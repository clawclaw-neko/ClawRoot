//go:build windows

// Package desktop is the ClawRoot GUI for Windows. It is a thin native
// front end over the same Go engine the CLI and the Android app use.
package desktop

import (
	"fmt"
	"os"
	"time"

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

// Smoke creates the real main window, lets it live for a moment and closes it.
// It is used by the Windows CI job to catch startup problems (for example a
// missing Common Controls 6 manifest) without requiring a human to click.
func Smoke() int {
	mw, err := newMainWindow()
	if err != nil {
		fmt.Fprintf(os.Stderr, "ClawRoot GUI smoke test failed: %v\n", err)
		return 1
	}
	time.AfterFunc(1500*time.Millisecond, func() {
		mw.Synchronize(func() { _ = mw.Close() })
	})
	mw.Run()
	return 0
}
