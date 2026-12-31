# Docker 環境

ClawRoot 在 Android 應用、Linux 網頁介面與 Windows GUI 中都提供 Docker 板塊。Android 應用透過 Podroid/QEMU 虛擬機執行本機 Docker；Linux 與 Windows 使用 Docker Engine 或 Docker Desktop。

## Android 與 Termux

一般 proot 容器無法提供 Docker daemon 所需的核心 namespace 與 cgroup 權限，因此 ClawRoot 的 Android 應用使用本機 QEMU 虛擬機執行 Docker。VM 資源來自 Podroid v1.3.0 的 QEMU、核心、initramfs 與 Alpine rootfs（包含 Docker、Podman、LXC），不會放進 ClawRoot APK；首次使用時從 Podroid Release 下載（約 310 MB），並驗證 SHA-256。

1. 開啟 Android 應用的 Docker 頁，點擊「準備 VM 資源」。
2. 等候下載與解壓完成，點擊「啟動 VM」。首次啟動會初始化 2 GB 稀疏磁碟，可能需要數分鐘。
3. VM 就緒後點擊「打開 Docker 終端」，使用 `root` / `podroid` 登入，執行 `docker ps`。
4. 應用仍保留遠端 Docker 指引，用於連線 Linux 或 Windows 主機上的 Docker。

```bash
# 在 Android VM 終端裡
docker ps
docker run --rm alpine echo "hello from the VM"
```

連線遠端 Docker 時：

```bash
# Debian / Ubuntu 容器：安裝 CLI（daemon 不會在 proot 裡執行）
apt-get update && apt-get install -y docker.io

# 暫時的 TCP 連線（僅限可信區域網路或 TLS 隧道）
export DOCKER_HOST=tcp://192.168.1.20:2375
docker ps

# 更安全的 SSH 隧道
ssh -L 2375:localhost:2375 user@host
docker -H tcp://127.0.0.1:2375 ps
```

Podroid 是獨立的 GPLv2 專案；VM 資源包含 QEMU、Linux 核心（GPLv2）與各自帶有授權條款的 Alpine 軟體包。ClawRoot 的 VM 啟動器為獨立實作。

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
