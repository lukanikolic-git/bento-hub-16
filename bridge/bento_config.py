"""Konfiguracija BentoBridge-a: bridge/config.json (lokalno, nikad u git-u)."""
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
    "weather": {"lat": 44.8040, "lon": 20.4651, "tz": "Europe/Belgrade", "place": "Beograd"},
    "gmail": {"user": "", "app_password": ""},
}


def _merge(base, extra):
    out = dict(base)
    for k, v in (extra or {}).items():
        out[k] = _merge(base[k], v) if isinstance(v, dict) and isinstance(base.get(k), dict) else v
    return out


def load():
    if not os.path.exists(PATH):
        with open(PATH, "w", encoding="utf-8") as f:
            json.dump(DEFAULTS, f, ensure_ascii=False, indent=2)
        log.info("napravljen config.json (upiši Gmail app-lozinku ako želiš mejlove na tabletu)")
        return dict(DEFAULTS)
    try:
        with open(PATH, encoding="utf-8-sig") as f:
            return _merge(DEFAULTS, json.load(f))
    except (OSError, ValueError) as e:
        log.warning("config.json nije ispravan (%s) - koristim podrazumevano", e)
        return dict(DEFAULTS)
