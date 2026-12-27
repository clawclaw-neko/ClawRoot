//go:build !windows

package container

import (
	"os"
	"os/exec"
	"path/filepath"
	"strings"

	"clawroot/internal/catalog"
	"clawroot/internal/proot"
	"clawroot/internal/util"
)

func (c *Container) ShmDir() string {
	dir := filepath.Join(util.HomeDir(), "shm", c.Name)
	util.EnsureDir(dir)
	return dir
}

func (c *Container) BindList(extra []string) []string {
	binds := []string{"/dev", "/proc", "/sys"}
	tmp := os.Getenv("PREFIX")
	if tmp == "" {
		tmp = "/data/data/com.termux/files/usr"
	}
	if util.IsDir(tmp + "/tmp") {
		binds = append(binds, tmp+"/tmp:/tmp")
	} else if dir := proot.TempDir(); dir != "" {
		binds = append(binds, dir+":/tmp")
	}
	binds = append(binds, c.ShmDir()+":/dev/shm")
	if c.Cfg.ExposeSdcard {
		for _, p := range []string{"/sdcard", "/storage/emulated/0"} {
			if util.IsDir(p) {
				binds = append(binds, p)
				break
			}
		}
	}
	for _, b := range c.Cfg.Binds {
		binds = append(binds, b)
	}
	return append(binds, extra...)
}

func (c *Container) GuestEnv(extra []string) []string {
	lang := c.Cfg.Locale
	if lang == "" {
		lang = "C.UTF-8"
	}
	shell := c.Cfg.DefaultShell
	env := []string{
		"HOME=/root",
		"USER=root",
		"LOGNAME=root",
		"SHELL=" + shell,
		"TERM=xterm-256color",
		"LANG=" + lang,
		"LC_ALL=" + lang,
		"PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin",
		"CLAWROOT_CONTAINER=" + c.Name,
		"CLAWROOT_HOME=" + util.HomeDir(),
		"PS1=root@localhost:\\w\\$ ",
	}
	env = append(env, c.Cfg.Env...)
	return append(env, extra...)
}

func (c *Container) ProotSpec(opt RunOptions) (proot.Spec, string, error) {
	cat, err := catalog.Load()
	if err != nil {
		return proot.Spec{}, "", err
	}
	bin, err := proot.Locate(c.Cfg)
	if err != nil {
		return proot.Spec{}, "", err
	}
	shell := c.Shell(cat)
	workdir := opt.WorkDir
	if workdir == "" {
		workdir = "/root"
	}
	base := append([]string{}, opt.Command...)
	if len(base) == 0 {
		base = []string{shell, "-l"}
	} else if len(base) == 1 && strings.ContainsAny(base[0], " |&;<>()$`\\\"'") {
		base = []string{shell, "-c", base[0]}
	}
	if opt.User != "" && opt.User != "root" {
		if len(opt.Command) == 0 {
			base = []string{"/bin/su", "-l", opt.User}
		} else {
			base = []string{"/bin/su", "-l", opt.User, "-c", strings.Join(opt.Command, " ")}
		}
	}
	checkList := []string{shell}
	if len(base) > 0 {
		checkList = append(checkList, base[0])
	}
	if err := c.EnsureRunReady(checkList...); err != nil {
		return proot.Spec{}, "", err
	}
	guestEnv := c.GuestEnv(opt.Env)
	command := base
	if util.Exists(filepath.Join(c.Rootfs, "usr/bin/env")) {
		command = append([]string{"/usr/bin/env", "-i"}, guestEnv...)
		command = append(command, base...)
	}
	noSeccomp := c.Cfg.NoSeccomp
	if opt.NoSeccomp {
		noSeccomp = true
	}
	spec := proot.Spec{
		Rootfs:       c.Rootfs,
		Binds:        c.BindList(opt.Binds),
		WorkDir:      workdir,
		Command:      command,
		Env:          guestEnv,
		Link2Symlink: true,
		FakeRoot:     true,
		NoSeccomp:    noSeccomp,
		KillOnExit:   opt.KillOnExit,
	}
	return spec, bin, nil
}

func (c *Container) Command(opt RunOptions) (*exec.Cmd, error) {
	spec, bin, err := c.ProotSpec(opt)
	if err != nil {
		return nil, err
	}
	cmd := exec.Command(bin, proot.Args(spec)...)
	cmd.Env = proot.CleanEnv([]string{}, spec.NoSeccomp)
	cmd.Dir = os.Getenv("HOME")
	return cmd, nil
}

func (c *Container) Login(opt RunOptions) error {
	spec, bin, err := c.ProotSpec(opt)
	if err != nil {
		return err
	}
	env := proot.CleanEnv([]string{}, spec.NoSeccomp)
	return proot.SysExec(bin, spec, env)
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
	spec, bin, err := c.ProotSpec(opt)
	if err != nil {
		return err
	}
	env := proot.CleanEnv([]string{}, spec.NoSeccomp)
	return proot.Run(bin, spec, env)
}
