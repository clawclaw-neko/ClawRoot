package container

import (
	"archive/tar"
	"compress/gzip"
	"encoding/json"
	"fmt"
	"io"
	"os"
	"path/filepath"
	"runtime"
	"strings"
	"time"

	"clawroot/internal/catalog"
	"clawroot/internal/extract"
	"clawroot/internal/util"
	"clawroot/internal/wsl"
)

func (c *Container) Remove(force, keepCache bool) error {
	if !force && c.IsRunning() {
		return fmt.Errorf("container is running, stop it first")
	}
	lock, err := util.AcquireLock(LockPath(c.Name))
	if err != nil {
		return err
	}
	defer lock.Release()
	if c.IsWSL() {
		if c.Meta.WSLDistro != "" && wsl.IsInstalled(c.Meta.WSLDistro) {
			_ = wsl.Terminate(c.Meta.WSLDistro)
			if err := wsl.Unregister(c.Meta.WSLDistro); err != nil {
				return err
			}
		}
		if c.Meta.WSLDistro != "" {
			_ = os.RemoveAll(filepath.Join(Home(), "wsl", c.Meta.WSLDistro))
		}
	}
	if err := os.RemoveAll(c.Dir); err != nil {
		return err
	}
	if !keepCache && c.Meta.TarballName != "" {
		os.Remove(TarballPath(c.Meta.TarballName))
	}
	return nil
}

func (c *Container) Reset(name string, logf func(string, ...any)) (*Container, error) {
	target := name
	if target == "" {
		target = c.Name
	}
	spec := c.Meta.Distro
	if c.Meta.Release != "" {
		spec = spec + ":" + c.Meta.Release
	}
	cacheName := c.Meta.TarballName
	var cachedPath string
	if cacheName != "" {
		cachedPath = TarballPath(cacheName)
	}
	if err := c.Remove(true, true); err != nil {
		return nil, err
	}
	if cachedPath != "" && !util.Exists(cachedPath) {
		cachedPath = ""
	}
	return Install(InstallOptions{Name: target, Distro: spec, Log: logf})
}

func Rename(oldName, newName string) error {
	c, err := Load(oldName)
	if err != nil {
		return err
	}
	if err := ValidName(newName); err != nil {
		return err
	}
	dst := ContainerDir(newName)
	if util.Exists(dst) {
		return fmt.Errorf("container already exists: %s", newName)
	}
	if err := os.Rename(c.Dir, dst); err != nil {
		return err
	}
	c.Name = newName
	c.Dir = dst
	if c.IsWSL() {
		c.Rootfs = wsl.RootfsPath(c.Meta.WSLDistro)
	} else {
		c.Rootfs = filepath.Join(dst, "rootfs")
	}
	c.Meta.Name = newName
	return c.SaveMeta()
}

func (c *Container) Backup(dest string) (string, error) {
	if c.IsWSL() {
		return "", fmt.Errorf("backup of WSL containers is not supported yet")
	}
	if dest == "" {
		home, _ := os.UserHomeDir()
		dest = filepath.Join(home, fmt.Sprintf("clawroot-backup-%s-%s.tar.gz", c.Name, time.Now().Format("20060102-150405")))
	}
	f, err := os.Create(dest)
	if err != nil {
		return "", err
	}
	defer f.Close()
	gz := gzip.NewWriter(f)
	defer gz.Close()
	tw := tar.NewWriter(gz)
	defer tw.Close()
	base := filepath.Join(c.Dir, "rootfs")
	err = filepath.Walk(base, func(p string, info os.FileInfo, err error) error {
		if err != nil {
			return nil
		}
		rel, rerr := filepath.Rel(base, p)
		if rerr != nil {
			return nil
		}
		hdr, herr := tar.FileInfoHeader(info, "")
		if herr != nil {
			return nil
		}
		hdr.Name = "rootfs/" + filepath.ToSlash(rel)
		if rel == "." {
			hdr.Name = "rootfs"
			return tw.WriteHeader(hdr)
		}
		if info.Mode()&os.ModeSymlink != 0 {
			if link, lerr := os.Readlink(p); lerr == nil {
				hdr.Linkname = link
			}
		}
		var in *os.File
		if info.Mode().IsRegular() && info.Size() > 0 {
			fh, oerr := os.Open(p)
			if oerr != nil {
				hdr.Size = 0
			} else {
				in = fh
			}
		}
		if err := tw.WriteHeader(hdr); err != nil {
			if in != nil {
				in.Close()
			}
			return err
		}
		if in != nil {
			_, cerr := io.Copy(tw, in)
			in.Close()
			if cerr != nil {
				return cerr
			}
		}
		return nil
	})
	if err != nil {
		return "", err
	}
	for _, name := range []string{"meta.json", "manifest.json"} {
		src := filepath.Join(c.Dir, name)
		data, rerr := os.ReadFile(src)
		if rerr != nil {
			continue
		}
		hdr := &tar.Header{Name: name, Mode: 0o600, Size: int64(len(data)), ModTime: time.Now()}
		if werr := tw.WriteHeader(hdr); werr != nil {
			return "", werr
		}
		if _, werr := tw.Write(data); werr != nil {
			return "", werr
		}
	}
	return dest, nil
}

func Restore(archive, name string) (*Container, error) {
	f, err := os.Open(archive)
	if err != nil {
		return nil, err
	}
	defer f.Close()
	var reader io.Reader = f
	if strings.HasSuffix(archive, ".gz") || strings.HasSuffix(archive, ".tgz") {
		gz, gerr := gzip.NewReader(f)
		if gerr != nil {
			return nil, gerr
		}
		defer gz.Close()
		reader = gz
	}
	if err := EnsureLayout(); err != nil {
		return nil, err
	}
	tmp, err := os.MkdirTemp(ContainersDir(), ".restore-")
	if err != nil {
		return nil, err
	}
	defer os.RemoveAll(tmp)
	tr := tar.NewReader(reader)
	var metaData []byte
	for {
		hdr, err := tr.Next()
		if err == io.EOF {
			break
		}
		if err != nil {
			return nil, err
		}
		if hdr.Name == "meta.json" || hdr.Name == "manifest.json" {
			data, rerr := io.ReadAll(io.LimitReader(tr, 8<<20))
			if rerr != nil {
				return nil, rerr
			}
			if werr := os.WriteFile(filepath.Join(tmp, hdr.Name), data, 0o600); werr != nil {
				return nil, werr
			}
			if hdr.Name == "meta.json" {
				metaData = data
			}
			continue
		}
		if err := extract.WriteEntry(tr, hdr, tmp); err != nil {
			return nil, err
		}
	}
	if !util.IsDir(filepath.Join(tmp, "rootfs")) {
		return nil, fmt.Errorf("archive is not a clawroot backup")
	}
	var meta Meta
	if len(metaData) > 0 {
		json.Unmarshal(metaData, &meta)
	}
	if name == "" {
		name = meta.Name
	}
	if name == "" {
		name = "restored"
	}
	if err := ValidName(name); err != nil {
		return nil, err
	}
	if util.Exists(ContainerDir(name)) {
		return nil, fmt.Errorf("container already exists: %s", name)
	}
	meta.Name = name
	meta.Updated = util.Now()
	if err := util.AtomicWrite(filepath.Join(tmp, "meta.json"), mustJSON(meta), 0o600); err != nil {
		return nil, err
	}
	final := ContainerDir(name)
	if err := os.Rename(tmp, final); err != nil {
		return nil, err
	}
	c, lerr := Load(name)
	if lerr != nil {
		return nil, lerr
	}
	c.RepatchBase()
	return c, nil
}

type Session struct {
	Name    string `json:"name"`
	PID     int    `json:"pid"`
	Started string `json:"started"`
	Command string `json:"command"`
}

func (c *Container) sessionFile() string {
	return filepath.Join(SessionsDir(), c.Name+".json")
}

func (c *Container) RecordSession(pid int, command string) {
	util.EnsureDir(SessionsDir())
	s := Session{Name: c.Name, PID: pid, Started: util.Now(), Command: command}
	data, err := json.Marshal(s)
	if err != nil {
		return
	}
	os.WriteFile(c.sessionFile(), data, 0o600)
}

func (c *Container) IsRunning() bool {
	data, err := os.ReadFile(c.sessionFile())
	if err != nil {
		return false
	}
	var s Session
	if err := json.Unmarshal(data, &s); err != nil {
		return false
	}
	return processAlive(s.PID)
}

func Sessions() []Session {
	entries, err := os.ReadDir(SessionsDir())
	if err != nil {
		return nil
	}
	var out []Session
	for _, e := range entries {
		if e.IsDir() || !strings.HasSuffix(e.Name(), ".json") {
			continue
		}
		data, rerr := os.ReadFile(filepath.Join(SessionsDir(), e.Name()))
		if rerr != nil {
			continue
		}
		var s Session
		if json.Unmarshal(data, &s) != nil {
			continue
		}
		if !processAlive(s.PID) {
			os.Remove(filepath.Join(SessionsDir(), e.Name()))
			continue
		}
		out = append(out, s)
	}
	return out
}

func KillSessions(name string) (int, error) {
	count := 0
	for _, s := range Sessions() {
		if name != "" && s.Name != name {
			continue
		}
		if err := terminateProcess(s.PID); err == nil {
			count++
		}
		os.Remove(filepath.Join(SessionsDir(), s.Name+".json"))
	}
	if name != "" && count == 0 {
		return 0, fmt.Errorf("no running session for %s", name)
	}
	return count, nil
}

func SplitCopyPath(spec string) (string, string, bool) {
	i := strings.Index(spec, ":")
	if i <= 0 {
		return "", spec, false
	}
	head := spec[:i]
	if _, err := Load(head); err != nil {
		return "", spec, false
	}
	return head, spec[i+1:], true
}

func Copy(srcSpec, dstSpec string) error {
	srcName, srcPath, srcIn := SplitCopyPath(srcSpec)
	dstName, dstPath, dstIn := SplitCopyPath(dstSpec)
	if srcIn && dstIn {
		return fmt.Errorf("both paths are inside containers")
	}
	if !srcIn && !dstIn {
		return fmt.Errorf("at least one path must be a container path (name:/path)")
	}
	if srcIn {
		c, err := Load(srcName)
		if err != nil {
			return err
		}
		srcPath = filepath.Join(c.Rootfs, strings.TrimPrefix(srcPath, "/"))
	}
	if dstIn {
		c, err := Load(dstName)
		if err != nil {
			return err
		}
		dstPath = filepath.Join(c.Rootfs, strings.TrimPrefix(dstPath, "/"))
	}
	fi, err := os.Stat(srcPath)
	if err != nil {
		return err
	}
	if dstIn && strings.HasSuffix(dstSpec, "/") {
		dstPath = filepath.Join(dstPath, filepath.Base(srcPath))
	}
	if fi.IsDir() {
		return util.CopyTree(srcPath, dstPath)
	}
	return util.CopyFile(srcPath, dstPath, fi.Mode().Perm())
}

func (c *Container) InfoMap() map[string]any {
	m := map[string]any{
		"name":        c.Name,
		"title":       c.Meta.Title,
		"distro":      c.Meta.Distro,
		"release":     c.Meta.Release,
		"arch":        c.Meta.Arch,
		"image_date":  c.Meta.ImageDate,
		"mirror":      c.Meta.Mirror,
		"provider":    c.Meta.Provider,
		"repo_mirror": c.Meta.RepoMirror,
		"created":     c.Meta.Created,
		"updated":     c.Meta.Updated,
		"files":       c.Meta.Files,
		"total_size":  c.Meta.TotalSize,
		"sha256":      c.Meta.SHA256,
		"rootfs":      c.Rootfs,
		"running":     c.IsRunning(),
	}
	m["total_size_human"] = util.HumanBytes(c.Meta.TotalSize)
	m["tarball_cached"] = c.HasTarball()
	iconFile := ""
	if cat, err := catalog.Load(); err == nil {
		if d, derr := cat.Distro(c.Meta.Distro); derr == nil {
			m["icon"] = d.Icon
			m["color"] = d.Color
			iconFile = d.IconFile
		}
	}
	m["icon_file"] = iconFile
	m["platform"] = runtime.GOOS
	return m
}
