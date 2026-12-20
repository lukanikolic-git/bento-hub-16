#!/bin/bash
# Build bez Gradle-a: aapt -> javac (Java 7 sintaksa, android.jar) -> dx -> zipalign -> apksigner (v1+v2, min 16)
set -euo pipefail
cd "$(dirname "$0")"
AJAR=/usr/lib/android-sdk/platforms/android-23/android.jar
rm -rf build gen && mkdir -p build/classes gen
aapt package -f -m -J gen -M AndroidManifest.xml -S res -A assets -I "$AJAR" \
  --min-sdk-version 16 --target-sdk-version 16 -F build/res.apk
find src gen -name '*.java' > build/sources.txt
javac -nowarn -Xlint:-options -source 8 -target 8 -encoding UTF-8 -bootclasspath "$AJAR" -d build/classes @build/sources.txt
dalvik-exchange --dex --min-sdk-version=16 --output=build/classes.dex build/classes
cp build/res.apk build/unsigned.apk
(cd build && zip -q -j unsigned.apk classes.dex)
zipalign -f 4 build/unsigned.apk build/aligned.apk
[ -f bento.jks ] || keytool -genkeypair -keystore bento.jks -storepass bentohub -keypass bentohub -alias bento \
  -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Bento Hub 16" >/dev/null 2>&1
apksigner sign --ks bento.jks --ks-pass pass:bentohub --key-pass pass:bentohub --min-sdk-version 16 \
  --out build/BentoHub16.apk build/aligned.apk
apksigner verify --min-sdk-version 16 build/BentoHub16.apk && ls -la build/BentoHub16.apk
