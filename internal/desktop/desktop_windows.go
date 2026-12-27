//go:build windows

// Package desktop is the ClawRoot GUI for Windows. It is a thin native
// front end over the same Go engine the CLI and the Android app use.
package desktop

import (
	"fmt"

	"github.com/lxn/walk"
)

const appTitle = "ClawRoot"

// Run opens the main window and blocks until it is closed.
func Run() int {
	mw, err := newMainWindow()
	if err != nil {
		walk.MsgBox(nil, appTitle, fmt.Sprintf("无法启动界面: %v", err), walk.MsgBoxIconError)
		return 1
	}
	mw.Run()
	return 0
}
