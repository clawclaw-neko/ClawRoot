//go:build windows

package wsl

import (
	"bytes"
	"encoding/base64"
	"encoding/binary"
	"fmt"
	"os"
	"os/exec"
	"path/filepath"
	"strings"
	"syscall"
	"unicode/utf16"
	"unicode/utf8"
)

func wslExe() string {
	if p, err := exec.LookPath("wsl.exe"); err == nil {
		return p
	}
	root := os.Getenv("SystemRoot")
	if root == "" {
		root = `C:\Windows`
	}
	for _, rel := range []string{
		filepath.Join(root, "System32", "wsl.exe"),
		filepath.Join(root, "Sysnative", "wsl.exe"),
	} {
		if info, err := os.Stat(rel); err == nil && !info.IsDir() {
			return rel
		}
	}
	return "wsl.exe"
}

func withEnv(cmd *exec.Cmd) *exec.Cmd {
	cmd.Env = append(os.Environ(), "WSL_UTF8=1")
	return cmd
}

func looksUTF16LE(b []byte) bool {
	if len(b) < 2 {
		return false
	}
	zeros := 0
	for i := 1; i < len(b); i += 2 {
		if b[i] == 0 {
			zeros++
		}
	}
	return zeros > len(b)/4
}

func decodeUTF16LE(b []byte) string {
	if len(b)%2 != 0 {
		b = b[:len(b)-1]
	}
	u := make([]uint16, len(b)/2)
	for i := range u {
		u[i] = binary.LittleEndian.Uint16(b[2*i:])
	}
	return string(utf16.Decode(u))
}

// decodeOutput normalises wsl.exe output, which is UTF-16LE on older Windows
// builds and UTF-8 when WSL_UTF8 is honoured.
func decodeOutput(b []byte) string {
	if len(b) >= 3 && bytes.Equal(b[:3], []byte{0xef, 0xbb, 0xbf}) {
		b = b[3:]
	}
	if len(b) >= 2 && b[0] == 0xff && b[1] == 0xfe {
		return strings.TrimSpace(decodeUTF16LE(b[2:]))
	}
	if looksUTF16LE(b) {
		return strings.TrimSpace(decodeUTF16LE(b))
	}
	b = bytes.TrimRight(b, "\x00")
	if utf8.Valid(b) {
		return strings.TrimSpace(string(b))
	}
	return strings.TrimSpace(string(b))
}

func hideWindow(cmd *exec.Cmd) *exec.Cmd {
	cmd.SysProcAttr = &syscall.SysProcAttr{HideWindow: true}
	return cmd
}

func run(args ...string) (string, error) {
	cmd := hideWindow(withEnv(exec.Command(wslExe(), args...)))
	out, err := cmd.CombinedOutput()
	text := decodeOutput(out)
	if err != nil {
		if text != "" {
			return text, fmt.Errorf("%v: %s", err, text)
		}
		return text, err
	}
	return text, nil
}

// Available reports whether wsl.exe is present. It does not require that a
// distribution has already been installed.
func Available() bool {
	return wslExe() != "wsl.exe" || func() bool {
		_, err := exec.LookPath("wsl.exe")
		return err == nil
	}()
}

func List() ([]string, error) {
	text, err := run("--list", "--quiet")
	if err != nil {
		return nil, err
	}
	out := make([]string, 0, 4)
	for _, line := range strings.Split(text, "\n") {
		line = strings.TrimSpace(strings.TrimSuffix(line, "\r"))
		if line != "" {
			out = append(out, line)
		}
	}
	return out, nil
}

func IsInstalled(distro string) bool {
	list, err := List()
	if err != nil {
		return false
	}
	for _, name := range list {
		if strings.EqualFold(name, distro) {
			return true
		}
	}
	return false
}

func Import(distro, dir, tarFile string) error {
	if err := os.MkdirAll(dir, 0o755); err != nil {
		return err
	}
	if _, err := run("--import", distro, dir, tarFile); err != nil {
		return err
	}
	return nil
}

func Unregister(distro string) error {
	_, err := run("--unregister", distro)
	return err
}

func Terminate(distro string) error {
	_, err := run("--terminate", distro)
	return err
}

// Command builds the wsl.exe invocation for a distribution. An empty argv
// opens the distribution's default login shell; otherwise argv is executed as
// the command after the -- separator.
func Command(distro, workDir string, argv []string) *exec.Cmd {
	args := []string{"-d", distro, "-u", "root"}
	if workDir != "" {
		args = append(args, "--cd", workDir)
	}
	if len(argv) == 0 {
		return withEnv(exec.Command(wslExe(), args...))
	}
	args = append(args, "--")
	args = append(args, argv...)
	return hideWindow(withEnv(exec.Command(wslExe(), args...)))
}

// ShellCommandBase64 wraps a shell script so it can cross the Windows/WSL
// command-line boundary without exposing quotes or newlines to wsl.exe.
func ShellCommandBase64(script string) []string {
	enc := base64.StdEncoding.EncodeToString([]byte(script))
	return []string{"/bin/sh", "-c", "echo " + enc + " | base64 -d | /bin/sh"}
}

// RunScript runs a POSIX shell script inside the distribution as root.
func RunScript(distro, script string) (string, error) {
	cmd := Command(distro, "", ShellCommandBase64(script))
	out, err := cmd.CombinedOutput()
	text := decodeOutput(out)
	if err != nil {
		if text != "" {
			return text, fmt.Errorf("%v: %s", err, text)
		}
		return text, err
	}
	return text, nil
}
