#!/usr/bin/env python3
"""API 16 audit: javap svih klasa -> lista android/java referenci; build pada ako se pojavi poznat API 17+ poziv.

Upotreba: api16_audit.py <classes_dir> <izlaz_refs.txt>
Lista (izlaz) se pregleda ručno pri svakoj novoj klasi; DENY sadrži zamke koje javac ne vidi (compile je na android-23).
"""
import os
import re
import subprocess
import sys

DENY = [
    # View / widget (17+)
    r"View\.generateViewId", r"\.setElevation", r"\.setLetterSpacing", r"\.setTextAlignment", r"\.setTextDirection",
    r"\.setLayoutDirection", r"\.setPaddingRelative", r"\.setMarginStart", r"\.setMarginEnd", r"\.setCompoundDrawablesRelative",
    r"\.getRealSize", r"\.getRealMetrics", r"\.setOutlineProvider", r"\.setClipToOutline", r"\.setTranslationZ",
    r"\.isAttachedToWindow", r"\.isLaidOut", r"ViewTreeObserver\.removeOnGlobalLayoutListener",
    r"SYSTEM_UI_FLAG_IMMERSIVE", r"Canvas\.drawRoundRect:\(FFFFFF", r"Canvas\.drawArc:\(FFFFFF", r"Canvas\.drawOval:\(FFFF",
    # Grafika
    r"RippleDrawable", r"VectorDrawable", r"BlurMaskFilter", r"Canvas\.clipPath",
    # Mediji / sistem (17+)
    r"AudioAttributes", r"MediaPlayer\.setAudioAttributes", r"AudioTrack\.Builder", r"AudioFocusRequest",
    r"PowerManager\.isInteractive", r"Settings\$Global", r"UserManager", r"NotificationListenerService",
    r"JobScheduler", r"android/bluetooth/le/", r"BluetoothLeScanner", r"BluetoothAdapter\.getBluetoothLeScanner",
    r"BluetoothManager",  # API 18
    # org.json / java (19+ na Androidu)
    r"JSONArray\.remove", r"java/util/Objects", r"java/nio/charset/StandardCharsets", r"java/util/Base64",
    r"java/time/", r"java/util/function/", r"java/util/stream/", r"HttpURLConnection\.setFixedLengthStreamingMode:\(J",
    r"java/lang/invoke/LambdaMetafactory", r"Integer\.compare", r"Long\.compare", r"Character\.isAlphabetic",
    r"String\.join", r"Map\.getOrDefault", r"Map\.putIfAbsent", r"List\.sort", r"Iterable\.forEach",
    r"Collections\.emptyIterator", r"Throwable\.addSuppressed", r"AutoCloseable",
]
REF = re.compile(r"// (?:Method|Field|InterfaceMethod|class) ((?:android|java|javax|org/json)/[^\s]+)")


def main():
    classes, out = sys.argv[1], sys.argv[2]
    files = []
    for d, _, names in os.walk(classes):
        files += [os.path.join(d, n) for n in names if n.endswith(".class")]
    refs = set()
    for i in range(0, len(files), 200):
        r = subprocess.run(["javap", "-c", "-p"] + files[i:i + 200], capture_output=True, text=True)
        refs.update(REF.findall(r.stdout))
    with open(out, "w") as f:
        f.write("\n".join(sorted(refs)) + "\n")
    bad = sorted(r for r in refs if any(re.search(p, r) for p in DENY))
    if bad:
        print("API 16 AUDIT: NEDOZVOLJENI POZIVI:\n  " + "\n  ".join(bad))
        sys.exit(1)
    print("API 16 audit OK: %d referenci, 0 zabranjenih (%s)" % (len(refs), out))


if __name__ == "__main__":
    main()
