//go:build linux && !android

package docker

import (
	"fmt"
	"os"
	"os/exec"
)

// Detect reports Docker CLI/daemon availability on a Linux host.
func Detect() Status {
	installed, running, version := probeDocker()
	s := Status{
		Platform:   "linux",
		Supported:  true,
		Installed:  installed,
		Running:    running,
		Version:    version,
		Guide:      guide(),
		NeedsRoot:  os.Geteuid() != 0,
		CanInstall: true,
	}
	switch {
	case !installed:
		s.Message = "未安装 Docker Engine"
	case !running:
		s.Message = "Docker 已安装，但 daemon 未运行"
	}
	return s
}

// InstallHost installs Docker Engine on the Linux host. It runs directly as
// root or through passwordless sudo; otherwise it returns an instruction.
func InstallHost(logf LogFunc) error {
	cmd, err := rootCommand(installDockerScript())
	if err != nil {
		return err
	}
	return runLogged(cmd, logf)
}

func rootCommand(script string) (*exec.Cmd, error) {
	if os.Geteuid() == 0 {
		return exec.Command("/bin/sh", "-c", script), nil
	}
	sudo, err := exec.LookPath("sudo")
	if err != nil {
		return nil, fmt.Errorf("安装 Docker 需要 root 权限：请用 sudo 运行 clawroot docker install")
	}
	return exec.Command(sudo, "-n", "/bin/sh", "-c", script), nil
}

func runLogged(cmd *exec.Cmd, logf LogFunc) error {
	lw := newLineWriter(logf)
	cmd.Stdout = lw
	cmd.Stderr = lw
	err := cmd.Run()
	lw.flush()
	return err
}

// InstallWSL is only available on Windows.
func InstallWSL(string, LogFunc) error { return ErrUnsupported }

// InstallWSLEnv is only available on Windows.
func InstallWSLEnv(string, LogFunc) error { return ErrUnsupported }

// InstallDesktop is only available on Windows.
func InstallDesktop(LogFunc) error { return ErrUnsupported }
