#!/bin/bash
# Throwaway key, only so the emulator can install the test build. Delivery builds are signed
# with the app's real key outside CI.
set -euo pipefail
SDK=${ANDROID_HOME:?}
BT=$(ls -d "$SDK"/build-tools/* | sort -V | tail -1)
ROOT=$(cd "$(dirname "$0")/.." && pwd)
KS=/tmp/ci.jks
rm -f "$KS"
"${JAVA_HOME}/bin/keytool" -genkeypair -keystore "$KS" -alias ci -keyalg RSA -keysize 2048 \
  -validity 30 -storepass cipass123 -keypass cipass123 -dname "CN=ci" >/dev/null 2>&1
"$BT/apksigner" sign --ks "$KS" --ks-pass pass:cipass123 --key-pass pass:cipass123 \
  --out "$ROOT/build/ingoal-ci.apk" "$ROOT/build/aligned.apk"
ls -lh "$ROOT/build/ingoal-ci.apk"
