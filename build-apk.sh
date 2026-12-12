#!/usr/bin/env sh
set -eu
DIR="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
"$DIR/gradlew" assembleDebug
echo "APK generado en app/build/outputs/apk/debug/app-debug.apk"
