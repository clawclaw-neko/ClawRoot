# Changelog

All notable changes to ClawRoot are recorded here. Release build details are also mirrored on the GitHub Releases page.

## 1.0.2 - 2026-12-31

- Added an in-app Android Docker VM: the Docker tab downloads the Podroid v1.3.0 QEMU/kernel/Alpine runtime on first use, starts it locally, and opens a terminal into the VM. Login is `root` / `podroid`; Docker is ready inside the guest. Linux and Windows continue to use their Docker Engine integrations.
- Removed the Android boot overlay and suppressed the Android 12 splash icon; the main UI appears immediately while the engine status is shown in the header/banner.
- Updated Docker documentation, README files, third-party notices, Android version (versionName 1.0.2, versionCode 3), Windows resources/installer and the release version.

## 1.0.1 - 2026-12-31

- Added `clawroot netcheck` and network diagnostic panels in the Android app, Windows GUI and web UI. The report shows the active DNS mode/servers and tests every configured mirror with the actual DNS/HTTP error.
- Fixed Android DNS when `/etc/resolv.conf` is missing. The engine now replaces Go's loopback fallback with reachable public resolvers, and the actual APK engine was verified with `resolv.conf` hidden.
- Added a Podroid local-VM entry to the Android Docker tab. Podroid is an external GPLv2 app that runs Docker / Podman / LXC inside a QEMU/UML Alpine VM; ClawRoot links to it but does not bundle its VM assets.
- Automatic mirror mode now falls back to the other region when the preferred mirrors fail, and reports the underlying error instead of only `no build`.
- Bumped app/server/installer version to 1.0.1 and refreshed Windows resources.

## 1.0.0 - 2026-12-31

- Rewritten Go engine and native Android app with proot containers, shared drive, PTY terminal, integrity checks, backups and a multilingual documentation site.
- Windows native GUI and setup installer with native MSYS2 and WSL-backed Linux distributions.
- Added Docker environment sections for Android, Linux and Windows.
- Fixed Windows LXC image architecture, official MSYS2 archive path, Windows XZ decoding and WSL console handling.
