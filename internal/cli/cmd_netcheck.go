package cli

import (
	"encoding/json"
	"fmt"

	"clawroot/internal/netcheck"
)

func cmdNetcheck(args []string) int {
	jsonOut := false
	for _, a := range args {
		switch a {
		case "--json":
			jsonOut = true
		case "-h", "--help":
			fmt.Println("usage: clawroot netcheck [--json]")
			return 0
		default:
			errf("usage: clawroot netcheck [--json]")
			return 2
		}
	}
	report := netcheck.Run()
	if jsonOut {
		b, _ := json.MarshalIndent(report, "", "  ")
		fmt.Println(string(b))
		return 0
	}
	fmt.Print(report.Text())
	return 0
}
