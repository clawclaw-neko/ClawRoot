# Docker 環境

ClawRoot 在 Android 應用、Linux 網頁介面與 Windows GUI 中都提供 Docker 板塊。Android 應用執行於一般 proot 環境，無法執行 Docker daemon；Linux 與 Windows 則可以安裝可用的 Docker Engine 或 Docker Desktop。

## Android 與 Termux

Android 應用使用 proot，無法提供 Docker daemon 所需的核心 namespace 與 cgroup 權限。應用中的 Docker 頁會明確說明這一點，並提供 Docker CLI / 遠端主機指引，而不會假裝在本機安裝 daemon。

1. 在一台 Linux 或 Windows 主機上安裝 Docker Engine 或 Docker Desktop。
2. 開啟遠端 Docker 存取或使用 SSH 隧道；不要將 `2375` 連接埠直接暴露到公網。
3. 在 ClawRoot 的 Linux 容器中安裝 Docker CLI，並讓它連線到該主機。
4. 使用 `docker ps` 驗證。

```bash
# Debian / Ubuntu 容器：安裝 CLI（daemon 不會在 proot 中執行）
apt-get update && apt-get install -y docker.io

# 暫時的 TCP 連線（僅限可信區域網路或 TLS 隧道）
export DOCKER_HOST=tcp://192.168.1.20:2375
docker ps
```

```bash
# 更安全的 SSH 隧道
ssh -L 2375:localhost:2375 user@host
docker -H tcp://127.0.0.1:2375 ps
```

如果要在手機上本機執行 Docker，Android 應用的 Docker 頁也提供 [Podroid](https://github.com/ExTV/Podroid) 入口。Podroid 是一個獨立的 GPLv2 應用，使用 QEMU/UML 執行 Alpine 虛擬機，並預裝 Docker、Podman 與 LXC。ClawRoot 不內建 Podroid 或其虛擬機映像。

```bash
clawroot docker status
clawroot docker guide
```

## Linux

Linux 網頁介面提供 Docker 板塊，命令列也提供相同能力：

```bash
clawroot docker status
sudo clawroot docker install
```

`docker install` 會透過發行版套件管理員安裝 Docker Engine 並啟動 daemon。它需要 root 權限；請使用 `sudo` 執行，或讓引擎具備免密 sudo。網頁介面的按鈕會呼叫同一個安裝函式，無法取得 root 時會顯示錯誤。

Linux 安裝輔助支援 apt、apk、pacman、dnf、zypper 與 xbps；部分發行版會使用 Docker 官方安裝腳本。

## Windows

MSYS2 是 Windows 上的 POSIX 環境，不能執行 Linux Docker。請使用 Windows GUI 的 Docker 頁或命令列：

```powershell
# 向既有 WSL 容器安裝 Docker Engine
clawroot.exe docker wsl debian

# 建立 Ubuntu WSL 環境並安裝 Docker Engine
clawroot.exe docker env docker

# 下載並啟動 Docker Desktop 安裝程式
clawroot.exe docker desktop
```

Windows GUI 的 Docker 頁同時提供兩個入口：建立 Ubuntu WSL Docker 環境，以及 Docker Desktop。WSL 內的 Docker Engine 需要本機已安裝 WSL；Docker Desktop 會下載官方安裝程式（約 620 MB），需要管理員權限，通常還需要重新開機。

ClawRoot 建立的 WSL 容器預設不啟用 systemd。安裝輔助會自行啟動 `dockerd` 並加入 shell 啟動鉤子；如果之後 daemon 不可用，請重新開啟 WSL 容器終端，或安裝 Docker Desktop 以取得主機的持久整合。

## 安全說明

- 不要將 Docker 的未加密 TCP 連接埠 `2375` 暴露到公網；請使用 SSH 隧道或 TLS。
- Docker daemon 的存取權限等同於主機的 root 權限。
- Docker Desktop 受 Docker 自身的授權條款約束。
- WSL 中安裝的 Docker Engine 與 Docker Desktop 相互獨立；需要在對應 WSL 容器終端中使用 `docker`。
