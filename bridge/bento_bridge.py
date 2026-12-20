"""
BentoBridge - PC strana za Bento Hub 16 (Windows).

Tablet (CMX Aquila, bez Bluetooth-a) je daljinski: zvuk svira sa PC-a.
 - UDP 47016: otkrivanje (tablet pošalje BENTO_DISCOVER, mi vratimo JSON sa portom)
 - HTTP 47017: /api/status, /api/cmd/<x>, /api/volume/<0-100>, /api/open/<spotify|youtube|music>,
   /api/hub (vreme + mejl + zadaci + "Sledeće:"), /api/notes/today, POST /api/notes/quick

Kontrole: Windows media sesija (SMTC, preko pywinrt) -> radi za Spotify, YouTube u pregledaču,
Media Player... Ako pywinrt nije dostupan, koriste se medijski tasteri (keybd_event).
Jačina: pycaw (ako je instaliran), inače VK_VOLUME tasteri.
Prihvata samo zahteve iz lokalne mreže i samo komande sa liste.
"""
import asyncio
import ipaddress
import json
import logging
import os
import platform
import queue
import socket
import subprocess
import sys
import threading
import time
import webbrowser
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

DISCOVERY_PORT = 47016
HTTP_PORT = 47017
PKG = "io.github.bentohub"
HERE = os.path.dirname(os.path.abspath(__file__))
IS_WIN = platform.system() == "Windows"
MUSIC_EXT = (".mp3", ".flac", ".m4a", ".wav", ".ogg", ".aac", ".wma", ".opus")

_handlers = [logging.FileHandler(os.path.join(HERE, "bridge.log"), encoding="utf-8")]
if sys.stdout is not None:  # pythonw (autostart) nema konzolu
    _handlers.append(logging.StreamHandler(sys.stdout))
logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(message)s", handlers=_handlers)
log = logging.getLogger("bento")

import bento_config  # noqa: E402
import bento_mem  # noqa: E402
from bento_mail import Mail  # noqa: E402
from bento_vault import Vault  # noqa: E402
from bento_weather import Weather  # noqa: E402


# --------------------------------------------------------------------------- media tasteri (fallback)
VK = {"playpause": 0xB3, "next": 0xB0, "prev": 0xB1, "volup": 0xAF, "voldown": 0xAE, "mute": 0xAD}


def press_key(vk):
    if not IS_WIN:
        log.info("[test] key 0x%X", vk)
        return
    import ctypes
    KEYEVENTF_EXTENDEDKEY, KEYEVENTF_KEYUP = 0x1, 0x2
    ctypes.windll.user32.keybd_event(vk, 0, KEYEVENTF_EXTENDEDKEY, 0)
    ctypes.windll.user32.keybd_event(vk, 0, KEYEVENTF_EXTENDEDKEY | KEYEVENTF_KEYUP, 0)


# --------------------------------------------------------------------------- audio radnik (jedna nit: SMTC + pycaw)
class AudioWorker(threading.Thread):
    def __init__(self):
        super().__init__(daemon=True, name="audio")
        self.jobs = queue.Queue()
        self.lock = threading.Lock()
        self.state = {"has": False, "title": "", "artist": "", "source": "", "playing": False}
        self.volume = -1
        self.muted = False
        self.smtc_ok = False
        self.vol_ok = False
        self._mgr = None
        self._vol = None

    # ---- pomoćno
    def snapshot(self):
        with self.lock:
            return dict(self.state), self.volume, self.muted

    def submit(self, fn, *args):
        self.jobs.put((fn, args))

    # ---- inicijalizacija u ovoj niti
    def _init_volume(self):
        """Samo IAudioEndpointVolume (bez pycaw.utils, koji povlači psutil i ~5 MB više RAM-a)."""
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
            dev = enum.GetDefaultAudioEndpoint(0, 1)  # eRender, eMultimedia
            vol = dev.Activate(IAudioEndpointVolume._iid_, CLSCTX_ALL, None).QueryInterface(IAudioEndpointVolume)
            vol.GetMasterVolumeLevelScalar()
            self._vol = vol
            if not self.vol_ok:
                log.info("jačina zvuka: Core Audio dostupan")
            self.vol_ok = True
        except Exception as e:  # noqa: BLE001
            self._vol = None
            log.warning("Core Audio nije dostupan (%s) - koristim tastere za jačinu", e)

    async def _init_smtc(self):
        try:
            from winrt.windows.media.control import \
                GlobalSystemMediaTransportControlsSessionManager as MediaManager
            self._mgr = await MediaManager.request_async()
            self.smtc_ok = True
            log.info("SMTC: Windows media sesija dostupna")
        except Exception as e:  # noqa: BLE001
            log.warning("SMTC nije dostupan (%s) - koristim medijske tastere", e)

    # ---- glavna petlja
    def run(self):
        loop = asyncio.new_event_loop()
        asyncio.set_event_loop(loop)
        if IS_WIN:
            self._init_volume()
            loop.run_until_complete(self._init_smtc())
        last_poll = 0.0
        last_dev = time.time()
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

    async def _poll(self):
        st = {"has": False, "title": "", "artist": "", "source": "", "playing": False}
        if self._mgr is not None:
            s = self._mgr.get_current_session()
            if s is not None:
                props = await s.try_get_media_properties_async()
                info = s.get_playback_info()
                st["has"] = bool(props and (props.title or props.artist))
                st["title"] = (props.title or "") if props else ""
                st["artist"] = (props.artist or "") if props else ""
                st["source"] = source_name(s.source_app_user_model_id or "")
                st["playing"] = int(info.playback_status) == 4 if info else False
        vol, muted = self.volume, self.muted
        if self._vol is not None:
            try:
                vol = int(round(self._vol.GetMasterVolumeLevelScalar() * 100))
                muted = bool(self._vol.GetMute())
            except Exception:  # noqa: BLE001
                pass
        with self.lock:
            self.state, self.volume, self.muted = st, vol, muted

    # ---- akcije (izvršavaju se u ovoj niti)
    async def media(self, cmd):
        s = self._mgr.get_current_session() if self._mgr is not None else None
        if s is not None and cmd in ("playpause", "next", "prev"):
            ok = await {"playpause": s.try_toggle_play_pause_async,
                        "next": s.try_skip_next_async,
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

    def set_volume(self, pct):
        if self._vol is not None:
            self._vol.SetMasterVolumeLevelScalar(max(0, min(100, pct)) / 100.0, None)
            if pct > 0 and self._vol.GetMute():
                self._vol.SetMute(0, None)
        else:
            log.info("set_volume bez pycaw-a nije moguć (traženo %d%%)", pct)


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
    if src == "spotify":
        try:
            if IS_WIN:
                os.startfile("spotify:")  # noqa: S606 - URI handler Spotify aplikacije
            else:
                log.info("[test] open spotify:")
            return True, "Spotify"
        except OSError:
            webbrowser.open("https://open.spotify.com")
            return True, "Spotify (web)"
    if src == "youtube":
        webbrowser.open("https://www.youtube.com") if IS_WIN else log.info("[test] open youtube")
        return True, "YouTube"
    if src == "music":
        root = os.path.join(os.path.expanduser("~"), "Music")
        files = []
        for d, _, names in os.walk(root):
            for n in names:
                if n.lower().endswith(MUSIC_EXT):
                    files.append(os.path.join(d, n))
            if len(files) > 5000:
                break
        if not files:
            log.info("nema muzike u %s", root)
            return False, "Nema muzike u folderu Music"
        files.sort(key=str.lower)
        pl = os.path.join(os.environ.get("TEMP", HERE), "bento_lokalna_muzika.m3u8")
        with open(pl, "w", encoding="utf-8") as f:
            f.write("#EXTM3U\n" + "\n".join(files) + "\n")
        if IS_WIN:
            os.startfile(pl)  # noqa: S606 - podrazumevani plejer
        log.info("lokalna plejlista: %d pesama", len(files))
        return True, "%d pesama" % len(files)
    return False, "nepoznat izvor"


# --------------------------------------------------------------------------- HTTP
AUDIO = AudioWorker()
PC_NAME = socket.gethostname()
CFG = bento_config.load()
WEATHER = Weather(CFG["weather"])
MAIL = Mail(CFG["gmail"])
VAULT = Vault(CFG)
SERVER = None


def status_json():
    media, vol, muted = AUDIO.snapshot()
    priv, _ = bento_mem.usage_mb()
    return {"ok": True, "name": PC_NAME, "media": media, "volume": vol, "muted": muted, "mem_mb": priv,
            "caps": {"smtc": AUDIO.smtc_ok, "volume": AUDIO.vol_ok}}


def hub_json():
    t = VAULT.today()
    return {"ok": True, "weather": WEATHER.snapshot(), "mail": MAIL.snapshot(),
            "vault": {"ok": t.get("ok", False), "file": t.get("file"), "exists": t.get("exists", False),
                      "preview": (t.get("text") or "")[:280], "tasks_open": t.get("tasks_open", [])[:3],
                      "tasks_done": t.get("tasks_done", 0), "tasks_total": t.get("tasks_total", 0),
                      "next": t.get("next"), "quick_count": len(t.get("quick_today", []))}}


def is_local(ip):
    try:
        a = ipaddress.ip_address(ip)
        return a.is_private or a.is_loopback or a.is_link_local
    except ValueError:
        return False


class Handler(BaseHTTPRequestHandler):
    server_version = "BentoBridge/1.0"

    def log_message(self, fmt, *args):  # tiho za status, ostalo u log
        if "/api/status" not in (args[0] if args else ""):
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
            self._send(403, {"ok": False, "error": "samo lokalna mreža"})
            return False
        return True

    def do_GET(self):
        if not self._guard():
            return
        if self.path == "/api/status":
            self._send(200, status_json())
        elif self.path == "/api/hub":
            self._send(200, hub_json())
        elif self.path == "/api/notes/today":
            self._send(200, VAULT.today())
        else:
            self._send(404, {"ok": False})

    def do_POST(self):
        if not self._guard():
            return
        n = int(self.headers.get("Content-Length") or 0)
        body = self.rfile.read(min(n, 8192)) if n else b""
        parts = self.path.strip("/").split("/")
        if self.path == "/api/notes/quick":
            try:
                text = json.loads(body.decode("utf-8")).get("text", "")
            except ValueError:
                text = ""
            ok = VAULT.add_quick(text)
            self._send(200, {"ok": ok})
            return
        if self.path == "/api/admin/quit" and self.client_address[0] == "127.0.0.1":
            self._send(200, {"ok": True})
            log.info("gašenje (zahtev sa ovog PC-a)")
            threading.Thread(target=SERVER.shutdown, daemon=True).start()
            return
        if len(parts) == 3 and parts[:2] == ["api", "cmd"] and parts[2] in VK:
            AUDIO.submit(AUDIO.media, parts[2])
            time.sleep(0.35)
            self._send(200, status_json())
        elif len(parts) == 3 and parts[:2] == ["api", "volume"] and parts[2].isdigit():
            AUDIO.submit(AUDIO.set_volume, int(parts[2]))
            time.sleep(0.2)
            self._send(200, status_json())
        elif len(parts) == 3 and parts[:2] == ["api", "open"] and parts[2] in ("spotify", "youtube", "music"):
            ok, msg = open_source(parts[2])
            log.info("open %s -> %s", parts[2], msg)
            st = status_json()
            st["message"] = msg
            self._send(200 if ok else 200, st)
        else:
            self._send(404, {"ok": False})


# --------------------------------------------------------------------------- UDP otkrivanje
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
    try:
        s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        s.connect(("<lan-ip>", 9))  # ne šalje ništa; samo bira podrazumevani interfejs
        ip = s.getsockname()[0]
        s.close()
        return ip
    except OSError:
        return "127.0.0.1"


def push_to_tablet(ip):
    """Ako je tablet na USB-u, javi mu adresu (rezerva ako ruter blokira broadcast)."""
    adb = os.path.join(os.environ.get("LOCALAPPDATA", ""), "Android", "Sdk", "platform-tools", "adb.exe")
    if not os.path.exists(adb):
        return
    try:
        r = subprocess.run([adb, "get-state"], capture_output=True, text=True, timeout=5)
        if r.stdout.strip() != "device":
            return
        subprocess.run([adb, "shell", "am", "broadcast", "-a", PKG + ".SET_BRIDGE", "--es", "host", ip,
                        "--ei", "port", str(HTTP_PORT)], capture_output=True, timeout=8)
        log.info("adresa poslata tabletu preko USB-a: %s", ip)
    except (OSError, subprocess.SubprocessError) as e:
        log.info("adb push preskočen: %s", e)


def already_running():
    try:
        import urllib.request
        with urllib.request.urlopen("http://127.0.0.1:%d/api/status" % HTTP_PORT, timeout=2) as r:
            return json.loads(r.read().decode("utf-8")).get("ok", False)
    except Exception:  # noqa: BLE001
        return False


def mem_log():
    peak, n = 0.0, 0
    while True:
        priv, ws = bento_mem.usage_mb()
        peak = max(peak, priv)
        log.info("RAM: privatno %.1f MB, working set %.1f MB (vrh %.1f MB)", priv, ws, peak)
        n += 1
        time.sleep(60 if n < 5 else 600)


def main():
    global SERVER
    if already_running():
        log.info("BentoBridge već radi na ovom PC-u - ova kopija se gasi")
        if sys.stdout is not None:
            print("\n  BentoBridge vec radi (verovatno automatski pokrenut). Ovaj prozor mozes da zatvoris.\n")
        return
    AUDIO.start()
    WEATHER.start()
    MAIL.start()
    threading.Thread(target=discovery_loop, daemon=True, name="udp").start()
    threading.Thread(target=mem_log, daemon=True, name="mem").start()
    ip = lan_ip()
    srv = ThreadingHTTPServer(("0.0.0.0", HTTP_PORT), Handler)
    SERVER = srv
    log.info("vault: %s (%s)", VAULT.root, "OK" if VAULT.ok() else "NIJE PRONAĐEN")
    log.info("BentoBridge radi: %s (%s) HTTP %d, UDP %d", PC_NAME, ip, HTTP_PORT, DISCOVERY_PORT)
    if sys.stdout is not None:
        print("\n  BentoBridge radi na %s:%d  -  ostavi ovaj prozor otvoren.\n" % (ip, HTTP_PORT))
    threading.Thread(target=push_to_tablet, args=(ip,), daemon=True).start()
    try:
        srv.serve_forever()
    except KeyboardInterrupt:
        pass


if __name__ == "__main__":
    main()
