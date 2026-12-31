package cli

import (
	"fmt"
	"os"
	"strings"

	"clawroot/internal/i18n"
)

const Version = "1.0.1"

var commands = map[string]func([]string) int{
	"help":        cmdHelp,
	"version":     cmdVersion,
	"list":        cmdList,
	"ls":          cmdList,
	"distros":     cmdDistros,
	"available":   cmdDistros,
	"install":     cmdInstall,
	"remove":      cmdRemove,
	"rm":          cmdRemove,
	"uninstall":   cmdRemove,
	"login":       cmdLogin,
	"exec":        cmdExec,
	"run":         cmdExec,
	"ps":          cmdPs,
	"kill":        cmdKill,
	"info":        cmdInfo,
	"config":      cmdConfig,
	"mirror":      cmdMirror,
	"check":       cmdCheck,
	"repair":      cmdRepair,
	"complete":    cmdComplete,
	"backup":      cmdBackup,
	"restore":     cmdRestore,
	"reset":       cmdReset,
	"rename":      cmdRename,
	"copy":        cmdCopy,
	"doctor":      cmdDoctor,
	"mt":          cmdMt,
	"drive":       cmdMt,
	"serve":       cmdServe,
	"docker":      cmdDocker,
	"netcheck":    cmdNetcheck,
	"startup":     cmdStartup,
	"completions": cmdCompletions,
}

func Run(args []string) int {
	if len(args) == 0 {
		return cmdHelp(nil)
	}
	if strings.HasPrefix(args[0], "-") {
		switch args[0] {
		case "-h", "--help":
			return cmdHelp(nil)
		case "-v", "--version":
			return cmdVersion(nil)
		case "--lang":
			if len(args) > 1 {
				i18n.Lang = args[1]
				args = args[2:]
			}
		}
	}
	if len(args) == 0 {
		return cmdHelp(nil)
	}
	fn, ok := commands[args[0]]
	if !ok {
		fmt.Fprintf(os.Stderr, "%s\n", i18n.T("err.unknown_command", args[0]))
		fmt.Fprintf(os.Stderr, "run 'clawroot help' for usage\n")
		return 2
	}
	return fn(args[1:])
}
