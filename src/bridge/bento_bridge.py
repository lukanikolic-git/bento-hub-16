"""
BentoBridge v2 - PC companion for Bento Hub 16 (Windows).

UDP 47016: discovery.  HTTP 47017 (home network only, fixed list of commands):
  GET  /api/status        media (SMTC or PC player) + volume + PC CPU/RAM + bridge RAM
  GET  /api/hub           weather (24 h; "place", "lat", "lon" from config.json "location") + Gmail + Obsidian summary
  GET  /api/notes/today   daily note           GET /api/tasks   open tasks (swipe)
  GET  /api/mail          latest 15 unread
  GET  /api/music/list    music_dir            GET /api/music/file?path=...  (cached on the tablet)
  POST /api/cmd/<playpause|next|prev|volup|voldown|mute>   /api/seek {ms}   /api/volume/<0-100>
  POST /api/open/<spotify|youtube|music>   /api/yt/play {q}   /api/pc/play {paths,start}
  POST /api/pcdeck/<lock|screenoff|sleep>
  POST /api/notes/quick {uuid,text}  /api/tasks/toggle {uuid,id,file,text,done}
  POST /api/focus/log {uuid,minutes,task,at}  /api/mail/seen {uid}   /api/admin/quit (127.0.0.1 only)
RAM budget: target <= 30 MB (max 50). Heavy modules (ssl, imaplib, email, urllib, webbrowser) are imported lazily.
"""
import asyncio
import ipaddress
import json
import logging
import os
import platform
import queue
import socket
import sys
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, quote, urlparse

DISCOVERY_PORT = 47016
HTTP_PORT = 47017
PKG = "io.github.bentohub"
HERE = os.path.dirname(os.path.abspath(__file__))
IS_WIN = platform.system() == "Windows"
NO_WINDOW = 0x08000000 if IS_WIN else 0
MUSIC_EXT = (".mp3", ".flac", ".m4a", ".wav", ".ogg", ".aac", ".wma", ".opus")

_handlers = [logging.FileHandler(os.path.join(HERE, "bridge.log"), encoding="utf-8")]
if sys.stdout is not None:  # pythonw (autostart) nema konzolu
    _handlers.append(logging.StreamHandler(sys.stdout))
logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(message)s", handlers=_handlers)
log = logging.getLogger("bento")

import bento_config  # noqa: E402
import bento_mem  # noqa: E402
import media_pc  # noqa: E402
from bento_mail import Mail  # noqa: E402
from bento_calendar import Calendar  # noqa: E402
from bento_vault import Plan, Vault  # noqa: E402
from bento_weather import Weather  # noqa: E402

VK = {"playpause": 0xB3, "next": 0xB0, "prev": 0xB1, "volup": 0xAF, "voldown": 0xAE, "mute": 0xAD}


def press_key(vk):
    if not IS_WIN:
        log.info("[test] key 0x%X", vk)
        return
    import ctypes
    ctypes.windll.user32.keybd_event(vk, 0, 0x1, 0)
    ctypes.windll.user32.keybd_event(vk, 0, 0x1 | 0x2, 0)


# --------------------------------------------------------------------------- audio radnik (SMTC + Core Audio, jedna nit)
class AudioWorker(threading.Thread):
    def __init__(self):
        super().__init__(daemon=True, name="audio")
        self.jobs = queue.Queue()
        self.lock = threading.Lock()
        self.state = {"has": False, "title": "", "artist": "", "source": "", "playing": False}
        self.volume, self.muted = -1, False
        self.smtc_ok = self.vol_ok = False
        self._mgr = self._vol = None

    def snapshot(self):
        with self.lock:
            return dict(self.state), self.volume, self.muted

    def submit(self, fn, *args):
        self.jobs.put((fn, args))

    def _init_volume(self):
        """Samo IAudioEndpointVolume (bez pycaw.utils/psutil)."""
        try:
            import comtypes
            try:
                comtypes.CoInitializeEx(comtypes.COINIT_MULTITHREADED)
            except OSError:
                pass
            from comtypes import CLSCTX_ALL
            from pycaw.api.endpointvolume import IAudioEndpointVolume
            from pycaw.api.mmdeviceapi import IMMDeviceEnumerator
            from pycaw.constants import CLSID_MMDeviceEnumerator
            enum = comtypes.CoCreateInstance(CLSID_MMDeviceEnumerator, IMMDeviceEnumerator, CLSCTX_ALL)
            dev = enum.GetDefaultAudioEndpoint(0, 1)
            vol = dev.Activate(IAudioEndpointVolume._iid_, CLSCTX_ALL, None).QueryInterface(IAudioEndpointVolume)
            vol.GetMasterVolumeLevelScalar()
            self._vol = vol
            if not self.vol_ok:
                log.info("jačina zvuka: Core Audio dostupan")
            self.vol_ok = True
        except Exception as e:  # noqa: BLE001
            self._vol = None
            log.warning("Core Audio nije dostupan (%s) - tasteri za jačinu", e)

    async def _init_smtc(self):
        try:
            from winrt.windows.media.control import \
                GlobalSystemMediaTransportControlsSessionManager as MediaManager
            self._mgr = await MediaManager.request_async()
            self.smtc_ok = True
            log.info("SMTC: Windows media sesija dostupna")
        except Exception as e:  # noqa: BLE001
            log.warning("SMTC nije dostupan (%s) - medijski tasteri", e)

    def run(self):
        loop = asyncio.new_event_loop()
        asyncio.set_event_loop(loop)
        if IS_WIN:
            self._init_volume()
            loop.run_until_complete(self._init_smtc())
        last_poll, last_dev = 0.0, time.time()
        while True:
            if IS_WIN and time.time() - last_dev > 60:
                last_dev = time.time()
                self._init_volume()
            try:
                fn, args = self.jobs.get(timeout=0.25)
                try:
                    r = fn(*args)
                    if asyncio.iscoroutine(r):
                        loop.run_until_complete(r)
                except Exception as e:  # noqa: BLE001
                    log.warning("komanda nije uspela: %s", e)
                last_poll = 0.0
            except queue.Empty:
                pass
            if time.time() - last_poll > 1.0:
                last_poll = time.time()
                try:
                    loop.run_until_complete(self._poll())
                except Exception as e:  # noqa: BLE001
                    log.debug("poll: %s", e)

    @staticmethod
    def _ms(td):
        try:
            return int(td.total_seconds() * 1000)
        except AttributeError:
            return int(td / 10000) if isinstance(td, int) else 0

    async def _poll(self):
        st = {"has": False, "title": "", "artist": "", "source": "", "playing": False}
        s = self._mgr.get_current_session() if self._mgr is not None else None
        if s is not None:
            props = await s.try_get_media_properties_async()
            info = s.get_playback_info()
            st["has"] = bool(props and (props.title or props.artist))
            st["title"] = (props.title or "") if props else ""
            st["artist"] = (props.artist or "") if props else ""
            st["source"] = source_name(s.source_app_user_model_id or "")
            st["playing"] = int(info.playback_status) == 4 if info else False
            try:
                tl = s.get_timeline_properties()
                dur = self._ms(tl.end_time) - self._ms(tl.start_time)
                if dur > 0:
                    st["pos_ms"], st["dur_ms"] = self._ms(tl.position), dur
            except Exception:  # noqa: BLE001
                pass
        vol, muted = self.volume, self.muted
        if self._vol is not None:
            try:
                vol = int(round(self._vol.GetMasterVolumeLevelScalar() * 100))
                muted = bool(self._vol.GetMute())
            except Exception:  # noqa: BLE001
                pass
        with self.lock:
            self.state, self.volume, self.muted = st, vol, muted

    async def media(self, cmd):
        s = self._mgr.get_current_session() if self._mgr is not None else None
        if s is not None and cmd in ("playpause", "next", "prev"):
            ok = await {"playpause": s.try_toggle_play_pause_async, "next": s.try_skip_next_async,
                        "prev": s.try_skip_previous_async}[cmd]()
            if ok:
                return
        if cmd == "mute" and self._vol is not None:
            self._vol.SetMute(0 if self._vol.GetMute() else 1, None)
            return
        if cmd in ("volup", "voldown") and self._vol is not None:
            v = self._vol.GetMasterVolumeLevelScalar() + (0.05 if cmd == "volup" else -0.05)
            self._vol.SetMasterVolumeLevelScalar(max(0.0, min(1.0, v)), None)
            return
        press_key(VK[cmd])

    async def seek(self, ms):
        s = self._mgr.get_current_session() if self._mgr is not None else None
        if s is not None:
            await s.try_change_playback_position_async(int(ms) * 10000)

    def set_volume(self, pct):
        if self._vol is not None:
            self._vol.SetMasterVolumeLevelScalar(max(0, min(100, pct)) / 100.0, None)
            if pct > 0 and self._vol.GetMute():
                self._vol.SetMute(0, None)


def source_name(aumid):
    a = aumid.lower()
    for key, name in (("spotify", "Spotify"), ("chrome", "Chrome"), ("msedge", "Edge"), ("firefox", "Firefox"),
                      ("opera", "Opera"), ("brave", "Brave"), ("zen", "Zen"), ("zunemusic", "Media Player"),
                      ("vlc", "VLC"), ("foobar", "foobar2000"), ("aimp", "AIMP"), ("musicbee", "MusicBee")):
        if key in a:
            return name
    base = aumid.split("!")[-1].split("\\")[-1]
    return base[:-4] if base.lower().endswith(".exe") else (base or "PC")


# --------------------------------------------------------------------------- izvori
def open_source(src):
    import webbrowser
    if src == "spotify":
        try:
            if IS_WIN:
                os.startfile("spotify:")  # noqa: S606
            return True, "Spotify"
        except OSError:
            webbrowser.open("https://open.spotify.com")
            return True, "Spotify (web)"
    if src == "youtube":
        if IS_WIN:
            webbrowser.open("https://www.youtube.com")
        return True, "YouTube"
    if src == "music":
        lib = PLAYER.library()
        paths = [t["path"] for t in lib["tracks"] if t["pc"]]
        if not paths:
            return False, "No music in " + PLAYER.dir
        return PLAYER.play(paths), "%d pesama" % len(paths)
    return False, "unknown source"


def yt_play(q):
    """Otvara najbolji pogodak (yt-dlp ako postoji) ili YouTube pretragu u pregledaču na PC-u."""
    import shutil
    import subprocess
    import webbrowser
    q = " ".join((q or "").split())[:120]
    if not q:
        return False, "empty search"
    url = "https://www.youtube.com/results?search_query=" + quote(q)
    exe = shutil.which("yt-dlp")
    if exe:
        try:
            r = subprocess.run([exe, "--get-id", "--no-warnings", "ytsearch1:" + q], capture_output=True, text=True,
                               timeout=20, creationflags=NO_WINDOW)
            vid = r.stdout.strip().splitlines()[0] if r.stdout.strip() else ""
            if len(vid) == 11:
                url = "https://www.youtube.com/watch?v=" + vid
        except Exception as e:  # noqa: BLE001
            log.info("yt-dlp: %s", e)
    if IS_WIN:
        webbrowser.open(url)
    log.info("YouTube: %s", "top pogodak" if "watch" in url else "pretraga")
    return True, "opened on the PC"


# --------------------------------------------------------------------------- stanje
AUDIO = AudioWorker()
PC_NAME = socket.gethostname()
CFG = bento_config.load()
WEATHER = Weather(bento_config.location(CFG))
MAIL = Mail(CFG["gmail"], CFG.get("gmail_allow_mark_read", False))
VAULT = Vault(CFG)
PLAN = Plan(VAULT)
CAL = Calendar(CFG)
PLAYER = media_pc.PcPlayer(CFG.get("music_dir") or "~/Music")
STATS = media_pc.PcStats()
SERVER = None


def status_json():
    media, vol, muted = AUDIO.snapshot()
    pcm = PLAYER.state()
    if pcm:
        media = pcm
    priv, _ = bento_mem.usage_mb()
    return {"ok": True, "name": PC_NAME, "media": media, "volume": vol, "muted": muted, "mem_mb": priv,
            "pc": STATS.snapshot(), "caps": {"smtc": AUDIO.smtc_ok, "volume": AUDIO.vol_ok}}


def hub_json():
    t = VAULT.today()
    m = MAIL.snapshot()
    m.pop("items", None)
    mail_top = MAIL.snapshot().get("items") or []
    m["top"] = (mail_top[0]["from"] + (": " + mail_top[0]["subject"] if mail_top[0]["subject"] else "")) if mail_top else None
    return {"ok": True, "weather": WEATHER.snapshot(), "mail": m,
            "vault": {"ok": t.get("ok", False), "file": t.get("file"), "exists": t.get("exists", False),
                      "preview": (t.get("text") or "")[:280], "tasks_open": t.get("tasks_open", [])[:3],
                      "tasks_done": t.get("tasks_done", 0), "tasks_total": t.get("tasks_total", 0),
                      "next": _next(t.get("next")), "quick_count": len(t.get("quick_today", []))},
            "deadlines": PLAN.deadlines(), "focus_week": PLAN.focus_week(),
            "calendar": {"configured": CAL.configured(), "status": CAL.status, "today": CAL.today()}}


def _next(vault_next):
    """„Sledeće:" = najraniji od: današnji zadatak sa vremenom iz vault-a ili događaj iz kalendara."""
    ev = CAL.next_event() if CAL.configured() else None
    if vault_next and ev:
        h, m = (int(x) for x in vault_next["time"].split(":"))
        vt = time.mktime(time.localtime()[:3] + (h, m, 0, 0, 0, -1))
        return vault_next if vt <= ev["at"] else _event_next(ev)
    if ev:
        return _event_next(ev)
    return vault_next


def _event_next(ev):
    return {k: ev[k] for k in ("time", "text", "date", "clock", "all_day") if k in ev}


def is_local(ip):
    try:
        a = ipaddress.ip_address(ip)
        return a.is_private or a.is_loopback or a.is_link_local
    except ValueError:
        return False


class Handler(BaseHTTPRequestHandler):
    server_version = "BentoBridge/2.0"
    protocol_version = "HTTP/1.0"

    def log_message(self, fmt, *args):
        line = args[0] if args else ""
        if not any(x in line for x in ("/api/status", "/api/hub", "/api/music/file")):
            log.info("%s %s", self.client_address[0], fmt % args)

    def _send(self, code, obj):
        body = json.dumps(obj, ensure_ascii=False).encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Connection", "close")
        self.end_headers()
        self.wfile.write(body)

    def _guard(self):
        if not is_local(self.client_address[0]):
            self._send(403, {"ok": False, "error": "local network only"})
            return False
        return True

    def do_GET(self):
        if not self._guard():
            return
        u = urlparse(self.path)
        p = u.path
        if p == "/api/status":
            self._send(200, status_json())
        elif p == "/api/hub":
            self._send(200, hub_json())
        elif p == "/api/notes/today":
            self._send(200, VAULT.today())
        elif p == "/api/tasks":
            self._send(200, VAULT.tasks())
        elif p == "/api/mail":
            self._send(200, MAIL.snapshot())
        elif p == "/api/music/list":
            self._send(200, PLAYER.library())
        elif p == "/api/music/file":
            self._file(parse_qs(u.query).get("path", [""])[0])
        else:
            self._send(404, {"ok": False})

    def _file(self, rel):
        path = PLAYER.safe(rel)
        if not path:
            self._send(403, {"ok": False, "error": "not allowed"})
            return
        size = os.path.getsize(path)
        self.send_response(200)
        self.send_header("Content-Type", "application/octet-stream")
        self.send_header("Content-Length", str(size))
        self.send_header("Connection", "close")
        self.end_headers()
        with open(path, "rb") as f:
            while True:
                chunk = f.read(64 * 1024)
                if not chunk:
                    break
                self.wfile.write(chunk)
        log.info("keš za tablet: %s (%d KB)", rel, size // 1024)

    def do_POST(self):
        if not self._guard():
            return
        n = int(self.headers.get("Content-Length") or 0)
        raw = self.rfile.read(min(n, 16384)) if n else b""
        try:
            body = json.loads(raw.decode("utf-8")) if raw else {}
        except ValueError:
            body = {}
        parts = self.path.strip("/").split("/")
        p = "/" + "/".join(parts)
        if len(parts) == 3 and parts[:2] == ["api", "cmd"] and parts[2] in VK:
            if PLAYER.active() and parts[2] in ("playpause", "next", "prev"):
                PLAYER.toggle() if parts[2] == "playpause" else PLAYER.step(1 if parts[2] == "next" else -1)
            else:
                AUDIO.submit(AUDIO.media, parts[2])
                time.sleep(0.35)
            self._send(200, status_json())
        elif p == "/api/seek":
            ms = int(body.get("ms", 0))
            PLAYER.seek(ms) if PLAYER.active() else AUDIO.submit(AUDIO.seek, ms)
            self._send(200, status_json())
        elif len(parts) == 3 and parts[:2] == ["api", "volume"] and parts[2].isdigit():
            AUDIO.submit(AUDIO.set_volume, int(parts[2]))
            time.sleep(0.2)
            self._send(200, status_json())
        elif len(parts) == 3 and parts[:2] == ["api", "open"] and parts[2] in ("spotify", "youtube", "music"):
            if parts[2] != "music":
                PLAYER.stop()
            ok, msg = open_source(parts[2])
            self._send(200, dict(status_json(), message=msg, ok=ok))
        elif p == "/api/yt/play":
            PLAYER.stop()
            ok, msg = yt_play(body.get("q", ""))
            self._send(200, {"ok": ok, "message": msg})
        elif p == "/api/pc/play":
            ok = PLAYER.play(list(body.get("paths") or [])[:500], int(body.get("start", 0)))
            self._send(200, dict(status_json(), ok=ok))
        elif len(parts) == 3 and parts[:2] == ["api", "pcdeck"] and parts[2] in ("lock", "screenoff", "sleep"):
            self._send(200, {"ok": True})
            log.info("PC deck: %s", parts[2])
            threading.Timer(0.3, media_pc.pc_action, args=(parts[2],)).start()
        elif p == "/api/notes/quick":
            self._send(200, {"ok": VAULT.add_quick(body.get("text", ""), body.get("uuid"))})
        elif p == "/api/tasks/toggle":
            ok, msg = VAULT.toggle(body)
            self._send(200, {"ok": ok, "message": msg})
        elif p == "/api/daily/create":
            ok, msg = PLAN.create_daily(body)
            self._send(200, {"ok": ok, "message": msg})
        elif p == "/api/focus/log":
            ok, msg = VAULT.focus_log(body)
            self._send(200, {"ok": ok, "message": msg})
        elif p == "/api/mail/seen":
            ok, msg = MAIL.mark_seen(str(body.get("uid", "")))
            self._send(200, {"ok": ok, "message": msg})
        elif p == "/api/admin/quit" and self.client_address[0] == "127.0.0.1":
            self._send(200, {"ok": True})
            log.info("gašenje (zahtev sa ovog PC-a)")
            PLAYER.stop()
            threading.Thread(target=SERVER.shutdown, daemon=True).start()
        else:
            self._send(404, {"ok": False})


# --------------------------------------------------------------------------- otkrivanje / pomoćno
def discovery_loop():
    s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    s.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    s.bind(("", DISCOVERY_PORT))
    reply = json.dumps({"bento": 1, "name": PC_NAME, "port": HTTP_PORT}).encode("utf-8")
    while True:
        try:
            data, addr = s.recvfrom(512)
            if data.strip() == b"BENTO_DISCOVER" and is_local(addr[0]):
                s.sendto(reply, addr)
                log.info("otkrivanje: tablet %s", addr[0])
        except OSError as e:
            log.warning("udp: %s", e)
            time.sleep(1)


def lan_ip():
    """Address of the default network interface. UDP connect() sends no packet; any non-local address works."""
    try:
        s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        s.connect(("10.254.254.254", 9))
        ip = s.getsockname()[0]
        s.close()
        return ip
    except OSError:
        return "127.0.0.1"


def push_to_tablet(ip):
    import shutil
    import subprocess
    adb = shutil.which("adb") or os.path.join(os.environ.get("LOCALAPPDATA", ""), "Android", "Sdk",
                                               "platform-tools", "adb.exe")
    if not os.path.exists(adb):
        return
    try:
        r = subprocess.run([adb, "get-state"], capture_output=True, text=True, timeout=5, creationflags=NO_WINDOW)
        if r.stdout.strip() != "device":
            return
        subprocess.run([adb, "shell", "am", "broadcast", "-a", PKG + ".SET_BRIDGE", "--es", "host", ip,
                        "--ei", "port", str(HTTP_PORT)], capture_output=True, timeout=8, creationflags=NO_WINDOW)
        log.info("adresa poslata tabletu preko ADB-a: %s", ip)
    except Exception as e:  # noqa: BLE001
        log.info("adb push preskočen: %s", e)


def already_running():
    try:
        s = socket.create_connection(("127.0.0.1", HTTP_PORT), timeout=2)
        s.sendall(b"GET /api/status HTTP/1.0\r\nHost: 127.0.0.1\r\n\r\n")
        data = s.recv(256)
        s.close()
        return b"200" in data.split(b"\r\n", 1)[0]
    except OSError:
        return False


def mem_log():
    peak, n = 0.0, 0
    while True:
        priv, ws = bento_mem.usage_mb()
        peak = max(peak, priv)
        log.info("RAM: privatno %.1f MB, working set %.1f MB (vrh %.1f MB) | internet danas %.0f KB",
                 priv, ws, peak, bento_mem.NET["bytes"] / 1024.0)
        n += 1
        time.sleep(60 if n < 5 else 600)


def main():
    global SERVER
    if already_running():
        log.info("BentoBridge već radi - ova kopija se gasi")
        if sys.stdout is not None:
            print("\n  BentoBridge is already running in the background. You can close this window.\n")
        return
    AUDIO.start()
    WEATHER.start()
    MAIL.start()
    CAL.start()
    threading.Thread(target=discovery_loop, daemon=True, name="udp").start()
    threading.Thread(target=mem_log, daemon=True, name="mem").start()
    ip = lan_ip()
    SERVER = ThreadingHTTPServer(("0.0.0.0", HTTP_PORT), Handler)
    SERVER.daemon_threads = True
    log.info("BentoBridge v2: %s (%s) HTTP %d | vault %s | music %s | weather %s", PC_NAME, ip, HTTP_PORT,
             "OK" if VAULT.ok() else "NOT FOUND", PLAYER.dir, "on" if WEATHER.loc else "off (no location)")
    if sys.stdout is not None:
        print("\n  BentoBridge is running on %s:%d  -  keep this window open.\n" % (ip, HTTP_PORT))
    threading.Thread(target=push_to_tablet, args=(ip,), daemon=True).start()
    try:
        SERVER.serve_forever()
    except KeyboardInterrupt:
        pass


if __name__ == "__main__":
    main()
