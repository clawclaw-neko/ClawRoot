package container

import "clawroot/internal/config"

func loadCfg() (config.Config, error) {
	return config.Load()
}
