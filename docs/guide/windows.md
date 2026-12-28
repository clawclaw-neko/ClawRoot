# Windows (MSYS2)

ClawRoot for Windows is a native Win32 GUI plus a setup installer. It uses MSYS2 as its POSIX runtime, so it does not require WSL and does not use proot.

## Install

1. Download `ClawRoot-1.0.0-<arch>-setup.exe` from [Releases](https://github.com/Cyre-Castorice114/ClawRoot/releases) (amd64, arm64 or 386), or unzip `clawroot-1.0.0-windows-<arch>.zip` and run `clawroot-gui.exe`.
2. The installer uses `%LOCALAPPDATA%\Programs\ClawRoot` by default, creates a Start Menu shortcut, adds the directory to the user PATH and registers an uninstall entry in Apps & Features.
3. On first launch choose **MSYS2** in the Install page.

## Using the GUI

- Containers: open a terminal, browse files, verify, repair and remove.
- Toolbox: mirror switching, common tools, Xorg + XFCE + TigerVNC desktop, sudo users, root rename, timezone, cleanup and CJK fonts.
- VNC desktop: connect to `127.0.0.1:5901`.

`clawroot.exe` sits next to the GUI and shares the same engine; use it from cmd or PowerShell for CLI operations.

## Data

Windows stores its data under `%USERPROFILE%\.clawroot`; set `CLAWROOT_HOME` to override the location.

## Troubleshooting

The setup and GUI are unsigned. If Windows SmartScreen warns, choose "More info → Run anyway" or use the ZIP build. The GUI and setup embed the Common Controls 6 manifest and the ClawRoot icon, so make sure you are using the latest 1.0.0 build.
