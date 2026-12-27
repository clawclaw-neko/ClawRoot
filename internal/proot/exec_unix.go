//go:build !windows

package proot

import (
	"os"
	"strings"
	"syscall"
)

func sysExec(bin string, args []string, env []string) error {
	if err := syscall.Exec(bin, args, env); err != nil {
		return err
	}
	return nil
}

func FindInPath(name string) (string, bool) {
	for _, dir := range strings.Split(os.Getenv("PATH"), ":") {
		p := dir + string(os.PathSeparator) + name
		if fi, err := os.Stat(p); err == nil && !fi.IsDir() {
			return p, true
		}
	}
	return "", false
}
