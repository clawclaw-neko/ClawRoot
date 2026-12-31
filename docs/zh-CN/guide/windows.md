# Windows（MSYS2 + WSL）

ClawRoot 的 Windows 版是原生 Win32 GUI 加 setup 安装程序，支持两条运行路径：**MSYS2** 作为原生 POSIX 运行时，不需要 WSL，也不是 proot；**WSL** 用于导入 Debian、Ubuntu、Alpine、Arch、Fedora 等目录中的其他发行版。

## 环境要求

- Windows 10 2004 或更高版本，或 Windows 11。
- MSYS2 容器不需要 WSL。要运行其他发行版，请以管理员身份打开 PowerShell 安装 WSL 并重启：

```powershell
wsl --install
```

建议使用 WSL 2，它需要固件支持虚拟化。
## 安装

1. 从 [Releases](https://github.com/clawclaw-neko/ClawRoot/releases) 下载 `ClawRoot-1.0.0-<arch>-setup.exe`（amd64 / arm64 / 386）安装，或解压 `clawroot-1.0.0-windows-<arch>.zip` 后运行 `clawroot-gui.exe`。
2. 安装程序默认使用 `%LOCALAPPDATA%\Programs\ClawRoot`，会创建开始菜单快捷方式、把目录加入用户 PATH，并在「应用和功能」中注册卸载项。

## 选择发行版

- **MSYS2** 安装在 `%USERPROFILE%\.clawroot\containers`，通过自带的 `bash.exe` 原生运行。
- **Debian、Ubuntu、Alpine、Arch、Fedora 等其他目录中的发行版** 会下载 LXC 镜像，并用 `wsl --import` 导入为名为 `ClawRoot-<容器名>` 的 WSL 发行版。ClawRoot 在本地保存元数据，通过 `\\wsl$\<发行版>\` 访问 rootfs。

首次启动后在「安装」页选择发行版；下载源选择器控制镜像区域。WSL 导入过程会显示在安装日志和进度条中。

## 使用 GUI

- 容器：打开终端、浏览文件和删除容器；MSYS2 容器还支持完整性检查和修复。
- 工具箱：按包管理器执行常用命令、sudo 用户、修改 root 用户名、时区、清理、中文字体和桌面 VNC 安装。工具箱可识别 apt、apk、pacman、dnf、zypper 和 xbps。
- 终端：MSYS2 使用 `bash.exe`，WSL 容器通过 `wsl.exe` 启动。
- `clawroot.exe` 与 GUI 位于同一目录并共用引擎，可在 cmd 或 PowerShell 中使用。

## 数据

ClawRoot 的元数据位于 `%USERPROFILE%\.clawroot`，可用 `CLAWROOT_HOME` 覆盖；WSL 发行版的磁盘保存在 `%USERPROFILE%\.clawroot\wsl\<发行版>`。

在 ClawRoot 中删除 WSL 容器会终止并注销对应的 WSL 发行版，并删除该目录。也可以手动检查和清理：

```powershell
wsl --list --verbose
wsl --unregister ClawRoot-<容器名>
```

## 限制

- WSL 容器暂不支持完整性检查、修复和备份。
- 安装非 MSYS2 发行版前必须先安装并启用 WSL。如果 `wsl --import` 失败，请以管理员身份运行 `wsl --install`、启用虚拟化后重启。
- setup 和 GUI 未签名。Windows SmartScreen 弹出警告时选择「更多信息 → 仍要运行」，或使用 ZIP 版。
- 如果某个非 MSYS2 发行版镜像与 WSL 不兼容，安装日志会显示导入错误；可以尝试其他版本或发行版。
