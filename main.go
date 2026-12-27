package main

import (
	"os"

	"clawroot/internal/cli"
)

func main() {
	os.Exit(cli.Run(os.Args[1:]))
}
