//go:build windows

package pty

import "os"

func environ() []string { return os.Environ() }
