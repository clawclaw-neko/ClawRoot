package cli

import (
	"encoding/json"
	"fmt"

	"clawroot/internal/container"
	"clawroot/internal/i18n"
)

func cmdCheck(args []string) int {
	deep, pkg, jsonOut := false, false, false
	name := ""
	for _, a := range args {
		switch a {
		case "--deep":
			deep = true
		case "--pkg", "--packages":
			pkg = true
		case "--json":
			jsonOut = true
		default:
			if name == "" {
				name = a
			}
		}
	}
	if name == "" {
		errf("usage: clawroot check <name> [--deep] [--pkg]")
		return 2
	}
	c, err := container.Load(name)
	if err != nil {
		errf("%s", i18n.T("err.container_missing", name))
		return 1
	}
	res, cerr := c.Check(container.CheckOptions{Deep: deep, Packages: pkg})
	if cerr != nil {
		errf("%v", cerr)
		return 1
	}
	if jsonOut {
		data, _ := json.MarshalIndent(res, "", "  ")
		fmt.Println(string(data))
		if !res.OK {
			return 1
		}
		return 0
	}
	fmt.Printf("%s %s\n\n", bold("integrity report"), c.Summary())
	fmt.Printf("  metadata %s   manifest %s   cache %s   state %s\n",
		tick(res.HasMeta), tick(res.HasManifest), tick(res.HasTarball), stateWord(res.Running))
	fmt.Printf("  files checked %d, missing %s, changed %s, other %s\n",
		res.Total, countWord(res.Missing), countWord(res.Changed), countWord(res.Other))
	for _, msg := range res.Mesg {
		warnf("%s", msg)
	}
	limit := len(res.Issues)
	if limit > 20 {
		limit = 20
	}
	for i := 0; i < limit; i++ {
		iss := res.Issues[i]
		fmt.Printf("  %s %-10s %s\n", dim("-"), iss.Kind, iss.Path)
	}
	if len(res.Issues) > limit {
		fmt.Printf("  %s\n", dim(fmt.Sprintf("... %d more", len(res.Issues)-limit)))
	}
	for _, p := range res.PkgIssues {
		fmt.Printf("  %s %s\n", dim("pkg"), p)
	}
	if res.OK {
		okf("%s", i18n.T("check.ok", c.Name))
		return 0
	}
	errf("%s", i18n.T("check.issues", res.Total))
	fmt.Printf("\n%s\n", dim("fix with: clawroot repair "+c.Name))
	return 1
}

func tick(v bool) string {
	if v {
		return green("yes")
	}
	return red("no")
}

func stateWord(running bool) string {
	if running {
		return green("running")
	}
	return dim("stopped")
}

func countWord(n int) string {
	if n == 0 {
		return green("0")
	}
	return red(fmt.Sprint(n))
}

func cmdRepair(args []string) int {
	name := ""
	base := true
	var only []string
	for i := 0; i < len(args); i++ {
		switch args[i] {
		case "--path", "-p":
			if i+1 < len(args) {
				only = append(only, args[i+1])
				i++
			}
		case "--no-base":
			base = false
		default:
			if name == "" {
				name = args[i]
			}
		}
	}
	if name == "" {
		errf("usage: clawroot repair <name> [--path P]")
		return 2
	}
	c, err := container.Load(name)
	if err != nil {
		errf("%s", i18n.T("err.container_missing", name))
		return 1
	}
	step(i18n.T("repair.started", name))
	n, rerr := c.Repair(container.RepairOptions{Only: only, Base: base})
	if rerr != nil {
		errf("%v", rerr)
		return 1
	}
	if n == 0 {
		okf("no damaged files found, base configuration refreshed")
		return 0
	}
	okf("%s", i18n.T("repair.done", n))
	return 0
}

func cmdComplete(args []string) int {
	name := ""
	download := false
	for _, a := range args {
		switch a {
		case "--download", "-d":
			download = true
		default:
			if name == "" {
				name = a
			}
		}
	}
	if name == "" {
		errf("usage: clawroot complete <name> [--download]")
		return 2
	}
	c, err := container.Load(name)
	if err != nil {
		errf("%s", i18n.T("err.container_missing", name))
		return 1
	}
	step("completing files for " + name)
	n, cerr := c.Complete(download, func(f string, a ...any) { fmt.Println(dim(fmt.Sprintf(f, a...))) })
	if cerr != nil {
		errf("%v", cerr)
		return 1
	}
	okf("%s", i18n.T("complete.done", n))
	return 0
}
