package vm

import (
	"strings"
	"testing"
)

func TestEnvWithReplacesInsteadOfAppending(t *testing.T) {
	t.Setenv("LD_LIBRARY_PATH", "/proot/lib")
	t.Setenv("KEEP_ME", "yes")
	env := EnvWith(map[string]string{"LD_LIBRARY_PATH": "/vm/native", "TERM": "xterm-256color"})
	var seenPath, seenTerm, seenKeep int
	for _, kv := range env {
		switch {
		case strings.HasPrefix(kv, "LD_LIBRARY_PATH="):
			seenPath++
			if kv != "LD_LIBRARY_PATH=/vm/native" {
				t.Fatalf("unexpected LD_LIBRARY_PATH entry: %q", kv)
			}
		case strings.HasPrefix(kv, "TERM="):
			seenTerm++
		case kv == "KEEP_ME=yes":
			seenKeep++
		}
	}
	if seenPath != 1 {
		t.Fatalf("LD_LIBRARY_PATH appears %d times, want 1", seenPath)
	}
	if seenTerm != 1 {
		t.Fatalf("TERM override missing")
	}
	if seenKeep != 1 {
		t.Fatalf("unrelated environment variable dropped")
	}
}
