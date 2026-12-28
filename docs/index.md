---
layout: home

hero:
  name: ClawRoot
  text: Linux, in your pocket
  tagline: Run real Linux distributions on Android without root. Native terminal, a shared drive visible in Files, and a fresh UI with no blur.
  image:
    src: /icon.png
    alt: ClawRoot
  actions:
    - theme: brand
      text: Get started
      link: /guide/getting-started
    - theme: alt
      text: Download for Android
      link: /guide/app
    - theme: alt
      text: Windows
      link: /guide/windows

features:
  - title: 18 distributions
    details: Alpine, Debian, Ubuntu, Arch, Kali, Fedora, openSUSE, NixOS and more, installed into a private rootfs.
  - title: Shared drive
    details: ClawRoot creates a folder that Android Files can browse, and mirrors every container into it automatically.
  - title: China-first mirrors
    details: TUNA, NJU, BFSU, ISCAS, Huawei, Tencent and more are probed and ordered for the local network.
  - title: Native terminal
    details: A real terminal emulator with a WebSocket PTY, soft keys and root@localhost prompts.
  - title: Integrity tools
    details: Manifest checks, fast repair and complete-from-cache keep containers usable after damage.
  - title: A new look
    details: Solid layered cards, warm ember accents, light and dark themes, and an all-new app icon — no blur or glass.
---

## Why ClawRoot?

ClawRoot is a ground-up rewrite of the TClaw PRoot container manager. The Go engine handles installation, mirrors, integrity and PTY sessions; the Android app adds a native, hand-drawn interface with its own design system.

<div class="cr-card">
<strong>No root required.</strong> PRoot runs every distribution as a normal Android app process. The <code>root@localhost</code> prompt is a careful illusion that behaves like a login shell, with working <code>apt</code>, <code>apk</code>, <code>pacman</code> and friends.
</div>

<div class="cr-card">
<strong>Open the app, get a drive.</strong> ClawRoot prepares <code>Download/ClawRoot</code> on first launch and mirrors containers there, so any file manager can open the Linux files without a rooted device.
</div>

::: tip New in this release
Uninstall the old TClaw build before installing ClawRoot; the package name is <code>io.clawroot.app</code> and data lives in <code>~/.clawroot</code>.
:::
