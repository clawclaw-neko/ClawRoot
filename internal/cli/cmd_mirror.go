package cli

import (
	"encoding/json"
	"fmt"
	"time"

	"clawroot/internal/catalog"
	"clawroot/internal/config"
	"clawroot/internal/mirror"
)

func cmdMirror(args []string) int {
	cat, err := catalog.Load()
	if err != nil {
		errf("%v", err)
		return 1
	}
	cfg, _ := config.Load()
	sub := "list"
	if len(args) > 0 {
		sub = args[0]
	}
	switch sub {
	case "list":
		rows := make([][]string, 0, len(cat.Providers))
		for _, p := range cat.Providers {
			rows = append(rows, []string{p.ID, p.Name, p.Region, orDash(p.LXC)})
		}
		table([]string{"ID", "NAME", "REGION", "IMAGE BASE"}, rows)
		fmt.Printf("\n%s\n", dim("select with: clawroot config set providers tuna,nju"))
		return 0
	case "test":
		opts := mirror.Options{Timeout: 20 * time.Second, Retries: 1}
		rows := make([][]string, 0, len(cat.Providers))
		for _, p := range cat.Providers {
			if p.LXC == "" {
				rows = append(rows, []string{p.ID, "repo only", "-", "-"})
				continue
			}
			start := time.Now()
			_, lerr := mirror.Releases(p, "alpine", catalog.Arch())
			ms := time.Since(start).Milliseconds()
			status := green("ok")
			if lerr != nil {
				status = red("fail")
			}
			rows = append(rows, []string{p.ID, status, fmt.Sprintf("%dms", ms), p.LXC})
		}
		_ = opts
		table([]string{"ID", "STATUS", "LATENCY", "BASE"}, rows)
		return 0
	case "use":
		if len(args) < 2 {
			errf("usage: clawroot mirror use <id>[,id2,...]")
			return 2
		}
		ids := []string{}
		for _, a := range args[1:] {
			ids = append(ids, a)
		}
		if err := config.Set(&cfg, "providers", joinCSV(ids)); err != nil {
			errf("%v", err)
			return 1
		}
		if err := config.Save(cfg); err != nil {
			errf("%v", err)
			return 1
		}
		okf("mirror order set to %s", joinCSV(ids))
		return 0
	case "json":
		data, _ := json.MarshalIndent(cat.Providers, "", "  ")
		fmt.Println(string(data))
		return 0
	}
	errf("usage: clawroot mirror [list|test|use|json]")
	return 2
}

func orDash(s string) string {
	if s == "" {
		return "-"
	}
	return s
}

func joinCSV(items []string) string {
	out := ""
	for i, it := range items {
		if i > 0 {
			out += ","
		}
		out += it
	}
	return out
}
