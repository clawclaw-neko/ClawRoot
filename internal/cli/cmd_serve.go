package cli

import (
	"flag"

	"clawroot/internal/server"
)

func cmdServe(args []string) int {
	fs := flag.NewFlagSet("serve", flag.ContinueOnError)
	port := fs.Int("port", 0, "listen port")
	token := fs.String("token", "", "api token")
	if err := fs.Parse(args); err != nil {
		return 2
	}
	if err := server.Run(*port, *token); err != nil {
		errf("%v", err)
		return 1
	}
	return 0
}
