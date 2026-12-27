package cli

import (
	"encoding/json"
	"fmt"

	"clawroot/internal/container"
	"clawroot/internal/i18n"
)

func cmdMt(args []string) int {
	if len(args) == 0 {
		errf("usage: clawroot drive <name> [--mode auto|bind|mirror] | drive list | drive eject <name>")
		return 2
	}
	switch args[0] {
	case "list", "status":
		drive, derr := container.DriveOverview()
		if derr != nil {
			errf("shared drive: %v", derr)
		}
		fmt.Printf("%s %s\n", bold("shared drive"), drive.Root)
		fmt.Printf("%s %v · %s\n\n", dim("writable:"), drive.Writable, dim(drive.DocumentURI))
		list, err := container.List()
		if err != nil {
			errf("%v", err)
			return 1
		}
		table([]string{"CONTAINER", "ROOT", "SHARED PATH", "READY", "WRITABLE"}, rows2(list))
		fmt.Printf("\n%s\n", dim("Each container is mirrored under the shared drive so file managers can open it"))
		return 0
	case "eject":
		if len(args) < 2 {
			errf("usage: clawroot drive eject <name>")
			return 2
		}
		c, err := container.Load(args[1])
		if err != nil {
			errf("%s", i18n.T("err.container_missing", args[1]))
			return 1
		}
		if err := c.MTEject(); err != nil {
			errf("%v", err)
			return 1
		}
		okf("ejected %s", args[1])
		return 0
	}
	name := args[0]
	mode := ""
	for i := 1; i < len(args); i++ {
		if (args[i] == "--mode" || args[i] == "-m") && i+1 < len(args) {
			mode = args[i+1]
			i++
		}
	}
	c, err := container.Load(name)
	if err != nil {
		errf("%s", i18n.T("err.container_missing", name))
		return 1
	}
	if mode == "" {
		st := c.MTStatus()
		data, _ := json.MarshalIndent(st, "", "  ")
		fmt.Println(string(data))
		if !st.Writable {
			fmt.Printf("%s\n", dim("shared storage is read-only: grant the all-files permission first"))
		}
		return 0
	}
	st, merr := c.MTMount(mode)
	if merr != nil {
		errf("%v", merr)
		return 1
	}
	okf("%s", st.Message)
	fmt.Printf("  %s\n", st.Target)
	fmt.Printf("  %s\n", st.DocumentURI)
	return 0
}

// rows2 builds the mt list table including the writability probe.
func rows2(list []*container.Container) [][]string {
	out := make([][]string, 0, len(list))
	for _, c := range list {
		st := c.MTStatus()
		out = append(out, []string{c.Name, boolWord(st.Rooted), st.Target, boolWord(st.Mounted), boolWord(st.Writable)})
	}
	return out
}

func boolWord(v bool) string {
	if v {
		return green("yes")
	}
	return dim("no")
}
