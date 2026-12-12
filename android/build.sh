#!/bin/bash
# Build Kobra Sleep debug APK without Gradle, using Android build-tools directly.
set -euo pipefail
cd "$(dirname "$0")"
TOOLS="$PWD/../tools"
export JAVA_HOME="$TOOLS/jdk"
export PATH="$JAVA_HOME/bin:$PATH"
BT="$TOOLS/android-sdk/build-tools/34.0.0"
ANDROID_JAR="$TOOLS/android-sdk/platforms/android-34/android.jar"
OUT="$PWD/build"
mkdir -p "$OUT/classes" "$OUT/dex" ../dist

# 1. Compile Java
"$JAVA_HOME/bin/javac" -encoding UTF-8 -source 8 -target 8 -classpath "$ANDROID_JAR" \
  -d "$OUT/classes" src/pl/oskar/kobrasleep/MainActivity.java

# 2. Dex
"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 --output "$OUT/dex" \
  $(find "$OUT/classes" -name '*.class')

# 3. Package resources + manifest
"$BT/aapt2" link -o "$OUT/unsigned.apk" -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml --min-sdk-version 26 --target-sdk-version 34 \
  --version-code 2 --version-name 1.1

# 4. Add classes.dex
(cd "$OUT/dex" && zip -q "$OUT/unsigned.apk" classes.dex)

# 5. Align
"$BT/zipalign" -f 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

# 6. Debug keystore + sign
KS="$OUT/debug.keystore"
if [ ! -f "$KS" ]; then
  "$JAVA_HOME/bin/keytool" -genkeypair -keystore "$KS" -storepass android \
    -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 \
    -validity 10000 -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
fi
"$BT/apksigner" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android \
  --out ../dist/kobra-sleep.apk "$OUT/aligned.apk"

"$BT/apksigner" verify --verbose ../dist/kobra-sleep.apk
ls -lh ../dist/kobra-sleep.apk
