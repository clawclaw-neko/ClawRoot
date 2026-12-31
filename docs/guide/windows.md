# Windows (MSYS2 + WSL)

ClawRoot for Windows is a native Win32 GUI plus a setup installer. It supports two runtime backends: **MSYS2** runs natively as a POSIX environment without WSL and without proot, while **WSL** is used to import Debian, Ubuntu, Alpine, Arch, Fedora and the other catalog distributions.

## Requirements

- Windows 10 version 2004 or newer, or Windows 11.
- MSYS2 containers need no WSL. To run any other distribution, install WSL from an elevated PowerShell and reboot:

```powershell
wsl --install
```

WSL 2 is recommended and requires virtualization support in firmware. 
## Install

1. Download `ClawRoot-1.0.1-<arch>-setup.exe` from [Releases](https://github.com/clawclaw-neko/ClawRoot/releases) (amd64, arm64 or 386), or unzip `clawroot-1.0.1-windows-<arch>.zip` and run `clawroot-gui.exe`.
2. The installer uses `%LOCALAPPDATA%\Programs\ClawRoot` by default, creates a Start Menu shortcut, adds the directory to the user PATH and registers an uninstall entry in Apps & Features.

## Choosing a distribution

- **MSYS2** is installed into `%USERPROFILE%\.clawroot\containers` and runs natively through its own `bash.exe`.
- **Debian, Ubuntu, Alpine, Arch, Fedora and the other catalog distributions** are downloaded as LXC images and imported with `wsl --import` as a WSL distribution named `ClawRoot-<container>`. ClawRoot keeps its metadata locally and reaches the rootfs through `\\wsl$\<distro>\`.

On first launch open the Install page and pick a distribution. The source selector controls the download mirror/region. WSL import work is shown in the install log and progress bar.

## Using the GUI

- Containers: open a terminal, browse files and remove containers. MSYS2 containers also support integrity check and repair.
- Toolbox: package-manager-aware common commands, sudo users, root rename, timezone, cleanup, CJK fonts and desktop VNC setup. The toolbox recognises apt, apk, pacman, dnf, zypper and xbps.
- Terminal: MSYS2 starts `bash.exe`; WSL containers start through `wsl.exe`.
- `clawroot.exe` sits next to the GUI and shares the same engine; use it from cmd or PowerShell for CLI operations.

## Data

ClawRoot metadata lives under `%USERPROFILE%\.clawroot`; set `CLAWROOT_HOME` to override it. WSL distribution disks are stored under `%USERPROFILE%\.clawroot\wsl\<distro>`.

Removing a WSL container from ClawRoot terminates and unregisters its WSL distribution and removes that directory. You can also inspect or clean it manually:

```powershell
wsl --list --verbose
wsl --unregister ClawRoot-<container>
```

## Limitations

- WSL containers do not yet support integrity check, repair or backup.
- WSL must be installed and enabled before installing a non-MSYS2 distribution. If `wsl --import` fails, run `wsl --install` in an elevated PowerShell, enable virtualization and reboot.
- Setup and GUI are unsigned. If Windows SmartScreen warns, choose "More info → Run anyway" or use the ZIP build.
- If a non-MSYS2 distribution image is not compatible with WSL, the import error is shown in the install log; try another release or distribution.
