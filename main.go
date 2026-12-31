package main

import (
	"os"

	"clawroot/internal/cli"
	_ "clawroot/internal/netfix"
)

func main() {
	os.Exit(cli.Run(os.Args[1:]))
}
