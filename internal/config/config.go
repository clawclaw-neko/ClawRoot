package config

import (
	"encoding/json"
	"fmt"
	"os"
	"path/filepath"
	"strconv"
	"strings"

	"clawroot/internal/util"
)

// Config is the persisted engine configuration (~/.clawroot/config.json).
type Config struct {
	Region          string   `json:"region"`
	Providers       []string `json:"providers"`
	IntegrityCheck  bool     `json:"integrity_check"`
	IntegrityDeep   bool     `json:"integrity_deep"`
	AutoRepair      bool     `json:"auto_repair"`
	KeepCache       bool     `json:"keep_cache"`
	DownloadRetries int      `json:"download_retries"`
	DownloadTimeout int      `json:"download_timeout"`
	Binds           []string `json:"binds"`
	Env             []string `json:"env"`
	ExposeSdcard    bool     `json:"expose_sdcard"`
	Locale          string   `json:"locale"`
	DefaultShell    string   `json:"default_shell"`
	DefaultUser     string   `json:"default_user"`
	NoSeccomp       bool     `json:"no_seccomp"`
	CacheMaxSize    string   `json:"cache_max_size"`
	ProotPath       string   `json:"proot_path"`
	AppPort         int      `json:"app_port"`
	AppToken        string   `json:"app_token"`
	DriveDir        string   `json:"drive_dir"`
	DriveMode       string   `json:"drive_mode"`
	AutoDrive       bool     `json:"auto_drive"`
	Theme           string   `json:"theme"`
}

func Default() Config {
	return Config{
		Region:          "auto",
		Providers:       nil,
		IntegrityCheck:  true,
		IntegrityDeep:   false,
		AutoRepair:      false,
		KeepCache:       true,
		DownloadRetries: 3,
		DownloadTimeout: 60,
		Binds:           nil,
		Env:             nil,
		ExposeSdcard:    false,
		Locale:          "",
		DefaultShell:    "/bin/bash",
		DefaultUser:     "root",
		NoSeccomp:       true,
		CacheMaxSize:    "8G",
		ProotPath:       "",
		AppPort:         8760,
		AppToken:        "",
		DriveDir:        "/storage/emulated/0/Download/ClawRoot",
		DriveMode:       "auto",
		AutoDrive:       true,
		Theme:           "system",
	}
}

func Path() string {
	return filepath.Join(util.HomeDir(), "config.json")
}

func Load() (Config, error) {
	cfg := Default()
	data, err := os.ReadFile(Path())
	if err != nil {
		if os.IsNotExist(err) {
			return cfg, nil
		}
		return cfg, err
	}
	if err := json.Unmarshal(data, &cfg); err != nil {
		return Default(), fmt.Errorf("invalid config: %w", err)
	}
	cfg.normalize()
	return cfg, nil
}

func (c *Config) normalize() {
	if c.Region == "" {
		c.Region = "auto"
	}
	if c.DownloadRetries <= 0 {
		c.DownloadRetries = 3
	}
	if c.DownloadTimeout <= 0 {
		c.DownloadTimeout = 60
	}
	if c.CacheMaxSize == "" {
		c.CacheMaxSize = "8G"
	}
	if c.AppPort == 0 {
		c.AppPort = 8760
	}
	if c.DriveDir == "" {
		c.DriveDir = "/storage/emulated/0/Download/ClawRoot"
	}
	if c.DriveMode == "" {
		c.DriveMode = "auto"
	}
	if c.DriveMode != "auto" && c.DriveMode != "bind" && c.DriveMode != "mirror" && c.DriveMode != "off" {
		c.DriveMode = "auto"
	}
	if c.Theme != "dark" && c.Theme != "light" && c.Theme != "system" {
		c.Theme = "system"
	}
}

func Save(c Config) error {
	c.normalize()
	data, err := json.MarshalIndent(c, "", "  ")
	if err != nil {
		return err
	}
	data = append(data, '\n')
	return util.AtomicWrite(Path(), data, 0o600)
}

func Keys() []string {
	return []string{
		"region", "providers", "integrity_check", "integrity_deep", "auto_repair",
		"keep_cache", "download_retries", "download_timeout", "binds", "env",
		"expose_sdcard", "locale", "default_shell", "default_user", "no_seccomp",
		"cache_max_size", "proot_path", "app_port", "app_token", "drive_dir",
		"drive_mode", "auto_drive", "theme",
	}
}

func Get(c Config, key string) (string, error) {
	switch key {
	case "region":
		return c.Region, nil
	case "providers":
		return strings.Join(c.Providers, ","), nil
	case "integrity_check":
		return strconv.FormatBool(c.IntegrityCheck), nil
	case "integrity_deep":
		return strconv.FormatBool(c.IntegrityDeep), nil
	case "auto_repair":
		return strconv.FormatBool(c.AutoRepair), nil
	case "keep_cache":
		return strconv.FormatBool(c.KeepCache), nil
	case "download_retries":
		return strconv.Itoa(c.DownloadRetries), nil
	case "download_timeout":
		return strconv.Itoa(c.DownloadTimeout), nil
	case "binds":
		return strings.Join(c.Binds, ","), nil
	case "env":
		return strings.Join(c.Env, ","), nil
	case "expose_sdcard":
		return strconv.FormatBool(c.ExposeSdcard), nil
	case "locale":
		return c.Locale, nil
	case "default_shell":
		return c.DefaultShell, nil
	case "default_user":
		return c.DefaultUser, nil
	case "no_seccomp":
		return strconv.FormatBool(c.NoSeccomp), nil
	case "cache_max_size":
		return c.CacheMaxSize, nil
	case "proot_path":
		return c.ProotPath, nil
	case "app_port":
		return strconv.Itoa(c.AppPort), nil
	case "app_token":
		return c.AppToken, nil
	case "drive_dir":
		return c.DriveDir, nil
	case "drive_mode":
		return c.DriveMode, nil
	case "auto_drive":
		return strconv.FormatBool(c.AutoDrive), nil
	case "theme":
		return c.Theme, nil
	}
	return "", fmt.Errorf("unknown key: %s", key)
}

func Set(c *Config, key, value string) error {
	boolVal := func() (bool, error) { return strconv.ParseBool(strings.ToLower(value)) }
	intVal := func(def int) (int, error) {
		if value == "" {
			return def, nil
		}
		return strconv.Atoi(value)
	}
	sliceVal := func() []string {
		if strings.TrimSpace(value) == "" {
			return nil
		}
		parts := strings.Split(value, ",")
		out := make([]string, 0, len(parts))
		for _, p := range parts {
			if s := strings.TrimSpace(p); s != "" {
				out = append(out, s)
			}
		}
		return out
	}
	var err error
	switch key {
	case "region":
		switch value {
		case "auto", "cn", "global":
			c.Region = value
		default:
			return fmt.Errorf("region must be auto, cn or global")
		}
	case "providers":
		c.Providers = sliceVal()
	case "integrity_check":
		c.IntegrityCheck, err = boolVal()
	case "integrity_deep":
		c.IntegrityDeep, err = boolVal()
	case "auto_repair":
		c.AutoRepair, err = boolVal()
	case "keep_cache":
		c.KeepCache, err = boolVal()
	case "download_retries":
		c.DownloadRetries, err = intVal(3)
	case "download_timeout":
		c.DownloadTimeout, err = intVal(60)
	case "binds":
		c.Binds = sliceVal()
	case "env":
		c.Env = sliceVal()
	case "expose_sdcard":
		c.ExposeSdcard, err = boolVal()
	case "locale":
		c.Locale = value
	case "default_shell":
		c.DefaultShell = value
	case "default_user":
		c.DefaultUser = value
	case "no_seccomp":
		c.NoSeccomp, err = boolVal()
	case "cache_max_size":
		if _, perr := util.ParseSize(value); perr != nil {
			return perr
		}
		c.CacheMaxSize = value
	case "proot_path":
		c.ProotPath = value
	case "app_port":
		c.AppPort, err = intVal(8760)
	case "app_token":
		c.AppToken = value
	case "drive_dir":
		c.DriveDir = value
	case "drive_mode":
		switch value {
		case "auto", "bind", "mirror", "off":
			c.DriveMode = value
		default:
			return fmt.Errorf("drive_mode must be auto, bind, mirror or off")
		}
	case "auto_drive":
		c.AutoDrive, err = boolVal()
	case "theme":
		switch value {
		case "dark", "light", "system":
			c.Theme = value
		default:
			return fmt.Errorf("theme must be dark, light or system")
		}
	default:
		return fmt.Errorf("unknown key: %s", key)
	}
	return err
}
