package proot

import (
	"fmt"
	"os"
	"os/exec"
	"path/filepath"
	"strings"

	"clawroot/internal/config"
	"clawroot/internal/util"
)

type Spec struct {
	Rootfs       string
	Binds        []string
	WorkDir      string
	Command      []string
	Env          []string
	Link2Symlink bool
	FakeRoot     bool
	NoSeccomp    bool
	KillOnExit   bool
}

func Locate(cfg config.Config) (string, error) {
	if v := os.Getenv("CLAWROOT_PROOT"); v != "" {
		return v, nil
	}
	if cfg.ProotPath != "" {
		return cfg.ProotPath, nil
	}
	if exe, err := os.Executable(); err == nil {
		dir := filepath.Dir(exe)
		for _, cand := range []string{
			filepath.Join(dir, "proot"),
			filepath.Join(dir, "bin", "proot"),
			filepath.Join(dir, "..", "libexec", "clawroot", "proot"),
		} {
			if fi, serr := os.Stat(cand); serr == nil && !fi.IsDir() {
				return cand, nil
			}
		}
	}
	if p, err := exec.LookPath("proot"); err == nil {
		return p, nil
	}
	return "", fmt.Errorf("proot binary not found, install proot or set proot_path")
}

func Args(spec Spec) []string {
	args := []string{"-r", spec.Rootfs}
	if spec.Link2Symlink {
		args = append(args, "--link2symlink")
	}
	if spec.FakeRoot {
		args = append(args, "-0")
	}
	if spec.KillOnExit {
		args = append(args, "--kill-on-exit")
	}
	for _, b := range spec.Binds {
		args = append(args, "-b", b)
	}
	if spec.WorkDir != "" {
		args = append(args, "-w", spec.WorkDir)
	}
	args = append(args, spec.Command...)
	return args
}

var dropEnv = map[string]bool{
	"LD_PRELOAD": true, "ADB_LIBUSB": true, "ANDROID_DATA": true,
	"ANDROID_ROOT": true, "ANDROID_STORAGE": true, "EXTERNAL_STORAGE": true,
	"PROOT_TMP_DIR": true,
}

func TempDir() string {
	candidates := []string{
		filepath.Join(util.HomeDir(), "tmp"),
		filepath.Join(os.Getenv("TMPDIR")),
		os.TempDir(),
	}
	for _, dir := range candidates {
		if dir == "" || dir == "." {
			continue
		}
		if err := os.MkdirAll(dir, 0o700); err != nil {
			continue
		}
		probe, err := os.CreateTemp(dir, ".proot-")
		if err != nil {
			continue
		}
		name := probe.Name()
		probe.Close()
		os.Remove(name)
		return dir
	}
	return ""
}

func CleanEnv(extra []string, noSeccomp bool) []string {
	env := make([]string, 0, len(os.Environ())+len(extra)+2)
	for _, kv := range os.Environ() {
		key := kv
		if i := strings.IndexByte(kv, '='); i > 0 {
			key = kv[:i]
		}
		if dropEnv[key] {
			continue
		}
		env = append(env, kv)
	}
	if noSeccomp {
		env = append(env, "PROOT_NO_SECCOMP=1")
	}
	if dir := TempDir(); dir != "" {
		env = append(env, "PROOT_TMP_DIR="+dir)
	}
	env = append(env, extra...)
	return env
}

func GuestEnv(spec Spec) []string {
	return append([]string{"-i"}, spec.Env...)
}

func Run(bin string, spec Spec, env []string) error {
	args := Args(spec)
	cmd := exec.Command(bin, args...)
	cmd.Stdin = os.Stdin
	cmd.Stdout = os.Stdout
	cmd.Stderr = os.Stderr
	cmd.Env = env
	cmd.Dir = os.Getenv("HOME")
	return cmd.Run()
}

func SysExec(bin string, spec Spec, env []string) error {
	args := append([]string{bin}, Args(spec)...)
	return sysExec(bin, args, env)
}
