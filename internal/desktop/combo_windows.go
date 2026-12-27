//go:build windows

package desktop

import (
	"sync"

	"github.com/lxn/walk"
)

// iconComboModel feeds the install picker with one icon per distribution.
type iconComboModel struct {
	walk.ListModelBase
	mu    sync.Mutex
	names []string
	icons []*walk.Icon
}

func (m *iconComboModel) ItemCount() int { m.mu.Lock(); defer m.mu.Unlock(); return len(m.names) }

func (m *iconComboModel) Value(i int) interface{} {
	m.mu.Lock()
	defer m.mu.Unlock()
	if i >= 0 && i < len(m.names) {
		return m.names[i]
	}
	return ""
}

func (m *iconComboModel) Image(i int) interface{} {
	m.mu.Lock()
	defer m.mu.Unlock()
	if i >= 0 && i < len(m.icons) {
		return m.icons[i]
	}
	return ""
}
