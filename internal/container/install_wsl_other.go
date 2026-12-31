//go:build !windows

package container

import (
	"fmt"

	"clawroot/internal/catalog"
	"clawroot/internal/config"
	"clawroot/internal/mirror"
)

// installWSL is only implemented on Windows.
func installWSL(name string, d *catalog.Distro, img *mirror.Image, tarPath, sum string, cfg config.Config, opts InstallOptions) (*Container, error) {
	return nil, fmt.Errorf("WSL containers are only available on Windows")
}
