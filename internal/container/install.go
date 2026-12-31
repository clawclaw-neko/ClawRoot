package container

import (
	"fmt"
	"os"
	"os/exec"
	"path/filepath"
	"runtime"
	"strings"
	"time"

	"clawroot/internal/catalog"
	"clawroot/internal/config"
	"clawroot/internal/download"
	"clawroot/internal/extract"
	"clawroot/internal/i18n"
	"clawroot/internal/manifest"
	"clawroot/internal/mirror"
	"clawroot/internal/util"
)

type InstallOptions struct {
	Name         string
	Distro       string
	Release      string
	Region       string
	Providers    []string
	MirrorID     string
	Arch         string
	NoRepoMirror bool
	Log          func(string, ...any)
	Stage        func(stage string, done, total int64)
}

func DetectRegion() string {
	if v := os.Getenv("CLAWROOT_REGION"); v != "" {
		return v
	}
	if out, err := exec.Command("getprop", "persist.sys.locale").Output(); err == nil {
		loc := strings.ToLower(strings.TrimSpace(string(out)))
		if strings.HasPrefix(loc, "zh") {
			return "cn"
		}
	}
	if data, err := os.ReadFile("/system/build.prop"); err == nil {
		for _, line := range strings.Split(string(data), "\n") {
			if strings.Contains(line, "ro.product.locale") && strings.Contains(line, "zh") {
				return "cn"
			}
		}
	}
	tz := os.Getenv("TZ")
	if strings.Contains(tz, "Shanghai") || strings.Contains(tz, "Chongqing") || strings.Contains(tz, "Asia/Shanghai") {
		return "cn"
	}
	lang := i18n.Lang
	if strings.HasPrefix(lang, "zh") {
		return "cn"
	}
	if data, err := os.ReadFile("/etc/timezone"); err == nil {
		if strings.Contains(string(data), "Shanghai") {
			return "cn"
		}
	}
	return "global"
}

func EffectiveRegion(cfg config.Config) string {
	if cfg.Region == "auto" || cfg.Region == "" {
		return DetectRegion()
	}
	return cfg.Region
}

func SplitSpec(spec string) (string, string) {
	spec = strings.TrimSpace(spec)
	if i := strings.Index(spec, ":"); i > 0 {
		return spec[:i], spec[i+1:]
	}
	return spec, ""
}

type regionEnv struct {
	cfg          config.Config
	region       string
	cat          *catalog.Catalog
	distro       *catalog.Distro
	preferredIDs []string
	auto         bool
}

func resolveRegion(region string, providers []string) (*regionEnv, error) {
	cfg, err := config.Load()
	if err != nil {
		return nil, err
	}
	if region == "" {
		region = cfg.Region
	}
	auto := false
	if region == "auto" || region == "" {
		auto = true
		region = DetectRegion()
	}
	cat, err := catalog.Load()
	if err != nil {
		return nil, err
	}
	list := append([]string{}, providers...)
	list = append(list, cfg.Providers...)
	return &regionEnv{cfg: cfg, region: region, cat: cat, preferredIDs: list, auto: auto}, nil
}

func (r *regionEnv) providers() []catalog.Provider {
	list := r.cat.ProvidersFor(r.region, r.preferredIDs)
	if !r.auto {
		return list
	}
	// "auto" means prefer the detected region, but never fail just because
	// that region's mirrors are unreachable or missing a build. Try the other
	// region's mirrors as a fallback.
	out := make([]catalog.Provider, 0, len(list)+len(r.cat.Providers))
	seen := make(map[string]bool, len(list)+len(r.cat.Providers))
	add := func(p catalog.Provider) {
		if seen[p.ID] {
			return
		}
		seen[p.ID] = true
		out = append(out, p)
	}
	for _, p := range list {
		add(p)
	}
	other := "global"
	if r.region == "global" {
		other = "cn"
	}
	for _, p := range r.cat.ProvidersFor(other, nil) {
		add(p)
	}
	return out
}

func ResolveImage(spec, release, region string, providers []string, mirrorID string, maxDates int, logf func(string, ...any)) (*catalog.Distro, *mirror.Image, string, error) {
	env, err := resolveRegion(region, providers)
	if err != nil {
		return nil, nil, "", err
	}
	id, rel := SplitSpec(spec)
	if release != "" {
		rel = release
	}
	d, err := env.cat.Distro(id)
	if err != nil {
		return nil, nil, "", err
	}
	provs := env.providers()
	if mirrorID != "" {
		p, perr := env.cat.Provider(mirrorID)
		if perr != nil {
			return nil, nil, "", perr
		}
		provs = []catalog.Provider{*p}
	}
	opts := mirror.Options{
		Timeout: time.Duration(env.cfg.DownloadTimeout) * time.Second,
		Retries: env.cfg.DownloadRetries,
		Log:     logf,
	}
	var img *mirror.Image
	if d.ID == "msys2" {
		img, err = mirror.ResolveMSYS2(provs, opts, logf)
	} else {
		img, err = mirror.Resolve(d, rel, catalog.Arch(), provs, opts, maxDates)
	}
	if err != nil {
		return nil, nil, "", err
	}
	return d, img, env.region, nil
}

func Install(opts InstallOptions) (*Container, error) {
	logf := opts.Log
	if logf == nil {
		logf = func(string, ...any) {}
	}
	d, img, _, err := ResolveImage(opts.Distro, opts.Release, opts.Region, opts.Providers, opts.MirrorID, 4, logf)
	if err != nil {
		return nil, err
	}
	name := opts.Name
	if name == "" {
		name = d.ID
	}
	if err := ValidName(name); err != nil {
		return nil, err
	}
	if util.IsDir(ContainerDir(name)) {
		return nil, fmt.Errorf("container already exists: %s", name)
	}
	if err := EnsureLayout(); err != nil {
		return nil, err
	}
	CleanupStaleTemp()
	lock, err := util.AcquireLock(LockPath(name))
	if err != nil {
		return nil, err
	}
	defer lock.Release()
	cfg, err := config.Load()
	if err != nil {
		return nil, err
	}
	if err := checkDiskSpace(img.Size); err != nil {
		return nil, err
	}
	stamp := strings.NewReplacer(":", "", "-", "").Replace(img.Date)
	tarName := fmt.Sprintf("%s_%s_%s_%s.tar.xz", d.ID, img.Release, img.Arch, stamp)
	tarPath := TarballPath(tarName)
	if opts.Stage != nil {
		opts.Stage("download", 0, img.Size)
	}
	logf(i18n.T("install.downloading", img.Mirror))
	sum, err := download.Download(download.Task{
		URL:      img.URL,
		Dest:     tarPath,
		Retries:  cfg.DownloadRetries,
		Timeout:  time.Duration(cfg.DownloadTimeout) * time.Second,
		WantSize: img.Size,
		Progress: func(done, total int64) {
			if opts.Stage != nil {
				opts.Stage("download", done, total)
			}
		},
	})
	if err != nil {
		// The translation is the whole message; using it as a format string would
		// let a stray '%' in any locale corrupt the output.
		return nil, fmt.Errorf("%s: %w", i18n.T("install.failed"), err)
	}
	// Non-MSYS2 distributions run inside WSL on Windows. The MSYS2 image keeps
	// using the native Windows runtime below.
	if runtime.GOOS == "windows" && d.ID != "msys2" {
		return installWSL(name, d, img, tarPath, sum, cfg, opts)
	}
	if opts.Stage != nil {
		opts.Stage("extract", 0, 0)
	}
	logf(i18n.T("install.extracting"))
	tmpDir, err := os.MkdirTemp(ContainersDir(), ".install-"+name+"-")
	if err != nil {
		return nil, err
	}
	defer os.RemoveAll(tmpDir)
	rootfs := filepath.Join(tmpDir, "rootfs")
	extractOpts := extract.Options{Progress: func(done, total int64) {
		if opts.Stage != nil {
			opts.Stage("extract", done, total)
		}
	}}
	if d.ID == "msys2" {
		extractOpts.Strip = "msys64/"
	}
	if _, err := extract.ExtractXZ(tarPath, rootfs, extractOpts); err != nil {
		return nil, fmt.Errorf("extract failed: %w", err)
	}
	c := &Container{Name: name, Dir: tmpDir, Rootfs: rootfs, Cfg: cfg}
	logf(i18n.T("install.patching"))
	prov := catalog.Provider{ID: img.Provider}
	if cat, cerr := catalog.Load(); cerr == nil {
		if p, perr := cat.Provider(img.Provider); perr == nil {
			prov = *p
		}
	}
	repoMirror, err := Patch(rootfs, c, d, prov, cfg)
	if err != nil {
		return nil, err
	}
	if opts.Stage != nil {
		opts.Stage("finalize", 0, 0)
	}
	deep := cfg.IntegrityDeep
	m, err := manifest.Build(rootfs, d.ID, img.Release, img.URL, deep)
	if err != nil {
		return nil, err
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
		TarballName: tarName,
		RepoMirror:  repoMirror,
		Created:     util.Now(),
		Updated:     util.Now(),
		Files:       m.Files,
		TotalSize:   m.TotalSize,
		Image:       *img,
	}
	if err := util.AtomicWrite(filepath.Join(tmpDir, "meta.json"), mustJSON(meta), 0o600); err != nil {
		return nil, err
	}
	if err := manifest.Save(filepath.Join(tmpDir, "manifest.json"), m); err != nil {
		return nil, err
	}
	final := ContainerDir(name)
	if err := os.Rename(tmpDir, final); err != nil {
		return nil, err
	}
	c.Dir = final
	c.Rootfs = filepath.Join(final, "rootfs")
	c.Meta = meta
	return c, nil
}

func checkDiskSpace(need int64) error {
	avail, ok := util.DiskFree(Home())
	if !ok {
		return nil
	}
	require := need * 3
	if avail < require {
		return fmt.Errorf("not enough space: need %s, available %s", util.HumanBytes(require), util.HumanBytes(avail))
	}
	return nil
}

func mustJSON(v any) []byte {
	data, err := jsonMarshal(v)
	if err != nil {
		return []byte("{}")
	}
	return data
}
