"""Obsidian vault: today's daily note, tasks, the "next" item and quick notes from the tablet (in inbox/)."""
import datetime as dt
import hashlib
import json
import logging
import os
import re
import threading
import time

log = logging.getLogger("bento")
TASK = re.compile(r"^\s*[-*]\s+\[( |x|X)\]\s+(.*)$")
FOCUS_HEAD = re.compile(r"^#{1,6}\s*(fokus|focus)\b", re.I)
APPLIED = os.path.join(os.path.dirname(os.path.abspath(__file__)), "applied_ops.json")
TIME = re.compile(r"\b([01]?\d|2[0-3])[:.]([0-5]\d)\b")
MAX_NOTE = 6000


SEARCH_SKIP = {"appdata", "node_modules", "onedrive", "$recycle.bin", "windows", "program files"}
SEARCH_MAX_DIRS = 400  # bound on directories listed while searching (keeps startup fast)


def _search_roots():
    """(folder, depth): the user's Documents folders two levels deep, the home folder one level deep."""
    home = os.path.expanduser("~")
    roots = [(os.path.join(home, "Documents"), 2), (os.path.join(home, "OneDrive", "Documents"), 2)]
    if os.environ.get("OneDrive"):
        roots.append((os.path.join(os.environ["OneDrive"], "Documents"), 2))
    roots.append((home, 1))
    return roots


def _find_vault(preferred):
    """Folder with .obsidian: the configured path first, then a shallow, bounded search under
    Documents and the home folder. Folder names containing "vault" are checked first."""
    if preferred and os.path.isdir(os.path.join(preferred, ".obsidian")):
        return preferred
    seen, listed = set(), 0
    for base, depth in _search_roots():
        level = [base]
        for _ in range(depth):
            nxt = []
            for d in level:
                if listed >= SEARCH_MAX_DIRS:
                    break
                listed += 1
                try:
                    names = os.listdir(d)
                except OSError:
                    continue
                for n in sorted(names, key=lambda x: ("vault" not in x.lower(), x.lower())):
                    if n.startswith((".", "$")) or n.lower() in SEARCH_SKIP:
                        continue
                    c = os.path.join(d, n)
                    key = os.path.normcase(c)
                    if key in seen or not os.path.isdir(c):
                        continue
                    seen.add(key)
                    if os.path.isdir(os.path.join(c, ".obsidian")):
                        return c
                    nxt.append(c)
            level = nxt
    if preferred and os.path.isdir(preferred):
        return preferred
    return None


class Vault:
    RETRY_S = 60

    def __init__(self, cfg):
        raw = cfg.get("vault_path") or cfg.get("vault") or ""
        self.cfg_root = os.path.expanduser(os.path.expandvars(str(raw).strip().strip('"')))
        self.root = self.cfg_root
        self.daily_dir = cfg["daily_dir"]
        self.daily_name = cfg["daily_name"]
        self.inbox_dir = cfg["inbox_dir"]
        self.lock = threading.Lock()
        self._next_try = 0.0
        self._resolve()

    def _resolve(self):
        """If the configured path is missing or empty (e.g. a drive not ready at autostart), look for a vault."""
        self._next_try = time.time() + self.RETRY_S
        if self.root and os.path.isdir(self.root):
            return True
        found = _find_vault(self.cfg_root)
        if found:
            if found != self.cfg_root:
                log.info("vault found: %s (config.json vault_path: %r)", found, self.cfg_root)
            self.root = found
            return True
        log.warning("vault not found (config.json vault_path: %r); set vault_path to your Obsidian vault folder",
                    self.cfg_root)
        return False

    def ok(self):
        if self.root and os.path.isdir(self.root):
            return True
        return time.time() >= self._next_try and self._resolve()

    def daily_path(self, day=None):
        day = day or dt.date.today()
        return os.path.join(self.root, self.daily_dir, day.strftime(self.daily_name))

    def inbox_path(self, day=None):
        day = day or dt.date.today()
        return os.path.join(self.root, self.inbox_dir, day.strftime("%Y-%m-%d") + "-tablet.md")

    @staticmethod
    def _read(path, limit=MAX_NOTE * 4):
        try:
            with open(path, encoding="utf-8", errors="replace") as f:
                return f.read(limit)
        except OSError:
            return None

    @staticmethod
    def _strip_frontmatter(text):
        if text.startswith("---"):
            end = text.find("\n---", 3)
            if end != -1:
                return text[end + 4:].lstrip("\n")
        return text

    def today(self):
        """Dnevna beleška + zadaci + sledeća stavka sa vremenom."""
        if not self.ok():
            return {"ok": False, "code": "vault_not_found", "error": "vault not found"}
        p = self.daily_path()
        raw = self._read(p)
        text = self._strip_frontmatter(raw) if raw is not None else ""
        tasks = self._tasks(text)
        inbox = self._read(self.inbox_path())
        if inbox:
            tasks += self._tasks(self._strip_frontmatter(inbox))
        return {
            "ok": True,
            "file": os.path.basename(p),
            "exists": raw is not None,
            "text": text[:MAX_NOTE],
            "tasks_open": [t["text"] for t in tasks if not t["done"]][:8],
            "tasks_done": sum(1 for t in tasks if t["done"]),
            "tasks_total": len(tasks),
            "next": self._next(tasks),
            "quick_today": self._quick_lines(inbox),
        }

    @staticmethod
    def _tasks(text):
        out = []
        for line in text.splitlines():
            m = TASK.match(line)
            if m:
                out.append({"done": m.group(1).lower() == "x", "text": m.group(2).strip()[:120]})
        return out

    @staticmethod
    def _next(tasks):
        now = dt.datetime.now()
        best = None
        for t in tasks:
            if t["done"]:
                continue
            m = TIME.search(t["text"])
            if not m:
                continue
            h, mi = int(m.group(1)), int(m.group(2))
            when = now.replace(hour=h, minute=mi, second=0, microsecond=0)
            if when < now - dt.timedelta(minutes=10):
                continue
            label = (t["text"][:m.start()] + t["text"][m.end():]).strip(" -–:") or t["text"]
            if best is None or when < best[0]:
                best = (when, "%02d:%02d" % (h, mi), label)
        return {"time": best[1], "text": best[2][:80]} if best else None

    @staticmethod
    def _quick_lines(inbox):
        if not inbox:
            return []
        return [ln[2:].strip() for ln in inbox.splitlines() if ln.startswith("- ")][-6:]

    def add_quick(self, text, uuid=None):
        text = " ".join((text or "").split())[:500]
        if not text or not self.ok():
            return False
        if uuid and uuid in self._applied():
            return True
        p = self.inbox_path()
        with self.lock:
            os.makedirs(os.path.dirname(p), exist_ok=True)
            new = not os.path.exists(p)
            with open(p, "a", encoding="utf-8") as f:
                if new:
                    f.write("---\ntype: inbox\nsource: bento-hub-16\ncreated: %s\n---\n\n# Brze beleške sa tableta\n\n"
                            % dt.date.today().isoformat())
                f.write("- %s %s\n" % (dt.datetime.now().strftime("%H:%M"), text))
            if uuid:
                self._mark_applied(uuid)
        log.info("brza beleška upisana u %s", p)
        return True

    # ------------------------------------------------------------------ zadaci (swipe) i fokus log
    @staticmethod
    def task_id(rel, line):
        return hashlib.sha1((rel + "\n" + line.strip()).encode("utf-8")).hexdigest()[:16]

    def _task_files(self):
        today = dt.date.today()
        out = []
        for i in range(7):
            p = self.daily_path(today - dt.timedelta(days=i))
            if os.path.isfile(p):
                out.append(p)
        inbox = os.path.join(self.root, self.inbox_dir)
        if os.path.isdir(inbox):
            limit = dt.datetime.now().timestamp() - 14 * 86400
            for n in sorted(os.listdir(inbox)):
                p = os.path.join(inbox, n)
                if n.lower().endswith(".md") and os.path.isfile(p) and os.path.getmtime(p) >= limit:
                    out.append(p)
        return out

    def tasks(self, limit=60):
        if not self.ok():
            return {"ok": False, "code": "vault_not_found", "error": "vault not found", "tasks": []}
        items = []
        for p in self._task_files():
            rel = os.path.relpath(p, self.root).replace("\\", "/")
            text = self._read(p) or ""
            for line in text.splitlines():
                m = TASK.match(line)
                if m and m.group(1) == " ":
                    items.append({"id": self.task_id(rel, line), "file": rel, "text": m.group(2).strip()[:140]})
                    if len(items) >= limit:
                        return {"ok": True, "tasks": items}
        return {"ok": True, "tasks": items}

    # idempotentnost Outbox operacija (tablet može poslati istu operaciju dvaput)
    def _applied(self):
        try:
            with open(APPLIED, encoding="utf-8") as f:
                return json.load(f)
        except (OSError, ValueError):
            return []

    def _mark_applied(self, uuid):
        lst = self._applied()[-499:]
        lst.append(uuid)
        try:
            with open(APPLIED, "w", encoding="utf-8") as f:
                json.dump(lst, f)
        except OSError:
            pass

    @staticmethod
    def _write_atomic(path, text):
        tmp = path + ".bento.tmp"
        with open(tmp, "w", encoding="utf-8", newline="") as f:
            f.write(text)
        os.replace(tmp, path)

    def toggle(self, op):
        """Menja tačno jedan red '- [ ]' <-> '- [x]'; ništa drugo u fajlu se ne dira."""
        uuid, tid, rel, done = op.get("uuid", ""), op.get("id", ""), op.get("file", ""), bool(op.get("done", True))
        if not uuid or uuid in self._applied():
            return True, "already applied"
        p = os.path.realpath(os.path.join(self.root, rel))
        if not p.startswith(os.path.realpath(self.root) + os.sep) or not p.lower().endswith(".md"):
            return False, "invalid path"
        with self.lock:
            raw = self._read(p, limit=2_000_000)
            if raw is None:
                return False, "file does not exist"
            lines = raw.splitlines(True)
            hit = None
            for i, line in enumerate(lines):
                if TASK.match(line.rstrip("\r\n")) and self.task_id(rel, line.rstrip("\r\n")) == tid:
                    hit = i
                    break
            if hit is None:
                want = (op.get("text") or "").strip()
                for i, line in enumerate(lines):
                    m = TASK.match(line.rstrip("\r\n"))
                    if m and want and m.group(2).strip()[:140] == want:
                        hit = i
                        break
            if hit is None:
                return False, "task not found (changed on the PC)"
            line = lines[hit]
            new = re.sub(r"\[( |x|X)\]", "[x]" if done else "[ ]", line, count=1)
            lines[hit] = new
            self._write_atomic(p, "".join(lines))
            self._mark_applied(uuid)
        log.info("zadatak %s u %s", "štikliran" if done else "vraćen", rel)
        return True, "ok"

    def focus_log(self, op):
        """'- [f] 25m — zadatak (HH:MM)' ispod '## Fokus' u današnjoj belešci, inače u inbox/."""
        uuid = op.get("uuid", "")
        if not uuid or uuid in self._applied():
            return True, "already applied"
        if not self.ok():
            return False, "vault not found"
        task = " ".join(str(op.get("task") or "Fokus").split())[:120]
        line = "- [f] %dm — %s (%s)\n" % (int(op.get("minutes", 25)), task, op.get("at") or dt.datetime.now().strftime("%H:%M"))
        with self.lock:
            p = self.daily_path()
            raw = self._read(p, limit=2_000_000)
            if raw is not None:
                lines = raw.splitlines(True)
                for i, l in enumerate(lines):
                    if FOCUS_HEAD.match(l.strip()):
                        j = i + 1
                        while j < len(lines) and lines[j].lstrip().startswith("- [f]"):
                            j += 1
                        if lines and not lines[-1].endswith("\n"):
                            lines[-1] += "\n"
                        lines.insert(j, line)
                        self._write_atomic(p, "".join(lines))
                        self._mark_applied(uuid)
                        log.info("fokus upisan u dnevnu belešku")
                        return True, "daily note"
            ip = self.inbox_path()
            os.makedirs(os.path.dirname(ip), exist_ok=True)
            new = not os.path.exists(ip)
            with open(ip, "a", encoding="utf-8") as f:
                if new:
                    f.write("---\ntype: inbox\nsource: bento-hub-16\ncreated: %s\n---\n\n# Brze beleške sa tableta\n\n"
                            % dt.date.today().isoformat())
                f.write(line)
            self._mark_applied(uuid)
        log.info("fokus upisan u inbox (nema '## Fokus' naslova)")
        return True, "inbox"


# ---------------------------------------------------------------- v0.5.3: rokovi, FOKUS nedelja, dnevna iz šablona
DUE = re.compile(r"(?:📅\s*|\[?due::\s*|\bdue:\s*|\brok:\s*|@)(\d{4}-\d{2}-\d{2})\]?", re.I)
FOCUS_LINE = re.compile(r"^\s*-\s*\[f\]\s*(\d{1,3})\s*m\b", re.I)
SKIP_DIRS = {"templates", "archive", "node_modules"}
MONTHS_SR = ["januar", "februar", "mart", "april", "maj", "jun", "jul", "avgust", "septembar", "oktobar",
             "novembar", "decembar"]
DAYS_FULL_SR = ["ponedeljak", "utorak", "sreda", "četvrtak", "petak", "subota", "nedelja"]


class Plan:
    """Čitanje plana iz vault-a. Rokovi: keš po mtime-u fajla + skeniranje najviše jednom u 2 min."""
    SCAN_S = 120

    def __init__(self, vault):
        self.v = vault
        self.cache = {}
        self.last = 0.0
        self.items = []
        self.lock = threading.Lock()

    def deadlines(self, limit=8):
        if not self.v.ok():
            return []
        with self.lock:
            if time.time() - self.last >= self.SCAN_S:
                self._scan()
                self.last = time.time()
            return self.items[:limit]

    def _scan(self):
        root = self.v.root
        seen, out = set(), []
        horizon = (dt.date.today() + dt.timedelta(days=45)).isoformat()
        oldest = (dt.date.today() - dt.timedelta(days=60)).isoformat()  # davno zaboravljeni rokovi ne zatrpavaju listu
        for d, dirs, files in os.walk(root):
            dirs[:] = [x for x in dirs if not x.startswith(".") and x.lower() not in SKIP_DIRS]
            for n in files:
                if not n.lower().endswith(".md"):
                    continue
                p = os.path.join(d, n)
                try:
                    mt = os.path.getmtime(p)
                except OSError:
                    continue
                seen.add(p)
                c = self.cache.get(p)
                if c is None or c[0] != mt:
                    c = (mt, self._file_items(p, os.path.relpath(p, root).replace("\\", "/")))
                    self.cache[p] = c
                out.extend(i for i in c[1] if oldest <= i["date"] <= horizon)
        for p in [k for k in self.cache if k not in seen]:
            del self.cache[p]
        out.sort(key=lambda i: (i["date"], i["text"]))
        self.items = out

    @staticmethod
    def _file_items(path, rel):
        items = []
        try:
            with open(path, encoding="utf-8", errors="replace") as f:
                for line in f:
                    m = TASK.match(line.rstrip("\r\n"))
                    if not m or m.group(1) != " ":
                        continue
                    dm = DUE.search(m.group(2))
                    if not dm:
                        continue
                    text = (m.group(2)[:dm.start()] + m.group(2)[dm.end():]).strip(" -–")
                    text = re.sub(r"\s+", " ", text)[:90] or "Rok"
                    items.append({"date": dm.group(1), "text": text, "file": rel})
        except OSError:
            pass
        return items

    def focus_week(self):
        """Minuti fokusa za poslednjih 7 dana (najstariji → danas), iz dnevnih beleški i inbox/ rezerve.
        Rezultat se kešira 60 s (hub se traži često, a čita se 14 malih fajlova)."""
        fw = getattr(self, "_fw", None)
        if fw and time.time() - fw[0] < 60 and fw[1] == dt.date.today():
            return fw[2]
        out = self._focus_week()
        self._fw = (time.time(), dt.date.today(), out)
        return out

    def _focus_week(self):
        out = []
        today = dt.date.today()
        for k in range(6, -1, -1):
            day = today - dt.timedelta(days=k)
            total = 0
            if self.v.ok():
                for p in (self.v.daily_path(day), self.v.inbox_path(day)):
                    raw = self.v._read(p, limit=400_000)
                    if raw:
                        for line in raw.splitlines():
                            m = FOCUS_LINE.match(line)
                            if m:
                                total += int(m.group(1))
            out.append(total)
        return out

    def create_daily(self, op):
        """Pravi današnju dnevnu belešku iz šablona; postojeću nikad ne menja."""
        uuid = op.get("uuid", "")
        if uuid and uuid in self.v._applied():
            return True, "already applied"
        if not self.v.ok():
            return False, "vault not found"
        p = self.v.daily_path()
        if os.path.exists(p):
            if uuid:
                self.v._mark_applied(uuid)
            return True, "already exists"
        text, src = self._template()
        today = dt.date.today()
        now = dt.datetime.now()
        repl = {
            "{{date}}": today.isoformat(), "{{title}}": os.path.splitext(os.path.basename(p))[0],
            "{{time}}": now.strftime("%H:%M"),
            "{{date:YYYY-MM-DD}}": today.isoformat(),
            "{{date:dddd}}": DAYS_FULL_SR[today.weekday()],
        }
        for k, v in repl.items():
            text = text.replace(k, v)
        with self.v.lock:
            os.makedirs(os.path.dirname(p), exist_ok=True)
            try:
                with open(p, "x", encoding="utf-8", newline="") as f:
                    f.write(text)
            except FileExistsError:
                return True, "already exists"
            if uuid:
                self.v._mark_applied(uuid)
        log.info("dnevna beleška napravljena (%s)", src)
        return True, "created"

    def _template(self):
        root = self.v.root
        name = None
        try:
            with open(os.path.join(root, ".obsidian", "daily-notes.json"), encoding="utf-8") as f:
                name = (json.load(f).get("template") or "").strip() or None
        except (OSError, ValueError):
            pass
        cands = []
        if name:
            cands.append(os.path.join(root, name if name.lower().endswith(".md") else name + ".md"))
        tdir = os.path.join(root, "templates")
        try:
            for n in sorted(os.listdir(tdir)):
                low = n.lower()
                if low.endswith(".md") and ("daily" in low or "dnev" in low):
                    cands.append(os.path.join(tdir, n))
        except OSError:
            pass
        for c in cands:
            raw = self.v._read(c, limit=200_000)
            if raw is not None:
                return raw, os.path.relpath(c, root).replace("\\", "/")
        t = dt.date.today()
        body = ("---\ndate: %s\ntype: daily\n---\n\n# %s, %d. %s %d.\n\n## Zadaci\n\n- [ ] \n\n## Beleške\n\n## Fokus\n"
                % (t.isoformat(), DAYS_FULL_SR[t.weekday()].capitalize(), t.day, MONTHS_SR[t.month - 1], t.year))
        return body, "podrazumevani šablon"
