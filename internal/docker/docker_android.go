//go:build android

package docker

// Detect reports that Docker Engine cannot run inside the normal proot-based
// Android app, and returns the remote Docker guide.
func Detect() Status {
	g := guide()
	g = append(g, "如果要在手机上本地运行 Docker，请在 Android 应用的 Docker 页准备并启动内置 Podroid/QEMU 虚拟机（首次下载约 310 MB，含 Docker、Podman 和 LXC）。")
	return Status{
		Platform:  "android",
		Supported: false,
		Message:   "Android 应用可在 Docker 页启动 Podroid/QEMU 本地 VM；CLI 使用远程 Docker 指引",
		Guide:     g,
	}
}

// InstallHost is unsupported on Android; use a remote Docker host instead.
func InstallHost(LogFunc) error { return ErrUnsupported }

// InstallWSL is only available on Windows.
func InstallWSL(string, LogFunc) error { return ErrUnsupported }

// InstallWSLEnv is only available on Windows.
func InstallWSLEnv(string, LogFunc) error { return ErrUnsupported }

// InstallDesktop is only available on Windows.
func InstallDesktop(LogFunc) error { return ErrUnsupported }
