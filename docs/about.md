# About ClawRoot

ClawRoot is a container manager for Android, Termux and Windows. The engine is written in Go and exposed through a small CLI and a token-protected local HTTP API. The Android app is a native view application — no WebView, no blur, no glassmorphism. The Windows build is a native Win32 GUI: MSYS2 runs natively, while other Linux distributions are imported into WSL.

- **Package:** `io.clawroot.app`
- **Engine binary:** `clawroot`
- **Android data:** private app files, `files/home/.clawroot`
- **Termux data:** `~/.clawroot` (override with `CLAWROOT_HOME`)
- **Windows data:** `%USERPROFILE%\.clawroot` (override with `CLAWROOT_HOME`)
- **License:** MIT, with third-party notices in `THIRD_PARTY_NOTICES.md`

## Design goals

1. **Reliable containers.** Every install records a manifest; every launch can check and repair the rootfs.
2. **A visible shared drive.** The first launch creates a folder under shared storage that the system file manager can browse.
3. **Keeping the engine alive.** A foreground service runs the engine, and the Settings page offers an ignore-battery-optimisation shortcut.
4. **A clean, legible interface.** Light and dark themes share one warm palette built from gradients, strokes, elevation and motion — never backdrop blur.

## Credits

The bundled `proot`, `loader`, `loader32`, `xz` and shared libraries come from the Termux ecosystem; see [THIRD_PARTY_NOTICES.md](https://github.com/clawclaw-neko/ClawRoot/blob/main/THIRD_PARTY_NOTICES.md).
