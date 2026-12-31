//go:build !android

package vm

import (
	"errors"
	"runtime"
)

var errUnsupported = errors.New("Docker VM is only available in the Android app")

// Supported reports whether this build can run the Android VM.
func Supported() bool { return false }

// Current returns an unsupported status on non-Android platforms.
func Current() Status {
	return Status{
		Supported: false,
		Platform:  runtime.GOOS,
		Phase:     "unsupported",
		Message:   "Linux、Windows 使用 Docker Engine；Android 使用 QEMU/Podroid 虚拟机。",
	}
}

func Install() error { return errUnsupported }
func Start() error   { return errUnsupported }
func Stop() error    { return errUnsupported }

func TerminalReady() bool { return false }

func Bridge() (string, string, string, error) {
	return "", "", "", errUnsupported
}
