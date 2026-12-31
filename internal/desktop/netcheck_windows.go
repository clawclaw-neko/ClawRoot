//go:build windows

package desktop

import (
	"github.com/lxn/walk"

	"clawroot/internal/netcheck"
)

func (m *mw) runNetCheck() {
	m.setStatus("正在诊断 DNS 与镜像连通性…")
	go func() {
		report := netcheck.Run()
		text := report.Text()
		m.uiCall(func() {
			m.setStatus("网络诊断完成")
			walk.MsgBox(m, appTitle, text, walk.MsgBoxIconInformation)
		})
	}()
}
