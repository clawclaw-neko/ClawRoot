package container

import (
	"fmt"
	"os"
	"path/filepath"
	"regexp"
	"strings"

	"clawroot/internal/util"
)

func Home() string {
	return util.HomeDir()
}

func ContainersDir() string {
	return filepath.Join(Home(), "containers")
}

func CacheDir() string {
	return filepath.Join(Home(), "cache")
}

func LocksDir() string {
	return filepath.Join(Home(), "locks")
}

func MountsDir() string {
	return filepath.Join(Home(), "mounts")
}

func SessionsDir() string {
	return filepath.Join(Home(), "sessions")
}

func LogsDir() string {
	return filepath.Join(Home(), "logs")
}

func ContainerDir(name string) string {
	return filepath.Join(ContainersDir(), name)
}

func RootfsDir(name string) string {
	return filepath.Join(ContainerDir(name), "rootfs")
}

func MetaPath(name string) string {
	return filepath.Join(ContainerDir(name), "meta.json")
}

func ManifestPath(name string) string {
	return filepath.Join(ContainerDir(name), "manifest.json")
}

func LockPath(name string) string {
	return filepath.Join(LocksDir(), name+".lock")
}

var nameRe = regexp.MustCompile(`^[a-zA-Z0-9][a-zA-Z0-9._-]{0,31}$`)

func ValidName(name string) error {
	if !nameRe.MatchString(name) {
		return fmt.Errorf("invalid container name: %s", name)
	}
	if strings.HasPrefix(name, "-") {
		return fmt.Errorf("invalid container name: %s", name)
	}
	return nil
}

func EnsureLayout() error {
	for _, d := range []string{ContainersDir(), CacheDir(), LocksDir(), MountsDir(), SessionsDir(), LogsDir(), TmpDir()} {
		if err := util.EnsureDir(d); err != nil {
			return err
		}
	}
	return nil
}

func TmpDir() string {
	return filepath.Join(util.HomeDir(), "tmp")
}

func TarballPath(imgName string) string {
	return filepath.Join(CacheDir(), imgName)
}

func CacheUsage() (int64, int) {
	var total int64
	count := 0
	entries, err := os.ReadDir(CacheDir())
	if err != nil {
		return 0, 0
	}
	for _, e := range entries {
		if e.IsDir() {
			continue
		}
		if info, ierr := e.Info(); ierr == nil {
			total += info.Size()
			count++
		}
	}
	return total, count
}
