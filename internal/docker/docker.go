// Package docker contains the platform-specific Docker environment helpers.
//
// Android/Termux can only provide a client-side guide; Linux can install Docker
// Engine on the host; Windows can install it inside a WSL container or launch
// Docker Desktop.
package docker

import (
	"context"
	"errors"
	"os/exec"
	"strings"
	"sync"
	"time"
)

// ErrUnsupported is returned when an installation is not possible on the
// current platform.
var ErrUnsupported = errors.New("Docker 环境安装不支持当前平台")

// LogFunc receives one line at a time from an installer.
type LogFunc func(string, ...any)

// Status describes the Docker environment on the current platform.
type Status struct {
	Platform   string   `json:"platform"`
	Supported  bool     `json:"supported"`
	Installed  bool     `json:"installed"`
	Running    bool     `json:"running"`
	Version    string   `json:"version,omitempty"`
	Message    string   `json:"message,omitempty"`
	Guide      []string `json:"guide,omitempty"`
	NeedsRoot  bool     `json:"needs_root,omitempty"`
	CanInstall bool     `json:"can_install"`
}

func guide() []string {
	return []string{
		"普通 Android / Termux 的 proot 环境无法运行 Docker 引擎；Docker 需要内核级的 namespace 和 cgroup 权限。",
		"推荐方案：在一台 Linux 或 Windows 主机上安装 Docker Engine / Docker Desktop，再让 ClawRoot 里的 Linux 容器作为 Docker 客户端连接过去。",
		"在主机上启用 Docker 的 TCP 访问或使用 SSH 隧道；不要把 2375 端口直接暴露到公网。",
		"在 Debian / Ubuntu 容器里可以用 apt-get update && apt-get install -y docker.io 安装 Docker CLI；其他发行版使用对应的 docker-cli 包。",
		"临时连接示例：export DOCKER_HOST=tcp://<主机IP>:2375，然后运行 docker ps。",
		"更安全的 SSH 隧道示例：ssh -L 2375:localhost:2375 user@主机，然后在容器内运行 docker -H tcp://127.0.0.1:2375 ps。",
	}
}

func probeDocker() (installed, running bool, version string) {
	if _, err := exec.LookPath("docker"); err != nil {
		return false, false, ""
	}
	installed = true
	ctx, cancel := context.WithTimeout(context.Background(), 6*time.Second)
	defer cancel()
	out, err := exec.CommandContext(ctx, "docker", "version", "--format", "{{.Client.Version}}|{{.Server.Version}}").Output()
	if err == nil {
		parts := strings.SplitN(strings.TrimSpace(string(out)), "|", 2)
		client := strings.TrimSpace(parts[0])
		server := ""
		if len(parts) > 1 {
			server = strings.TrimSpace(parts[1])
		}
		version = server
		if version == "" {
			version = client
		}
		return installed, server != "", version
	}
	ctx2, cancel2 := context.WithTimeout(context.Background(), 4*time.Second)
	defer cancel2()
	out, err = exec.CommandContext(ctx2, "docker", "--version").Output()
	if err == nil {
		version = strings.TrimSpace(string(out))
		version = strings.TrimPrefix(version, "Docker version ")
	}
	return installed, false, version
}

// installDockerScript installs Docker Engine using the distribution's package
// manager and then starts (or verifies) the daemon. It is executed as root.
func installDockerScript() string {
	return `set -e
if [ "$(id -u)" != "0" ]; then
  echo "需要 root 权限"
  exit 2
fi
if command -v docker >/dev/null 2>&1 && command -v dockerd >/dev/null 2>&1; then
  echo "Docker 已安装，检查 daemon..."
else
  if command -v apt-get >/dev/null 2>&1; then
    apt-get update -qq
    DEBIAN_FRONTEND=noninteractive apt-get install -y ca-certificates curl docker.io
  elif command -v apk >/dev/null 2>&1; then
    apk add --no-cache ca-certificates curl docker
  elif command -v pacman >/dev/null 2>&1; then
    pacman -Sy --noconfirm --needed docker
  elif command -v dnf >/dev/null 2>&1; then
    dnf install -y ca-certificates curl
    curl -fsSL https://get.docker.com -o /tmp/clawroot-get-docker.sh
    sh /tmp/clawroot-get-docker.sh
    rm -f /tmp/clawroot-get-docker.sh
  elif command -v zypper >/dev/null 2>&1; then
    zypper --non-interactive install -y ca-certificates curl docker
  elif command -v xbps-install >/dev/null 2>&1; then
    xbps-install -Sy ca-certificates curl docker
  else
    echo "未识别的包管理器，无法自动安装 Docker"
    exit 1
  fi
fi
if [ -d /run/systemd/system ] && command -v systemctl >/dev/null 2>&1; then
  systemctl enable --now docker || true
else
  if command -v service >/dev/null 2>&1; then service docker start || true; fi
fi
if ! docker info >/dev/null 2>&1; then
  if command -v dockerd >/dev/null 2>&1; then
    nohup dockerd >/var/log/clawroot-dockerd.log 2>&1 &
    i=0
    while [ "$i" -lt 30 ]; do
      docker info >/dev/null 2>&1 && break
      i=$((i + 1))
      sleep 1
    done
  fi
fi
if [ ! -d /run/systemd/system ]; then
  mkdir -p /etc/profile.d
  cat > /etc/profile.d/clawroot-docker.sh <<'CLAWROOT'
if command -v dockerd >/dev/null 2>&1 && ! docker info >/dev/null 2>&1; then
  (nohup dockerd >/var/log/clawroot-dockerd.log 2>&1 &) >/dev/null 2>&1
fi
CLAWROOT
  chmod 644 /etc/profile.d/clawroot-docker.sh
  for f in /root/.bashrc /root/.bash_profile /root/.profile; do
    if [ -f "$f" ] && grep -q 'clawroot-docker.sh' "$f" 2>/dev/null; then continue; fi
    printf '\n[ -f /etc/profile.d/clawroot-docker.sh ] && . /etc/profile.d/clawroot-docker.sh\n' >> "$f"
  done
fi
if command -v docker >/dev/null 2>&1; then docker --version || true; fi
if docker info >/dev/null 2>&1; then
  echo "Docker 引擎已安装并运行"
else
  echo "Docker 已安装，但 daemon 未运行"
  if [ -f /var/log/clawroot-dockerd.log ]; then tail -n 30 /var/log/clawroot-dockerd.log; fi
  exit 1
fi
`
}

// lineWriter forwards command output to a LogFunc one line at a time.
type lineWriter struct {
	mu   sync.Mutex
	buf  string
	logf LogFunc
}

func newLineWriter(logf LogFunc) *lineWriter {
	if logf == nil {
		logf = func(string, ...any) {}
	}
	return &lineWriter{logf: logf}
}

func (w *lineWriter) Write(p []byte) (int, error) {
	w.mu.Lock()
	defer w.mu.Unlock()
	w.buf += string(p)
	for {
		i := strings.IndexByte(w.buf, '\n')
		if i < 0 {
			break
		}
		line := strings.TrimSpace(strings.TrimSuffix(w.buf[:i], "\r"))
		w.buf = w.buf[i+1:]
		if line != "" {
			w.logf("%s", line)
		}
	}
	return len(p), nil
}

func (w *lineWriter) flush() {
	w.mu.Lock()
	defer w.mu.Unlock()
	if line := strings.TrimSpace(w.buf); line != "" {
		w.logf("%s", line)
	}
	w.buf = ""
}
