# Windows（MSYS2）

ClawRoot 的 Windows 版是原生 Win32 GUI 加 setup 安装程序。它使用 MSYS2 作为 POSIX 运行时，不依赖 WSL，也不是 proot。

## 安装

1. 从 [Releases](https://github.com/Cyre-Castorice114/ClawRoot/releases) 下载 `ClawRoot-1.0.0-<arch>-setup.exe`（amd64 / arm64 / 386）安装，或解压 `clawroot-1.0.0-windows-<arch>.zip` 后运行 `clawroot-gui.exe`。
2. 安装程序默认使用 `%LOCALAPPDATA%\Programs\ClawRoot`，会创建开始菜单快捷方式、把目录加入用户 PATH，并在「应用和功能」中注册卸载项。
3. 首次启动后在「安装」页选择 **MSYS2**。

## 使用 GUI

- 容器：打开终端、浏览文件、检查、修复和删除。
- 工具箱：镜像切换、常用命令、Xorg + XFCE + TigerVNC 桌面、sudo 用户、修改 root 用户名、时区、清理和中文字体。
- VNC 桌面：连接 `127.0.0.1:5901`。

`clawroot.exe` 与 GUI 位于同一目录并共用引擎，可在 cmd 或 PowerShell 中使用。

## 数据

Windows 的数据目录是 `%USERPROFILE%\.clawroot`；可用 `CLAWROOT_HOME` 覆盖。

## 故障排查

setup 和 GUI 未签名。Windows SmartScreen 弹出警告时选择「更多信息 → 仍要运行」，或使用 ZIP 版。GUI 和 setup 已内嵌 Common Controls 6 manifest 与 ClawRoot 图标；如果窗口仍无法启动，请确认使用的是最新 1.0.0 构建。
