"""Obsidian vault: današnja dnevna beleška, zadaci, "Sledeće:" i brze beleške sa tableta (u inbox/)."""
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


DEFAULT_VAULT = r"D:\Notes\Notes"


def _find_vault(preferred):
    """Traži folder sa .obsidian: prvo zadata putanja, pa podrazumevana, pa jedan nivo ispod uobičajenih mesta."""
    cands = [preferred, DEFAULT_VAULT]
    home = os.path.expanduser("~")
    for base in (r"D:\Notes", r"D:\\", os.path.join(home, "Documents"), home,
                 os.path.join(home, "OneDrive", "Documents")):
        try:
            for n in sorted(os.listdir(base), key=lambda x: ("vault" not in x.lower(), x.lower())):
                cands.append(os.path.join(base, n))
        except OSError:
            pass
    for c in cands:
        if c and os.path.isdir(os.path.join(c, ".obsidian")):
            return c
    for c in cands[:2]:
        if c and os.path.isdir(c):
            return c
    return None


class Vault:
    RETRY_S = 60

    def __init__(self, cfg):
        self.cfg_root = os.path.expandvars(str(cfg["vault"]).strip().strip('"'))
        self.root = self.cfg_root
        self.daily_dir = cfg["daily_dir"]
        self.daily_name = cfg["daily_name"]
        self.inbox_dir = cfg["inbox_dir"]
        self.lock = threading.Lock()
        self._next_try = 0.0
        self._resolve()

    def _resolve(self):
        """Ako zadata putanja ne postoji (npr. disk D: još nije spreman pri autostartu), nađi vault sam."""
        self._next_try = time.time() + self.RETRY_S
        if os.path.isdir(self.root):
            return True
        found = _find_vault(self.cfg_root)
        if found:
            if found != self.cfg_root:
                log.warning("vault iz config.json ne postoji (%r) - koristim pronađeni: %s", self.cfg_root, found)
            self.root = found
            return True
        log.warning("vault nije pronađen: config=%r, disk postoji=%s", self.cfg_root,
                    os.path.isdir(os.path.splitdrive(self.cfg_root)[0] + "\\"))
        return False

    def ok(self):
        if os.path.isdir(self.root):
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
            return {"ok": False, "error": "vault nije pronađen"}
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
            return {"ok": False, "error": "vault nije pronađen", "tasks": []}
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
            return True, "već primenjeno"
        p = os.path.realpath(os.path.join(self.root, rel))
        if not p.startswith(os.path.realpath(self.root) + os.sep) or not p.lower().endswith(".md"):
            return False, "neispravna putanja"
        with self.lock:
            raw = self._read(p, limit=2_000_000)
            if raw is None:
                return False, "fajl ne postoji"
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
                return False, "zadatak nije pronađen (izmenjen na PC-u)"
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
            return True, "već primenjeno"
        if not self.ok():
            return False, "vault nije pronađen"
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
                        return True, "dnevna beleška"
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
