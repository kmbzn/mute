#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT"

# Locate JDK 17+ javac
if command -v javac >/dev/null 2>&1; then
  JDK_BIN="$(dirname "$(command -v javac)")"
elif [ -x "$HOME/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2/bin/javac" ]; then
  JDK_BIN="$HOME/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2/bin"
else
  echo "Error: javac not found. Install JDK 17+ or add it to PATH." >&2
  exit 1
fi

ANDROID_SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
BT="$ANDROID_SDK/build-tools/35.0.0"
PLATFORM="$ANDROID_SDK/platforms/android-35/android.jar"

# Download Shizuku API AARs + androidx.annotation if missing
mkdir -p libs
BASE="https://repo1.maven.org/maven2/dev/rikka/shizuku"
for mod in api provider aidl shared; do
  if [ ! -f "libs/$mod/classes.jar" ]; then
    echo "Downloading Shizuku $mod-13.1.5.aar..."
    curl -fsSL "$BASE/$mod/13.1.5/$mod-13.1.5.aar" -o "libs/$mod.aar"
    mkdir -p "libs/$mod"
    unzip -qo "libs/$mod.aar" -d "libs/$mod"
  fi
done
if [ ! -f "libs/annotation.jar" ]; then
  echo "Downloading androidx.annotation..."
  curl -fsSL "https://dl.google.com/dl/android/maven2/androidx/annotation/annotation/1.7.1/annotation-1.7.1.jar" -o "libs/annotation.jar"
fi

# Clean & build
rm -rf out
mkdir -p out/classes out/dex out/gen

"$BT/aapt2" link \
  -I "$PLATFORM" \
  --manifest AndroidManifest.xml \
  -o out/unsigned.apk \
  --java out/gen \
  --min-sdk-version 31 \
  --target-sdk-version 35

CP="$PLATFORM:libs/api/classes.jar:libs/provider/classes.jar:libs/aidl/classes.jar:libs/shared/classes.jar:libs/annotation.jar"
"$JDK_BIN/javac" -source 11 -target 11 -cp "$CP" -d out/classes src/com/custom/saturation50/*.java

"$BT/d8" --min-api 31 --lib "$PLATFORM" --output out/dex \
  $(find out/classes -name "*.class") \
  libs/api/classes.jar \
  libs/provider/classes.jar \
  libs/aidl/classes.jar \
  libs/shared/classes.jar

(cd out/dex && zip -q ../unsigned.apk classes.dex)
"$BT/zipalign" -f 4 out/unsigned.apk out/aligned.apk

if [ ! -f debug.keystore ]; then
  "$JDK_BIN/keytool" -genkeypair -v -keystore debug.keystore -storepass android \
    -alias sat50 -keypass android -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Saturation50,O=Custom,C=KR"
fi

"$BT/apksigner" sign \
  --ks debug.keystore --ks-pass pass:android --key-pass pass:android \
  --out out/Saturation50.apk out/aligned.apk

ls -lh out/Saturation50.apk
