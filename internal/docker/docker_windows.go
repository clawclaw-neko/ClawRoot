//go:build windows

package docker

import (
	"fmt"
	"path/filepath"
	"runtime"
	"syscall"
	"time"

	"golang.org/x/sys/windows"

	"clawroot/internal/container"
	"clawroot/internal/download"
	"clawroot/internal/util"
)

// Detect reports Docker CLI/daemon availability on Windows. Docker Engine is
// installed inside WSL containers or via Docker Desktop from this section.
func Detect() Status {
	installed, running, version := probeDocker()
	s := Status{
		Platform:   "windows",
		Supported:  true,
		Installed:  installed,
		Running:    running,
		Version:    version,
		Guide:      guide(),
		CanInstall: true,
	}
	switch {
	case !installed:
		s.Message = "未检测到 Docker CLI；可安装 WSL Docker Engine 或 Docker Desktop"
	case !running:
		s.Message = "Docker CLI 已安装，但 daemon 未运行"
	}
	return s
}

// InstallHost is not used on Windows; use InstallWSL, InstallWSLEnv or
// InstallDesktop instead.
func InstallHost(LogFunc) error {
	return fmt.Errorf("Windows 请使用 clawroot docker env / wsl / desktop，或 Windows GUI 的 Docker 页")
}

func runWSLScript(c *container.Container, script string, logf LogFunc) error {
	cmd, err := c.Command(container.RunOptions{Command: []string{"/bin/sh", "-c", script}})
	if err != nil {
		return err
	}
	cmd.SysProcAttr = &syscall.SysProcAttr{HideWindow: true}
	lw := newLineWriter(logf)
	cmd.Stdout = lw
	cmd.Stderr = lw
	err = cmd.Run()
	lw.flush()
	return err
}

// InstallWSL installs Docker Engine inside an existing WSL container.
func InstallWSL(containerName string, logf LogFunc) error {
	if logf == nil {
		logf = func(string, ...any) {}
	}
	c, err := container.Load(containerName)
	if err != nil {
		return err
	}
	if !c.IsWSL() {
		return fmt.Errorf("容器 %s 不是 WSL 容器；Docker Engine 只能安装在 WSL 发行版里", containerName)
	}
	logf("在 WSL 容器 %s 中安装 Docker Engine...", containerName)
	return runWSLScript(c, installDockerScript(), logf)
}

// InstallWSLEnv creates an Ubuntu WSL container (or reuses an existing WSL
// one) and installs Docker Engine inside it.
func InstallWSLEnv(name string, logf LogFunc) error {
	if logf == nil {
		logf = func(string, ...any) {}
	}
	if name == "" {
		name = "docker"
	}
	if err := container.ValidName(name); err != nil {
		return err
	}
	if c, err := container.Load(name); err == nil {
		if !c.IsWSL() {
			return fmt.Errorf("容器 %s 已存在但不是 WSL 容器", name)
		}
		logf("WSL 容器 %s 已存在，直接安装 Docker Engine", name)
		return InstallWSL(name, logf)
	}
	logf("创建 Ubuntu WSL 环境 %s ...", name)
	if _, err := container.Install(container.InstallOptions{
		Name:   name,
		Distro: "ubuntu",
		Log:    logf,
	}); err != nil {
		return err
	}
	return InstallWSL(name, logf)
}

// InstallDesktop downloads the official Docker Desktop installer and launches
// it elevated. The Docker Desktop installer itself handles the actual setup.
func InstallDesktop(logf LogFunc) error {
	if logf == nil {
		logf = func(string, ...any) {}
	}
	var arch string
	switch runtime.GOARCH {
	case "amd64":
		arch = "amd64"
	case "arm64":
		arch = "arm64"
	default:
		return fmt.Errorf("Docker Desktop 不支持当前 Windows 架构: %s", runtime.GOARCH)
	}
	url := "https://desktop.docker.com/win/main/" + arch + "/Docker%20Desktop%20Installer.exe"
	dir := filepath.Join(util.HomeDir(), "docker")
	if err := util.EnsureDir(dir); err != nil {
		return err
	}
	dest := filepath.Join(dir, "DockerDesktopInstaller.exe")
	logf("下载 Docker Desktop 安装器（约 620 MB，可能需要一些时间）...")
	last := int64(-1)
	_, err := download.Download(download.Task{
		URL:     url,
		Dest:    dest,
		Timeout: 45 * time.Minute,
		Retries: 3,
		Progress: func(done, total int64) {
			if total <= 0 {
				return
			}
			pct := done * 100 / total
			if last < 0 || pct/5 != last/5 {
				last = pct
				logf("Docker Desktop 安装器下载 %d%%", pct)
			}
		},
	})
	if err != nil {
		return err
	}
	logf("下载完成，正在启动 Docker Desktop 安装程序（会请求管理员权限）...")
	if err := windows.ShellExecute(0, windows.StringToUTF16Ptr("runas"), windows.StringToUTF16Ptr(dest), nil, nil, windows.SW_SHOWNORMAL); err != nil {
		return fmt.Errorf("启动 Docker Desktop 安装程序失败: %w", err)
	}
	logf("Docker Desktop 安装程序已启动，请按窗口提示完成安装；安装后通常需要重启或注销。")
	return nil
}
