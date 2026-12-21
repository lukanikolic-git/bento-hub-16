"""Weather for config.json "location" (Open-Meteo): current conditions, 24 hourly values and 3 days.
Nothing is fetched when no location is set.
RAM: plain HTTP over a raw socket (no urllib/http.client/ssl, ~5 MB less); HTTPS only as a fallback."""
import json
import logging
import socket
import threading
import time

log = logging.getLogger("bento")
URL = ("https://api.open-meteo.com/v1/forecast?latitude={lat}&longitude={lon}"
       "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m,is_day"
       "&hourly=temperature_2m,precipitation_probability,precipitation,weather_code"
       "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset"
       "&timezone=auto&forecast_days=3&forecast_hours=24&wind_speed_unit=kmh")
PERIOD = 20 * 60  # Open-Meteo updates its models about hourly; 20 min is enough (~0.4 MB/day)


def normalize(j, place, lat=None, lon=None):
    """Same shape the tablet uses for its direct (fallback) request; "lat"/"lon" tell it where the data is for."""
    cur, d, h = j["current"], j["daily"], j.get("hourly", {})
    days = [{"date": d["time"][i], "code": d["weather_code"][i], "tmax": d["temperature_2m_max"][i],
             "tmin": d["temperature_2m_min"][i]} for i in range(min(3, len(d["time"])))]
    hourly = {"h": [t[11:13] for t in h.get("time", [])][:24],
              "t": (h.get("temperature_2m") or [])[:24],
              "pp": [x or 0 for x in (h.get("precipitation_probability") or [])][:24],
              "mm": [x or 0 for x in (h.get("precipitation") or [])][:24],
              "code": (h.get("weather_code") or [])[:24]}
    return {"ok": True, "place": place, "lat": lat, "lon": lon, "updated": int(time.time()), "src": "PC",
            "temp": cur["temperature_2m"], "feels": cur["apparent_temperature"],
            "humidity": cur["relative_humidity_2m"], "wind": cur["wind_speed_10m"],
            "code": cur["weather_code"], "is_day": cur.get("is_day", 1),
            "sunrise": d["sunrise"][0][-5:], "sunset": d["sunset"][0][-5:], "days": days, "hourly": hourly}


class Weather(threading.Thread):
    def __init__(self, loc):
        """loc: validated {"name", "lat", "lon"} (bento_config.location) or None = weather disabled."""
        super().__init__(daemon=True, name="weather")
        self.loc = loc
        self.lock = threading.Lock()
        self.data = {"ok": False, "place": loc["name"] if loc else "", "lat": loc["lat"] if loc else None,
                     "lon": loc["lon"] if loc else None}

    def snapshot(self):
        with self.lock:
            return dict(self.data)

    def run(self):
        if not self.loc:
            log.info("weather disabled: no location in config.json (python bento_config.py set-location \"<city>\")")
            return
        while True:
            self.fetch()
            time.sleep(PERIOD)

    @staticmethod
    def _get_plain(url):
        """HTTP/1.0 GET over a socket: no chunked response, the server closes the connection."""
        host, path = url[len("https://"):].split("/", 1)
        with socket.create_connection((host, 80), timeout=15) as s:
            s.sendall(("GET /%s HTTP/1.0\r\nHost: %s\r\nUser-Agent: BentoBridge\r\n"
                       "Connection: close\r\n\r\n" % (path, host)).encode("ascii"))
            buf = bytearray()
            while True:
                b = s.recv(16384)
                if not b:
                    break
                buf += b
        import bento_mem
        bento_mem.net_add(len(buf))
        head, _, body = bytes(buf).partition(b"\r\n\r\n")
        if b" 200 " not in head.split(b"\r\n", 1)[0]:
            raise IOError(head.split(b"\r\n", 1)[0].decode("latin-1"))
        return body

    def fetch(self):
        c = self.loc
        url = URL.format(lat=c["lat"], lon=c["lon"])
        try:
            try:
                raw = self._get_plain(url)
            except Exception as e:  # noqa: BLE001
                log.info("weather over HTTP failed (%s), trying HTTPS", e)
                import urllib.request
                with urllib.request.urlopen(url, timeout=15) as r:
                    raw = r.read()
            data = normalize(json.loads(raw.decode("utf-8")), c.get("name", ""), c["lat"], c["lon"])
            with self.lock:
                self.data = data
            log.info("weather: %s°C, code %s", data["temp"], data["code"])
        except Exception as e:  # noqa: BLE001
            log.warning("weather not fetched: %s", e)
