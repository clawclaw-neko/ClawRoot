package container

import (
	"fmt"
	"path/filepath"
	"strings"

	"clawroot/internal/catalog"
	"clawroot/internal/util"
)

type RunOptions struct {
	User       string
	WorkDir    string
	Binds      []string
	Command    []string
	Env        []string
	Login      bool
	KillOnExit bool
	NoSeccomp  bool
}

func (c *Container) Shell(cat *catalog.Catalog) string {
	shell := c.Cfg.DefaultShell
	if d, err := cat.Distro(c.Meta.Distro); err == nil && d.Shell != "" {
		shell = d.Shell
	}
	candidates := []string{shell, shell + ".exe"}
	for _, cand := range candidates {
		if util.Exists(filepath.Join(c.Rootfs, strings.TrimPrefix(cand, "/"))) {
			return shell
		}
	}
	for _, cand := range []string{"/bin/bash", "/usr/bin/bash", "/bin/sh", "/usr/bin/env"} {
		if util.Exists(filepath.Join(c.Rootfs, strings.TrimPrefix(cand, "/"))) ||
			util.Exists(filepath.Join(c.Rootfs, strings.TrimPrefix(cand, "/")+".exe")) {
			return cand
		}
	}
	return shell
}

func (c *Container) Summary() string {
	return fmt.Sprintf("%s (%s %s %s)", c.Name, c.Meta.Title, c.Meta.Release, c.Meta.Arch)
}
