//go:build !windows

package wsl

import (
	"errors"
	"os/exec"
)

// ErrUnsupported is returned when a WSL operation is requested off Windows.
var ErrUnsupported = errors.New("WSL is only available on Windows")

func Available() bool                            { return false }
func List() ([]string, error)                    { return nil, ErrUnsupported }
func IsInstalled(string) bool                    { return false }
func Import(string, string, string) error        { return ErrUnsupported }
func Unregister(string) error                    { return ErrUnsupported }
func Terminate(string) error                     { return ErrUnsupported }
func Command(string, string, []string) *exec.Cmd { return nil }
func RunScript(string, string) (string, error)   { return "", ErrUnsupported }
