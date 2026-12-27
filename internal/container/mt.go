package container

import (
	"fmt"
	"os"
	"os/exec"
	"path/filepath"
	"strings"

	"clawroot/internal/termux"
	"clawroot/internal/util"
)

type MTStatus struct {
	Name    string `json:"name"`
	Mode    string `json:"mode"`
	Source  string `json:"source"`
	Target  string `json:"target"`
	Mounted bool   `json:"mounted"`
	Rooted  bool   `json:"rooted"`
	Message string `json:"message"`
	// Public is the container path to open in any file manager, e.g.
	// /storage/emulated/0/Download/ClawRoot/debian.
	Public string `json:"public"`
	// DocumentURI is the DocumentsUI address of Target.
	DocumentURI string `json:"document_uri"`
	// Writable reports whether shared storage is actually writable, which is
	// false until the storage permission is granted.
	Writable bool `json:"writable"`
	// Bootstrap is the Termux-style helper binary file managers can execute.
	Bootstrap string `json:"bootstrap"`
}

func hasRoot() bool {
	if _, err := exec.LookPath("su"); err != nil {
		return false
	}
	cmd := exec.Command("su", "-c", "id -u")
	cmd.Stderr = nil
	out, err := cmd.Output()
	if err != nil {
		return false
	}
	return strings.TrimSpace(string(out)) == "0"
}

func runRoot(script string) (string, error) {
	cmd := exec.Command("su", "-c", script)
	out, err := cmd.CombinedOutput()
	return string(out), err
}

func (c *Container) MTPath() string {
	return c.Rootfs
}

// PublicPath is the container's folder inside shared storage, where every file
// manager can open it without root.
func (c *Container) PublicPath() string {
	return MTTarget(c.Name)
}

// sharedStorage returns the Android shared storage root the app can read/write
// without root (what the system pickers and file managers show).
func sharedStorage() string {
	for _, p := range []string{"/storage/emulated/0", "/sdcard"} {
		if util.IsDir(p) {
			return p
		}
	}
	return "/sdcard"
}

// MountRoot is the directory every container is exposed under. It lives on
// shared storage so file managers (MT Manager, Files, DocumentsUI) see it next
// to Pictures and Downloads without any root, the same way Termux exposes
// ~/storage/shared.
func MountRoot() string {
	cfg, _ := loadCfg()
	dir := cfg.DriveDir
	if dir == "" || strings.HasPrefix(dir, "/data/") {
		dir = filepath.Join(sharedStorage(), "ClawRoot")
	}
	return dir
}

func MTTarget(name string) string {
	return filepath.Join(MountRoot(), name)
}

// effectiveMode resolves "auto" the same way MTMount does, so eject and status
// agree with the mode that was actually used.
func effectiveMode() string {
	cfg, _ := loadCfg()
	mode := cfg.DriveMode
	if mode == "" || mode == "auto" {
		if hasRoot() {
			return "bind"
		}
		return "mirror"
	}
	return mode
}

func (c *Container) MTStatus() MTStatus {
	cfg, _ := loadCfg()
	mode := cfg.DriveMode
	if mode == "" || mode == "auto" {
		mode = effectiveMode()
	}
	st := MTStatus{
		Name:   c.Name,
		Mode:   mode,
		Source: c.Rootfs,
		Target: MTTarget(c.Name),
		Rooted: hasRoot(),
	}
	if util.IsDir(st.Target) {
		st.Mounted = true
	}
	st.Public = c.PublicPath()
	st.DocumentURI = termux.DocumentURI(st.Target)
	st.Writable = termux.ProbeWritable(st.Target)
	st.Bootstrap = filepath.Join(st.Target, "CLAWROOT-MOUNT.txt")
	return st
}

func (c *Container) MTEject() error {
	target := MTTarget(c.Name)
	mode := effectiveMode()
	if hasRoot() {
		runRoot(fmt.Sprintf("umount %q 2>/dev/null || true", target))
		return nil
	}
	if mode == "mirror" {
		// Pull edits made in the file manager back into the container before
		// the public copy is removed, so mirror mode behaves like a real mount.
		if err := syncBack(target, c.Rootfs); err != nil {
			return fmt.Errorf("sync back failed: %w", err)
		}
	}
	if err := os.RemoveAll(target); err != nil {
		return err
	}
	return nil
}

// syncBack copies files from the public mirror into the container, skipping the
// marker and never deleting container files that are absent from the mirror.
func syncBack(src, dst string) error {
	return filepath.Walk(src, func(p string, info os.FileInfo, err error) error {
		if err != nil || info == nil {
			return nil
		}
		rel, rerr := filepath.Rel(src, p)
		if rerr != nil || rel == "." {
			return nil
		}
		rel = filepath.ToSlash(rel)
		if rel == ".clawroot-mirror" || rel == "CLAWROOT-MOUNT.txt" || rel == ".termux" ||
			strings.HasPrefix(rel, ".termux/") {
			return nil
		}
		target := filepath.Join(dst, rel)
		if info.IsDir() {
			return util.EnsureDir(target)
		}
		if info.Mode()&os.ModeSymlink != 0 {
			return nil
		}
		return util.CopyFile(p, target, info.Mode().Perm())
	})
}

func (c *Container) MTMount(mode string) (MTStatus, error) {
	cfg, _ := loadCfg()
	if mode == "" {
		mode = cfg.DriveMode
	}
	if mode == "auto" {
		// Bind needs root. Without it the public folder is a mirror that is
		// synced back when the mount is ejected.
		if hasRoot() {
			mode = "bind"
		} else {
			mode = "mirror"
		}
	}
	if mode == "bind" && !hasRoot() {
		// A stored config may still say "bind" from a rooted setup, or the app
		// may run on an unrooted phone. Fall back instead of failing the mount.
		mode = "mirror"
	}
	target := MTTarget(c.Name)
	if err := util.EnsureDir(filepath.Dir(target)); err != nil {
		return c.MTStatus(), fmt.Errorf("%w: grant storage permission first", err)
	}
	if !termux.ProbeWritable(filepath.Dir(target)) {
		return c.MTStatus(), fmt.Errorf("storage is not writable: grant the all-files permission in Settings, then retry")
	}
	// Termux-style layout: paths written next to the container files so a file
	// manager can jump into the sandbox. Never fatal on its own.
	_, _ = termux.Create(target, c.Name, c.Rootfs, sharedStorage(), sharedStorage())
	switch mode {
	case "bind":
		if !hasRoot() {
			return c.MTStatus(), fmt.Errorf("bind mount needs root; use --mode mirror")
		}
		if err := util.EnsureDir(target); err != nil {
			return c.MTStatus(), fmt.Errorf("cannot create %s without storage permission: %w", target, err)
		}
		out, err := runRoot(fmt.Sprintf("mount --bind %q %q", c.Rootfs, target))
		if err != nil {
			return c.MTStatus(), fmt.Errorf("bind failed: %s %v", strings.TrimSpace(out), err)
		}
	case "mirror":
		if err := util.EnsureDir(target); err != nil {
			return c.MTStatus(), err
		}
		if err := mirrorRootfs(c.Rootfs, target); err != nil {
			return c.MTStatus(), err
		}
		util.AtomicWrite(filepath.Join(target, ".clawroot-mirror"), []byte(util.Now()+"\n"), 0o644)
	default:
		return c.MTStatus(), fmt.Errorf("unknown mode: %s", mode)
	}
	st := c.MTStatus()
	st.Message = fmt.Sprintf("%s ready at %s", mode, target)
	return st, nil
}

// DriveStatus describes the shared "disk" that mirrors containers into a place
// the system file manager can browse.
type DriveStatus struct {
	Root        string     `json:"root"`
	Mode        string     `json:"mode"`
	Writable    bool       `json:"writable"`
	Rooted      bool       `json:"rooted"`
	DocumentURI string     `json:"document_uri"`
	AutoDrive   bool       `json:"auto_drive"`
	Containers  []MTStatus `json:"containers"`
}

// EnsureDrive creates the shared drive directory and a short README so every
// file manager shows a meaningful ClawRoot folder even before a container is
// installed. It never removes existing files.
func EnsureDrive() (DriveStatus, error) {
	root := MountRoot()
	if err := util.EnsureDir(root); err != nil {
		return DriveStatus{Root: root}, err
	}
	cfg, _ := loadCfg()
	st := DriveStatus{
		Root:        root,
		Mode:        effectiveMode(),
		Writable:    termux.ProbeWritable(root),
		Rooted:      hasRoot(),
		DocumentURI: termux.DocumentURI(root),
		AutoDrive:   cfg.AutoDrive,
	}
	note := filepath.Join(root, "CLAWROOT-DRIVE.txt")
	if !util.Exists(note) {
		body := "ClawRoot shared drive\n" +
			"\nThis folder is shown in the Android file manager so container files are easy\n" +
			"to reach. Each installed container appears as its own subfolder.\n" +
			"\nMode: " + st.Mode + "\nShared path: " + root + "\n\n" +
			"On Android 11+ grant \"All files access\" to ClawRoot so this folder stays writable.\n"
		_ = util.AtomicWrite(note, []byte(body), 0o644)
	}
	return st, nil
}

// DriveOverview returns the drive directory plus the mirror state of every container.
func DriveOverview() (DriveStatus, error) {
	st, err := EnsureDrive()
	if err != nil {
		return st, err
	}
	list, lerr := List()
	if lerr != nil {
		return st, nil
	}
	st.Containers = make([]MTStatus, 0, len(list))
	for _, c := range list {
		st.Containers = append(st.Containers, c.MTStatus())
	}
	return st, nil
}

// MountAllDrive mirrors every installed container into the shared drive. It is
// used by the Android app when the "shared disk" option is enabled.
func MountAllDrive(mode string) (DriveStatus, error) {
	if _, err := EnsureDrive(); err != nil {
		return DriveStatus{}, err
	}
	list, err := List()
	if err != nil {
		return DriveStatus{}, err
	}
	for _, c := range list {
		if _, merr := c.MTMount(mode); merr != nil {
			return DriveOverview()
		}
	}
	return DriveOverview()
}

// mirrorSkip lists pseudo filesystems and caches that are never useful in a
// file manager and can be huge.
var mirrorSkip = []string{
	"proc", "sys", "dev", "run", "tmp",
	"var/cache", "var/lib/apt/lists", "var/lib/pacman/sync",
}

func skipMirror(rel string) bool {
	rel = filepath.ToSlash(rel)
	for _, p := range mirrorSkip {
		if rel == p || strings.HasPrefix(rel, p+"/") {
			return true
		}
	}
	return false
}

func mirrorRootfs(src, dst string) error {
	return filepath.Walk(src, func(p string, info os.FileInfo, err error) error {
		if err != nil {
			return nil
		}
		rel, rerr := filepath.Rel(src, p)
		if rerr != nil || rel == "." {
			return nil
		}
		if skipMirror(rel) {
			if info.IsDir() {
				return filepath.SkipDir
			}
			return nil
		}
		target := filepath.Join(dst, rel)
		if info.Mode()&os.ModeSymlink != 0 {
			return nil
		}
		if info.IsDir() {
			return util.EnsureDir(target)
		}
		if !info.Mode().IsRegular() {
			return nil
		}
		if fi, serr := os.Stat(target); serr == nil && fi.Size() == info.Size() {
			return nil
		}
		if cerr := util.CopyFile(p, target, info.Mode().Perm()); cerr != nil {
			return nil
		}
		return nil
	})
}
