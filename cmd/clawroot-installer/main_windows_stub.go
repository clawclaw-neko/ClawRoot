//go:build windows && !installer

package main

import (
	"fmt"
	"os"
)

// The real setup program is produced by scripts/build-all.sh with -tags installer,
// which embeds the per-architecture payload.
func main() {
	fmt.Println("This stub must be rebuilt with -tags installer to embed the payload.")
	os.Exit(1)
}
