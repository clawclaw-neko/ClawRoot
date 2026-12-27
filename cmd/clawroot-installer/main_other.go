//go:build !windows

package main

import "fmt"

func main() {
	fmt.Println("the installer is only available for Windows")
}
