#!/bin/bash
set -e
SDK="$HOME/sdk"
BT="$SDK/build-tools/34.0.0"
PLATFORM="$SDK/platforms/android-34/android.jar"
JAVAC="$HOME/jdk/bin/javac"
KEYTOOL="$HOME/jdk/bin/keytool"
rm -rf build
mkdir -p build/gen build/classes build/dex
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/base.apk -I "$PLATFORM" --manifest AndroidManifest.xml \
    --java build/gen -R build/res.zip --auto-add-overlay --min-sdk-version 26 --target-sdk-version 34
"$JAVAC" -encoding UTF-8 -source 8 -target 8 -nowarn -bootclasspath "$PLATFORM" -classpath "$PLATFORM" \
    -d build/classes $(find src build/gen -name '*.java')
"$BT/d8" --lib "$PLATFORM" --min-api 26 --output build/dex $(find build/classes -name '*.class')
cp build/base.apk build/unsigned.apk
(cd build/dex && zip -q ../unsigned.apk classes.dex)
"$BT/zipalign" -f 4 build/unsigned.apk build/aligned.apk
echo "built"
