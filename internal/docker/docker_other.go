//go:build !linux && !android && !windows

package docker

// Detect reports Docker support on platforms where ClawRoot has no Docker
// installer integration.
func Detect() Status {
	return Status{
		Platform:  "other",
		Supported: false,
		Message:   "当前平台不支持 Docker 环境安装",
		Guide:     guide(),
	}
}

func InstallHost(LogFunc) error { return ErrUnsupported }
func InstallWSL(string, LogFunc) error {
	return ErrUnsupported
}
func InstallWSLEnv(string, LogFunc) error { return ErrUnsupported }
func InstallDesktop(LogFunc) error        { return ErrUnsupported }
