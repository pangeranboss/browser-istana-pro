#!/usr/bin/env bash
# Build APK Browser Istana Pro tanpa Gradle: aapt2 -> javac -> d8 -> zipalign -> apksigner
set -euo pipefail
cd "$(dirname "$0")"
SDK="$HOME/Android/Sdk"
BT="$SDK/build-tools/34.0.0"
JAR="$SDK/platforms/android-34/android.jar"
export JAVA_HOME="$HOME/jdk-17"
OUT=build/manual
rm -rf "$OUT"; mkdir -p "$OUT/res" "$OUT/gen" "$OUT/classes" "$OUT/dex"

sed 's|<manifest |<manifest package="com.istana.browserpro" |' \
  app/src/main/AndroidManifest.xml > "$OUT/AndroidManifest.xml"
"$BT/aapt2" compile --dir app/src/main/res -o "$OUT/res.zip"
"$BT/aapt2" link -o "$OUT/base.apk" -I "$JAR" \
  --manifest "$OUT/AndroidManifest.xml" \
  --java "$OUT/gen" --min-sdk-version 24 --target-sdk-version 34 \
  --version-code 4 --version-name 1.3 \
  "$OUT/res.zip"

find app/src/main/java "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
"$JAVA_HOME/bin/javac" -encoding UTF-8 -source 8 -target 8 \
  -classpath "$JAR" -d "$OUT/classes" @"$OUT/sources.txt"

"$BT/d8" --lib "$JAR" --min-api 24 --output "$OUT/dex" \
  $(find "$OUT/classes" -name '*.class')

cp "$OUT/base.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q ../unsigned.apk classes.dex)
"$BT/zipalign" -f 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

PASS=$(grep '^storePassword=' keystore.properties | cut -d= -f2-)
"$BT/apksigner" sign --ks app/browser-istana-pro.keystore \
  --ks-key-alias browser-istana-pro \
  --ks-pass "pass:$PASS" --key-pass "pass:$PASS" \
  --out browser-istana-pro-v1.3.apk "$OUT/aligned.apk"
"$BT/apksigner" verify --verbose browser-istana-pro-v1.3.apk
echo "APK: $(pwd)/browser-istana-pro-v1.3.apk"
ls -la browser-istana-pro-v1.3.apk
sha256sum browser-istana-pro-v1.3.apk
