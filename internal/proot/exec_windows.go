//go:build windows

package proot

import (
	"os"
	"os/exec"
	"path/filepath"
	"strings"
)

func sysExec(bin string, args []string, env []string) error {
	cmd := exec.Command(bin, args...)
	cmd.Stdin = os.Stdin
	cmd.Stdout = os.Stdout
	cmd.Stderr = os.Stderr
	cmd.Env = env
	return cmd.Run()
}

func FindInPath(name string) (string, bool) {
	for _, dir := range strings.Split(os.Getenv("PATH"), ";") {
		p := filepath.Join(dir, name)
		if fi, err := os.Stat(p); err == nil && !fi.IsDir() {
			return p, true
		}
	}
	return "", false
}
