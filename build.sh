#!/data/data/com.termux/files/usr/bin/bash
set -e

DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$DIR"

export GOPROXY="${GOPROXY:-https://goproxy.cn,direct}"
export GOFLAGS="${GOFLAGS:--mod=mod}"

TARGETS="${TARGETS:-android/arm64}"

mkdir -p build dist

for target in $TARGETS; do
  os="${target%%/*}"
  arch="${target##*/}"
  out="dist/clawroot-${arch}"
  if [ "$os" = "android" ] && [ "$arch" = "arm64" ]; then
    out="build/clawroot"
  fi
  printf '\033[36m==> %s/%s -> %s\033[0m\n' "$os" "$arch" "$out"
  CGO_ENABLED=0 GOOS="$os" GOARCH="$arch" go build -trimpath -ldflags "-s -w" -o "$out" .
done

printf '\033[32mbuild finished\033[0m\n'
ls -l build dist 2>/dev/null || true
