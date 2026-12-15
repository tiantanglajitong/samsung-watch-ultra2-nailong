#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p signing validation dist
mode=animated
if [[ "${1:-}" == --static ]]; then mode=static; shift; fi
if [[ "$mode" == static ]]; then
  python3 tools/generate_watchface.py --static
  trap 'python3 tools/generate_watchface.py' EXIT
else
  python3 tools/generate_watchface.py
fi
if [[ ! -f signing/local-debug.keystore ]]; then
  keytool -genkeypair -keystore signing/local-debug.keystore \
    -storepass android -keypass android -alias androiddebugkey \
    -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=Nailong Stained Glass Debug,O=Local'
fi
./gradlew :app:assembleDebug :app:lintDebug --no-daemon "$@" 2>&1 | tee "validation/gradle-$mode.txt"
mkdir -p "validation/$mode"
cp app/build/reports/lint-results-debug.txt "validation/$mode/lint.txt"
bash tools/validate.sh "$mode"
destination=dist
if [[ "$mode" == static ]]; then destination=dist/comparison; fi
mkdir -p "$destination"
cp app/build/outputs/apk/debug/app-debug.apk "$destination/Nailong_Stained_Glass_1.2_${mode}.apk"
