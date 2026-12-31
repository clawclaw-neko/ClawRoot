package catalog

import (
	_ "embed"
	"encoding/json"
	"fmt"
	"runtime"
	"sort"
	"strings"
	"sync"
)

//go:embed distros.json
var raw []byte

type Provider struct {
	ID        string            `json:"id"`
	Name      string            `json:"name"`
	Region    string            `json:"region"`
	LXC       string            `json:"lxc"`
	Base      string            `json:"base"`
	RepoPaths map[string]string `json:"repo_paths"`
}

func (p Provider) RepoPath(distro string) string {
	if p.RepoPaths == nil {
		return ""
	}
	return p.RepoPaths[distro]
}

type Distro struct {
	ID       string   `json:"id"`
	Title    string   `json:"title"`
	LXC      string   `json:"lxc"`
	Prefer   []string `json:"prefer"`
	Pkg      string   `json:"pkg"`
	Shell    string   `json:"shell"`
	RepoPath string   `json:"repo_path"`
	RepoKind string   `json:"repo_kind"`
	Icon     string   `json:"icon"`
	IconFile string   `json:"icon_file"`
	Color    string   `json:"color"`
	Note     string   `json:"note"`
}

type Catalog struct {
	Version   int               `json:"version"`
	ArchMap   map[string]string `json:"arch_map"`
	Providers []Provider        `json:"providers"`
	Distros   []Distro          `json:"distros"`
	byID      map[string]*Distro
	provByID  map[string]*Provider
}

var (
	once sync.Once
	inst *Catalog
	err  error
)

func Load() (*Catalog, error) {
	once.Do(func() {
		var c Catalog
		if e := json.Unmarshal(raw, &c); e != nil {
			err = e
			return
		}
		// On Windows MSYS2 is the only distribution that runs natively; the
		// other distributions are installed through WSL. On Android/Termux all
		// of them run through proot, while MSYS2 itself is Windows-only.
		filtered := c.Distros[:0]
		for _, d := range c.Distros {
			isMSYS2 := d.ID == "msys2"
			if runtime.GOOS == "windows" || !isMSYS2 {
				filtered = append(filtered, d)
			}
		}
		c.Distros = filtered
		if runtime.GOOS == "windows" {
			// Keep MSYS2 as the first/default choice: it is the only runtime
			// that works without installing WSL first.
			sort.SliceStable(c.Distros, func(i, j int) bool {
				if c.Distros[i].ID == "msys2" {
					return c.Distros[j].ID != "msys2"
				}
				if c.Distros[j].ID == "msys2" {
					return false
				}
				return false
			})
		}
		c.byID = make(map[string]*Distro, len(c.Distros))
		for i := range c.Distros {
			c.byID[c.Distros[i].ID] = &c.Distros[i]
		}
		c.provByID = make(map[string]*Provider, len(c.Providers))
		for i := range c.Providers {
			c.provByID[c.Providers[i].ID] = &c.Providers[i]
		}
		inst = &c
	})
	return inst, err
}

func Arch() string {
	return lxcArch()
}

func lxcArch() string {
	c, e := Load()
	if e != nil {
		return runtime.GOARCH
	}
	if v, ok := c.ArchMap[runtime.GOARCH]; ok {
		return v
	}
	return runtime.GOARCH
}

func (c *Catalog) Distro(id string) (*Distro, error) {
	id = strings.ToLower(strings.TrimSpace(id))
	if d, ok := c.byID[id]; ok {
		return d, nil
	}
	for _, d := range c.Distros {
		if strings.HasPrefix(d.ID, id) {
			return c.byID[d.ID], nil
		}
	}
	return nil, fmt.Errorf("unknown distribution: %s", id)
}

func (c *Catalog) DistroIDs() []string {
	ids := make([]string, 0, len(c.Distros))
	for _, d := range c.Distros {
		ids = append(ids, d.ID)
	}
	sort.Strings(ids)
	return ids
}

func (c *Catalog) Provider(id string) (*Provider, error) {
	if p, ok := c.provByID[id]; ok {
		return p, nil
	}
	return nil, fmt.Errorf("unknown mirror: %s", id)
}

func (c *Catalog) ProvidersFor(region string, preferred []string) []Provider {
	out := make([]Provider, 0, len(c.Providers))
	seen := map[string]bool{}
	add := func(p Provider) {
		if p.LXC == "" || seen[p.ID] {
			return
		}
		seen[p.ID] = true
		out = append(out, p)
	}
	for _, id := range preferred {
		if p, err := c.Provider(id); err == nil {
			add(*p)
		}
	}
	wantCN := region == "cn"
	wantGlobal := region == "global"
	for _, p := range c.Providers {
		if wantCN && p.Region != "cn" {
			continue
		}
		if wantGlobal && p.Region != "global" {
			continue
		}
		add(p)
	}
	return out
}

func (c *Catalog) RepoProviders(region string, preferred []string) []Provider {
	out := make([]Provider, 0, len(c.Providers))
	seen := map[string]bool{}
	add := func(p Provider) {
		if p.Base == "" || seen[p.ID] {
			return
		}
		seen[p.ID] = true
		out = append(out, p)
	}
	for _, id := range preferred {
		if p, err := c.Provider(id); err == nil {
			add(*p)
		}
	}
	for _, p := range c.Providers {
		if region == "global" && p.Region == "global" {
			continue
		}
		add(p)
	}
	return out
}
