#!/data/data/com.termux/files/usr/bin/bash
set -e

DIR="$(cd "$(dirname "$0")" && pwd)"
PREFIX_BIN="${PREFIX:-/data/data/com.termux/files/usr}/bin"
TARGET="$PREFIX_BIN/clawroot"

say() { printf '\033[36m%s\033[0m\n' "$*"; }
ok() { printf '\033[32m%s\033[0m\n' "$*"; }
warn() { printf '\033[33m%s\033[0m\n' "$*"; }
die() { printf '\033[31m%s\033[0m\n' "$*" >&2; exit 1; }

case "$(uname -m)" in
  aarch64|arm64) ARCH=arm64 ;;
  armv7l|armv8l) ARCH=arm ;;
  x86_64|amd64) ARCH=amd64 ;;
  i386|i686) ARCH=386 ;;
  *) die "unsupported architecture: $(uname -m)" ;;
esac

say "clawroot installer (${ARCH})"

if command -v proot >/dev/null 2>&1; then
  ok "proot found: $(command -v proot)"
else
  warn "proot is missing; installing with pkg"
  command -v pkg >/dev/null 2>&1 || die "pkg not found; install Termux packages manually"
  pkg install -y proot
fi

if command -v xz >/dev/null 2>&1; then
  ok "xz found: $(command -v xz)"
else
  warn "xz is missing; installing for fast image extraction"
  command -v pkg >/dev/null 2>&1 && pkg install -y xz
fi

BIN=""
for candidate in "$DIR/build/clawroot" "$DIR/clawroot" "$DIR/dist/clawroot-$ARCH"; do
  if [ -f "$candidate" ]; then BIN="$candidate"; break; fi
done

if [ -z "$BIN" ]; then
  say "binary not found, building from source"
  command -v go >/dev/null 2>&1 || die "go toolchain not found; install golang or ship a prebuilt binary"
  mkdir -p "$DIR/build"
  ( cd "$DIR" && GOFLAGS=-mod=mod GOPROXY="${GOPROXY:-https://goproxy.cn,direct}" go build -trimpath -ldflags "-s -w" -o build/clawroot . )
  BIN="$DIR/build/clawroot"
fi

install -Dm755 "$BIN" "$TARGET"
ok "installed $TARGET"

if [ -d "$HOME/.clawroot" ]; then
  ok "existing data kept at $HOME/.clawroot"
fi

"$TARGET" version
printf '\n'
ok "run: clawroot doctor"
