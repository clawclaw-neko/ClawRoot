#!/usr/bin/env bash
# Rebuild the Android APK. The engine binary is bundled from
# app/app/src/main/assets/bin/clawroot, so it is rebuilt first; forgetting
# this step silently ships an old engine (this bit us before).
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

GOOS_TARGET="${GOOS_TARGET:-android}"
GOARCH_TARGET="${GOARCH_TARGET:-arm64}"

echo "==> rebuilding engine asset ($GOOS_TARGET/$GOARCH_TARGET)"
CGO_ENABLED=0 GOOS="$GOOS_TARGET" GOARCH="$GOARCH_TARGET" \
  go build -trimpath -ldflags "-s -w" -o app/app/src/main/assets/bin/clawroot .

# GOOS=android matters: it links against /system/bin/linker64 as a PIE and
# avoids the Linux static runtime, which the app sandbox refuses to start on
# Android 10+. Do not change this to GOOS=linux.
echo "==> building release APK"
cd app
if [ -n "${GRADLE_OFFLINE:-}" ]; then
  ./gradlew --offline assembleRelease
else
  ./gradlew assembleRelease
fi

APK="app/build/outputs/apk/release/app-release.apk"
echo "==> APK: $ROOT/app/$APK"
ls -lh "$APK"
