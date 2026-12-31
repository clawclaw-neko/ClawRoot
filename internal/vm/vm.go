// Package vm manages the optional Android Docker VM. The VM assets are taken
// from Podroid's open-source QEMU/Alpine image; Linux and Windows keep using
// their native Docker engines.
package vm

import (
	"os"
	"strings"
)

// TerminalName is the reserved terminal session name used by the Android UI
// to reach the VM console. It cannot be installed as a normal container name.
const TerminalName = "__clawroot_vm__"

// Status is the state surfaced to the Android Docker tab.
type Status struct {
	Supported   bool   `json:"supported"`
	Platform    string `json:"platform"`
	Installed   bool   `json:"installed"`
	Running     bool   `json:"running"`
	Ready       bool   `json:"ready"`
	Phase       string `json:"phase"`
	Message     string `json:"message"`
	Error       string `json:"error,omitempty"`
	Progress    int    `json:"progress"`
	Downloaded  int64  `json:"downloaded"`
	Total       int64  `json:"total"`
	StorageSize int64  `json:"storage_size,omitempty"`
}

// EnvWith returns the current environment with the given variables replaced
// (not duplicated). Android's app environment sets LD_LIBRARY_PATH for proot;
// QEMU and the Podroid bridge must see only their own native-library path.
func EnvWith(overrides map[string]string) []string {
	env := make([]string, 0, len(os.Environ())+len(overrides))
	for _, kv := range os.Environ() {
		key := kv
		if i := strings.IndexByte(kv, '='); i >= 0 {
			key = kv[:i]
		}
		if _, ok := overrides[key]; ok {
			continue
		}
		env = append(env, kv)
	}
	for k, v := range overrides {
		env = append(env, k+"="+v)
	}
	return env
}
