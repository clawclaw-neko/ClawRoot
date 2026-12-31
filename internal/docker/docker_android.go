//go:build android

package docker

// Detect reports that Docker Engine cannot run inside the normal proot-based
// Android app, and returns the remote Docker guide.
func Detect() Status {
	g := guide()
	g = append(g, "如果要在手机上本地运行 Docker，可参考 Podroid：这是一个独立的 QEMU/UML Alpine 虚拟机应用，预装 Docker、Podman 和 LXC（GPLv2）。https://github.com/ExTV/Podroid")
	return Status{
		Platform:  "android",
		Supported: false,
		Message:   "普通 Android / Termux 应用无法运行 Docker 引擎",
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
