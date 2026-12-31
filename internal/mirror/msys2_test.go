package mirror

import (
	"testing"

	"clawroot/internal/catalog"
)

func TestMSYS2CandidatePaths(t *testing.T) {
	cands := msys2Candidates([]catalog.Provider{
		{ID: "tuna", Base: "https://mirrors.tuna.tsinghua.edu.cn/"},
		{ID: "lxc", Base: ""},
	})
	if len(cands) != 2 {
		t.Fatalf("got %d candidates, want 2", len(cands))
	}
	if cands[0].id != "tuna" || cands[0].base != "https://mirrors.tuna.tsinghua.edu.cn" || cands[0].path != "/msys2/distrib/x86_64/" {
		t.Fatalf("unexpected mirror candidate: %+v", cands[0])
	}
	if cands[1].id != "msys2" || cands[1].base != "https://repo.msys2.org" || cands[1].path != "/distrib/x86_64/" {
		t.Fatalf("unexpected official candidate: %+v", cands[1])
	}
}
