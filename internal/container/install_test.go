package container

import (
	"testing"

	"clawroot/internal/catalog"
)

func TestAutoRegionProvidersIncludeFallback(t *testing.T) {
	cat, err := catalog.Load()
	if err != nil {
		t.Fatal(err)
	}
	ids := func(env *regionEnv) map[string]bool {
		out := map[string]bool{}
		for _, p := range env.providers() {
			out[p.ID] = true
		}
		return out
	}
	auto := ids(&regionEnv{cat: cat, region: "cn", auto: true})
	if !auto["tuna"] || !auto["lxc"] {
		t.Fatalf("auto region providers missing fallback: %v", auto)
	}
	explicit := ids(&regionEnv{cat: cat, region: "cn", auto: false})
	if !explicit["tuna"] || explicit["lxc"] {
		t.Fatalf("explicit cn providers unexpectedly include global fallback: %v", explicit)
	}
}
