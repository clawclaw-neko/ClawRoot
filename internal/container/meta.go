package container

import (
	"encoding/json"
	"fmt"
	"os"
	"sort"

	"clawroot/internal/config"
	"clawroot/internal/manifest"
	"clawroot/internal/mirror"
	"clawroot/internal/util"
	"clawroot/internal/wsl"
)

type Meta struct {
	Name        string       `json:"name"`
	Distro      string       `json:"distro"`
	Title       string       `json:"title"`
	Release     string       `json:"release"`
	Arch        string       `json:"arch"`
	ImageDate   string       `json:"image_date"`
	SourceURL   string       `json:"source_url"`
	Mirror      string       `json:"mirror"`
	Provider    string       `json:"provider"`
	SHA256      string       `json:"sha256"`
	TarballSize int64        `json:"tarball_size"`
	TarballName string       `json:"tarball_name"`
	RepoMirror  string       `json:"repo_mirror"`
	Created     string       `json:"created"`
	Updated     string       `json:"updated"`
	Files       int          `json:"files"`
	TotalSize   int64        `json:"total_size"`
	Image       mirror.Image `json:"image"`
	Backend     string       `json:"backend,omitempty"`
	WSLDistro   string       `json:"wsl_distro,omitempty"`
}

type Container struct {
	Name   string
	Dir    string
	Rootfs string
	Meta   Meta
	Cfg    config.Config
}

func List() ([]*Container, error) {
	if err := EnsureLayout(); err != nil {
		return nil, err
	}
	entries, err := os.ReadDir(ContainersDir())
	if err != nil {
		return nil, err
	}
	out := make([]*Container, 0, len(entries))
	for _, e := range entries {
		if !e.IsDir() {
			continue
		}
		c, err := Load(e.Name())
		if err != nil {
			continue
		}
		out = append(out, c)
	}
	sort.Slice(out, func(i, j int) bool { return out[i].Name < out[j].Name })
	return out, nil
}

func Names() []string {
	list, err := List()
	if err != nil {
		return nil
	}
	out := make([]string, 0, len(list))
	for _, c := range list {
		out = append(out, c.Name)
	}
	return out
}

func Load(name string) (*Container, error) {
	if err := ValidName(name); err != nil {
		return nil, err
	}
	dir := ContainerDir(name)
	if !util.IsDir(dir) {
		return nil, fmt.Errorf("container not found: %s", name)
	}
	cfg, _ := config.Load()
	c := &Container{Name: name, Dir: dir, Rootfs: RootfsDir(name), Cfg: cfg}
	data, err := os.ReadFile(MetaPath(name))
	if err == nil {
		if err := json.Unmarshal(data, &c.Meta); err != nil {
			return nil, fmt.Errorf("broken metadata for %s: %w", name, err)
		}
	}
	if c.Meta.Name == "" {
		c.Meta.Name = name
	}
	if c.Meta.Backend == "wsl" {
		if c.Meta.WSLDistro == "" {
			c.Meta.WSLDistro = wsl.DistroPrefix + name
		}
		c.Rootfs = wsl.RootfsPath(c.Meta.WSLDistro)
	}
	return c, nil
}

// IsWSL reports whether the container is backed by a Windows Subsystem for
// Linux distribution instead of a local rootfs directory.
func (c *Container) IsWSL() bool { return c.Meta.Backend == "wsl" }

func (c *Container) SaveMeta() error {
	c.Meta.Updated = util.Now()
	if c.Meta.Created == "" {
		c.Meta.Created = c.Meta.Updated
	}
	data, err := json.MarshalIndent(c.Meta, "", "  ")
	if err != nil {
		return err
	}
	return util.AtomicWrite(MetaPath(c.Name), append(data, '\n'), 0o600)
}

func (c *Container) LoadManifest() (*manifest.Manifest, error) {
	return manifest.Load(ManifestPath(c.Name))
}

func (c *Container) SaveManifest(m *manifest.Manifest) error {
	return manifest.Save(ManifestPath(c.Name), m)
}

func (c *Container) Tarball() string {
	if c.Meta.TarballName == "" {
		return ""
	}
	return TarballPath(c.Meta.TarballName)
}

func (c *Container) HasTarball() bool {
	p := c.Tarball()
	return p != "" && util.Exists(p)
}
