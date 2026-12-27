package cli

import (
	"encoding/json"
	"fmt"
	"os"
	"strings"

	"clawroot/internal/catalog"
	"clawroot/internal/container"
	"clawroot/internal/util"
)

func cmdList(args []string) int {
	jsonOut := false
	for _, a := range args {
		if a == "--json" {
			jsonOut = true
		}
	}
	list, err := container.List()
	if err != nil {
		errf("%v", err)
		return 1
	}
	if jsonOut {
		out := make([]map[string]any, 0, len(list))
		for _, c := range list {
			out = append(out, c.InfoMap())
		}
		data, _ := json.MarshalIndent(map[string]any{"containers": out}, "", "  ")
		fmt.Println(string(data))
		return 0
	}
	if len(list) == 0 {
		fmt.Println("no containers yet, install one with: clawroot install debian")
		return 0
	}
	rows := make([][]string, 0, len(list))
	for _, c := range list {
		state := "stopped"
		if c.IsRunning() {
			state = "running"
		}
		rows = append(rows, []string{
			c.Name,
			c.Meta.Distro,
			c.Meta.Release,
			c.Meta.Arch,
			util.HumanBytes(c.Meta.TotalSize),
			state,
			c.Meta.Provider,
		})
	}
	table([]string{"NAME", "DISTRO", "RELEASE", "ARCH", "SIZE", "STATE", "MIRROR"}, rows)
	fmt.Printf("\n%s\n", dim("login with: clawroot login <name>"))
	return 0
}

func cmdDistros(args []string) int {
	jsonOut := false
	region := ""
	for i, a := range args {
		switch a {
		case "--json":
			jsonOut = true
		case "--region":
			if i+1 < len(args) {
				region = args[i+1]
			}
		}
	}
	cat, err := catalog.Load()
	if err != nil {
		errf("%v", err)
		return 1
	}
	_ = region
	installed := map[string]string{}
	if list, lerr := container.List(); lerr == nil {
		for _, c := range list {
			installed[c.Meta.Distro] = c.Name
		}
	}
	if jsonOut {
		data, _ := json.MarshalIndent(map[string]any{"distros": cat.Distros, "arch": catalog.Arch()}, "", "  ")
		fmt.Println(string(data))
		return 0
	}
	rows := make([][]string, 0, len(cat.Distros))
	for _, d := range cat.Distros {
		mark := ""
		if name, ok := installed[d.ID]; ok {
			mark = "installed:" + name
		}
		rows = append(rows, []string{
			d.ID,
			d.Title,
			strings.Join(d.Prefer, ","),
			d.Pkg,
			mark,
		})
	}
	fmt.Printf("%s %s\n\n", bold("available distributions"), dim("arch "+catalog.Arch()))
	table([]string{"ID", "TITLE", "RELEASES", "PACKAGES", "LOCAL"}, rows)
	fmt.Printf("\n%s\n", dim("install with: clawroot install <id>[:release]"))
	_ = os.Stdout
	return 0
}
