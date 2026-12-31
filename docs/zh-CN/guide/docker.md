# Docker 环境

ClawRoot 在 Android 应用、Linux 网页界面和 Windows GUI 中都提供了 Docker 板块。Android 应用通过 Podroid/QEMU 虚拟机运行本地 Docker；Linux 与 Windows 使用 Docker Engine 或 Docker Desktop。

## Android 与 Termux

普通 proot 容器无法提供 Docker daemon 所需的内核 namespace 和 cgroup 权限，因此 ClawRoot 的 Android 应用使用本地 QEMU 虚拟机运行 Docker。VM 资源来自 Podroid v1.3.0 的 QEMU、内核、initramfs 和 Alpine rootfs（包含 Docker、Podman、LXC），不会打进 ClawRoot APK；首次使用时从 Podroid Release 下载（约 310 MB），并校验 SHA-256。

1. 打开 Android 应用的 Docker 页，点击“准备 VM 资源”。
2. 等待下载和解压完成，点击“启动 VM”。首次启动会初始化 2 GB 稀疏磁盘，可能需要几分钟。
3. VM 就绪后点击“打开 Docker 终端”，使用 `root` / `podroid` 登录，运行 `docker ps`。
4. 应用仍保留远程 Docker 指引，用于连接 Linux 或 Windows 主机上的 Docker。

```bash
# 在 Android VM 终端里
docker ps
docker run --rm alpine echo "hello from the VM"
```

如果连接 Linux 或 Windows 主机上的远程 Docker：

```bash
# Debian / Ubuntu 容器：安装 CLI（daemon 不会在 proot 里运行）
apt-get update && apt-get install -y docker.io

# 临时 TCP 连接（只在可信局域网或 TLS 隧道中使用）
export DOCKER_HOST=tcp://192.168.1.20:2375
docker ps

# 更安全的 SSH 隧道
ssh -L 2375:localhost:2375 user@host
docker -H tcp://127.0.0.1:2375 ps
```

Podroid 是独立的 GPLv2 项目；VM 资源包含 QEMU、Linux 内核（GPLv2）以及各自带有许可证的 Alpine 软件包。ClawRoot 的 VM 启动器为独立实现。

```bash
clawroot docker status
clawroot docker guide
```

## Linux

Linux 网页界面提供了 Docker 板块，命令行也提供相同能力：

```bash
clawroot docker status
sudo clawroot docker install
```

`docker install` 会通过发行版包管理器安装 Docker Engine 并启动 daemon。它需要 root 权限；请使用 `sudo` 运行，或让引擎具备免密 sudo。网页界面的按钮调用同一个安装函数，无法取得 root 时会显示错误。

Linux 安装辅助支持 apt、apk、pacman、dnf、zypper 和 xbps；部分发行版会使用 Docker 官方安装脚本。

## Windows

MSYS2 是 Windows 上的 POSIX 环境，不能运行 Linux Docker。请使用 Windows GUI 的 Docker 页或命令行：

```powershell
# 向已有 WSL 容器安装 Docker Engine
clawroot.exe docker wsl debian

# 新建 Ubuntu WSL 环境并安装 Docker Engine
clawroot.exe docker env docker

# 下载并启动 Docker Desktop 安装器
clawroot.exe docker desktop
```

Windows GUI 的 Docker 页同时提供两个入口：新建 Ubuntu WSL Docker 环境，以及 Docker Desktop。WSL 内的 Docker Engine 需要本机已安装 WSL；Docker Desktop 会下载官方安装器（约 620 MB），需要管理员权限，通常还需要重启。

ClawRoot 创建的 WSL 容器默认不启用 systemd。安装辅助会自行启动 `dockerd` 并添加 shell 启动钩子；如果之后 daemon 不可用，请重新打开 WSL 容器终端，或安装 Docker Desktop 以获得宿主机的持久集成。

## 安全说明

- 不要把 Docker 的未加密 TCP 端口 `2375` 暴露到公网；请使用 SSH 隧道或 TLS。
- Docker daemon 的访问权限等同于宿主机的 root 权限。
- Docker Desktop 受 Docker 自身的许可条款约束。
- WSL 中安装的 Docker Engine 与 Docker Desktop 相互独立；需要在对应 WSL 容器终端中使用 `docker`。
