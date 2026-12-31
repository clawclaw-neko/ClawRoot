package mirror

import (
	"fmt"
	"regexp"
	"sort"
	"strings"

	"clawroot/internal/catalog"
)

var msys2Re = regexp.MustCompile(`msys2-base-x86_64-(\d{8})\.tar\.xz`)

// msys2Candidate describes where a mirror publishes MSYS2 base archives.
type msys2Candidate struct {
	base string
	path string
	id   string
}

func msys2Candidates(providers []catalog.Provider) []msys2Candidate {
	seen := map[string]bool{}
	var bases []msys2Candidate
	for _, p := range providers {
		if p.Base == "" || seen[p.Base] {
			continue
		}
		seen[p.Base] = true
		bases = append(bases, msys2Candidate{base: strings.TrimRight(p.Base, "/"), path: "/msys2/distrib/x86_64/", id: p.ID})
	}
	// The official repository serves the base archive under /distrib/x86_64/,
	// while the Chinese mirrors currently expose it under /msys2/distrib/x86_64/.
	bases = append(bases, msys2Candidate{base: "https://repo.msys2.org", path: "/distrib/x86_64/", id: "msys2"})
	return bases
}

// ResolveMSYS2 finds the newest MSYS2 base archive on the configured mirrors.
func ResolveMSYS2(providers []catalog.Provider, opts Options, logf func(string, ...any)) (*Image, error) {
	if logf == nil {
		logf = func(string, ...any) {}
	}
	bases := msys2Candidates(providers)

	var lastErr error
	for _, c := range bases {
		dir := c.base + c.path
		body, err := fetch(dir, opts)
		if err != nil {
			lastErr = err
			logf("  probe %s failed: %v", c.id, err)
			continue
		}
		type release struct {
			file string
			date string
		}
		var releases []release
		for _, m := range msys2Re.FindAllStringSubmatch(body, -1) {
			releases = append(releases, release{file: m[0], date: m[1]})
		}
		if len(releases) == 0 {
			lastErr = fmt.Errorf("%s: no msys2-base archive", dir)
			continue
		}
		sort.Slice(releases, func(i, j int) bool { return releases[i].date > releases[j].date })
		pick := releases[0]
		url := dir + pick.file
		size, _ := Head(url, opts)
		logf("  msys2 %s from %s", pick.date, c.id)
		return &Image{
			Distro:   "msys2",
			Release:  "base",
			Arch:     "x86_64",
			Date:     pick.date,
			URL:      url,
			Mirror:   strings.TrimRight(dir, "/"),
			Provider: c.id,
			Size:     size,
		}, nil
	}
	if lastErr == nil {
		lastErr = fmt.Errorf("no msys2 mirror reachable")
	}
	return nil, lastErr
}
