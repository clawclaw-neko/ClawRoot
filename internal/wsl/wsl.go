// Package wsl wraps the small part of wsl.exe that ClawRoot needs on Windows.
// The package has no effect on other operating systems.
package wsl

// DistroPrefix keeps ClawRoot-managed WSL distributions separate from the
// distributions a user may have installed from the Microsoft Store.
const DistroPrefix = "ClawRoot-"

// RootfsPath returns the UNC path Windows exposes for a running WSL distro.
func RootfsPath(distro string) string {
	return `\\wsl$\` + distro + `\`
}
