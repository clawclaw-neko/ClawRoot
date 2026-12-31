// Package netcheck provides a quick DNS and mirror connectivity diagnosis.
package netcheck

import (
	"context"
	"fmt"
	"net"
	"net/http"
	"net/url"
	"os"
	"runtime"
	"strings"
	"sync"
	"time"

	"clawroot/internal/catalog"
	"clawroot/internal/config"
	"clawroot/internal/container"
	"clawroot/internal/netfix"
)

// ProviderResult is the outcome of probing one mirror provider.
type ProviderResult struct {
	ID        string `json:"id"`
	Name      string `json:"name"`
	Region    string `json:"region"`
	Host      string `json:"host"`
	URL       string `json:"url"`
	OK        bool   `json:"ok"`
	LatencyMS int64  `json:"latency_ms"`
	Error     string `json:"error,omitempty"`
}

// Report is the result of a network diagnostic run.
type Report struct {
	Platform  string           `json:"platform"`
	Region    string           `json:"region"`
	CheckedAt string           `json:"checked_at"`
	DNSMode   string           `json:"dns_mode"`
	DNS       []string         `json:"dns,omitempty"`
	Providers []ProviderResult `json:"providers"`
}

func resolverInfo() (string, []string) {
	if data, err := os.ReadFile("/etc/resolv.conf"); err == nil {
		var servers []string
		for _, line := range strings.Split(string(data), "\n") {
			fields := strings.Fields(line)
			if len(fields) >= 2 && fields[0] == "nameserver" {
				servers = append(servers, fields[1])
			}
		}
		if len(servers) > 0 {
			return "system", servers
		}
	}
	if servers := netfix.FallbackServers(); len(servers) > 0 {
		return "android-fallback", servers
	}
	return "system", nil
}

func providerURL(p catalog.Provider) string {
	if p.LXC != "" {
		return strings.TrimRight(p.LXC, "/")
	}
	return strings.TrimRight(p.Base, "/")
}

func probeProvider(p catalog.Provider) ProviderResult {
	base := providerURL(p)
	res := ProviderResult{ID: p.ID, Name: p.Name, Region: p.Region, URL: base}
	u, err := url.Parse(base)
	if err != nil || u.Hostname() == "" {
		res.Error = "invalid mirror URL"
		return res
	}
	res.Host = u.Hostname()
	start := time.Now()
	ctx, cancel := context.WithTimeout(context.Background(), 6*time.Second)
	_, err = net.DefaultResolver.LookupHost(ctx, res.Host)
	cancel()
	if err != nil {
		res.Error = "DNS: " + err.Error()
		return res
	}
	req, err := http.NewRequest(http.MethodHead, base+"/", nil)
	if err != nil {
		res.Error = err.Error()
		return res
	}
	req.Header.Set("User-Agent", "clawroot/1.0")
	cl := &http.Client{Timeout: 8 * time.Second}
	resp, err := cl.Do(req)
	if err != nil {
		res.Error = "connect: " + err.Error()
		return res
	}
	resp.Body.Close()
	if resp.StatusCode >= 400 {
		res.Error = fmt.Sprintf("http %d", resp.StatusCode)
		return res
	}
	res.OK = true
	res.LatencyMS = time.Since(start).Milliseconds()
	return res
}

// Run probes every configured mirror host in parallel and reports the real
// DNS/connection error for each one.
func Run() Report {
	cfg, _ := config.Load()
	cat, err := catalog.Load()
	report := Report{
		Platform:  runtime.GOOS,
		Region:    container.EffectiveRegion(cfg),
		CheckedAt: time.Now().Format(time.RFC3339),
	}
	report.DNSMode, report.DNS = resolverInfo()
	if err != nil || cat == nil {
		return report
	}
	providers := cat.Providers
	results := make([]ProviderResult, len(providers))
	var wg sync.WaitGroup
	for i, p := range providers {
		wg.Add(1)
		go func(i int, p catalog.Provider) {
			defer wg.Done()
			results[i] = probeProvider(p)
		}(i, p)
	}
	wg.Wait()
	report.Providers = results
	return report
}

// Text renders a human-readable report for CLI and desktop dialogs.
func (r Report) Text() string {
	var b strings.Builder
	fmt.Fprintf(&b, "platform: %s\nregion: %s\n", r.Platform, r.Region)
	if len(r.DNS) == 0 {
		b.WriteString("DNS: system resolver\n")
	} else {
		fmt.Fprintf(&b, "DNS (%s): %s\n", r.DNSMode, strings.Join(r.DNS, ", "))
	}
	for _, p := range r.Providers {
		status := "ok"
		if !p.OK {
			status = "fail"
		}
		fmt.Fprintf(&b, "%-8s %-4s %5dms  %s", p.ID, status, p.LatencyMS, p.URL)
		if p.Error != "" {
			b.WriteString("  — " + p.Error)
		}
		b.WriteByte('\n')
	}
	return b.String()
}
