package extract

import (
	"bytes"
	"context"
	"io"
	"os"
	"os/exec"
	"path/filepath"
	"runtime"
	"strconv"
	"strings"
	"time"

	"github.com/ulikunitz/xz"
)

func executableFile(path string) bool {
	info, err := os.Stat(path)
	if err != nil || info.IsDir() {
		return false
	}
	return info.Mode()&0o111 != 0
}

func XZBinary() string {
	// On Windows an xz.exe found on PATH is usually an MSYS/Git tool that
	// mishandles native Windows paths. Prefer the pure-Go decoder there so
	// extraction does not depend on an unrelated installation.
	if runtime.GOOS == "windows" {
		return ""
	}
	if custom := os.Getenv("CLAWROOT_XZ"); custom != "" && executableFile(custom) {
		return custom
	}
	if exe, err := os.Executable(); err == nil {
		sibling := filepath.Join(filepath.Dir(exe), "xz")
		if executableFile(sibling) {
			return sibling
		}
	}
	if found, err := exec.LookPath("xz"); err == nil {
		return found
	}
	return ""
}

type Stream struct {
	io.Reader
	cmd    *exec.Cmd
	file   *os.File
	closed bool
}

func (s *Stream) Wait() error {
	if s.closed {
		return nil
	}
	s.closed = true
	if s.cmd != nil {
		if s.cmd.Process != nil {
			_ = s.cmd.Process.Kill()
		}
		return s.cmd.Wait()
	}
	if s.file != nil {
		return s.file.Close()
	}
	return nil
}

func (s *Stream) Abort() {
	if s.closed {
		return
	}
	s.closed = true
	if s.cmd != nil && s.cmd.Process != nil {
		_ = s.cmd.Process.Kill()
		_ = s.cmd.Wait()
	}
	if s.file != nil {
		_ = s.file.Close()
	}
}

func OpenXZ(tarPath string) (*Stream, error) {
	if bin := XZBinary(); bin != "" {
		cmd := exec.Command(bin, "-dc", "--", tarPath)
		var stderr bytes.Buffer
		cmd.Stderr = &stderr
		stdout, err := cmd.StdoutPipe()
		if err == nil {
			if err := cmd.Start(); err == nil {
				return &Stream{Reader: stdout, cmd: cmd}, nil
			}
		}
		if stdout != nil {
			_ = stdout.Close()
		}
	}
	f, err := os.Open(tarPath)
	if err != nil {
		return nil, err
	}
	r, err := xz.NewReader(f)
	if err != nil {
		_ = f.Close()
		return nil, err
	}
	return &Stream{Reader: r, file: f}, nil
}

func UncompressedSize(tarPath string) int64 {
	bin := XZBinary()
	if bin == "" {
		return 0
	}
	ctx, cancel := context.WithTimeout(context.Background(), 6*time.Second)
	defer cancel()
	out, err := exec.CommandContext(ctx, bin, "--robot", "--list", "--", tarPath).Output()
	if err != nil {
		return 0
	}
	for _, line := range strings.Split(string(out), "\n") {
		fields := strings.Fields(line)
		if len(fields) >= 5 && fields[0] == "totals" {
			if v, err := strconv.ParseInt(fields[4], 10, 64); err == nil && v > 0 {
				return v
			}
		}
	}
	return 0
}

type countingReader struct {
	reader io.Reader
	done   int64
	total  int64
	report func(done, total int64)
	last   time.Time
}

func (c *countingReader) Read(p []byte) (int, error) {
	n, err := c.reader.Read(p)
	if n > 0 {
		c.done += int64(n)
		if c.report != nil {
			now := time.Now()
			if now.Sub(c.last) > 120*time.Millisecond || err != nil {
				c.last = now
				c.report(c.done, c.total)
			}
		}
	}
	return n, err
}
