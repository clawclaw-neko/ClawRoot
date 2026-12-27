package cli

import (
	"flag"
	"fmt"
	"strings"

	"clawroot/internal/container"
	"clawroot/internal/i18n"
)

func cmdLogin(args []string) int {
	fs := flag.NewFlagSet("login", flag.ContinueOnError)
	user := fs.String("user", "", "login user")
	workdir := fs.String("workdir", "", "working directory")
	bind := fs.String("bind", "", "extra bind mount host:guest")
	noSeccomp := fs.Bool("no-seccomp", false, "disable seccomp acceleration")
	killOnExit := fs.Bool("kill-on-exit", true, "kill processes on exit")
	if err := fs.Parse(args); err != nil {
		return 2
	}
	rest := fs.Args()
	if len(rest) == 0 {
		errf("usage: clawroot login <name> [-- command...]")
		return 2
	}
	name := rest[0]
	cmd := rest[1:]
	if len(cmd) > 0 && (cmd[0] == "--" || cmd[0] == "-") {
		cmd = cmd[1:]
	}
	c, err := container.Load(name)
	if err != nil {
		errf("%s", i18n.T("err.container_missing", name))
		return 1
	}
	var binds []string
	if *bind != "" {
		for _, b := range strings.Split(*bind, ",") {
			if s := strings.TrimSpace(b); s != "" {
				binds = append(binds, s)
			}
		}
	}
	opt := container.RunOptions{
		User:       *user,
		WorkDir:    *workdir,
		Binds:      binds,
		Command:    cmd,
		NoSeccomp:  *noSeccomp,
		KillOnExit: *killOnExit,
	}
	if len(cmd) > 0 {
		if rerr := c.Run(opt); rerr != nil {
			errf("%v", rerr)
			return 1
		}
		return 0
	}
	fmt.Printf("%s %s\n", dim("entering"), bold(c.Summary()))
	if rerr := c.Login(opt); rerr != nil {
		errf("%v", rerr)
		return 1
	}
	return 0
}

func cmdExec(args []string) int {
	if len(args) < 2 {
		errf("usage: clawroot exec <name> <command...>")
		return 2
	}
	c, err := container.Load(args[0])
	if err != nil {
		errf("%s", i18n.T("err.container_missing", args[0]))
		return 1
	}
	opt := container.RunOptions{Command: args[1:], KillOnExit: true}
	if rerr := c.Run(opt); rerr != nil {
		errf("%v", rerr)
		return 1
	}
	return 0
}
