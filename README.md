# ClawRoot

**简体中文** | [English](README.en.md) | [日本語](README.ja.md)

[![Docs](https://img.shields.io/badge/docs-GitHub%20Pages-F0783D?style=flat-square&logo=github)](https://clawclaw-neko.github.io/ClawRoot/)
[![Platform](https://img.shields.io/badge/platform-Android%20%7C%20Termux%20%7C%20Windows-35D0BA?style=flat-square)](https://github.com/clawclaw-neko/ClawRoot)
[![Go](https://img.shields.io/badge/Go-1.26%2B-00ADD8?style=flat-square&logo=go&logoColor=white)](go.mod)
[![License](https://img.shields.io/badge/license-MIT-1f883d?style=flat-square)](LICENSE)

<img src="docs/public/icon.png" width="112" alt="ClawRoot icon">

在 Android / Termux 上运行完整 Linux 发行版的容器管理工具：内核由 Go 重写（安装、镜像、完整性、PTY 与共享盘），配套全新的原生 Android 应用；Windows 版提供 MSYS2 原生运行时与原生 GUI，并可通过 WSL 运行 Debian、Ubuntu、Alpine 等其他发行版。

> 打开应用就能得到一个可见于系统文件管理器的共享盘；默认提示符是 `root@localhost`。

## 特性

- **18 个发行版**：Alpine、Arch Linux、Debian、Ubuntu、Kali、Fedora、CentOS Stream、AlmaLinux、Rocky Linux、Oracle Linux、openEuler、openSUSE、Devuan、Void Linux、NixOS、OpenWrt、ALT、BusyBox。
- **共享盘**：首次启动自动创建 `Download/ClawRoot`，可在 Android 系统文件管理器里打开；`auto_drive` 默认开启，会同步全部容器。
- **国内镜像优先**：自动探测并按速度排序 tuna → nju → bfsu → iscas → huawei → tencent，海外回落到 `images.linuxcontainers.org`。
- **快速解压**：优先使用系统/内置的 `xz`，缺失时回退纯 Go 解码器。
- **软件源同步**：容器内 apt / apk / pacman / dnf / zypper / xbps / opkg / nix 源自动换成国内镜像。
- **完整性体系**：安装时生成文件清单，`check` 校验，`repair` 从缓存修复，`complete` 补全缺失文件。
- **生命周期管理**：备份、恢复、复制、重命名、重置、进程查看与清理。
- **原生终端**：WebSocket PTY + 自制终端模拟器，软键盘快捷键栏。
- **全新界面**：分层实色卡片、暖橙与青绿点缀、完整的浅色/深色/跟随系统主题，全部使用渐变、描边、层次与动效，不使用 blur / 毛玻璃。
- **后台保活**：设置页显示电池优化状态，并可直接请求忽略电池优化，避免引擎被系统杀掉。
- **工具箱**：新建 sudo 用户、修改 root 用户名、常用命令、镜像源、XFCE + VNC 桌面、时区、主机名、清理空间、中文环境、备份，全部保留。
- **Windows 桌面版**：原生 Win32 GUI 与 setup 安装程序；MSYS2 无需 WSL 即可运行，其他 Linux 发行版通过 WSL 安装。
- **Docker 环境**：Android 端内置 Podroid / QEMU 本地 Docker VM（首次使用下载约 310 MB，同时保留远程 Docker 指引）；Linux 端可安装宿主 Docker Engine；Windows 端支持 WSL Docker Engine 与 Docker Desktop 安装入口。
- **网络诊断**：`clawroot netcheck`、Android / Windows / 网页设置页可检查 DNS 与镜像站连通性，并显示具体错误。
- **快速启动**：Android 启动时直接进入主界面，不再显示全屏启动页。
- **内置图标**：全新的矢量自适应应用图标，爪痕 + 终端提示符，配暖橙渐变。

## 安卓应用

从 [Releases](https://github.com/clawclaw-neko/ClawRoot/releases) 下载 `ClawRoot-1.0.2-arm64.apk`（arm64）并安装。首次启动会释放内置运行时并准备共享盘。

### 权限说明

| 权限 | 用途 |
| --- | --- |
| 存储 / 所有文件访问 | 把容器镜像到 `Download/ClawRoot`，并让系统文件管理器可直接浏览 |
| 通知 | 前台引擎服务的常驻通知 |
| 忽略电池优化 | 避免系统清理后台，保持容器终端与引擎存活 |

Android 11+ 需要在 **设置 → 共享盘 → 授权** 中打开「所有文件访问权限」；Android 10 及以下只需普通存储权限。

### 共享盘与后台保活

- **设置 → 共享盘**：显示共享盘路径和挂载方式，可一键同步所有容器、打开文件管理器。
- **设置 → 后台保活**：显示电池优化状态；点击「去开启」会跳到系统授权。
- **设置 → 外观**：浅色 / 深色 / 跟随系统；也可以选一张背景图（不做模糊处理）。

## 安装（Termux）

```bash
pkg install proot xz
git clone https://github.com/clawclaw-neko/ClawRoot.git
cd ClawRoot
./install.sh
clawroot doctor
```

或者直接构建：

```bash
pkg install golang proot xz
./build.sh
./build/clawroot version
```

## Windows（MSYS2 + WSL）

Windows 版有两条运行路径：**MSYS2** 作为原生 POSIX 运行时（不需要 WSL，也不是 proot），以及 **WSL** 导入 Debian、Ubuntu、Alpine、Arch、Fedora 等其他发行版。使用非 MSYS2 发行版前，请先在管理员 PowerShell 中运行 `wsl --install` 并重启 Windows（Windows 10 2004+ / Windows 11，建议 WSL 2）。

1. 从 [Releases](https://github.com/clawclaw-neko/ClawRoot/releases) 下载 `ClawRoot-1.0.2-<arch>-setup.exe` 安装（支持 amd64 / arm64 / 386），或解压 `clawroot-1.0.2-windows-<arch>.zip` 后直接运行 `clawroot-gui.exe`。
2. 安装程序默认使用 `%LOCALAPPDATA%\Programs\ClawRoot`，会创建开始菜单快捷方式、加入用户 PATH，并在「应用和功能」中注册卸载项。
3. 首次启动后在「安装」页选择 **MSYS2** 可直接安装；选择 Debian、Ubuntu、Alpine、Arch、Fedora 等发行版时，ClawRoot 会下载 LXC 镜像并通过 `wsl --import` 导入为 WSL 发行版（`ClawRoot-<容器名>`）。
4. 「容器」页支持打开终端、浏览文件和删除；工具箱会自动识别 apt / apk / pacman / dnf / zypper / xbps，提供常用命令、sudo 用户、修改 root 用户名、时区、清理、字体和桌面 VNC 等操作。WSL 容器可通过 `\\wsl$\<发行版>\` 访问文件。
5. VNC 桌面启动后连接 `127.0.0.1:5901`；`clawroot.exe` 可直接在 cmd / PowerShell 中使用，与 GUI 共用同一个引擎。
6. 「Docker」页可以新建 Ubuntu Docker 环境、向已有 WSL 容器安装 Docker Engine，或下载并启动 Docker Desktop 安装器。

WSL 容器目前不支持完整性检查/修复和备份。未签名的 setup 可能被 SmartScreen 拦截，点击「更多信息 → 仍要运行」即可，或者直接使用 ZIP 版。GUI 和 setup 使用 Windows GUI 子系统，并内嵌 Common Controls 6 manifest 与 ClawRoot 图标。

## 快速开始

```bash
clawroot distros
clawroot install alpine
clawroot login alpine       # 首次进入后提示符为 root@localhost
```

国内网络建议显式指定：

```bash
clawroot config set region cn
clawroot config set providers tuna,nju
clawroot install debian --mirror tuna
```

## 常用命令

| 命令 | 说明 |
| --- | --- |
| `list` | 列出本地容器 |
| `distros` | 列出可安装发行版 |
| `install <distro>[:release]` | 安装容器 |
| `login <name>` | 进入容器 |
| `exec <name> <cmd>` | 在容器内执行命令 |
| `check <name> [--deep] [--pkg]` | 完整性检查 |
| `repair <name>` | 修复损坏文件 |
| `complete <name> [--download]` | 补全缺失文件 |
| `backup <name>` / `restore <file>` | 备份与恢复 |
| `copy <src> <dst>` | 主机与容器互拷 |
| `config list/set/unset` | 配置管理 |
| `mirror list/test/use` | 镜像源管理 |
| `drive <name> [--mode auto\|bind\|mirror]` | 镜像容器到共享盘 |
| `drive list` / `drive eject <name>` | 查看/移除共享盘镜像 |
| `startup <name> --edit` | 编辑容器启动文件 |
| `serve [--port N] [--token T]` | 启动本地 API 与网页界面 |
| `docker status` / `docker install` | 查看 Docker 环境 / 在 Linux 宿主机安装 |
| `docker env [name]` / `docker wsl <container>` | Windows WSL Docker 环境 |
| `docker desktop` | 下载并启动 Docker Desktop 安装器（Windows） |
| `netcheck [--json]` | DNS 与镜像站连通性诊断 |
| `doctor` | 环境自检 |

完整的多语言文档在 [文档站](https://clawclaw-neko.github.io/ClawRoot/)（English / 简体中文 / 繁體中文 / 日本語）；本地构建见 [docs/development/build.md](docs/development/build.md)；更新记录见 [CHANGELOG.md](CHANGELOG.md)。

## Android 构建

```bash
cd app
./gradlew :app:assembleRelease
```

产物：`app/app/build/outputs/apk/release/app-release.apk`。脚本 `./scripts/build-apk.sh` 会先重新生成内置引擎资源，再构建 APK。

### Release 签名

仓库**不包含**任何签名密钥或密码。`app/app/build.gradle.kts` 从环境变量或未纳入版本控制的 `app/keystore.properties` 读取签名信息：

```properties
storeFile=clawroot.jks
storePassword=...
keyAlias=clawroot
keyPassword=...
```

对应环境变量：`CLAWROOT_STORE_FILE`、`CLAWROOT_STORE_PASSWORD`、`CLAWROOT_KEY_ALIAS`、`CLAWROOT_KEY_PASSWORD`。没有配置时 `assembleRelease` 会回退到 debug 密钥（仍可安装，但请勿用于正式发布）。

## 构建与测试

```bash
# 引擎 / CLI
go build -trimpath -ldflags "-s -w" -o build/clawroot .
./build/clawroot version

# 静态检查
gofmt -l .
go vet ./...
go test ./...

# 文档
cd docs && npm install && npm run docs:build
```

## 数据目录

默认 `~/.clawroot`，可用 `CLAWROOT_HOME` 覆盖；Windows 下为 `%USERPROFILE%\.clawroot`。

```text
~/.clawroot
├── containers/<name>/      容器（rootfs、meta.json、manifest.json）
├── cache/                  已下载的镜像
├── locks/                  安装与操作锁
├── sessions/               终端会话记录
├── logs/                   日志
├── mounts/                 旧版导出元数据
└── config.json             配置
```

共享盘默认位于 `/storage/emulated/0/Download/ClawRoot`，可在配置里用 `drive_dir` 修改。

## 配置

```bash
clawroot config set region cn
clawroot config set providers tuna,huawei
clawroot config set integrity_check true
clawroot config set drive_mode auto
clawroot config set auto_drive true
```

常用键：`region`、`providers`、`integrity_check`、`integrity_deep`、`auto_repair`、`keep_cache`、`download_retries`、`download_timeout`、`expose_sdcard`、`default_shell`、`default_user`、`drive_dir`、`drive_mode`、`auto_drive`、`theme`、`app_port`、`app_token`。`mt` 命令作为 `drive` 的兼容别名保留。

## 本地 API

`serve` 只监听 `127.0.0.1`。除 `/api/ping` 外，所有 `/api/*` 路由都要求 `X-ClawRoot-Token` 请求头或 `?token=`，令牌使用常量时间比较。文件浏览接口会解析符号链接并拒绝逃出 rootfs 的路径，且只预览普通文件。共享盘接口为 `GET/POST /api/drive`。

## 常见问题

**为什么提示没有存储权限？**

Android 11+ 请在「设置 → 共享盘 → 授权」开启所有文件访问权限，然后回到应用点「同步全部」。

**为什么提示符不是 root@localhost？**

新安装的容器会自动写入该提示符；升级前创建的旧容器不会自动改写，可在工具箱里修改 root 用户名或重新创建容器。

**没有 root 能用吗？**

可以。PRoot 通过 `-0` 模拟 root，共享盘使用 mirror 模式，eject 时自动回写。

**为什么安装后旧应用还在？**

ClawRoot 使用新包名 `io.clawroot.app`，与旧版 TClaw 并存；卸载旧版即可。

## 仓库结构

```text
main.go              CLI 入口
internal/            Go 引擎（catalog、cli、container、download、extract、i18n、
                     manifest、mirror、proot、pty、server、util）
app/                 Android 应用（Java + 原生终端，包名 io.clawroot.app）
docs/                VitePress 多语言文档站（English / 简体中文 / 繁體中文 / 日本語）
scripts/             构建与冒烟测试脚本
```

## 贡献

欢迎 issue 与 PR。提交前请确认：

```bash
gofmt -l .        # 应无输出
go vet ./...
go build ./...
```

## 许可证

MIT，见 [LICENSE](LICENSE)。内置的 `proot` 来自 Termux，遵循 GPL-2.0；`libtalloc` 为 LGPL-3.0；其余第三方组件见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
