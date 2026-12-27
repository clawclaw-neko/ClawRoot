package cli

import (
	"fmt"
	"sort"

	"clawroot/internal/config"
	"clawroot/internal/i18n"
	"clawroot/internal/util"
)

func cmdConfig(args []string) int {
	cfg, err := config.Load()
	if err != nil {
		errf("%v", err)
		return 1
	}
	if len(args) == 0 || args[0] == "list" || args[0] == "show" {
		if len(args) > 0 && args[0] == "show" {
			return showConfig(cfg)
		}
		keys := config.Keys()
		sort.Strings(keys)
		rows := make([][]string, 0, len(keys))
		for _, k := range keys {
			v, _ := config.Get(cfg, k)
			rows = append(rows, []string{k, v})
		}
		fmt.Printf("%s %s\n\n", bold("configuration"), dim(config.Path()))
		table([]string{"KEY", "VALUE"}, rows)
		return 0
	}
	switch args[0] {
	case "get":
		if len(args) < 2 {
			errf("usage: clawroot config get <key>")
			return 2
		}
		v, gerr := config.Get(cfg, args[1])
		if gerr != nil {
			errf("%v", gerr)
			return 1
		}
		fmt.Println(v)
		return 0
	case "set":
		if len(args) < 2 {
			errf("usage: clawroot config set <key> <value>")
			return 2
		}
		value := ""
		if len(args) > 2 {
			value = args[2]
		}
		if err := config.Set(&cfg, args[1], value); err != nil {
			errf("%v", err)
			return 1
		}
		if err := config.Save(cfg); err != nil {
			errf("%v", err)
			return 1
		}
		okf("%s", i18n.T("config.saved", args[1], value))
		return 0
	case "unset":
		if len(args) < 2 {
			errf("usage: clawroot config unset <key>")
			return 2
		}
		if err := config.Set(&cfg, args[1], ""); err != nil {
			errf("%v", err)
			return 1
		}
		if err := config.Save(cfg); err != nil {
			errf("%v", err)
			return 1
		}
		okf("reset %s", args[1])
		return 0
	case "path":
		fmt.Println(config.Path())
		return 0
	case "reset":
		if err := config.Save(config.Default()); err != nil {
			errf("%v", err)
			return 1
		}
		okf("configuration restored to defaults")
		return 0
	}
	errf("usage: clawroot config [list|get|set|unset|path|reset]")
	return 2
}

func showConfig(cfg config.Config) int {
	fmt.Printf("home: %s\n", util.HomeDir())
	fmt.Printf("config: %s\n", config.Path())
	fmt.Printf("region: %s\n", cfg.Region)
	fmt.Printf("providers: %v\n", cfg.Providers)
	fmt.Printf("integrity_check: %v\n", cfg.IntegrityCheck)
	fmt.Printf("integrity_deep: %v\n", cfg.IntegrityDeep)
	fmt.Printf("auto_repair: %v\n", cfg.AutoRepair)
	fmt.Printf("download_retries: %d\n", cfg.DownloadRetries)
	fmt.Printf("drive_dir: %s\n", cfg.DriveDir)
	fmt.Printf("drive_mode: %s\n", cfg.DriveMode)
	fmt.Printf("auto_drive: %v\n", cfg.AutoDrive)
	return 0
}
