"""Google Kalendar (ili bilo koji iCal) preko privatnog ICS linka iz config.json ("calendar_ics").

RAM: fajl se čita red po red (bez celog ICS-a u memoriji), čuvaju se samo događaji koji mogu da padnu u
prozor od 7 dana; urllib/ssl se učitavaju tek ako je link podešen. Bez zoneinfo/tzdata (nema ih na Windows-u):
'Z' vreme se pretvara u lokalno vreme PC-a, TZID vreme se uzima kao lokalno vreme PC-a.
"""
import calendar
import datetime as dt
import logging
import threading
import time

log = logging.getLogger("bento")
PERIOD = 30 * 60  # + gzip i uslovni GET (304 = bez preuzimanja), da kalendar ne troši internet
WINDOW_DAYS = 7
DAYS_EN = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"]
WD = {"MO": 0, "TU": 1, "WE": 2, "TH": 3, "FR": 4, "SA": 5, "SU": 6}


def _parse_dt(value, params):
    """Vraća (datetime lokalno, all_day)."""
    v = value.strip()
    if "VALUE=DATE" in params or (len(v) == 8 and v.isdigit()):
        return dt.datetime(int(v[0:4]), int(v[4:6]), int(v[6:8])), True
    d = dt.datetime(int(v[0:4]), int(v[4:6]), int(v[6:8]), int(v[9:11]), int(v[11:13]), int(v[13:15] or 0))
    if v.endswith("Z"):
        d = dt.datetime.fromtimestamp(calendar.timegm(d.timetuple()))
    return d, False


def _unescape(s):
    return s.replace("\\n", " ").replace("\\N", " ").replace("\\,", ",").replace("\\;", ";").replace("\\\\", "\\").strip()


def _rrule(s):
    out = {}
    for part in s.split(";"):
        if "=" in part:
            k, v = part.split("=", 1)
            out[k.upper()] = v
    return out


def _occurrences(start, rule, lo, hi):
    """Pojavljivanja ponavljajućeg događaja u [lo, hi]. Podržano: DAILY/WEEKLY(+BYDAY)/MONTHLY/YEARLY,
    INTERVAL, COUNT, UNTIL. Ograničeno na 3000 koraka."""
    freq = rule.get("FREQ", "")
    step = max(1, int(rule.get("INTERVAL", "1") or 1))
    count = int(rule["COUNT"]) if rule.get("COUNT", "").isdigit() else None
    until = None
    if rule.get("UNTIL"):
        try:
            until, _ = _parse_dt(rule["UNTIL"], "")
        except (ValueError, IndexError):
            until = None
    byday = [WD[d[-2:]] for d in rule.get("BYDAY", "").split(",") if d[-2:] in WD]
    n = 0
    i = 0
    while i < 3000:
        if freq == "DAILY":
            cands = [start + dt.timedelta(days=i * step)]
        elif freq == "WEEKLY":
            base = start + dt.timedelta(weeks=i * step)
            if byday:
                monday = base - dt.timedelta(days=base.weekday())
                cands = sorted(monday + dt.timedelta(days=w) for w in byday)
                cands = [c for c in cands if c >= start]
            else:
                cands = [base]
        elif freq == "MONTHLY":
            m = start.month - 1 + i * step
            y, m = start.year + m // 12, m % 12 + 1
            try:
                cands = [start.replace(year=y, month=m)]
            except ValueError:
                cands = []
        elif freq == "YEARLY":
            try:
                cands = [start.replace(year=start.year + i * step)]
            except ValueError:
                cands = []
        else:
            return
        for c in cands:
            if (until and c > until) or (count is not None and n >= count) or c > hi:
                return
            n += 1
            if c >= lo:
                yield c
        i += 1


class Calendar(threading.Thread):
    def __init__(self, cfg):
        super().__init__(daemon=True, name="calendar")
        self.url = (cfg.get("calendar_ics") or "").strip()
        self.lock = threading.Lock()
        self.events = []
        self.status = "not_configured" if not self.url else "waiting"  # stable codes: not_configured|waiting|ok|error
        self.etag = None
        self.modified = None

    def configured(self):
        return bool(self.url)

    def run(self):
        if not self.url:
            log.info("Kalendar nije podešen (config.json -> calendar_ics) - preskačem")
            return
        while True:
            self.fetch()
            time.sleep(PERIOD)

    def fetch(self):
        import urllib.request
        now = dt.datetime.now()
        lo, hi = now - dt.timedelta(hours=12), now + dt.timedelta(days=WINDOW_DAYS)
        found, masters, overrides = [], [], {}
        try:
            import gzip
            import urllib.error
            import bento_mem
            h = {"User-Agent": "BentoBridge", "Accept-Encoding": "gzip"}
            if self.etag:
                h["If-None-Match"] = self.etag
            if self.modified:
                h["If-Modified-Since"] = self.modified
            req = urllib.request.Request(self.url.replace("webcal://", "https://"), headers=h)
            try:
                r = urllib.request.urlopen(req, timeout=20)
            except urllib.error.HTTPError as he:
                if he.code == 304:  # nije se menjao: zadrži postojeće događaje, ~0 KB
                    with self.lock:
                        self.status = "ok"
                    return
                raise
            with r:
                self.etag = r.headers.get("ETag")
                self.modified = r.headers.get("Last-Modified")
                cl = r.headers.get("Content-Length")
                src = gzip.GzipFile(fileobj=r) if (r.headers.get("Content-Encoding") or "").lower() == "gzip" else r
                ev, prev = None, None
                for raw in src:
                    line = raw.decode("utf-8", "replace").rstrip("\r\n")
                    if line[:1] in (" ", "\t") and prev is not None:
                        prev[1] += line[1:]
                        continue
                    if prev is not None and ev is not None:
                        self._field(ev, prev[0], prev[1])
                    prev = None
                    if line == "BEGIN:VEVENT":
                        ev = {"ex": set()}
                    elif line == "END:VEVENT" and ev is not None:
                        self._collect(ev, lo, hi, found, masters, overrides)
                        ev = None
                    elif ev is not None and ":" in line:
                        k, v = line.split(":", 1)
                        prev = [k, v]
            bento_mem.net_add(int(cl) if cl and cl.isdigit() else 0)
            for m in masters:
                skip = m["ex"] | overrides.get(m.get("uid"), set())
                for c in _occurrences(m["start"], m["rule"], lo, hi):
                    if c not in skip:
                        found.append((c, m["allday"], m["title"]))
            found.sort(key=lambda e: e[0])
            with self.lock:
                self.events = found[:20]
                self.status = "ok"
            log.info("kalendar: %d događaja u narednih %d dana", len(found), WINDOW_DAYS)
        except Exception as e:  # noqa: BLE001
            with self.lock:
                self.status = "error"
            log.warning("kalendar nije preuzet: %s", e)

    @staticmethod
    def _field(ev, key, val):
        name, _, params = key.partition(";")
        name = name.upper()
        try:
            if name == "DTSTART":
                ev["start"], ev["allday"] = _parse_dt(val, params)
            elif name == "SUMMARY":
                ev["title"] = _unescape(val)[:80]
            elif name == "RRULE":
                ev["rule"] = _rrule(val)
            elif name == "EXDATE":
                for v in val.split(","):
                    ev["ex"].add(_parse_dt(v, params)[0])
            elif name == "RECURRENCE-ID":
                ev["recur"] = _parse_dt(val, params)[0]
            elif name == "UID":
                ev["uid"] = val
            elif name == "STATUS" and val.upper() == "CANCELLED":
                ev["cancelled"] = True
        except (ValueError, IndexError):
            pass

    @staticmethod
    def _collect(ev, lo, hi, found, masters, overrides):
        if "start" not in ev:
            return
        if "recur" in ev:  # izmenjena pojava ponavljajućeg događaja: sakrij original
            overrides.setdefault(ev.get("uid"), set()).add(ev["recur"])
        if ev.get("cancelled"):
            return
        title = ev.get("title") or ""  # untitled: the app shows its own word for "Event"
        if "rule" in ev and "recur" not in ev:
            masters.append({"start": ev["start"], "rule": ev["rule"], "ex": ev["ex"], "uid": ev.get("uid"),
                            "allday": ev["allday"], "title": title})
        elif lo <= ev["start"] <= hi or (ev["allday"] and lo.date() <= ev["start"].date() <= hi.date()):
            found.append((ev["start"], ev["allday"], title))

    def next_event(self):
        """Sledeći događaj u obliku koji tablet već prikazuje: {"time": "tomorrow 09:00", "text": ..., "at": ts, "date", "clock", "all_day"}."""
        now = dt.datetime.now()
        with self.lock:
            evs = list(self.events)
        timed = [e for e in evs if not e[1] and e[0] >= now - dt.timedelta(minutes=10)]
        allday = [e for e in evs if e[1] and e[0].date() >= now.date()]
        e = timed[0] if timed else (allday[0] if allday else None)
        if e is None:
            return None
        # "time" is a ready English label (older apps); "date"/"clock"/"all_day" let the app build it in its language
        return {"time": self.label(e[0], e[1], now), "text": e[2], "at": int(time.mktime(e[0].timetuple())),
                "date": e[0].date().isoformat(), "clock": "" if e[1] else e[0].strftime("%H:%M"), "all_day": e[1]}

    def today(self):
        now = dt.datetime.now()
        with self.lock:
            return [{"time": "all day" if a else s.strftime("%H:%M"), "all_day": a, "text": t}
                    for s, a, t in self.events if s.date() == now.date() and (a or s >= now - dt.timedelta(hours=1))][:5]

    @staticmethod
    def label(start, allday, now):
        days = (start.date() - now.date()).days
        day = "" if days == 0 else ("tomorrow" if days == 1 else DAYS_EN[start.weekday()])
        if allday:
            return day or "today"
        return (day + " " if day else "") + start.strftime("%H:%M")
