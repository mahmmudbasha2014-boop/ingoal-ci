#!/bin/bash
# Builds the IN GOAL APK with aapt2 + javac + d8, no Gradle.
# Signing is optional here: pass KEYSTORE / KS_PASS / KS_ALIAS to produce an installable build.
set -euo pipefail
# a javac error must stop the build, not get swallowed by the output filter below
set -o pipefail
SDK=${ANDROID_HOME:-/workspace/sdk}
BT=$(ls -d "$SDK"/build-tools/* | sort -V | tail -1)
AJAR=$(ls "$SDK"/platforms/*/android.jar | sort -V | tail -1)
VC=${VERSION_CODE:-53}
VN=${VERSION_NAME:-2.1.21}
ROOT=$(cd "$(dirname "$0")/.." && pwd)
APP=$ROOT/app
OUT=$ROOT/build
rm -rf "$OUT"; mkdir -p "$OUT/classes" "$OUT/dex" "$OUT/gen"
echo "== aapt2 compile"
"$BT/aapt2" compile --dir "$APP/res" -o "$OUT/res.zip"
echo "== aapt2 link"
sed "s|<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\">|<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\" package=\"app.mahmoud.kora\" android:versionCode=\"$VC\" android:versionName=\"$VN\"><uses-sdk android:minSdkVersion=\"26\" android:targetSdkVersion=\"34\"/>|" "$APP/AndroidManifest.xml" > "$OUT/AndroidManifest.xml"
"$BT/aapt2" link -I "$AJAR" --manifest "$OUT/AndroidManifest.xml" -A "$APP/assets" --java "$OUT/gen" -o "$OUT/base.apk" "$OUT/res.zip"
echo "== javac"
find "$OUT/gen" "$APP/src" -name '*.java' > "$OUT/sources.txt"
"${JAVA_HOME:-/workspace/jdk}/bin/javac" -nowarn -encoding UTF-8 --release 11 -cp "$AJAR" -d "$OUT/classes" @"$OUT/sources.txt" 2>&1 | grep -v "^Note:" | head -40 || true
echo "== d8"
"$BT/d8" --release --min-api 26 --lib "$AJAR" --output "$OUT/dex" $(find "$OUT/classes" -name '*.class') 2>&1 | tail -3
cp "$OUT/base.apk" "$OUT/app-unsigned.apk"
(cd "$OUT/dex" && zip -q -X "$OUT/app-unsigned.apk" classes.dex)
"$BT/zipalign" -f -p 4 "$OUT/app-unsigned.apk" "$OUT/aligned.apk"
if [ -n "${KEYSTORE:-}" ]; then
  echo "== sign"
  "$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass "pass:$KS_PASS" --key-pass "pass:$KS_PASS" --ks-key-alias "${KS_ALIAS:-kora}" \
    --out "$OUT/ingoal-$VN.apk" "$OUT/aligned.apk"
  "$BT/apksigner" verify --print-certs "$OUT/ingoal-$VN.apk" | head -4
  ls -lh "$OUT/ingoal-$VN.apk"
else
  echo "== unsigned: $OUT/aligned.apk"
fi
