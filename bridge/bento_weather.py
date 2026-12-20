"""Vreme za Beograd (Open-Meteo). PC radi HTTPS umesto tableta (Android 4.1 nema TLS 1.2 uključen po defaultu)."""
import json
import logging
import threading
import time
import urllib.request

log = logging.getLogger("bento")
URL = ("https://api.open-meteo.com/v1/forecast?latitude={lat}&longitude={lon}"
       "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m,is_day"
       "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset"
       "&timezone={tz}&forecast_days=3&wind_speed_unit=kmh")
PERIOD = 10 * 60


class Weather(threading.Thread):
    def __init__(self, cfg):
        super().__init__(daemon=True, name="weather")
        self.cfg = cfg
        self.lock = threading.Lock()
        self.data = {"ok": False}

    def snapshot(self):
        with self.lock:
            return dict(self.data)

    def run(self):
        while True:
            self.fetch()
            time.sleep(PERIOD)

    def fetch(self):
        c = self.cfg
        url = URL.format(lat=c["lat"], lon=c["lon"], tz=c["tz"].replace("/", "%2F"))
        try:
            with urllib.request.urlopen(url, timeout=15) as r:
                j = json.loads(r.read().decode("utf-8"))
            cur, d = j["current"], j["daily"]
            days = []
            for i in range(min(3, len(d["time"]))):
                days.append({"date": d["time"][i], "code": d["weather_code"][i],
                             "tmax": d["temperature_2m_max"][i], "tmin": d["temperature_2m_min"][i]})
            data = {
                "ok": True, "place": c.get("place", ""), "updated": int(time.time()),
                "temp": cur["temperature_2m"], "feels": cur["apparent_temperature"],
                "humidity": cur["relative_humidity_2m"], "wind": cur["wind_speed_10m"],
                "code": cur["weather_code"], "is_day": cur.get("is_day", 1),
                "sunrise": d["sunrise"][0][-5:], "sunset": d["sunset"][0][-5:], "days": days,
            }
            with self.lock:
                self.data = data
            log.info("vreme: %s°C, kod %s", data["temp"], data["code"])
        except Exception as e:  # noqa: BLE001 - mreža / format
            log.warning("vreme nije preuzeto: %s", e)
