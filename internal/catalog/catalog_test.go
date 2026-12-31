package catalog

import (
	"runtime"
	"testing"
)

func TestArchUsesLXCArchitecture(t *testing.T) {
	c, err := Load()
	if err != nil {
		t.Fatal(err)
	}
	want, ok := c.ArchMap[runtime.GOARCH]
	if !ok {
		t.Skipf("no LXC architecture mapping for %s", runtime.GOARCH)
	}
	if got := Arch(); got != want {
		t.Fatalf("Arch() = %q, want LXC architecture %q for %s/%s", got, want, runtime.GOOS, runtime.GOARCH)
	}
}
