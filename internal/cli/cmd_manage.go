package cli

import (
	"encoding/json"
	"flag"
	"fmt"
	"path/filepath"

	"clawroot/internal/container"
	"clawroot/internal/i18n"
	"clawroot/internal/util"
)

func cmdRemove(args []string) int {
	fs := flag.NewFlagSet("remove", flag.ContinueOnError)
	force := fs.Bool("force", false, "remove even if running")
	keepCache := fs.Bool("keep-cache", true, "keep downloaded image")
	if err := fs.Parse(reorderPositional(args)); err != nil {
		return 2
	}
	if fs.NArg() == 0 {
		errf("usage: clawroot remove <name>")
		return 2
	}
	name := fs.Arg(0)
	c, err := container.Load(name)
	if err != nil {
		errf("%s", i18n.T("err.container_missing", name))
		return 1
	}
	if err := c.Remove(*force, *keepCache); err != nil {
		errf("%v", err)
		return 1
	}
	okf("%s", i18n.T("remove.done", name))
	return 0
}

func cmdReset(args []string) int {
	if len(args) == 0 {
		errf("usage: clawroot reset <name>")
		return 2
	}
	c, err := container.Load(args[0])
	if err != nil {
		errf("%s", i18n.T("err.container_missing", args[0]))
		return 1
	}
	step(i18n.T("repair.started", args[0]))
	if _, rerr := c.Reset("", func(f string, a ...any) { fmt.Println(dim(fmt.Sprintf(f, a...))) }); rerr != nil {
		errf("%v", rerr)
		return 1
	}
	okf("%s", i18n.T("install.done", args[0]))
	return 0
}

func cmdRename(args []string) int {
	if len(args) < 2 {
		errf("usage: clawroot rename <old> <new>")
		return 2
	}
	if err := container.Rename(args[0], args[1]); err != nil {
		errf("%v", err)
		return 1
	}
	okf("renamed %s -> %s", args[0], args[1])
	return 0
}

func cmdInfo(args []string) int {
	jsonOut := false
	var name string
	for _, a := range args {
		if a == "--json" {
			jsonOut = true
			continue
		}
		if name == "" {
			name = a
		}
	}
	if name == "" {
		errf("usage: clawroot info <name> [--json]")
		return 2
	}
	c, err := container.Load(name)
	if err != nil {
		errf("%s", i18n.T("err.container_missing", name))
		return 1
	}
	if jsonOut {
		data, _ := json.MarshalIndent(c.InfoMap(), "", "  ")
		fmt.Println(string(data))
		return 0
	}
	rows := [][]string{
		{"name", c.Name},
		{"distribution", c.Meta.Title},
		{"release", c.Meta.Release},
		{"architecture", c.Meta.Arch},
		{"image date", c.Meta.ImageDate},
		{"source", c.Meta.SourceURL},
		{"mirror", c.Meta.Provider},
		{"package mirror", c.Meta.RepoMirror},
		{"sha256", c.Meta.SHA256},
		{"files", fmt.Sprint(c.Meta.Files)},
		{"size", util.HumanBytes(c.Meta.TotalSize)},
		{"created", c.Meta.Created},
		{"rootfs", c.Rootfs},
		{"cached image", fmt.Sprint(c.HasTarball())},
		{"running", fmt.Sprint(c.IsRunning())},
	}
	table([]string{"KEY", "VALUE"}, rows)
	return 0
}

func cmdBackup(args []string) int {
	fs := flag.NewFlagSet("backup", flag.ContinueOnError)
	out := fs.String("o", "", "output archive")
	if err := fs.Parse(reorderPositional(args)); err != nil {
		return 2
	}
	if fs.NArg() == 0 {
		errf("usage: clawroot backup <name> [-o file]")
		return 2
	}
	c, err := container.Load(fs.Arg(0))
	if err != nil {
		errf("%s", i18n.T("err.container_missing", fs.Arg(0)))
		return 1
	}
	step("archiving " + c.Name)
	path, berr := c.Backup(*out)
	if berr != nil {
		errf("%v", berr)
		return 1
	}
	abs, _ := filepath.Abs(path)
	okf("backup written to %s", abs)
	return 0
}

func cmdRestore(args []string) int {
	fs := flag.NewFlagSet("restore", flag.ContinueOnError)
	name := fs.String("name", "", "container name")
	if err := fs.Parse(reorderPositional(args)); err != nil {
		return 2
	}
	if fs.NArg() == 0 {
		errf("usage: clawroot restore <archive> [--name N]")
		return 2
	}
	step("restoring archive")
	c, err := container.Restore(fs.Arg(0), *name)
	if err != nil {
		errf("%v", err)
		return 1
	}
	okf("restored %s", c.Name)
	return 0
}

func cmdCopy(args []string) int {
	if len(args) < 2 {
		errf("usage: clawroot copy <src> <dst>  (use name:/path for container paths)")
		return 2
	}
	if err := container.Copy(args[0], args[1]); err != nil {
		errf("%v", err)
		return 1
	}
	okf("copied %s -> %s", args[0], args[1])
	return 0
}

func cmdPs(args []string) int {
	sessions := container.Sessions()
	if len(sessions) == 0 {
		fmt.Println("no running sessions")
		return 0
	}
	rows := make([][]string, 0, len(sessions))
	for _, s := range sessions {
		rows = append(rows, []string{s.Name, fmt.Sprint(s.PID), s.Started, s.Command})
	}
	table([]string{"CONTAINER", "PID", "STARTED", "COMMAND"}, rows)
	return 0
}

func cmdKill(args []string) int {
	all := false
	name := ""
	for _, a := range args {
		if a == "--all" || a == "-a" {
			all = true
			continue
		}
		if name == "" {
			name = a
		}
	}
	if !all && name == "" {
		errf("usage: clawroot kill <name>|--all")
		return 2
	}
	n, err := container.KillSessions(name)
	if err != nil {
		errf("%v", err)
		return 1
	}
	okf("stopped %d session(s)", n)
	return 0
}
