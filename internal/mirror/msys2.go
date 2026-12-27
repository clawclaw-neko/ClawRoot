package mirror

import (
	"fmt"
	"regexp"
	"sort"
	"strings"

	"clawroot/internal/catalog"
)

var msys2Re = regexp.MustCompile(`msys2-base-x86_64-(\d{8})\.tar\.xz`)

// ResolveMSYS2 finds the newest MSYS2 base archive on the configured mirrors.
func ResolveMSYS2(providers []catalog.Provider, opts Options, logf func(string, ...any)) (*Image, error) {
	if logf == nil {
		logf = func(string, ...any) {}
	}
	seen := map[string]bool{}
	type candidate struct {
		base string
		id   string
	}
	var bases []candidate
	for _, p := range providers {
		if p.Base == "" || seen[p.Base] {
			continue
		}
		seen[p.Base] = true
		bases = append(bases, candidate{base: strings.TrimRight(p.Base, "/"), id: p.ID})
	}
	bases = append(bases, candidate{base: "https://repo.msys2.org", id: "msys2"})

	var lastErr error
	for _, c := range bases {
		dir := c.base + "/msys2/distrib/x86_64/"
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
