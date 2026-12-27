//go:build windows

package pty

import (
	"context"
	"errors"
	"os/exec"
	"strconv"
	"strings"
	"syscall"

	"github.com/UserExistsError/conpty"
)

type PTY struct {
	cpty *conpty.ConPty
}

func Open() (*PTY, error) {
	if !conpty.IsConPtyAvailable() {
		return nil, errors.New("ConPTY not available (Windows 10 1809+ required)")
	}
	return &PTY{}, nil
}

func (p *PTY) SetSize(cols, rows uint16) error {
	if p.cpty == nil || cols == 0 || rows == 0 {
		return nil
	}
	return p.cpty.Resize(int(cols), int(rows))
}

func (p *PTY) Close() {
	if p.cpty != nil {
		p.cpty.Close()
		p.cpty = nil
	}
}

func (p *PTY) Read(b []byte) (int, error)  { return p.cpty.Read(b) }
func (p *PTY) Write(b []byte) (int, error) { return p.cpty.Write(b) }

func (p *PTY) Wait() error {
	if p.cpty == nil {
		return nil
	}
	_, err := p.cpty.Wait(context.Background())
	return err
}

func (p *PTY) Kill() error {
	if p.cpty == nil {
		return nil
	}
	c := exec.Command("taskkill", "/PID", strconv.Itoa(p.cpty.Pid()), "/T", "/F")
	c.SysProcAttr = &syscall.SysProcAttr{HideWindow: true}
	return c.Run()
}

func (p *PTY) Pid() int {
	if p.cpty == nil {
		return 0
	}
	return p.cpty.Pid()
}

func quoteArg(a string) string {
	if a == "" {
		return `""`
	}
	if !strings.ContainsAny(a, " \t\"") {
		return a
	}
	return syscall.EscapeArg(a)
}

func Start(cmd *exec.Cmd, p *PTY, cols, rows uint16) error {
	if cmd == nil {
		return errors.New("nil command")
	}
	if cols == 0 || rows == 0 {
		cols, rows = 100, 30
	}
	line := quoteArg(cmd.Path)
	for _, a := range cmd.Args[1:] {
		line += " " + quoteArg(a)
	}
	opts := []conpty.ConPtyOption{conpty.ConPtyDimensions(int(cols), int(rows))}
	if cmd.Dir != "" {
		opts = append(opts, conpty.ConPtyWorkDir(cmd.Dir))
	}
	env := cmd.Env
	if env == nil {
		env = append([]string{}, environ()...)
	}
	opts = append(opts, conpty.ConPtyEnv(env))
	cpty, err := conpty.Start(line, opts...)
	if err != nil {
		return err
	}
	p.cpty = cpty
	return nil
}
