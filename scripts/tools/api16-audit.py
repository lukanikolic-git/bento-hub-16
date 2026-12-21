#!/usr/bin/env python3
"""API 16 audit: javap svih klasa -> lista android/java referenci; build pada ako se pojavi poznat API 17+ poziv.

Upotreba: api16-audit.py <classes_dir> <izlaz_refs.txt>
Lista (izlaz) se pregleda ručno pri svakoj novoj klasi; DENY sadrži zamke koje javac ne vidi (compile je na android-23).

Izuzetak: COMPAT klasa (util/Compat.java, i njene unutrašnje klase) sme da poziva novije API-je, jer je svaki
takav poziv iza provere Build.VERSION.SDK_INT. Sve ostale klase i dalje padaju na API 17+ referencama; refleksija
(java/lang/reflect) je takođe dozvoljena samo u COMPAT klasi.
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
    # 19+ (budilnik, dozvole, prozor) — dozvoljeno samo kroz util/Compat
    r"AlarmManager\.setExact", r"AlarmManager\.setWindow", r"AlarmManager\.setAlarmClock", r"AlarmManager\$AlarmClockInfo",
    r"AlarmManager\.setAndAllowWhileIdle", r"AlarmManager\.setExactAndAllowWhileIdle",
    r"\.checkSelfPermission", r"\.requestPermissions", r"\.shouldShowRequestPermissionRationale",
    r"Activity\.setShowWhenLocked", r"Activity\.setTurnScreenOn", r"KeyguardManager\.requestDismissKeyguard",
    r"Notification\$Builder\.setCategory", r"Notification\$Builder\.setVisibility", r"Notification\$Builder\.setChannelId",
    r"NotificationChannel", r"Context\.getColor", r"Resources\.getColor:\(ILandroid", r"Context\.getDrawable",
    r"Context\.getSystemService:\(Ljava/lang/Class", r"Context\.getExternalMediaDirs", r"Context\.getNoBackupFilesDir",
    r"Build\$VERSION\.BASE_OS", r"Build\$VERSION\.SECURITY_PATCH", r"Build\.SUPPORTED_ABIS",
    r"Display\.getMode", r"WindowInsets", r"View\.setOnApplyWindowInsetsListener", r"Window\.setStatusBarColor",
    r"Window\.setNavigationBarColor", r"Window\.setDecorFitsSystemWindows", r"PowerManager\.isDeviceIdleMode",
    r"PowerManager\.isIgnoringBatteryOptimizations", r"ConnectivityManager\.getActiveNetwork:",
    r"ConnectivityManager\.registerNetworkCallback", r"ConnectivityManager\$NetworkCallback", r"android/net/Network\b",
    r"FileProvider", r"StrictMode\$VmPolicy\$Builder\.detectFileUriExposure",
    r"java/lang/reflect/",
]
# Klasa kojoj su novije reference dozvoljene (putanja .class fajla relativno na classes_dir, bez ekstenzije).
COMPAT = "io/github/bentohub/util/Compat"
REF = re.compile(r"// (?:Method|Field|InterfaceMethod|class) ((?:android|java|javax|org/json)/[^\s]+)")


def is_compat(path, classes):
    rel = os.path.relpath(path, classes).replace(os.sep, "/")[:-len(".class")]
    return rel == COMPAT or rel.startswith(COMPAT + "$")


def collect(files):
    refs = set()
    for i in range(0, len(files), 200):
        r = subprocess.run(["javap", "-c", "-p"] + files[i:i + 200], capture_output=True, text=True)
        if r.returncode != 0:
            print("API 16 AUDIT: javap greška:\n" + r.stderr)
            sys.exit(1)
        refs.update(REF.findall(r.stdout))
    return refs


def main():
    classes, out = sys.argv[1], sys.argv[2]
    files = []
    for d, _, names in os.walk(classes):
        files += [os.path.join(d, n) for n in names if n.endswith(".class")]
    compat = [f for f in files if is_compat(f, classes)]
    rest = [f for f in files if not is_compat(f, classes)]
    refs = collect(rest)
    compat_refs = collect(compat) if compat else set()
    with open(out, "w") as f:
        f.write("\n".join(sorted(refs)) + "\n")
        f.write("\n# util/Compat (API 17+ dozvoljen iza SDK_INT provere):\n")
        f.write("\n".join(sorted(compat_refs)) + "\n")
    bad = sorted(r for r in refs if any(re.search(p, r) for p in DENY))
    if bad:
        print("API 16 AUDIT: NEDOZVOLJENI POZIVI (van util/Compat):\n  " + "\n  ".join(bad))
        sys.exit(1)
    newer = sorted(r for r in compat_refs if any(re.search(p, r) for p in DENY))
    print("API 16 audit OK: %d referenci, 0 zabranjenih van Compat; Compat: %d novijih (%s)"
          % (len(refs), len(newer), out))


if __name__ == "__main__":
    main()
