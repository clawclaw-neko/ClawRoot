// Package termux records the Termux-style paths a file manager needs to jump
// from shared storage into a container. Android's shared storage (FUSE) does
// not support symlinks or executable bits, so the paths are written as a plain
// text map instead of the ~/.termux/termux-browser trick Termux uses inside its
// own private directory.
package termux

import (
	"crypto/sha256"
	"encoding/hex"
	"os"
	"path/filepath"
	"strings"

	"clawroot/internal/util"
)

// markerTag is the prefix of the identifier written into CLAWROOT-MOUNT.txt.
const markerTag = "CLAWROOT_MOUNT"

// Marker returns the text the helper binary prints for an id.
func Marker(id string) string {
	sum := sha256.Sum256([]byte("clawroot-mount/" + id))
	return markerTag + ":" + hex.EncodeToString(sum[:])[:24] + ":" + id
}

// StorageLayout is the Termux-style storage tree a user expects to see.
type StorageLayout struct {
	Root        string   `json:"root"`
	Links       []string `json:"links"`
	Bootstrap   string   `json:"bootstrap"`
	DocumentURI string   `json:"document_uri"`
	Writable    bool     `json:"writable"`
}

// Create lays out the shared-storage mirror for one container:
//
//	<root>/            container files (mirror mode) or the bind target
//	<root>/CLAWROOT-MOUNT.txt   paths a file manager needs to reach the rootfs
//
// Shared storage cannot host symlinks, so the information a termux-browser
// style helper would carry is written as text instead.
func Create(root, id, rootfs, home string, sharedStorage string) (StorageLayout, error) {
	out := StorageLayout{Root: root, Bootstrap: filepath.Join(root, ".termux", "clawroot-browser")}
	if err := util.EnsureDir(root); err != nil {
		return out, err
	}
	// Android's shared storage (FUSE) rejects symlinks, chmod and exec, so the
	// layout below ships a plain-text map instead of symlinks. Writing it is a
	// bonus: the caller ignores errors from this helper.
	out.Bootstrap = filepath.Join(root, "CLAWROOT-MOUNT.txt")
	readme := out.Bootstrap
	body := Marker(id) + "\n" +
		"ClawRoot mount\n" +
		"container: " + id + "\n" +
		"rootfs: " + rootfs + "\n" +
		"home: " + home + "\n" +
		"shared: " + sharedStorage + "\n" +
		"\nShared storage cannot hold symlinks, so this folder is a mirror.\n" +
		"Grant all-files access and use the app's mount action to refresh it.\n"
	if err := util.AtomicWrite(readme, []byte(body), 0o644); err != nil {
		return out, err
	}
	out.Links = append(out.Links, readme)
	out.DocumentURI = DocumentURI(root)
	out.Writable = ProbeWritable(root)
	return out, nil
}

// DocumentURI builds the DocumentsUI URI for a shared storage folder.
func DocumentURI(path string) string {
	p := strings.TrimPrefix(path, "/storage/emulated/0/")
	p = strings.TrimPrefix(p, "/sdcard/")
	p = strings.Trim(p, "/")
	if p == "" {
		return "content://com.android.externalstorage.documents/root/primary"
	}
	return "content://com.android.externalstorage.documents/document/primary%3A" + strings.ReplaceAll(p, "/", "%2F")
}

// ProbeWritable performs a real write test, which is the check that actually
// fails when the app has no storage permission (WRITE_EXTERNAL_STORAGE on
// Android < 11, MANAGE_EXTERNAL_STORAGE on 11+).
func ProbeWritable(dir string) bool {
	if err := util.EnsureDir(dir); err != nil {
		return false
	}
	probe := filepath.Join(dir, ".clawroot-write-probe")
	if err := os.WriteFile(probe, []byte("ok"), 0o644); err != nil {
		return false
	}
	_ = os.Remove(probe)
	return true
}
