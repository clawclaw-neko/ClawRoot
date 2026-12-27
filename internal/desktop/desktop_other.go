//go:build !windows

package desktop

import "fmt"

// Run is only available in the Windows build.
func Run() int {
	fmt.Println("the desktop GUI is only available on Windows")
	return 1
}
