#!/bin/bash
# Build bez Gradle-a (izvor u android/), dve varijante:  ./build.sh nobt | bt | all   (podrazumevano: all)
#   aapt -> javac (Java 7 sintaksa, android.jar) -> dx -> zipalign -> apksigner (v1+v2, min 16) -> API 16 audit (javap)
set -euo pipefail
cd "$(dirname "$0")/.."   # koren repoa
AJAR=/usr/lib/android-sdk/platforms/android-23/android.jar
A=src/android
VERSION_NAME=$(grep -o 'android:versionName="[^"]*"' $A/AndroidManifest.xml | cut -d'"' -f2)
# Ključ za potpisivanje se NIKAD ne pravi automatski: novi ključ = APK se ne može nadograditi preko postojećeg.
[ -f bento.jks ] || { echo "GREŠKA: bento.jks nije pronađen u korenu repoa (kopija bento-signing.jks). Build staje."; exit 1; }

build() {
  local F=$1 HAS_BT=false OUT=build/$1
  [ "$F" = bt ] && HAS_BT=true
  rm -rf "$OUT" && mkdir -p "$OUT/classes" "$OUT/gen/io/github/bentohub"
  if [ "$F" = bt ]; then
    sed 's#<!--BT_PERMISSION-->#<uses-permission android:name="android.permission.BLUETOOTH" />\n    <uses-feature android:name="android.hardware.bluetooth" android:required="false" />#' \
      $A/AndroidManifest.xml > "$OUT/AndroidManifest.xml"
  else
    sed 's#<!--BT_PERMISSION-->##' $A/AndroidManifest.xml > "$OUT/AndroidManifest.xml"
  fi
  cat > "$OUT/gen/io/github/bentohub/BuildConfig.java" <<EOF
package io.github.bentohub;

/** Generisano iz build.sh - ne menjati ručno. */
public final class BuildConfig {
    public static final boolean HAS_BLUETOOTH = $HAS_BT;
    public static final String FLAVOR = "$F";
    public static final String VERSION = "$VERSION_NAME";

    private BuildConfig() { }
}
EOF
  aapt package -f -m -J "$OUT/gen" -M "$OUT/AndroidManifest.xml" -S $A/res -A $A/assets -I "$AJAR" \
    --min-sdk-version 16 --target-sdk-version 16 -F "$OUT/res.apk"
  find $A/src/main/java "$A/src/$F/java" "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
  javac -nowarn -Xlint:-options -source 8 -target 8 -encoding UTF-8 -bootclasspath "$AJAR" -d "$OUT/classes" @"$OUT/sources.txt"
  python3 scripts/tools/api16-audit.py "$OUT/classes" "$OUT/api_refs.txt"
  dalvik-exchange --dex --min-sdk-version=16 --output="$OUT/classes.dex" "$OUT/classes"
  cp "$OUT/res.apk" "$OUT/unsigned.apk"
  (cd "$OUT" && zip -q -j unsigned.apk classes.dex)
  zipalign -f 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
  apksigner sign --ks bento.jks --ks-pass pass:bentohub --key-pass pass:bentohub --min-sdk-version 16 \
    --out "build/BentoHub16-$F.apk" "$OUT/aligned.apk"
  apksigner verify --min-sdk-version 16 "build/BentoHub16-$F.apk"
  echo "OK  build/BentoHub16-$F.apk  $(stat -c %s "build/BentoHub16-$F.apk") B"
}

case "${1:-all}" in
  nobt) build nobt ;;
  bt) build bt ;;
  all) build nobt; build bt ;;
  *) echo "upotreba: ./build.sh nobt|bt|all"; exit 1 ;;
esac
