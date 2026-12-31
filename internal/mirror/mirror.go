package mirror

import (
	"fmt"
	"io"
	"net/http"
	"net/url"
	"regexp"
	"sort"
	"strings"
	"time"

	"clawroot/internal/catalog"
)

type Image struct {
	Distro   string `json:"distro"`
	Release  string `json:"release"`
	Arch     string `json:"arch"`
	Date     string `json:"date"`
	URL      string `json:"url"`
	Mirror   string `json:"mirror"`
	Provider string `json:"provider"`
	Size     int64  `json:"size"`
}

type Options struct {
	Timeout time.Duration
	Retries int
	Client  *http.Client
	Log     func(string, ...any)
}

var (
	hrefRe  = regexp.MustCompile(`href="([^"]+)"`)
	dateRe  = regexp.MustCompile(`^\d{8}_\d{2}:\d{2}$`)
	slashRe = regexp.MustCompile(`/+$`)
)

func client(opts Options) *http.Client {
	if opts.Client != nil {
		return opts.Client
	}
	t := opts.Timeout
	if t <= 0 {
		t = 25 * time.Second
	}
	return &http.Client{Timeout: t}
}

func retries(opts Options) int {
	if opts.Retries > 0 {
		return opts.Retries
	}
	return 3
}

func fetch(rawurl string, opts Options) (string, error) {
	cl := client(opts)
	var last error
	for attempt := 0; attempt < retries(opts); attempt++ {
		if attempt > 0 {
			time.Sleep(time.Duration(attempt) * 700 * time.Millisecond)
		}
		req, err := http.NewRequest(http.MethodGet, rawurl, nil)
		if err != nil {
			return "", err
		}
		req.Header.Set("User-Agent", "clawroot/1.0")
		resp, err := cl.Do(req)
		if err != nil {
			last = err
			continue
		}
		body, err := io.ReadAll(io.LimitReader(resp.Body, 4<<20))
		resp.Body.Close()
		if err != nil {
			last = err
			continue
		}
		if resp.StatusCode != http.StatusOK {
			last = fmt.Errorf("%s: http %d", rawurl, resp.StatusCode)
			continue
		}
		return string(body), nil
	}
	if last == nil {
		last = fmt.Errorf("%s: unreachable", rawurl)
	}
	return "", last
}

func Head(rawurl string, opts Options) (int64, bool) {
	cl := client(opts)
	req, err := http.NewRequest(http.MethodHead, rawurl, nil)
	if err != nil {
		return 0, false
	}
	req.Header.Set("User-Agent", "clawroot/1.0")
	resp, err := cl.Do(req)
	if err != nil {
		return 0, false
	}
	defer resp.Body.Close()
	io.Copy(io.Discard, io.LimitReader(resp.Body, 1))
	if resp.StatusCode != http.StatusOK {
		return 0, false
	}
	return resp.ContentLength, true
}

func parseDirs(body string) []string {
	var out []string
	for _, m := range hrefRe.FindAllStringSubmatch(body, -1) {
		ref := m[1]
		if strings.Contains(ref, "?") || strings.HasPrefix(ref, "/") || strings.HasPrefix(ref, "http") {
			continue
		}
		decoded, err := url.PathUnescape(ref)
		if err != nil {
			continue
		}
		decoded = slashRe.ReplaceAllString(decoded, "")
		if decoded == "" || decoded == "." || decoded == ".." {
			continue
		}
		out = append(out, decoded)
	}
	return out
}

func Releases(p catalog.Provider, lxcName, arch string) ([]string, error) {
	base := strings.TrimRight(p.LXC, "/")
	body, err := fetch(base+"/images/"+lxcName+"/", Options{})
	if err != nil {
		return nil, err
	}
	names := parseDirs(body)
	out := make([]string, 0, len(names))
	for _, n := range names {
		if n == "meta" || strings.Contains(n, "/") {
			continue
		}
		out = append(out, n)
	}
	sort.Strings(out)
	return out, nil
}

func Dates(p catalog.Provider, lxcName, release, arch string) ([]string, error) {
	base := strings.TrimRight(p.LXC, "/")
	body, err := fetch(base+"/images/"+lxcName+"/"+release+"/"+arch+"/default/", Options{})
	if err != nil {
		return nil, err
	}
	var out []string
	for _, n := range parseDirs(body) {
		if dateRe.MatchString(n) {
			out = append(out, n)
		}
	}
	sort.Strings(out)
	return out, nil
}

func OrderReleases(prefer []string, avail []string) []string {
	seen := map[string]bool{}
	var out []string
	for _, p := range prefer {
		if seen[p] {
			continue
		}
		seen[p] = true
		out = append(out, p)
	}
	rest := make([]string, 0, len(avail))
	for _, a := range avail {
		if seen[a] {
			continue
		}
		rest = append(rest, a)
	}
	sort.Sort(sort.Reverse(sort.StringSlice(rest)))
	return append(out, rest...)
}

func Resolve(d *catalog.Distro, release, arch string, providers []catalog.Provider, opts Options, maxDates int) (*Image, error) {
	if maxDates <= 0 {
		maxDates = 4
	}
	var failures []string
	for _, p := range providers {
		if p.LXC == "" {
			continue
		}
		rels := []string{release}
		if release == "" {
			avail, err := Releases(p, d.LXC, arch)
			if err == nil {
				rels = OrderReleases(d.Prefer, avail)
			} else {
				rels = d.Prefer
			}
		}
		for _, rel := range rels {
			if rel == "" {
				continue
			}
			if opts.Log != nil {
				opts.Log("  probe %s %s/%s", p.ID, d.ID, rel)
			}
			dates, err := Dates(p, d.LXC, rel, arch)
			if err != nil {
				failures = append(failures, fmt.Sprintf("%s %s/%s: %v", p.ID, d.ID, rel, err))
				continue
			}
			if len(dates) == 0 {
				failures = append(failures, fmt.Sprintf("%s %s/%s: no build", p.ID, d.ID, rel))
				continue
			}
			start := len(dates) - 1
			var picks []string
			for i := start; i >= 0 && len(picks) < maxDates; i-- {
				picks = append(picks, dates[i])
			}
			for _, date := range picks {
				u := strings.TrimRight(p.LXC, "/") + "/images/" + d.LXC + "/" + rel + "/" + arch + "/default/" + date + "/rootfs.tar.xz"
				if size, ok := Head(u, opts); ok && size > 0 {
					return &Image{
						Distro:   d.ID,
						Release:  rel,
						Arch:     arch,
						Date:     date,
						URL:      u,
						Mirror:   strings.TrimRight(p.LXC, "/"),
						Provider: p.ID,
						Size:     size,
					}, nil
				}
				failures = append(failures, fmt.Sprintf("%s %s/%s@%s: not synced", p.ID, d.ID, rel, date))
			}
		}
	}
	if len(failures) > 12 {
		failures = failures[:12]
	}
	return nil, fmt.Errorf("no usable image found:\n  %s", strings.Join(failures, "\n  "))
}
