"""Konfiguracija BentoBridge-a: config.json pored skripte (lokalno, nikad u git-u)."""
import json
import logging
import os

HERE = os.path.dirname(os.path.abspath(__file__))
PATH = os.path.join(HERE, "config.json")
log = logging.getLogger("bento")

DEFAULTS = {
    "vault": r"D:\Notes\Notes",
    "daily_dir": "daily",
    "daily_name": "%Y-%m-%d.md",
    "inbox_dir": "inbox",
    "music_dir": r"%USERPROFILE%\Music",
    "weather": {"lat": 44.8040, "lon": 20.4651, "tz": "Europe/Belgrade", "place": "Beograd"},
    "gmail": {"user": "", "app_password": ""},
    "gmail_allow_mark_read": False,
    "calendar_ics": "",
}


def _merge(base, extra):
    out = dict(base)
    for k, v in (extra or {}).items():
        out[k] = _merge(base[k], v) if isinstance(v, dict) and isinstance(base.get(k), dict) else v
    return out


def load():
    cfg = dict(DEFAULTS)
    if os.path.exists(PATH):
        try:
            with open(PATH, encoding="utf-8-sig") as f:
                cfg = _merge(DEFAULTS, json.load(f))
        except (OSError, ValueError) as e:
            log.warning("config.json nije ispravan (%s) - koristim podrazumevano", e)
            return cfg
    # dopiši nove ključeve (bez brisanja postojećih vrednosti)
    try:
        with open(PATH, "w", encoding="utf-8") as f:
            json.dump(cfg, f, ensure_ascii=False, indent=2)
    except OSError:
        pass
    return cfg
