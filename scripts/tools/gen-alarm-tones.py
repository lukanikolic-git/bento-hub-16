#!/usr/bin/env python3
"""Generiše zvuke budilnika (originalna sinteza, bez licenci) u src/android/assets/alarm/*.pcm.

Format: sirovi PCM, 16-bit little-endian, mono, 22050 Hz. Svaki fajl je petlja (počinje i završava se tišinom,
pa se ponavlja bez pucketanja). AlarmTone.java ih čita jednom i pušta kroz AudioTrack (STREAM_ALARM).
Pokretanje: python3 scripts/tools/gen-alarm-tones.py
"""
import os
import numpy as np

SR = 22050
OUT = os.path.join(os.path.dirname(__file__), '..', '..', 'src', 'android', 'assets', 'alarm')


def env(n, attack, tau):
    t = np.arange(n) / SR
    a = np.minimum(1.0, t / max(attack, 1e-4))
    return a * np.exp(-t / tau)


def add(buf, start, sig):
    i = int(start * SR)
    j = min(len(buf), i + len(sig))
    buf[i:j] += sig[:j - i]


def note(f, dur, partials, attack=0.003):
    n = int(dur * SR)
    t = np.arange(n) / SR
    s = np.zeros(n)
    for ratio, amp, tau in partials:
        s += amp * np.sin(2 * np.pi * f * ratio * t) * env(n, attack, tau)
    return s


def hz(m):  # MIDI → Hz
    return 440.0 * 2 ** ((m - 69) / 12.0)


def marimba():
    """Blagi arpeđo (Cdur, uzlazno pa nazad) — podrazumevani, prijatan ali jasan."""
    buf = np.zeros(int(4.0 * SR))
    seq = [72, 76, 79, 84, 79, 76, 79, 84]
    mar = [(1, 1.0, 0.45), (4.0, 0.30, 0.06), (9.9, 0.10, 0.02)]
    for k, m in enumerate(seq):
        add(buf, 0.05 + k * 0.22, note(hz(m), 1.2, mar))
        add(buf, 0.05 + k * 0.22, 0.35 * note(hz(m - 12), 1.0, [(1, 1.0, 0.35)]))
    return buf


def digital():
    """Klasični digitalni „bip-bip-bip-bip" (kao stoni sat)."""
    buf = np.zeros(int(1.25 * SR))
    n = int(0.085 * SR)
    t = np.arange(n) / SR
    win = np.minimum(1, np.minimum(t, t[::-1]) / 0.004)
    beep = (np.sin(2 * np.pi * 2048 * t) + 0.22 * np.sin(2 * np.pi * 4096 * t) + 0.12 * np.sin(2 * np.pi * 1024 * t)) * win
    for k in range(4):
        add(buf, 0.02 + k * 0.15, beep)
    return buf


def bell():
    """Mehaničko zvono (dva zvona, čekić ~16 udaraca/s), 2 s zvoni pa pauza."""
    buf = np.zeros(int(3.2 * SR))
    parts = [(1.0, 1.0, 0.50), (2.0, 0.55, 0.32), (2.42, 0.40, 0.22), (3.03, 0.28, 0.16), (4.18, 0.20, 0.10), (5.40, 0.12, 0.07)]
    k = 0
    t0 = 0.02
    while t0 < 2.0:
        f = 1318.5 if k % 2 == 0 else 1396.9
        add(buf, t0, 0.55 * note(f, 0.9, parts, attack=0.0015))
        t0 += 1 / 16.0
        k += 1
    return buf


def sunrise():
    """Svitanje: mekana zvona preko tihog akorda koji raste i spušta se (najnežniji)."""
    dur = 6.0
    n = int(dur * SR)
    t = np.arange(n) / SR
    swell = np.sin(np.pi * t / dur) ** 2
    pad = sum(np.sin(2 * np.pi * hz(m) * t + m) for m in (60, 64, 67, 71, 74)) * 0.10 * swell
    buf = pad.copy()
    chime = [(1, 1.0, 0.9), (2.76, 0.25, 0.25), (5.4, 0.08, 0.08)]
    for k, m in enumerate([79, 83, 86, 84, 88, 86]):
        add(buf, 0.3 + k * 0.85, 0.55 * note(hz(m), 2.0, chime, attack=0.006))
    return buf


def finish(x):
    fade = int(0.03 * SR)  # rep do tišine: petlja bez klika
    x[-fade:] *= np.linspace(1, 0, fade)
    x = x / max(1e-9, np.abs(x).max()) * 0.89
    return (x * 32767).astype('<i2')


if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    for name, fn in [('marimba', marimba), ('digital', digital), ('bell', bell), ('sunrise', sunrise)]:
        data = finish(fn())
        data.tofile(os.path.join(OUT, name + '.pcm'))
        print(name, len(data) / SR, 's', data.nbytes, 'B')
