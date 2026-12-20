"""Obsidian vault: današnja dnevna beleška, zadaci, "Sledeće:" i brze beleške sa tableta (u inbox/)."""
import datetime as dt
import logging
import os
import re
import threading

log = logging.getLogger("bento")
TASK = re.compile(r"^\s*[-*]\s+\[( |x|X)\]\s+(.*)$")
TIME = re.compile(r"\b([01]?\d|2[0-3])[:.]([0-5]\d)\b")
MAX_NOTE = 6000


class Vault:
    def __init__(self, cfg):
        self.root = cfg["vault"]
        self.daily_dir = cfg["daily_dir"]
        self.daily_name = cfg["daily_name"]
        self.inbox_dir = cfg["inbox_dir"]
        self.lock = threading.Lock()

    def ok(self):
        return os.path.isdir(self.root)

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

    def add_quick(self, text):
        text = " ".join(text.split())[:500]
        if not text or not self.ok():
            return False
        p = self.inbox_path()
        with self.lock:
            os.makedirs(os.path.dirname(p), exist_ok=True)
            new = not os.path.exists(p)
            with open(p, "a", encoding="utf-8") as f:
                if new:
                    f.write("---\ntype: inbox\nsource: bento-hub-16\ncreated: %s\n---\n\n# Brze beleške sa tableta\n\n"
                            % dt.date.today().isoformat())
                f.write("- %s %s\n" % (dt.datetime.now().strftime("%H:%M"), text))
        log.info("brza beleška upisana u %s", p)
        return True
