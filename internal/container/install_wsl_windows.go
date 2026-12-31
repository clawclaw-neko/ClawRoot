//go:build windows

package container

import (
	"archive/tar"
	"fmt"
	"io"
	"os"
	"path/filepath"
	"strings"

	"clawroot/internal/catalog"
	"clawroot/internal/config"
	"clawroot/internal/extract"
	"clawroot/internal/i18n"
	"clawroot/internal/mirror"
	"clawroot/internal/util"
	"clawroot/internal/wsl"
)

const wslPromptScript = `mkdir -p /etc/profile.d /root; printf '%s\n' "export PS1='root@localhost:\\w\\$ '" > /etc/profile.d/clawroot.sh; chmod 644 /etc/profile.d/clawroot.sh; for f in /root/.bashrc /root/.bash_profile /root/.profile; do if [ -f "$f" ] && grep -q 'ClawRoot prompt' "$f" 2>/dev/null; then continue; fi; printf '\n# ClawRoot prompt\n[ -f /etc/profile.d/clawroot.sh ] && . /etc/profile.d/clawroot.sh\n' >> "$f"; done`

func installWSL(name string, d *catalog.Distro, img *mirror.Image, tarPath, sum string, cfg config.Config, opts InstallOptions) (*Container, error) {
	logf := opts.Log
	if logf == nil {
		logf = func(string, ...any) {}
	}
	if !wsl.Available() {
		return nil, fmt.Errorf("WSL is not available; install it with 'wsl --install' in an elevated PowerShell, then reboot")
	}
	distro := wsl.DistroPrefix + name
	if wsl.IsInstalled(distro) {
		return nil, fmt.Errorf("WSL distribution %s already exists; remove it with: wsl --unregister %s", distro, distro)
	}
	if opts.Stage != nil {
		opts.Stage("extract", 0, 0)
	}
	tmpTar, err := os.CreateTemp(TmpDir(), "wsl-"+name+"-*.tar")
	if err != nil {
		return nil, err
	}
	tmpPath := tmpTar.Name()
	if err := tmpTar.Close(); err != nil {
		os.Remove(tmpPath)
		return nil, err
	}
	defer os.Remove(tmpPath)

	logf("WSL: decompressing %s", d.Title)
	if _, err := extract.DecompressXZTo(tarPath, tmpPath, func(done, total int64) {
		if opts.Stage != nil {
			opts.Stage("extract", done, total)
		}
	}); err != nil {
		return nil, fmt.Errorf("prepare image for WSL: %w", err)
	}

	files, totalSize, err := tarStats(tmpPath)
	if err != nil {
		return nil, fmt.Errorf("inspect image for WSL: %w", err)
	}

	dir := filepath.Join(Home(), "wsl", distro)
	if opts.Stage != nil {
		opts.Stage("import", 0, 0)
	}
	logf("%s", i18n.T("install.wsl_importing", d.Title))
	logf("如果导入失败，请确认已启用 WSL（管理员 PowerShell: wsl --install，然后重启）")
	if err := wsl.Import(distro, dir, tmpPath); err != nil {
		_ = os.RemoveAll(dir)
		return nil, fmt.Errorf("WSL import failed (install WSL with 'wsl --install' and enable virtualization if needed): %w", err)
	}
	imported := true
	success := false
	defer func() {
		if imported && !success {
			_ = wsl.Terminate(distro)
			_ = wsl.Unregister(distro)
			_ = os.RemoveAll(dir)
		}
	}()

	if _, err := wsl.RunScript(distro, wslPromptScript); err != nil {
		logf("WSL: prompt setup warning: %v", err)
	}

	meta := Meta{
		Name:        name,
		Distro:      d.ID,
		Title:       d.Title,
		Release:     img.Release,
		Arch:        img.Arch,
		ImageDate:   img.Date,
		SourceURL:   img.URL,
		Mirror:      img.Mirror,
		Provider:    img.Provider,
		SHA256:      sum,
		TarballSize: img.Size,
		TarballName: tarNameFor(d, img),
		Created:     util.Now(),
		Updated:     util.Now(),
		Files:       files,
		TotalSize:   totalSize,
		Image:       *img,
		Backend:     "wsl",
		WSLDistro:   distro,
	}
	if err := os.MkdirAll(ContainerDir(name), 0o755); err != nil {
		return nil, err
	}
	if err := util.AtomicWrite(MetaPath(name), append(mustJSON(meta), '\n'), 0o600); err != nil {
		_ = os.RemoveAll(ContainerDir(name))
		return nil, err
	}
	success = true
	return &Container{
		Name:   name,
		Dir:    ContainerDir(name),
		Rootfs: wsl.RootfsPath(distro),
		Meta:   meta,
		Cfg:    cfg,
	}, nil
}

func tarNameFor(d *catalog.Distro, img *mirror.Image) string {
	stamp := strings.NewReplacer(":", "", "-", "").Replace(img.Date)
	return fmt.Sprintf("%s_%s_%s_%s.tar.xz", d.ID, img.Release, img.Arch, stamp)
}

func tarStats(path string) (int, int64, error) {
	f, err := os.Open(path)
	if err != nil {
		return 0, 0, err
	}
	defer f.Close()
	tr := tar.NewReader(f)
	files := 0
	var total int64
	for {
		hdr, err := tr.Next()
		if err == io.EOF {
			break
		}
		if err != nil {
			return 0, 0, err
		}
		if hdr.Typeflag == tar.TypeReg || hdr.Typeflag == tar.TypeRegA {
			files++
			total += hdr.Size
		}
	}
	return files, total, nil
}
