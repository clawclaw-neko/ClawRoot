# Getting started

## On Termux

```bash
pkg install proot xz
git clone https://github.com/Cyre-Castorice114/ClawRoot.git
cd ClawRoot
./install.sh
clawroot doctor
```

`install.sh` installs the engine to `$PREFIX/bin/clawroot`. To build it yourself:

```bash
pkg install golang proot xz
./build.sh
./build/clawroot version
```

## First container

```bash
clawroot distros
clawroot install alpine
clawroot login alpine
```

The shell prompt starts as `root@localhost`. Install Debian or Arch in the same way. Mirrors are chosen based on language and network region; set them explicitly with:

```bash
clawroot config set region cn
clawroot config set providers tuna,nju
clawroot install debian --mirror tuna
```

## Android app

Install the release APK on an arm64 device, open ClawRoot and wait for the engine pill to turn green. The first launch extracts the bundled runtime and creates the shared drive. See [Android app](/guide/app).

## Where data lives

```text
~/.clawroot
├── containers/<name>/      rootfs, meta.json, manifest.json
├── cache/                  downloaded images
├── locks/                  install and operation locks
├── sessions/               live session records
├── mounts/                 legacy export metadata
├── logs/                   logs
└── config.json             configuration
```

`CLAWROOT_HOME` overrides the data directory.
