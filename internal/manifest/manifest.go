package manifest

import (
	"encoding/json"
	"os"
	"path/filepath"
	"sort"

	"clawroot/internal/util"
)

const Version = 1

type Entry struct {
	Path  string `json:"p"`
	Type  string `json:"t"`
	Mode  uint32 `json:"m"`
	Size  int64  `json:"s"`
	MTime int64  `json:"mt"`
	Link  string `json:"l,omitempty"`
	Hash  string `json:"h,omitempty"`
}

type Manifest struct {
	Version   int     `json:"version"`
	Created   string  `json:"created"`
	Distro    string  `json:"distro"`
	Release   string  `json:"release"`
	Source    string  `json:"source"`
	Files     int     `json:"files"`
	TotalSize int64   `json:"total_size"`
	Entries   []Entry `json:"entries"`
}

type Issue struct {
	Path   string `json:"path"`
	Kind   string `json:"kind"`
	Detail string `json:"detail"`
}

func Build(root, distro, release, source string, deep bool) (*Manifest, error) {
	m := &Manifest{Version: Version, Created: util.Now(), Distro: distro, Release: release, Source: source}
	err := filepath.Walk(root, func(p string, info os.FileInfo, err error) error {
		if err != nil {
			return nil
		}
		rel, rerr := filepath.Rel(root, p)
		if rerr != nil || rel == "." {
			return nil
		}
		e := Entry{Path: filepath.ToSlash(rel), Mode: uint32(info.Mode().Perm()), Size: info.Size(), MTime: info.ModTime().Unix()}
		switch {
		case info.Mode()&os.ModeSymlink != 0:
			e.Type = "l"
			if link, lerr := os.Readlink(p); lerr == nil {
				e.Link = link
			}
			e.Size = 0
		case info.IsDir():
			e.Type = "d"
			e.Size = 0
		case info.Mode().IsRegular():
			e.Type = "f"
			if deep && info.Size() > 0 && info.Size() <= 8<<20 {
				if sum, herr := util.SHA256File(p); herr == nil {
					e.Hash = sum
				}
			}
		default:
			e.Type = "o"
		}
		m.Entries = append(m.Entries, e)
		m.TotalSize += e.Size
		return nil
	})
	if err != nil {
		return nil, err
	}
	m.Files = len(m.Entries)
	sort.Slice(m.Entries, func(i, j int) bool { return m.Entries[i].Path < m.Entries[j].Path })
	return m, nil
}

func Save(path string, m *Manifest) error {
	data, err := json.Marshal(m)
	if err != nil {
		return err
	}
	return util.AtomicWrite(path, data, 0o600)
}

func Load(path string) (*Manifest, error) {
	data, err := os.ReadFile(path)
	if err != nil {
		return nil, err
	}
	var m Manifest
	if err := json.Unmarshal(data, &m); err != nil {
		return nil, err
	}
	return &m, nil
}

func Verify(root string, m *Manifest, deep bool) []Issue {
	var issues []Issue
	for _, e := range m.Entries {
		p := filepath.Join(root, filepath.FromSlash(e.Path))
		info, err := os.Lstat(p)
		if err != nil {
			issues = append(issues, Issue{Path: e.Path, Kind: "missing", Detail: e.Type})
			continue
		}
		switch e.Type {
		case "l":
			link, lerr := os.Readlink(p)
			if lerr != nil || (e.Link != "" && link != e.Link) {
				issues = append(issues, Issue{Path: e.Path, Kind: "symlink", Detail: link})
			}
		case "d":
			if !info.IsDir() {
				issues = append(issues, Issue{Path: e.Path, Kind: "not_dir", Detail: ""})
			}
		case "f":
			if !info.Mode().IsRegular() {
				issues = append(issues, Issue{Path: e.Path, Kind: "not_file", Detail: ""})
				continue
			}
			if e.Size > 0 && info.Size() != e.Size {
				issues = append(issues, Issue{Path: e.Path, Kind: "size", Detail: e.Path})
			}
			if e.Mode&0o111 != 0 && info.Mode().Perm()&0o111 == 0 {
				issues = append(issues, Issue{Path: e.Path, Kind: "mode", Detail: e.Path})
			}
			if deep && e.Hash != "" {
				if sum, herr := util.SHA256File(p); herr != nil || sum != e.Hash {
					issues = append(issues, Issue{Path: e.Path, Kind: "hash", Detail: e.Path})
				}
			}
		}
	}
	return issues
}

func Paths(issues []Issue) map[string]bool {
	out := make(map[string]bool, len(issues))
	for _, i := range issues {
		if i.Kind == "missing" || i.Kind == "size" || i.Kind == "hash" || i.Kind == "mode" || i.Kind == "not_file" || i.Kind == "not_dir" || i.Kind == "symlink" {
			out[i.Path] = true
		}
	}
	return out
}

type Summary struct {
	Total   int
	Missing int
	Changed int
	Other   int
}

func Summarize(issues []Issue) Summary {
	var s Summary
	s.Total = len(issues)
	for _, i := range issues {
		switch i.Kind {
		case "missing":
			s.Missing++
		case "size", "hash":
			s.Changed++
		default:
			s.Other++
		}
	}
	return s
}
