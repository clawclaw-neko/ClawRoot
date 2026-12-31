package cli

import (
	"encoding/json"
	"fmt"
	"os"
	"os/exec"
	"runtime"
	"strings"
	"time"

	"clawroot/internal/catalog"
	"clawroot/internal/config"
	"clawroot/internal/container"
	"clawroot/internal/extract"
	"clawroot/internal/mirror"
	"clawroot/internal/proot"
	"clawroot/internal/util"
)

type doctorItem struct {
	Name   string `json:"name"`
	Status string `json:"status"`
	Detail string `json:"detail"`
}

func cmdDoctor(args []string) int {
	jsonOut := false
	for _, a := range args {
		if a == "--json" {
			jsonOut = true
		}
	}
	items := []doctorItem{}
	add := func(name, status, detail string) {
		items = append(items, doctorItem{Name: name, Status: status, Detail: detail})
	}
	cfg, cfgErr := config.Load()
	if cfgErr != nil {
		add("config", "fail", cfgErr.Error())
	} else {
		add("config", "ok", config.Path())
	}
	if err := util.EnsureDir(util.HomeDir()); err != nil {
		add("home", "fail", err.Error())
	} else {
		add("home", "ok", util.HomeDir())
	}
	if runtime.GOOS == "windows" {
		add("runtime", "ok", "msys2 (native Windows POSIX userland)")
	} else {
		prov, perr := proot.Locate(cfg)
		if perr != nil {
			add("proot", "fail", perr.Error())
		} else {
			add("proot", "ok", prov)
			if out, err := exec.Command(prov, "--version").CombinedOutput(); err == nil || len(out) > 0 {
				first := strings.Split(strings.TrimSpace(string(out)), "\n")
				if len(first) > 0 && first[0] != "" {
					add("proot-run", "ok", util.Truncate(first[0], 40))
				}
			}
		}
	}
	add("arch", "ok", runtime.GOARCH+" -> lxc "+catalog.Arch())
	if dir := proot.TempDir(); dir != "" {
		add("proot-tmp", "ok", dir)
	} else {
		add("proot-tmp", "warn", "no writable temp dir for proot glue rootfs")
	}
	if bin := extract.XZBinary(); bin != "" {
		add("xz", "ok", bin)
	} else {
		add("xz", "warn", "xz not found, extraction falls back to slow pure-Go decoder")
	}
	if runtime.GOOS == "windows" {
		add("pty", "ok", "ConPTY")
	} else if util.Exists("/dev/ptmx") {
		add("pty", "ok", "/dev/ptmx")
	} else {
		add("pty", "warn", "missing /dev/ptmx, terminal preview unavailable")
	}
	if os.Getenv("LD_PRELOAD") != "" {
		add("ld-preload", "warn", "termux-exec detected, stripped for proot")
	}
	if avail, ok := util.DiskFree(util.HomeDir()); ok {
		add("space", "ok", util.HumanBytes(avail)+" free")
	}
	if cat, err := catalog.Load(); err == nil {
		reg := container.EffectiveRegion(cfg)
		provs := cat.ProvidersFor(reg, cfg.Providers)
		best := ""
		bestMs := int64(1 << 62)
		for _, p := range provs {
			if p.LXC == "" {
				continue
			}
			start := time.Now()
			if _, err := mirror.Releases(p, "alpine", catalog.Arch()); err == nil {
				if ms := time.Since(start).Milliseconds(); ms < bestMs {
					bestMs = ms
					best = p.ID
				}
			}
		}
		if best != "" {
			add("mirror", "ok", fmt.Sprintf("fastest %s (%dms)", best, bestMs))
		} else {
			add("mirror", "warn", "no mirror reachable right now")
		}
		add("region", "ok", reg)
	}
	total, count := container.CacheUsage()
	add("cache", "ok", fmt.Sprintf("%d image(s), %s", count, util.HumanBytes(total)))
	if jsonOut {
		data, _ := json.MarshalIndent(map[string]any{"items": items}, "", "  ")
		fmt.Println(string(data))
		return 0
	}
	rows := make([][]string, 0, len(items))
	bad := 0
	for _, it := range items {
		status := green("ok  ")
		switch it.Status {
		case "warn":
			status = yellow("warn")
		case "fail":
			status = red("fail")
			bad++
		}
		rows = append(rows, []string{status, it.Name, it.Detail})
	}
	table([]string{"STATUS", "CHECK", "DETAIL"}, rows)
	if bad > 0 {
		errf("%d check(s) failed", bad)
		return 1
	}
	return 0
}

func cmdCompletions(args []string) int {
	shell := "bash"
	if len(args) > 0 {
		shell = args[0]
	}
	cmds := []string{"list", "distros", "install", "login", "exec", "ps", "kill", "info",
		"config", "mirror", "check", "repair", "complete", "backup", "restore", "reset",
		"rename", "remove", "copy", "doctor", "drive", "mt", "serve", "docker", "netcheck", "help", "version"}
	switch shell {
	case "bash":
		fmt.Printf(`_clawroot() {
  local cur="${COMP_WORDS[COMP_CWORD]}"
  if [ "$COMP_CWORD" -eq 1 ]; then
    COMPREPLY=( $(compgen -W "%s" -- "$cur") )
    return
  fi
  COMPREPLY=( $(compgen -W "$(clawroot list 2>/dev/null | awk 'NR>1 {print $1}')" -- "$cur") )
}
complete -F _clawroot clawroot
`, strings.Join(cmds, " "))
	case "zsh":
		fmt.Printf(`#compdef clawroot
_clawroot() {
  local -a commands
  commands=(%s)
  _describe 'command' commands
}
compdef _clawroot clawroot
`, strings.Join(cmds, " "))
	case "fish":
		for _, c := range cmds {
			fmt.Printf("complete -c clawroot -n __fish_use_subcommand -a %s\n", c)
		}
	default:
		errf("supported shells: bash, zsh, fish")
		return 2
	}
	return 0
}

func ensureHome() bool {
	if err := util.EnsureDir(util.HomeDir()); err != nil {
		errf("cannot create %s: %v", util.HomeDir(), err)
		return false
	}
	return true
}
