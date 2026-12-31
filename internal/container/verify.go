package container

import (
	"fmt"
	"path/filepath"
	"strings"

	"time"

	"clawroot/internal/catalog"
	"clawroot/internal/download"
	"clawroot/internal/extract"
	"clawroot/internal/manifest"
	"clawroot/internal/util"
)

type CheckOptions struct {
	Deep     bool
	Packages bool
	Log      func(string, ...any)
}

type CheckResult struct {
	Name        string           `json:"name"`
	OK          bool             `json:"ok"`
	HasMeta     bool             `json:"has_meta"`
	HasManifest bool             `json:"has_manifest"`
	HasTarball  bool             `json:"has_tarball"`
	Running     bool             `json:"running"`
	Total       int              `json:"total"`
	Missing     int              `json:"missing"`
	Changed     int              `json:"changed"`
	Other       int              `json:"other"`
	Issues      []manifest.Issue `json:"issues"`
	PkgIssues   []string         `json:"pkg_issues"`
	Mesg        []string         `json:"messages"`
}

var critical = map[string][]string{
	"default": {"/bin/sh", "/etc/passwd", "/etc/group", "/etc/hosts"},
	"apt":     {"/usr/bin/apt-get", "/var/lib/dpkg/status"},
	"apk":     {"/sbin/apk", "/etc/apk/repositories"},
	"pacman":  {"/usr/bin/pacman", "/var/lib/pacman/local"},
	"dnf":     {"/usr/bin/dnf", "/etc/yum.repos.d"},
	"zypper":  {"/usr/bin/zypper", "/etc/zypp"},
	"xbps":    {"/usr/bin/xbps-install", "/etc/xbps.d"},
	"opkg":    {"/bin/opkg", "/etc/opkg"},
}

func (c *Container) Check(opts CheckOptions) (*CheckResult, error) {
	if c.IsWSL() {
		return nil, fmt.Errorf("integrity checks are not supported for this WSL container")
	}
	res := &CheckResult{Name: c.Name}
	res.HasMeta = util.Exists(MetaPath(c.Name))
	res.HasTarball = c.HasTarball()
	res.Running = c.IsRunning()
	cat, _ := catalog.Load()
	d, derr := cat.Distro(c.Meta.Distro)
	if !res.HasMeta {
		res.Mesg = append(res.Mesg, "metadata missing")
	}
	if !util.IsDir(c.Rootfs) {
		res.Mesg = append(res.Mesg, "rootfs missing")
		return res, nil
	}
	if derr == nil {
		keys := append([]string{"default"}, d.Pkg)
		seen := map[string]bool{}
		for _, k := range keys {
			for _, rel := range critical[k] {
				if seen[rel] {
					continue
				}
				seen[rel] = true
				if !util.Exists(filepath.Join(c.Rootfs, strings.TrimPrefix(rel, "/"))) {
					res.Issues = append(res.Issues, manifest.Issue{Path: strings.TrimPrefix(rel, "/"), Kind: "missing", Detail: "critical"})
				}
			}
		}
	}
	m, merr := c.LoadManifest()
	if merr != nil {
		res.HasManifest = false
		res.Mesg = append(res.Mesg, "manifest missing, run complete to rebuild")
	} else {
		res.HasManifest = true
		issues := manifest.Verify(c.Rootfs, m, opts.Deep)
		res.Issues = append(res.Issues, issues...)
	}
	sum := manifest.Summarize(res.Issues)
	res.Total = sum.Total
	res.Missing = sum.Missing
	res.Changed = sum.Changed
	res.Other = sum.Other
	res.OK = res.Total == 0 && res.HasMeta
	if len(res.Issues) > 200 {
		res.Issues = res.Issues[:200]
	}
	if opts.Packages && d != nil {
		out, err := c.CapturePkg(d.Pkg)
		if err == nil && strings.TrimSpace(out) != "" {
			lines := strings.Split(strings.TrimSpace(out), "\n")
			res.PkgIssues = lines
			if len(lines) > 0 {
				res.OK = false
			}
		}
	}
	return res, nil
}

func (c *Container) CapturePkg(pkg string) (string, error) {
	var script string
	switch pkg {
	case "apt":
		script = "dpkg --audit 2>&1; dpkg -C 2>&1"
	case "pacman":
		script = "pacman -Qk 2>&1 | grep -v ' 0 missing files' || true"
	case "dnf":
		script = "rpm -Va 2>/dev/null | head -40"
	case "apk":
		script = "apk audit --system 2>&1 | head -40"
	case "xbps":
		script = "xbps-pkgdb -a 2>&1 | head -40"
	case "zypper":
		script = "rpm -Va 2>/dev/null | head -40"
	default:
		return "", nil
	}
	return c.Capture(script)
}

type RepairOptions struct {
	Only []string
	Base bool
	Deep bool
	Log  func(string, ...any)
}

func (c *Container) Repair(opts RepairOptions) (int, error) {
	if c.IsWSL() {
		return 0, fmt.Errorf("repair is not supported for WSL containers")
	}
	if !c.HasTarball() {
		return 0, fmt.Errorf("cached tarball missing for %s", c.Name)
	}
	var targets map[string]bool
	if len(opts.Only) > 0 {
		targets = map[string]bool{}
		for _, p := range opts.Only {
			targets[strings.TrimPrefix(filepath.ToSlash(p), "/")] = true
		}
	} else {
		m, err := c.LoadManifest()
		if err != nil {
			return 0, fmt.Errorf("manifest missing, run complete instead")
		}
		issues := manifest.Verify(c.Rootfs, m, opts.Deep)
		targets = manifest.Paths(issues)
	}
	if opts.Base {
		if err := c.RepatchBase(); err != nil {
			return 0, err
		}
	}
	if len(targets) > 0 {
		if _, err := extract.ExtractXZ(c.Tarball(), c.Rootfs, extract.Options{Only: targets}); err != nil {
			return 0, err
		}
	}
	if err := c.RefreshManifest(); err != nil {
		return 0, err
	}
	return len(targets), nil
}

func (c *Container) Complete(downloadMissing bool, logf func(string, ...any)) (int, error) {
	if c.IsWSL() {
		return 0, fmt.Errorf("complete is not supported for WSL containers")
	}
	if logf == nil {
		logf = func(string, ...any) {}
	}
	tarPath := c.Tarball()
	if !c.HasTarball() {
		if !downloadMissing {
			return 0, fmt.Errorf("cached tarball missing; allow download to restore it")
		}
		if c.Meta.SourceURL == "" {
			return 0, fmt.Errorf("no source url recorded")
		}
		logf("downloading missing image %s", c.Meta.SourceURL)
		if _, err := download.Download(download.Task{
			URL:      c.Meta.SourceURL,
			Dest:     tarPath,
			Timeout:  time.Duration(c.Cfg.DownloadTimeout) * time.Second,
			Retries:  c.Cfg.DownloadRetries,
			WantSize: c.Meta.TarballSize,
			WantSHA:  c.Meta.SHA256,
		}); err != nil {
			return 0, err
		}
	}
	names, err := extract.List(tarPath)
	if err != nil {
		return 0, err
	}
	missing := map[string]bool{}
	for _, rel := range names {
		full := filepath.Join(c.Rootfs, rel)
		if !util.Exists(full) {
			missing[rel] = true
		}
	}
	if len(missing) == 0 {
		if err := c.RefreshManifest(); err != nil {
			return 0, err
		}
		return 0, nil
	}
	if _, err := extract.ExtractXZ(tarPath, c.Rootfs, extract.Options{Only: missing}); err != nil {
		return 0, err
	}
	if err := c.RepatchBase(); err != nil {
		return 0, err
	}
	if err := c.RefreshManifest(); err != nil {
		return 0, err
	}
	return len(missing), nil
}

func (c *Container) RefreshManifest() error {
	m, err := manifest.Build(c.Rootfs, c.Meta.Distro, c.Meta.Release, c.Meta.SourceURL, c.Cfg.IntegrityDeep)
	if err != nil {
		return err
	}
	if err := c.SaveManifest(m); err != nil {
		return err
	}
	c.Meta.Files = m.Files
	c.Meta.TotalSize = m.TotalSize
	return c.SaveMeta()
}

func (c *Container) RepatchBase() error {
	cat, err := catalog.Load()
	if err != nil {
		return err
	}
	d, derr := cat.Distro(c.Meta.Distro)
	if derr != nil {
		return nil
	}
	prov := catalog.Provider{ID: c.Meta.Provider}
	if p, perr := cat.Provider(c.Meta.Provider); perr == nil {
		prov = *p
	}
	_, err = Patch(c.Rootfs, c, d, prov, c.Cfg)
	return err
}
