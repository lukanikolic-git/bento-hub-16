#!/bin/bash
# Build bez Gradle-a (izvor u src/android/): jedan univerzalni APK -> build/bento-hub-16.apk
#   aapt -> javac (Java 7 sintaksa, android.jar) -> API 16 audit (javap) -> dx -> zipalign -> apksigner (v1+v2, min 16)
# Upotreba (iz korena repoa ili bilo odakle):  ./scripts/build-apk.sh
# Ključ za potpisivanje: bento.jks u korenu repoa (nikad u gitu, vidi .gitignore). Build ga NIKAD ne pravi sam:
# novi ključ = aplikacija ne može da se nadogradi preko postojeće instalacije.
set -euo pipefail
cd "$(dirname "$0")/.."   # koren repoa

AJAR=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}
A=src/android
PKG=io.github.bentohub
OUT=build/universal
APK=build/bento-hub-16.apk
MIN_SDK=16
attr() { grep -o "android:$1=\"[^\"]*\"" $A/AndroidManifest.xml | head -1 | cut -d'"' -f2; }
VERSION_NAME=$(attr versionName)
TARGET_SDK=$(attr targetSdkVersion)

# Ključ za potpisivanje se NIKAD ne pravi automatski: novi ključ = APK se ne može nadograditi preko postojećeg.
[ -f bento.jks ] || { echo "GREŠKA: bento.jks nije pronađen u korenu repoa. Build staje."; exit 1; }
[ -f "$AJAR" ] || { echo "GREŠKA: android.jar nije pronađen ($AJAR); postavi ANDROID_JAR."; exit 1; }

rm -rf "$OUT" && mkdir -p "$OUT/classes" "$OUT/gen/${PKG//.//}"
cat > "$OUT/gen/${PKG//.//}/BuildConfig.java" <<EOF
package $PKG;

/** Generisano iz scripts/build-apk.sh - ne menjati ručno. */
public final class BuildConfig {
    public static final String FLAVOR = "universal";
    public static final String VERSION = "$VERSION_NAME";

    private BuildConfig() { }
}
EOF

aapt package -f -m -J "$OUT/gen" -M $A/AndroidManifest.xml -S $A/res -A $A/assets -I "$AJAR" \
  --min-sdk-version $MIN_SDK --target-sdk-version "$TARGET_SDK" -F "$OUT/res.apk"
find $A/src/main/java "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
javac -nowarn -Xlint:-options -source 8 -target 8 -encoding UTF-8 -bootclasspath "$AJAR" -d "$OUT/classes" @"$OUT/sources.txt"
python3 scripts/tools/api16-audit.py "$OUT/classes" "$OUT/api_refs.txt"
dalvik-exchange --dex --min-sdk-version=$MIN_SDK --output="$OUT/classes.dex" "$OUT/classes"
cp "$OUT/res.apk" "$OUT/unsigned.apk"
(cd "$OUT" && zip -q -j unsigned.apk classes.dex)
zipalign -f 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
apksigner sign --ks bento.jks --ks-pass pass:bentohub --key-pass pass:bentohub --min-sdk-version $MIN_SDK \
  --out "$APK" "$OUT/aligned.apk"
apksigner verify --min-sdk-version $MIN_SDK "$APK"
rm -f "$APK.idsig"

echo "OK      $APK  (v$VERSION_NAME, minSdk $MIN_SDK, targetSdk $TARGET_SDK)"
echo "Size    $(stat -c %s "$APK") B"
echo "SHA-256 $(sha256sum "$APK" | cut -d' ' -f1)"
