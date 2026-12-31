# ClawRoot

[简体中文](README.md) | **English** | [日本語](README.ja.md)

[![Docs](https://img.shields.io/badge/docs-GitHub%20Pages-F0783D?style=flat-square&logo=github)](https://clawclaw-neko.github.io/ClawRoot/)
[![Platform](https://img.shields.io/badge/platform-Android%20%7C%20Termux%20%7C%20Windows-35D0BA?style=flat-square)](https://github.com/clawclaw-neko/ClawRoot)
[![Go](https://img.shields.io/badge/Go-1.26%2B-00ADD8?style=flat-square&logo=go&logoColor=white)](go.mod)
[![License](https://img.shields.io/badge/license-MIT-1f883d?style=flat-square)](LICENSE)

<img src="docs/public/icon.png" width="112" alt="ClawRoot icon">

A proot container manager for Android and Termux, rewritten around a Go engine (images, mirrors, integrity, PTY and a shared drive) and a brand-new native Android app; the Windows build adds an MSYS2 runtime, WSL-backed Linux distributions and a native GUI.

> Open the app and you get a shared drive visible in the system file manager; the default prompt is `root@localhost`.

## Features

- **18 distributions**: Alpine, Arch Linux, Debian, Ubuntu, Kali, Fedora, CentOS Stream, AlmaLinux, Rocky Linux, Oracle Linux, openEuler, openSUSE, Devuan, Void Linux, NixOS, OpenWrt, ALT and BusyBox.
- **Shared drive**: the first launch creates `Download/ClawRoot`, browsable in Android's file manager. `auto_drive` is on by default and mirrors all containers.
- **China-first mirrors**: probes and orders tuna → nju → bfsu → iscas → huawei → tencent, falling back to `images.linuxcontainers.org`.
- **Fast extraction**: uses `xz` when available and falls back to the pure Go decoder.
- **Package source sync**: apt / apk / pacman / dnf / zypper / xbps / opkg / nix sources in containers are rewritten to the selected mirror.
- **Integrity**: manifests at install time, `check`, `repair` from the image cache and `complete` for missing files.
- **Lifecycle**: backup, restore, copy, rename, reset, process view and cleanup.
- **Native terminal**: WebSocket PTY plus a hand-written terminal emulator and soft keys.
- **Fresh UI**: layered solid cards, warm ember and teal accents, light/dark/system themes, built from gradients, strokes, elevation and motion — no blur or glassmorphism.
- **Keep-alive**: the settings page shows the battery-optimisation state and requests the ignore-battery-optimisation permission so the engine is not killed.
- **Toolbox**: sudo user, root rename, common tools, mirrors, XFCE + VNC desktop, timezone, hostname, cleanup, locale and backup — all kept.
- **Windows desktop build**: a native Win32 GUI plus setup installer; MSYS2 runs natively without WSL, while other Linux distributions run through WSL.
- **Docker environment**: the Android app embeds a Podroid / QEMU local Docker VM (downloads about 310 MB on first use, with remote Docker guidance still available); the Linux build installs host Docker Engine; the Windows build offers WSL Docker Engine and Docker Desktop entries.
- **Network diagnostics**: `clawroot netcheck` and the Android, Windows and web settings pages check DNS and mirror reachability and show the actual error.
- **Fast startup**: the Android app opens straight into the main UI; the full-screen boot splash is gone.
- **New icon**: an adaptive vector icon with a claw mark and a terminal prompt over an ember-to-ink gradient.

## Android app

Download `ClawRoot-1.0.2-arm64.apk` (arm64) from [Releases](https://github.com/clawclaw-neko/ClawRoot/releases). The first launch extracts the bundled runtime and prepares the shared drive.

### Permissions

| Permission | Why |
| --- | --- |
| Storage / all files access | Mirror containers into `Download/ClawRoot` so any file manager can browse them |
| Notifications | Persistent notification for the foreground engine service |
| Ignore battery optimisation | Keeps the engine and terminal sessions alive |

On Android 11+ grant "All files access" via **Settings → Shared drive → Grant**; Android 10 and below only needs ordinary storage permission.

### Shared drive and keep-alive

- **Settings → Shared drive**: shows the drive path, mode and lets you sync all containers or open the file manager.
- **Settings → Background keep-alive**: shows the battery-optimisation state and jumps to the system permission dialog.
- **Settings → Appearance**: light / dark / system, plus an optional wallpaper (never blurred).

## Install (Termux)

```bash
pkg install proot xz
git clone https://github.com/clawclaw-neko/ClawRoot.git
cd ClawRoot
./install.sh
clawroot doctor
```

Or build it yourself:

```bash
pkg install golang proot xz
./build.sh
./build/clawroot version
```

## Windows (MSYS2 + WSL)

The Windows build has two runtimes: **MSYS2** runs natively as a POSIX environment (no WSL, no proot), while **WSL** imports Debian, Ubuntu, Alpine, Arch, Fedora and the other distributions. To use a non-MSYS2 distribution, run `wsl --install` in an elevated PowerShell and reboot first (Windows 10 2004+ / Windows 11; WSL 2 recommended).

1. Download `ClawRoot-1.0.2-<arch>-setup.exe` from [Releases](https://github.com/clawclaw-neko/ClawRoot/releases) (amd64, arm64 or 386), or unzip `clawroot-1.0.2-windows-<arch>.zip` and run `clawroot-gui.exe`.
2. The installer uses `%LOCALAPPDATA%\Programs\ClawRoot` by default, creates a Start Menu shortcut, adds the directory to the user PATH and registers an uninstall entry in Apps & Features.
3. On first launch choose **MSYS2** for the native runtime, or choose Debian, Ubuntu, Alpine, Arch, Fedora, etc.; ClawRoot downloads the LXC image and imports it with `wsl --import` as a WSL distribution named `ClawRoot-<container>`.
4. The Containers page opens terminals, browses files and removes containers; WSL containers are accessible through `\\wsl$\<distro>\`. The toolbox detects apt / apk / pacman / dnf / zypper / xbps and provides common commands, sudo users, root rename, timezone, cleanup, fonts and the desktop VNC setup.
5. Connect to the VNC desktop at `127.0.0.1:5901`. `clawroot.exe` is the console CLI for cmd/PowerShell and shares the same engine as the GUI.
6. The Docker page can create an Ubuntu Docker environment, install Docker Engine into an existing WSL container, or download and launch the Docker Desktop installer.

WSL containers do not yet support integrity check/repair or backup. Unsigned setup programs can trigger SmartScreen; choose "More info → Run anyway", or use the ZIP build. The GUI and setup use the Windows GUI subsystem and embed the Common Controls 6 manifest and the ClawRoot icon.

## Quick start

```bash
clawroot distros
clawroot install alpine
clawroot login alpine       # the prompt is root@localhost
```

For networks in China:

```bash
clawroot config set region cn
clawroot config set providers tuna,nju
clawroot install debian --mirror tuna
```

## Common commands

| Command | What it does |
| --- | --- |
| `list` | List local containers |
| `distros` | List installable distributions |
| `install <distro>[:release]` | Install a container |
| `login <name>` | Enter a container |
| `exec <name> <cmd>` | Run one command |
| `check <name> [--deep] [--pkg]` | Verify integrity |
| `repair <name>` | Restore damaged files |
| `complete <name> [--download]` | Fill missing files |
| `backup <name>` / `restore <file>` | Backup and restore |
| `copy <src> <dst>` | Copy between host and container |
| `config list/set/unset` | Configuration |
| `mirror list/test/use` | Mirror management |
| `drive <name> [--mode auto\|bind\|mirror]` | Mirror a container into the shared drive |
| `drive list` / `drive eject <name>` | Inspect/remove shared-drive mirrors |
| `startup <name> --edit` | Edit the container startup script |
| `serve [--port N] [--token T]` | Local API and web UI |
| `docker status` / `docker install` | Docker status / host install (Linux) |
| `docker env [name]` / `docker wsl <container>` | Windows WSL Docker environment |
| `docker desktop` | Download and launch Docker Desktop (Windows) |
| `netcheck [--json]` | DNS and mirror connectivity diagnostics |
| `doctor` | Environment diagnostics |

The full multilingual documentation lives at the [docs site](https://clawclaw-neko.github.io/ClawRoot/) (English / 简体中文 / 繁體中文 / 日本語); local builds are covered in [docs/development/build.md](docs/development/build.md), and changes are listed in [CHANGELOG.md](CHANGELOG.md).

## Android build

```bash
cd app
./gradlew :app:assembleRelease
```

Artifact: `app/app/build/outputs/apk/release/app-release.apk`. The helper `./scripts/build-apk.sh` rebuilds the bundled engine first.

### Release signing

No signing material is committed. `app/app/build.gradle.kts` reads variables or the untracked `app/keystore.properties`:

```properties
storeFile=clawroot.jks
storePassword=...
keyAlias=clawroot
keyPassword=...
```

Environment names: `CLAWROOT_STORE_FILE`, `CLAWROOT_STORE_PASSWORD`, `CLAWROOT_KEY_ALIAS`, `CLAWROOT_KEY_PASSWORD`. Without them, `assembleRelease` falls back to debug signing (installable, but do not publish with it).

## Build and check

```bash
go build -trimpath -ldflags "-s -w" -o build/clawroot .
./build/clawroot version

gofmt -l .
go vet ./...
go test ./...

cd docs && npm install && npm run docs:build
```

## Data directory

`~/.clawroot` by default; override with `CLAWROOT_HOME` (on Windows this is `%USERPROFILE%\.clawroot`):

```text
~/.clawroot
├── containers/<name>/      rootfs, meta.json, manifest.json
├── cache/                  downloaded images
├── locks/                  install and operation locks
├── sessions/               session records
├── logs/                   logs
├── mounts/                 legacy export metadata
└── config.json             configuration
```

The shared drive defaults to `/storage/emulated/0/Download/ClawRoot` (`drive_dir` in config).

## Configuration

```bash
clawroot config set region cn
clawroot config set providers tuna,huawei
clawroot config set integrity_check true
clawroot config set drive_mode auto
clawroot config set auto_drive true
```

Keys: `region`, `providers`, `integrity_check`, `integrity_deep`, `auto_repair`, `keep_cache`, `download_retries`, `download_timeout`, `expose_sdcard`, `default_shell`, `default_user`, `drive_dir`, `drive_mode`, `auto_drive`, `theme`, `app_port`, `app_token`. `mt` remains an alias of `drive`.

## Local API

`serve` only binds `127.0.0.1`. Every `/api/*` route except `/api/ping` requires the `X-ClawRoot-Token` header or `?token=`, compared in constant time. File endpoints resolve symlinks and refuse paths that escape the rootfs, and only preview regular files. The shared drive is exposed at `GET/POST /api/drive`.

## FAQ

**Why is storage access missing?**

On Android 11+ grant all-files access from Settings → Shared drive → Grant and tap Sync all.

**Why isn't the prompt root@localhost?**

New containers get it automatically; containers created by an older build keep their old prompt. Recreate the container or edit the root name from the toolbox.

**Can it run without root?**

Yes. PRoot runs under `-0`, and the shared drive uses mirror mode with a write-back on eject.

**Why do I still have the old app?**

ClawRoot uses the new package `io.clawroot.app`; uninstall the old TClaw build if you no longer need it.

## Layout

```text
main.go              CLI entry
internal/            Go engine (catalog, cli, container, download, extract, i18n,
                     manifest, mirror, proot, pty, server, util)
app/                 Android app (Java + native terminal, package io.clawroot.app)
docs/                multilingual VitePress site (English / 简体中文 / 繁體中文 / 日本語)
scripts/             build and smoke scripts
```

## Contributing

Issues and PRs are welcome. Before submitting:

```bash
gofmt -l .        # should print nothing
go vet ./...
go build ./...
```

## License

MIT — see [LICENSE](LICENSE). The bundled `proot` comes from Termux under GPL-2.0; `libtalloc` is LGPL-3.0; see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
