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
	if len(os.Args) > 1 {
		switch os.Args[1] {
		case "--cli":
			os.Exit(cli.Run(os.Args[2:]))
		case "--smoke":
			os.Exit(desktop.Smoke())
		}
	}
	os.Exit(desktop.Run())
}
