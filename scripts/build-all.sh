#!/usr/bin/env bash
# Build every supported target of ClawRoot: Linux/Termux CLIs, Windows
# CLIs, the native Windows GUI and per-architecture setup programs.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

VERSION="${VERSION:-1.0.1}"
OUT="$ROOT/dist/$VERSION"
BUILD="$ROOT/build/$VERSION"
LINUX_TARGETS="${LINUX_TARGETS:-amd64 arm64 arm 386 riscv64 loong64}"
WIN_TARGETS="${WIN_TARGETS:-amd64 arm64 386}"
LDFLAGS="-s -w"

mkdir -p "$OUT" "$BUILD"

say() { printf '\033[36m==> %s\033[0m\n' "$*"; }
ok()  { printf '\033[32mok\033[0m %s\n' "$*"; }

build_dir() {
  local os="$1" arch="$2" dir="$3"
  mkdir -p "$dir"
  say "engine $os/$arch"
  CGO_ENABLED=0 GOOS="$os" GOARCH="$arch" go build -trimpath -ldflags "$LDFLAGS" -o "$dir/clawroot.exe" . 2>/dev/null || \
  CGO_ENABLED=0 GOOS="$os" GOARCH="$arch" go build -trimpath -ldflags "$LDFLAGS" -o "$dir/clawroot" .
}

say "ClawRoot $VERSION"

for arch in $LINUX_TARGETS; do
  dir="$BUILD/linux-$arch"
  mkdir -p "$dir"
  say "engine linux/$arch"
  CGO_ENABLED=0 GOOS=linux GOARCH="$arch" GOARM=7 go build -trimpath -ldflags "$LDFLAGS" -o "$dir/clawroot" .
  cp README.md LICENSE THIRD_PARTY_NOTICES.md "$dir/" 2>/dev/null || true
  tar -C "$dir" -czf "$OUT/clawroot-$VERSION-linux-$arch.tar.gz" .
  cp "$dir/clawroot" "$OUT/clawroot-$VERSION-linux-$arch" 2>/dev/null || true
  ok "linux/$arch"
done

# Termux/Android shares the linux/arm64 binary.
if [ -f "$OUT/clawroot-$VERSION-linux-arm64.tar.gz" ]; then
  cp "$OUT/clawroot-$VERSION-linux-arm64.tar.gz" "$OUT/clawroot-$VERSION-android-arm64.tar.gz"
  ok "android/arm64"
fi

for arch in $WIN_TARGETS; do
  dir="$BUILD/windows-$arch"
  rm -rf "$dir"; mkdir -p "$dir"
  say "engine windows/$arch"
  CGO_ENABLED=0 GOOS=windows GOARCH="$arch" go build -trimpath -ldflags "$LDFLAGS" -o "$dir/clawroot.exe" .
  say "gui windows/$arch"
  CGO_ENABLED=0 GOOS=windows GOARCH="$arch" go build -trimpath -ldflags "$LDFLAGS -H=windowsgui" -o "$dir/clawroot-gui.exe" ./cmd/clawroot-gui
  cp README.md LICENSE THIRD_PARTY_NOTICES.md "$dir/" 2>/dev/null || true

  say "bundle windows/$arch"
  ( cd "$dir" && zip -q -r "$BUILD/clawroot-$arch.zip" . )

  say "installer windows/$arch"
  cp "$BUILD/clawroot-$arch.zip" cmd/clawroot-installer/payload.zip
  CGO_ENABLED=0 GOOS=windows GOARCH="$arch" go build -tags installer -trimpath -ldflags "$LDFLAGS -H=windowsgui" \
    -o "$OUT/ClawRoot-$VERSION-$arch-setup.exe" ./cmd/clawroot-installer
  rm -f cmd/clawroot-installer/payload.zip

  cp "$BUILD/clawroot-$arch.zip" "$OUT/clawroot-$VERSION-windows-$arch.zip"
  ok "windows/$arch"
done

say "checksums"
( cd "$OUT" && sha256sum * > SHA256SUMS.txt 2>/dev/null || true )

say "artifacts in dist/$VERSION"
ls -lh "$OUT"
