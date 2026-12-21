"""PC strana: plejer za music_dir na zvučnicima PC-a (MCI/winmm, bez ffmpeg-a), Mini PC Deck i CPU/RAM (ctypes)."""
import ctypes
import logging
import os
import platform
import threading
import time

log = logging.getLogger("bento")
IS_WIN = platform.system() == "Windows"
MCI_EXT = (".mp3", ".wav", ".wma", ".m4a", ".aac")
TAB_EXT = (".mp3", ".m4a", ".aac", ".ogg", ".wav", ".flac")


class PcPlayer:
    """Jedan MCI uređaj ("bento"), red pesama, auto-sledeća. Sve komande pod jednim lock-om."""

    def __init__(self, music_dir):
        self.dir = os.path.realpath(os.path.expanduser(os.path.expandvars(music_dir)))
        self.lock = threading.RLock()
        self.queue, self.idx = [], -1
        self.playing = self.paused = False
        self.length = 0
        threading.Thread(target=self._watch, daemon=True, name="pcplayer").start()

    # ---------- biblioteka
    def safe(self, rel, exts=TAB_EXT):
        """Samo fajlovi unutar music_dir (zaštita od ../ i apsolutnih putanja)."""
        if not rel or "\x00" in rel:
            return None
        p = os.path.realpath(os.path.join(self.dir, rel))
        if not (p.startswith(self.dir + os.sep)) or not os.path.isfile(p) or not p.lower().endswith(exts):
            return None
        return p

    def library(self, limit=1500):
        out = []
        if not os.path.isdir(self.dir):
            return {"ok": False, "dir": self.dir, "tracks": []}
        for d, dirs, names in os.walk(self.dir):
            dirs.sort(key=str.lower)
            for n in sorted(names, key=str.lower):
                if n.lower().endswith(TAB_EXT):
                    full = os.path.join(d, n)
                    try:
                        size = os.path.getsize(full)
                    except OSError:
                        continue
                    out.append({"path": os.path.relpath(full, self.dir).replace("\\", "/"), "size": size,
                                "pc": n.lower().endswith(MCI_EXT)})
                    if len(out) >= limit:
                        return {"ok": True, "dir": self.dir, "tracks": out, "truncated": True}
        return {"ok": True, "dir": self.dir, "tracks": out}

    # ---------- MCI
    @staticmethod
    def _mci(cmd):
        if not IS_WIN:
            log.info("[test] mci %s", cmd)
            return 0, ""
        buf = ctypes.create_unicode_buffer(256)
        r = ctypes.windll.winmm.mciSendStringW(cmd, buf, 255, None)
        return r, buf.value

    def _close(self):
        self._mci("close bento")

    def _start(self):
        self._close()
        if not (0 <= self.idx < len(self.queue)):
            self.playing = self.paused = False
            return False
        path = self.queue[self.idx]
        r, _ = self._mci('open "%s" type mpegvideo alias bento' % path)
        if r != 0:
            log.warning("MCI ne može da otvori %s (kod %d)", os.path.basename(path), r)
            self.playing = False
            return False
        self._mci("set bento time format milliseconds")
        _, ln = self._mci("status bento length")
        self.length = int(ln) if ln.isdigit() else 0
        self._mci("play bento")
        self.playing, self.paused = True, False
        return True

    def play(self, rels, start=0):
        with self.lock:
            files = [p for p in (self.safe(r, MCI_EXT) for r in rels) if p]
            if not files:
                return False
            self.queue, self.idx = files, max(0, min(start, len(files) - 1))
            return self._start()

    def active(self):
        return self.playing or self.paused

    def toggle(self):
        with self.lock:
            if not self.active():
                return False
            if self.paused:
                self._mci("resume bento")
            else:
                self._mci("pause bento")
            self.paused = not self.paused
            return True

    def step(self, d):
        with self.lock:
            if not self.queue:
                return False
            self.idx = (self.idx + d) % len(self.queue)
            return self._start()

    def seek(self, ms):
        with self.lock:
            if self.active():
                self._mci("play bento from %d" % max(0, int(ms)))
                self.paused = False

    def stop(self):
        with self.lock:
            self._close()
            self.playing = self.paused = False

    def state(self):
        with self.lock:
            if not self.active():
                return None
            _, pos = self._mci("status bento position")
            title = os.path.splitext(os.path.basename(self.queue[self.idx]))[0]
            return {"has": True, "title": title, "artist": "%d / %d" % (self.idx + 1, len(self.queue)),
                    "source": "PC muzika", "playing": not self.paused, "local": True,
                    "pos_ms": int(pos) if pos.isdigit() else 0, "dur_ms": self.length}

    def _watch(self):
        while True:
            time.sleep(1.0)
            with self.lock:
                if not self.playing or self.paused:
                    continue
                _, mode = self._mci("status bento mode")
                if mode == "stopped":
                    if self.idx < len(self.queue) - 1:
                        self.idx += 1
                        self._start()
                    else:
                        self.stop()


# --------------------------------------------------------------------------- Mini PC Deck
class _MEM(ctypes.Structure):
    _fields_ = [("dwLength", ctypes.c_ulong), ("dwMemoryLoad", ctypes.c_ulong),
                ("ullTotalPhys", ctypes.c_ulonglong), ("ullAvailPhys", ctypes.c_ulonglong),
                ("ullTotalPageFile", ctypes.c_ulonglong), ("ullAvailPageFile", ctypes.c_ulonglong),
                ("ullTotalVirtual", ctypes.c_ulonglong), ("ullAvailVirtual", ctypes.c_ulonglong),
                ("ullAvailExtendedVirtual", ctypes.c_ulonglong)]


class PcStats:
    def __init__(self):
        self._last = None

    @staticmethod
    def _times():
        i, k, u = (ctypes.c_ulonglong(), ctypes.c_ulonglong(), ctypes.c_ulonglong())
        ctypes.windll.kernel32.GetSystemTimes(ctypes.byref(i), ctypes.byref(k), ctypes.byref(u))
        return i.value, k.value + u.value  # kernel uključuje idle

    def snapshot(self):
        if not IS_WIN:
            return {"cpu": -1, "ram": -1}
        m = _MEM()
        m.dwLength = ctypes.sizeof(_MEM)
        ctypes.windll.kernel32.GlobalMemoryStatusEx(ctypes.byref(m))
        idle, total = self._times()
        cpu = -1
        if self._last:
            di, dt = idle - self._last[0], total - self._last[1]
            cpu = int(round(100.0 * (dt - di) / dt)) if dt > 0 else 0
        self._last = (idle, total)
        return {"cpu": cpu, "ram": int(m.dwMemoryLoad),
                "ram_total_gb": round(m.ullTotalPhys / 1073741824.0, 1)}


def pc_action(a):
    if not IS_WIN:
        log.info("[test] pc %s", a)
        return True
    u32 = ctypes.windll.user32
    if a == "lock":
        return bool(u32.LockWorkStation())
    if a == "screenoff":
        u32.PostMessageW(0xFFFF, 0x0112, 0xF170, 2)  # HWND_BROADCAST, WM_SYSCOMMAND, SC_MONITORPOWER, off
        return True
    if a == "sleep":
        return bool(ctypes.windll.powrprof.SetSuspendState(0, 1, 0))
    return False
