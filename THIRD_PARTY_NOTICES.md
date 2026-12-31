# Third-party notices

## proot

`proot` (bundled in the Android app under `app/app/src/main/assets/bin/proot`) is distributed under the GNU General Public License version 2. Source: Termux packages (`termux/termux-packages`), upstream `proot-me/proot`.

Anyone redistributing the Android app must comply with the GPL-2.0 for that component and provide the corresponding source code.

## libtalloc

`libtalloc.so.2` is part of Samba's talloc library (LGPL-3.0-or-later). Source: Termux packages.

## libandroid-shmem

`libandroid-shmem.so` is distributed under the BSD-2-Clause license. Source: Termux packages.

## Linux Containers images

Container root filesystems are downloaded at runtime from Linux Containers image servers or their mirrors; they are not distributed with this project and carry their own licenses.

## xterm.js

The web terminal uses `xterm.js` (MIT). Source: xtermjs/xterm.js.

## Go module

`github.com/ulikunitz/xz` (BSD-3-Clause) for XZ decompression.

## Podroid VM resources

The Android app can download the Podroid v1.3.0 release APK at runtime and use its QEMU binary, Linux kernel, initramfs, Alpine rootfs and QEMU support files. Podroid is distributed under the GNU General Public License version 2; QEMU and the Linux kernel are GPL-2.0; Alpine and its packages carry their own licenses. Source: https://github.com/ExTV/Podroid. The VM files are not bundled in the ClawRoot APK; they are downloaded on the user's device and verified with SHA-256 before use. ClawRoot's VM launcher and integration code are implemented independently.
