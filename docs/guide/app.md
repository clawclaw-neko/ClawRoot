# Android app

ClawRoot for Android is a native Java application that drives the same Go engine as the CLI. Install `ClawRoot-1.0.2-arm64.apk` from the GitHub releases page (arm64).

## What you get

- Native terminal (WebSocket PTY) with soft keys and the `root@localhost` prompt.
- Install sheet with release, name and mirror region selection.
- File browser over any container rootfs, with text preview.
- Full toolbox: sudo user, root rename, common tools, mirrors, XFCE + VNC desktop, timezone, hostname, cleanup, locale and backup.
- Shared drive that opens in the system file manager.
- Light, dark and system themes, implemented with a custom palette — no blur, no glass, no frosted cards.
- A newly designed app icon and a motion system built from scale, fade and slide.
- Built-in Docker tab: download Podroid v1.3.0's QEMU/Alpine runtime on first use, start a local Docker VM, and use Docker from the built-in terminal.
- No full-screen boot splash: the main UI appears immediately while the engine starts.

## Shared drive

On first engine start the app prepares the drive and mirrors every container:

```text
/storage/emulated/0/Download/ClawRoot/
├── CLAWROOT-DRIVE.txt
└── <container>/...
```

`Settings → 共享盘` shows its state, lets you change the path and mount mode and sync all containers. Tap **打开文件管理器** to jump straight to it. On Android 11+ the "All files access" permission is required; grant it from the same card. Android 10 and below only needs storage permission. If you use the CLI on Termux, run `clawroot drive <name>` instead.

## Keep the engine alive

Settings → **后台保活** shows the current battery-optimisation status and asks Android permission to ignore battery optimisation for ClawRoot. Accepting it stops aggressive vendor task killers from disposing the foreground engine service. You can also open the system battery settings page from the same card.

## Terminal prompt

New containers are written with a `root@localhost` prompt in `/root/.bashrc`, `/root/.profile` and the login environment, so the first shell you open already shows it — no manual setup.

## Icon and theme

The icon is an adaptive vector: an ember claw over an ink-to-teal gradient with a crisp terminal prompt. The interface supports light and dark modes from **设置 → 外观**; the default follows the system.
