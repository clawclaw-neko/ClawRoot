#!/data/data/com.termux/files/usr/bin/bash
set -u

BIN="${BIN:-$(cd "$(dirname "$0")/.." && pwd)/build/clawroot}"
NAME="${NAME:-smoke-$$}"
PASS=0
FAIL=0

say() { printf '\n\033[36m== %s\033[0m\n' "$*"; }
ok() { PASS=$((PASS + 1)); printf '\033[32mok\033[0m %s\n' "$*"; }
no() { FAIL=$((FAIL + 1)); printf '\033[31mfail\033[0m %s\n' "$*"; }

check() { if [ "$1" = "0" ]; then ok "$2"; else no "$2"; fi; }

[ -x "$BIN" ] || { echo "binary not found: $BIN"; exit 1; }

say "version and help"
"$BIN" version >/dev/null 2>&1; check $? "version"
"$BIN" help >/dev/null 2>&1; check $? "help"
"$BIN" distros --json >/dev/null 2>&1; check $? "distros json"

say "mirror and config"
"$BIN" mirror list >/dev/null 2>&1; check $? "mirror list"
"$BIN" config list >/dev/null 2>&1; check $? "config list"
"$BIN" config set download_retries 3 >/dev/null 2>&1; check $? "config set"
"$BIN" config get download_retries | grep -q 3; check $? "config get"

say "install $NAME"
"$BIN" install alpine --name "$NAME" --region cn >/dev/null 2>&1; check $? "install alpine"

say "container operations"
"$BIN" list --json | grep -q "$NAME"; check $? "list contains container"
"$BIN" exec "$NAME" 'echo hello' | grep -q hello; check $? "exec"
"$BIN" info "$NAME" --json >/dev/null 2>&1; check $? "info"
"$BIN" check "$NAME" >/dev/null 2>&1; check $? "check"

say "repair after damage"
"$BIN" check "$NAME" --json >/dev/null 2>&1
HOME_DIR="${CLAWROOT_HOME:-$HOME/.clawroot}"
rm -f "$HOME_DIR/containers/$NAME/rootfs/etc/hostname" 2>/dev/null
"$BIN" repair "$NAME" >/dev/null 2>&1; check $? "repair"
"$BIN" check "$NAME" >/dev/null 2>&1; check $? "check after repair"

say "copy"
tmp="$(mktemp)"
echo smoke >"$tmp"
"$BIN" copy "$tmp" "$NAME:/root/smoke.txt" >/dev/null 2>&1; check $? "copy in"
"$BIN" exec "$NAME" 'cat /root/smoke.txt' | grep -q smoke; check $? "copy content"
rm -f "$tmp"

say "backup, restore, remove"
bak="$(mktemp -u).tar.gz"
"$BIN" backup "$NAME" -o "$bak" >/dev/null 2>&1; check $? "backup"
"$BIN" restore "$bak" --name "${NAME}-r" >/dev/null 2>&1; check $? "restore"
"$BIN" remove "${NAME}-r" --force >/dev/null 2>&1; check $? "remove restored"
"$BIN" remove "$NAME" --force >/dev/null 2>&1; check $? "remove"
rm -f "$bak"

printf '\n\033[36mpassed %d, failed %d\033[0m\n' "$PASS" "$FAIL"
[ "$FAIL" = "0" ] || exit 1
