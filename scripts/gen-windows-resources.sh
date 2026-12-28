#!/usr/bin/env bash
# Regenerate the Windows resource objects (Common Controls v6 manifest + app icon).
# Requires rsrc: go install github.com/akavel/rsrc@v0.10.2
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
RSRC="${RSRC:-rsrc}"
if ! command -v "$RSRC" >/dev/null 2>&1 && [ -x "$(go env GOPATH)/bin/rsrc" ]; then
  RSRC="$(go env GOPATH)/bin/rsrc"
fi

if ! command -v "$RSRC" >/dev/null 2>&1; then
  echo "rsrc not found. Install it with: go install github.com/akavel/rsrc@v0.10.2" >&2
  exit 1
fi

for arch in 386 amd64 arm64; do
  for dir in cmd/clawroot-gui cmd/clawroot-installer; do
    "$RSRC" -arch "$arch" \
      -manifest "$ROOT/resources/windows/clawroot.exe.manifest" \
      -ico "$ROOT/resources/windows/clawroot.ico" \
      -o "$ROOT/$dir/rsrc_windows_${arch}.syso"
  done
done
