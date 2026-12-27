//go:build windows

package container

import (
	"errors"
	"fmt"
	"os"
	"os/exec"
	"path/filepath"
	"strings"

	"clawroot/internal/util"
)

// GuestEnv returns the environment handed to the MSYS2 shell.
func (c *Container) GuestEnv(extra []string) []string {
	lang := c.Cfg.Locale
	if lang == "" {
		lang = "C.UTF-8"
	}
	env := []string{
		"HOME=/root",
		"USER=root",
		"LOGNAME=root",
		"SHELL=/usr/bin/bash",
		"TERM=xterm-256color",
		"LANG=" + lang,
		"LC_ALL=" + lang,
		"MSYSTEM=MSYS",
		"MSYS2_PATH_TYPE=inherit",
		"CLAWROOT_CONTAINER=" + c.Name,
		"CLAWROOT_HOME=" + util.HomeDir(),
	}
	env = append(env, c.Cfg.Env...)
	return append(env, extra...)
}

func (c *Container) bashPath() string {
	return filepath.Join(c.Rootfs, "usr", "bin", "bash.exe")
}

func (c *Container) checkRuntime() error {
	bash := c.bashPath()
	if !util.Exists(bash) {
		return fmt.Errorf("container %s is missing usr/bin/bash.exe; reinstall the MSYS2 environment", c.Name)
	}
	return nil
}

func (c *Container) Command(opt RunOptions) (*exec.Cmd, error) {
	if err := c.checkRuntime(); err != nil {
		return nil, err
	}
	args := []string{"--login", "-i"}
	if len(opt.Command) > 0 {
		args = []string{"--login", "-c", shellCommand(opt.Command)}
	}
	cmd := exec.Command(c.bashPath(), args...)
	cmd.Env = mergeEnv(c.GuestEnv(opt.Env))
	cmd.Dir = c.Rootfs
	if opt.WorkDir != "" {
		wd := filepath.Join(c.Rootfs, filepath.FromSlash(strings.TrimPrefix(opt.WorkDir, "/")))
		if util.IsDir(wd) {
			cmd.Dir = wd
		}
	}
	return cmd, nil
}

func (c *Container) Login(opt RunOptions) error {
	cmd, err := c.Command(opt)
	if err != nil {
		return err
	}
	cmd.Stdin = os.Stdin
	cmd.Stdout = os.Stdout
	cmd.Stderr = os.Stderr
	return cmd.Run()
}

func (c *Container) Capture(script string) (string, error) {
	cmd, err := c.Command(RunOptions{Command: []string{"/bin/sh", "-c", script}})
	if err != nil {
		return "", err
	}
	out, cerr := cmd.CombinedOutput()
	return string(out), cerr
}

func (c *Container) Run(opt RunOptions) error {
	cmd, err := c.Command(opt)
	if err != nil {
		return err
	}
	cmd.Stdin = os.Stdin
	cmd.Stdout = os.Stdout
	cmd.Stderr = os.Stderr
	return cmd.Run()
}

// shellCommand turns argv into one bash script. A shell wrapper such as
// /bin/sh -c "..." is passed through so callers keep their quoting.
func shellCommand(argv []string) string {
	if len(argv) >= 3 && (argv[0] == "/bin/sh" || argv[0] == "/bin/bash" || argv[0] == "sh" || argv[0] == "bash") && argv[1] == "-c" {
		return argv[2]
	}
	parts := make([]string, 0, len(argv))
	for _, a := range argv {
		parts = append(parts, quoteArg(a))
	}
	return strings.Join(parts, " ")
}

func quoteArg(s string) string {
	if s == "" {
		return "''"
	}
	if isSafeArg(s) {
		return s
	}
	return "'" + strings.ReplaceAll(s, "'", `'\''`) + "'"
}

func isSafeArg(s string) bool {
	for _, r := range s {
		if (r >= 'a' && r <= 'z') || (r >= 'A' && r <= 'Z') || (r >= '0' && r <= '9') {
			continue
		}
		switch r {
		case '_', '-', '.', '/', ':', '=', '+', ',', '@', '%':
			continue
		}
		return false
	}
	return true
}

func mergeEnv(guest []string) []string {
	out := make([]string, 0, len(os.Environ())+len(guest))
	overrides := map[string]bool{}
	for _, kv := range guest {
		if i := strings.IndexByte(kv, '='); i > 0 {
			overrides[strings.ToUpper(kv[:i])] = true
		}
	}
	for _, kv := range os.Environ() {
		if i := strings.IndexByte(kv, '='); i > 0 {
			if overrides[strings.ToUpper(kv[:i])] {
				continue
			}
		}
		out = append(out, kv)
	}
	return append(out, guest...)
}

var errNotSupported = errors.New("not supported on this platform")
