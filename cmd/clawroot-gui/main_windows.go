//go:build windows

package main

import (
	"os"

	"clawroot/internal/cli"
	"clawroot/internal/desktop"
)

// The GUI binary doubles as a CLI host so the "Terminal" button can open a
// native console with the exact same engine build.
func main() {
	if len(os.Args) > 1 && os.Args[1] == "--cli" {
		os.Exit(cli.Run(os.Args[2:]))
	}
	os.Exit(desktop.Run())
}
