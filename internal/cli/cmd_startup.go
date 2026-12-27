package cli

import (
	"flag"
	"fmt"
	"os"
	"path/filepath"

	"clawroot/internal/container"
)

const startupRel = ".clawroot/startup.sh"

// startupPath returns the startup file inside a container rootfs.
func startupPath(name string) string {
	return filepath.Join(container.RootfsDir(name), filepath.FromSlash(startupRel))
}

// runStartup executes the startup file once inside the container. It is called
// by terminals and the GUI when a container is started.
func runStartup(name string) {
	c, err := container.Load(name)
	if err != nil {
		return
	}
	if !startupEnabled(c) {
		return
	}
	_ = c.Run(container.RunOptions{Command: []string{"/bin/sh", filepath.ToSlash("/root/" + startupRel)}, KillOnExit: false})
}

// startupEnabled reports whether the startup file should be executed.
func startupEnabled(c *container.Container) bool {
	path := filepath.Join(c.Rootfs, filepath.FromSlash(startupRel))
	info, err := os.Stat(path)
	if err != nil || info.IsDir() {
		return false
	}
	_, err = os.Stat(filepath.Join(c.Rootfs, ".clawroot", "startup.off"))
	return os.IsNotExist(err)
}

func cmdStartup(args []string) int {
	fs := flag.NewFlagSet("startup", flag.ContinueOnError)
	show := fs.Bool("show", false, "print the startup file")
	edit := fs.Bool("edit", false, "print the host path of the startup file")
	off := fs.Bool("off", false, "disable the startup file")
	on := fs.Bool("on", false, "enable the startup file")
	run := fs.Bool("run", false, "run the startup file now")
	if err := fs.Parse(args); err != nil {
		return 2
	}
	rest := fs.Args()
	if len(rest) == 0 {
		errf("usage: clawroot startup <name> [--show|--edit|--off|--on|--run]")
		return 2
	}
	name := rest[0]
	c, err := container.Load(name)
	if err != nil {
		errf("%v", err)
		return 1
	}
	path := startupPath(name)
	flagFile := filepath.Join(c.Rootfs, ".clawroot", "startup.off")
	switch {
	case *off:
		if err := os.WriteFile(flagFile, []byte("disabled\n"), 0o600); err != nil {
			errf("%v", err)
			return 1
		}
		fmt.Println(dim("startup disabled for " + name))
	case *on:
		_ = os.Remove(flagFile)
		fmt.Println(dim("startup enabled for " + name))
	case *run:
		runStartup(name)
		fmt.Println(dim("startup executed in " + name))
	case *edit:
		fmt.Println(path)
	case *show:
		data, rerr := os.ReadFile(path)
		if rerr != nil {
			fmt.Println(dim("no startup file; create " + path))
			return 0
		}
		fmt.Print(string(data))
	default:
		state := "enabled"
		if !startupEnabled(c) {
			state = "disabled"
		}
		fmt.Printf("%s  %s\n%s\n", bold(name+": startup "+state), dim(path),
			"edit the file above; it runs once when the container terminal starts")
	}
	return 0
}
