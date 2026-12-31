# Docker environment

ClawRoot provides a Docker section in the Android app, the Linux web UI and the Windows GUI. The Android app uses a Podroid/QEMU VM for local Docker; Linux and Windows use Docker Engine or Docker Desktop.

## Android and Termux

Ordinary proot containers cannot provide the kernel namespace and cgroup permissions a Docker daemon needs. ClawRoot's Android app therefore runs Docker in a local QEMU VM. The VM resources are Podroid v1.3.0's QEMU, kernel, initramfs and Alpine rootfs (Docker, Podman and LXC included). They are not included in the ClawRoot APK; on first use the app downloads them (about 310 MB) from Podroid's release and verifies the SHA-256.

1. Open the Docker tab in the Android app and tap **准备 VM 资源**.
2. Wait for the download and extraction, then tap **启动 VM**. The first boot initializes a 2 GB sparse VM disk and can take a few minutes.
3. Once the VM is ready, tap **打开 Docker 终端**. Log in with `root` / `podroid` and run `docker ps`.
4. The app still keeps the remote-Docker guide for connecting to Docker on a Linux or Windows host.

```bash
# Inside the Android VM console
docker ps
docker run --rm alpine echo "hello from the VM"
```

For remote Docker on a Linux or Windows host:

```bash
# Debian / Ubuntu container: install the CLI (the daemon will not run inside proot)
apt-get update && apt-get install -y docker.io

# Temporary TCP connection (use a trusted LAN or a TLS tunnel)
export DOCKER_HOST=tcp://192.168.1.20:2375
docker ps

# Safer SSH tunnel
ssh -L 2375:localhost:2375 user@host
docker -H tcp://127.0.0.1:2375 ps
```

Podroid is a separate GPLv2 project; its VM resources include QEMU and the Linux kernel (GPLv2) and Alpine packages with their own licenses. ClawRoot's VM launcher is implemented independently.

```bash
clawroot docker status
clawroot docker guide
```

## Linux

The Linux web UI has a Docker tab, and the CLI exposes the same operations:

```bash
clawroot docker status
sudo clawroot docker install
```

`docker install` installs Docker Engine through the distribution package manager and starts the daemon. It requires root; the CLI must be run with `sudo` or the engine must have passwordless sudo. The web UI button uses the same helper and reports an error when it cannot obtain root.

The Linux helper supports apt, apk, pacman, dnf, zypper and xbps; some distributions use Docker's official installation script for Docker Engine.

## Windows

MSYS2 is a Windows POSIX environment and cannot run Linux Docker. Use the Docker tab in the Windows GUI or the CLI:

```powershell
# Install Docker Engine into an existing WSL container
clawroot.exe docker wsl debian

# Create an Ubuntu WSL environment and install Docker Engine into it
clawroot.exe docker env docker

# Download and launch the Docker Desktop installer
clawroot.exe docker desktop
```

The Windows GUI Docker tab offers both entries: an Ubuntu WSL Docker environment and Docker Desktop. Docker Engine in WSL requires WSL; Docker Desktop downloads the official installer (about 620 MB), needs administrator permission and usually a reboot.

WSL containers created by ClawRoot do not enable systemd by default. The helper starts `dockerd` itself and adds a profile hook; if the daemon is not available later, open the WSL container terminal again or install Docker Desktop for a persistent host integration.

## Security

- Do not expose Docker's unencrypted TCP port `2375` to the public internet. Use SSH tunnels or TLS.
- Docker daemon access is equivalent to root access on the host.
- Docker Desktop is subject to Docker's own licence terms.
- Docker Engine installed in WSL is separate from Docker Desktop; use the WSL container terminal to run `docker` there.
