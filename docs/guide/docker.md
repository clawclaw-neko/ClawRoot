# Docker environment

ClawRoot provides a Docker section in the Android app, the Linux web UI and the Windows GUI. The Android app cannot run a Docker daemon in its normal proot environment, while Linux and Windows can install a real Docker Engine or Docker Desktop.

## Android and Termux

The Android app uses proot, which does not provide the kernel namespace and cgroup permissions required by a Docker daemon. The Docker tab in the app explains this and shows the remote-host guide instead of pretending to install a local daemon.

1. Install Docker Engine or Docker Desktop on a Linux or Windows host.
2. Enable remote Docker access or create an SSH tunnel. Never expose port `2375` directly to the public internet.
3. Install a Docker CLI inside a ClawRoot Linux container and point it at the host.
4. Verify with `docker ps`.

```bash
# Debian / Ubuntu container: install the CLI (the daemon will not run inside proot)
apt-get update && apt-get install -y docker.io

# Temporary TCP connection (use a trusted LAN or a TLS tunnel)
export DOCKER_HOST=tcp://192.168.1.20:2375
docker ps
```

```bash
# Safer SSH tunnel
ssh -L 2375:localhost:2375 user@host
docker -H tcp://127.0.0.1:2375 ps
```

For local Docker on the phone, the Android app's Docker tab also links to [Podroid](https://github.com/ExTV/Podroid). Podroid is a separate GPLv2 app that runs a QEMU/UML Alpine VM with Docker, Podman and LXC preinstalled. ClawRoot does not bundle Podroid or its VM image.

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
