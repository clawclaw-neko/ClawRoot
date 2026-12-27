package download

import (
	"crypto/sha256"
	"encoding/hex"
	"fmt"
	"io"
	"net/http"
	"os"
	"path/filepath"
	"time"

	"clawroot/internal/util"
)

type Task struct {
	URL      string
	Dest     string
	Retries  int
	Timeout  time.Duration
	Progress func(done, total int64)
	WantSHA  string
	WantSize int64
}

func Download(t Task) (string, error) {
	if t.Retries <= 0 {
		t.Retries = 3
	}
	if t.Timeout <= 0 {
		t.Timeout = 60 * time.Second
	}
	if err := util.EnsureDir(filepath.Dir(t.Dest)); err != nil {
		return "", err
	}
	if util.Exists(t.Dest) && t.WantSize > 0 {
		if fi, err := os.Stat(t.Dest); err == nil && fi.Size() == t.WantSize {
			sum, err := util.SHA256File(t.Dest)
			if err == nil && (t.WantSHA == "" || sum == t.WantSHA) {
				if t.Progress != nil {
					t.Progress(t.WantSize, t.WantSize)
				}
				return sum, nil
			}
			os.Remove(t.Dest)
		}
	}
	var last error
	for attempt := 0; attempt < t.Retries; attempt++ {
		if attempt > 0 {
			time.Sleep(time.Duration(attempt) * time.Second)
		}
		err := fetch(t)
		if err == nil {
			sum, err := util.SHA256File(t.Dest)
			if err != nil {
				return "", err
			}
			if t.WantSHA != "" && sum != t.WantSHA {
				os.Remove(t.Dest)
				last = fmt.Errorf("checksum mismatch: got %s", sum)
				continue
			}
			return sum, nil
		}
		last = err
	}
	if last == nil {
		last = fmt.Errorf("download failed")
	}
	return "", last
}

func fetch(t Task) error {
	var offset int64
	if fi, err := os.Stat(t.Dest); err == nil && fi.Size() > 0 {
		offset = fi.Size()
	}
	req, err := http.NewRequest(http.MethodGet, t.URL, nil)
	if err != nil {
		return err
	}
	req.Header.Set("User-Agent", "clawroot/1.0")
	if offset > 0 {
		req.Header.Set("Range", fmt.Sprintf("bytes=%d-", offset))
	}
	cl := &http.Client{Timeout: t.Timeout}
	resp, err := cl.Do(req)
	if err != nil {
		return err
	}
	defer resp.Body.Close()
	flags := os.O_CREATE | os.O_WRONLY | os.O_APPEND
	if resp.StatusCode == http.StatusOK {
		offset = 0
		flags = os.O_CREATE | os.O_WRONLY | os.O_TRUNC
	} else if resp.StatusCode != http.StatusPartialContent {
		return fmt.Errorf("http %d for %s", resp.StatusCode, t.URL)
	}
	total := resp.ContentLength
	if total > 0 {
		total += offset
	}
	f, err := os.OpenFile(t.Dest, flags, 0o644)
	if err != nil {
		return err
	}
	defer f.Close()
	done := offset
	buf := make([]byte, 256*1024)
	lastReport := time.Now()
	for {
		n, rerr := resp.Body.Read(buf)
		if n > 0 {
			if _, werr := f.Write(buf[:n]); werr != nil {
				return werr
			}
			done += int64(n)
			if t.Progress != nil && time.Since(lastReport) > 200*time.Millisecond {
				lastReport = time.Now()
				t.Progress(done, total)
			}
		}
		if rerr == io.EOF {
			break
		}
		if rerr != nil {
			return rerr
		}
	}
	if t.Progress != nil {
		t.Progress(done, total)
	}
	if err := f.Sync(); err != nil {
		return err
	}
	if total > 0 && done != total {
		return fmt.Errorf("incomplete transfer: %d/%d", done, total)
	}
	return nil
}

func SumFile(p string) (string, error) {
	f, err := os.Open(p)
	if err != nil {
		return "", err
	}
	defer f.Close()
	h := sha256.New()
	if _, err := io.Copy(h, f); err != nil {
		return "", err
	}
	return hex.EncodeToString(h.Sum(nil)), nil
}
