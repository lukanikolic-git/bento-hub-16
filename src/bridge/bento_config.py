"""BentoBridge settings: config.json next to this file (local only, never committed).

Module name keeps an underscore because bento_bridge.py imports it.

Command line (run with the bridge's Python):
  python bento_config.py set-location "<city>"          geocode once (Open-Meteo) and save the location
  python bento_config.py set-location "<name>" LAT LON   save the location without any network request
  python bento_config.py clear-location                  remove the location (weather is then not fetched)
  python bento_config.py show-location                   print the saved location (exit code 1 if none)
Only the "location" key is written; every other key (including secrets) is left as it is.
"""
import json
import logging
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
PATH = os.path.join(HERE, "config.json")
log = logging.getLogger("bento")

# "vault_path" empty = auto-discover a folder that contains .obsidian (see bento_vault._find_vault).
# "location" is optional and not listed here: weather is fetched only when it is set.
DEFAULTS = {
    "vault_path": "",
    "daily_dir": "daily",
    "daily_name": "%Y-%m-%d.md",
    "inbox_dir": "inbox",
    "music_dir": r"%USERPROFILE%\Music",
    "gmail": {"user": "", "app_password": ""},
    "gmail_allow_mark_read": False,
    "calendar_ics": "",
}

GEOCODE_URL = "https://geocoding-api.open-meteo.com/v1/search?name={q}&count=1&language=en&format=json"


def _merge(base, extra):
    out = dict(base)
    for k, v in (extra or {}).items():
        out[k] = _merge(base[k], v) if isinstance(v, dict) and isinstance(base.get(k), dict) else v
    return out


def location(cfg):
    """Validated {"name", "lat", "lon"} from cfg["location"], or None when it is missing or invalid."""
    loc = (cfg or {}).get("location")
    if not isinstance(loc, dict):
        return None
    try:
        lat, lon = float(loc["lat"]), float(loc["lon"])
    except (KeyError, TypeError, ValueError):
        return None
    if not (-90.0 <= lat <= 90.0 and -180.0 <= lon <= 180.0):
        return None
    return {"name": str(loc.get("name") or "").strip()[:60], "lat": lat, "lon": lon}


def _migrate(cfg):
    """Older configs: "vault" -> "vault_path", "weather" {lat, lon, place} -> "location"."""
    if "vault" in cfg and not cfg.get("vault_path"):
        cfg["vault_path"] = cfg.get("vault") or ""
    cfg.pop("vault", None)
    old = cfg.pop("weather", None)
    if isinstance(old, dict) and "location" not in cfg and "lat" in old and "lon" in old:
        cfg["location"] = {"name": old.get("place", ""), "lat": old["lat"], "lon": old["lon"]}
    return cfg


def load():
    cfg = dict(DEFAULTS)
    if os.path.exists(PATH):
        try:
            with open(PATH, encoding="utf-8-sig") as f:
                cfg = _merge(DEFAULTS, _migrate(json.load(f)))
        except (OSError, ValueError) as e:
            log.warning("config.json is not valid (%s) - using defaults", e)
            return cfg
    # add new keys (existing values are kept)
    _write(cfg)
    return cfg


def _write(cfg):
    tmp = PATH + ".tmp"
    try:
        with open(tmp, "w", encoding="utf-8") as f:
            json.dump(cfg, f, ensure_ascii=False, indent=2)
        os.replace(tmp, PATH)
    except OSError:
        pass


def _read_raw():
    """config.json exactly as stored (no defaults merged in)."""
    if not os.path.exists(PATH):
        return {}
    with open(PATH, encoding="utf-8-sig") as f:
        data = json.load(f)
    if not isinstance(data, dict):
        raise ValueError("config.json must contain a JSON object")
    return data


def _save_location(loc):
    raw = _read_raw()
    if loc is None:
        raw.pop("location", None)
    else:
        raw["location"] = loc
    tmp = PATH + ".tmp"
    with open(tmp, "w", encoding="utf-8") as f:
        json.dump(raw, f, ensure_ascii=False, indent=2)
    os.replace(tmp, PATH)


def geocode(city):
    """One small HTTPS request to the Open-Meteo geocoding API. Returns (location, description) or None."""
    import urllib.parse
    import urllib.request
    url = GEOCODE_URL.format(q=urllib.parse.quote(city))
    req = urllib.request.Request(url, headers={"User-Agent": "BentoBridge"})
    with urllib.request.urlopen(req, timeout=15) as r:
        data = json.loads(r.read(65536).decode("utf-8"))
    hits = data.get("results") or []
    if not hits:
        return None
    h = hits[0]
    loc = {"name": h.get("name") or city, "lat": round(float(h["latitude"]), 4),
           "lon": round(float(h["longitude"]), 4)}
    desc = ", ".join(x for x in (h.get("name"), h.get("admin1"), h.get("country")) if x)
    return loc, desc


def _cli(argv):
    usage = ('usage: bento_config.py set-location "<city>"\n'
             '       bento_config.py set-location "<name>" LAT LON\n'
             '       bento_config.py clear-location\n'
             '       bento_config.py show-location')
    if not argv:
        print(usage)
        return 2
    cmd, args = argv[0], argv[1:]
    try:
        if cmd == "show-location":
            loc = location(_read_raw())
            if loc is None:
                print("No location set.")
                return 1
            print("%s (%.4f, %.4f)" % (loc["name"], loc["lat"], loc["lon"]))
            return 0
        if cmd == "clear-location":
            _save_location(None)
            print("Location removed. Weather will not be fetched.")
            return 0
        if cmd == "set-location" and len(args) == 3:
            loc = location({"location": {"name": args[0], "lat": args[1], "lon": args[2]}})
            if loc is None or not loc["name"]:
                print("Invalid name or coordinates.")
                return 2
            _save_location(loc)
            print("Location saved: %s (%.4f, %.4f)" % (loc["name"], loc["lat"], loc["lon"]))
            return 0
        if cmd == "set-location" and len(args) == 1 and args[0].strip():
            try:
                hit = geocode(args[0].strip())
            except Exception as e:  # noqa: BLE001
                print("Could not reach the geocoding service: %s" % e)
                return 1
            if hit is None:
                print('City "%s" was not found. Try the English name, or give coordinates.' % args[0])
                return 1
            loc, desc = hit
            _save_location(loc)
            print("Location saved: %s (%.4f, %.4f)" % (desc, loc["lat"], loc["lon"]))
            return 0
    except (OSError, ValueError) as e:
        print("Could not update %s: %s" % (PATH, e))
        return 1
    print(usage)
    return 2


if __name__ == "__main__":
    sys.exit(_cli(sys.argv[1:]))
