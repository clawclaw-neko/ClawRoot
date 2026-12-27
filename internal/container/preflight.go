package container

import (
	"debug/elf"
	"errors"
	"fmt"
	"os"
	"path/filepath"
	"strings"

	"clawroot/internal/catalog"
	"clawroot/internal/i18n"
)

func resolveGuest(rootfs, guest string) (string, error) {
	current := guest
	for i := 0; i < 12; i++ {
		host := filepath.Join(rootfs, strings.TrimPrefix(current, "/"))
		info, err := os.Lstat(host)
		if err != nil {
			return "", fmt.Errorf("%s: %w", current, err)
		}
		if info.Mode()&os.ModeSymlink == 0 {
			return host, nil
		}
		target, err := os.Readlink(host)
		if err != nil {
			return "", err
		}
		if strings.HasPrefix(target, "/") {
			current = target
		} else {
			current = filepath.Join(filepath.Dir(current), target)
		}
	}
	return "", fmt.Errorf("%s: symlink loop", guest)
}

func ensureSearchable(rootfs, host string) bool {
	repaired := false
	dir := filepath.Dir(host)
	for {
		if dir == rootfs || !strings.HasPrefix(dir, rootfs) {
			break
		}
		info, err := os.Stat(dir)
		if err == nil && info.Mode().Perm()&0o100 == 0 {
			if os.Chmod(dir, info.Mode().Perm()|0o100) == nil {
				repaired = true
			}
		}
		dir = filepath.Dir(dir)
	}
	return repaired
}

func ensureExecutable(host string) bool {
	info, err := os.Stat(host)
	if err != nil {
		return false
	}
	if info.Mode().Perm()&0o111 == 0 {
		if os.Chmod(host, info.Mode().Perm()|0o755) == nil {
			return true
		}
	}
	return false
}

func interpreterOf(host string) string {
	data := make([]byte, 4)
	f, err := os.Open(host)
	if err != nil {
		return ""
	}
	defer f.Close()
	if _, err := f.Read(data); err != nil {
		return ""
	}
	if data[0] == 0x7f && data[1] == 'E' && data[2] == 'L' && data[3] == 'F' {
		ef, err := elf.Open(host)
		if err != nil {
			return ""
		}
		defer ef.Close()
		for _, prog := range ef.Progs {
			if prog.Type != elf.PT_INTERP || prog.Filesz == 0 || prog.Filesz > 4096 {
				continue
			}
			buf := make([]byte, prog.Filesz)
			if _, err := prog.ReadAt(buf, 0); err != nil {
				continue
			}
			return strings.TrimRight(string(buf), "\x00")
		}
		return ""
	}
	head := make([]byte, 256)
	f.Seek(0, 0)
	n, _ := f.Read(head)
	if n > 2 && head[0] == '#' && head[1] == '!' {
		line := string(head[2:n])
		if idx := strings.IndexByte(line, '\n'); idx >= 0 {
			line = line[:idx]
		}
		fields := strings.Fields(line)
		if len(fields) > 0 {
			return fields[0]
		}
	}
	return ""
}

func (c *Container) Preflight(commands ...string) (bool, error) {
	repaired := false
	checked := map[string]bool{}
	for _, guest := range commands {
		if guest == "" || !strings.HasPrefix(guest, "/") || checked[guest] {
			continue
		}
		checked[guest] = true
		host, err := resolveGuest(c.Rootfs, guest)
		if err != nil {
			// i18n.T already returns a fully formatted message; wrapping it in
			// fmt.Errorf treated the translation as a format string, so a stray '%'
			// in any locale would panic or render "%!s(MISSING)".
			return repaired, errors.New(i18n.T("run.missing", c.Name, guest, c.Name))
		}
		if ensureSearchable(c.Rootfs, host) {
			repaired = true
		}
		if ensureExecutable(host) {
			repaired = true
		}
		interp := interpreterOf(host)
		if interp == "" {
			continue
		}
		if _, err := resolveGuest(c.Rootfs, interp); err != nil {
			return repaired, errors.New(i18n.T("run.loader", c.Name, interp, c.Name))
		}
	}
	return repaired, nil
}

func (c *Container) Ready() (bool, error) {
	cat, err := catalog.Load()
	if err != nil {
		return false, err
	}
	shell := c.Shell(cat)
	repaired, err := c.Preflight(shell)
	if err != nil {
		return repaired, err
	}
	if repaired {
		c.RefreshManifest()
	}
	return repaired, nil
}

func (c *Container) EnsureRunReady(commands ...string) error {
	repaired, err := c.Preflight(commands...)
	if err != nil {
		return err
	}
	if repaired {
		c.RefreshManifest()
	}
	return nil
}

func StaleTempDirs() []string {
	entries, err := os.ReadDir(ContainersDir())
	if err != nil {
		return nil
	}
	var out []string
	for _, e := range entries {
		if strings.HasPrefix(e.Name(), ".install-") || strings.HasPrefix(e.Name(), ".restore-") {
			out = append(out, filepath.Join(ContainersDir(), e.Name()))
		}
	}
	return out
}

func CleanupStaleTemp() int {
	n := 0
	for _, dir := range StaleTempDirs() {
		if err := os.RemoveAll(dir); err == nil {
			n++
		}
	}
	return n
}
