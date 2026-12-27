package extract

import (
	"archive/tar"
	"errors"
	"fmt"
	"io"
	"os"
	"path/filepath"
	"runtime"
	"strings"
)

type Stats struct {
	Entries int
	Bytes   int64
}

type Options struct {
	Only     map[string]bool
	Verbose  func(string)
	Progress func(done, total int64)
	Strip    string
}

func strip(name, prefix string) string {
	if prefix == "" {
		return name
	}
	name = strings.TrimPrefix(name, "./")
	if strings.HasPrefix(name, prefix) {
		return name[len(prefix):]
	}
	return name
}

var ErrUnsafe = errors.New("unsafe archive entry")

func clean(name string) (string, bool) {
	name = strings.TrimPrefix(name, "./")
	name = strings.TrimPrefix(name, "/")
	if name == "" || name == "." {
		return "", false
	}
	// Reject parent-directory traversal by component. A substring test on ".."
	// also threw away perfectly legal entries such as "lib/foo..bar.so", which
	// silently dropped files from the extracted rootfs.
	for _, part := range strings.Split(name, "/") {
		if part == ".." {
			return "", false
		}
	}
	return name, true
}

func ExtractXZ(tarPath, dest string, opts Options) (Stats, error) {
	var st Stats
	stream, err := OpenXZ(tarPath)
	if err != nil {
		return st, fmt.Errorf("xz reader: %w", err)
	}
	finished := false
	defer func() {
		if !finished {
			stream.Abort()
		}
	}()
	total := int64(0)
	if opts.Progress != nil {
		total = UncompressedSize(tarPath)
		opts.Progress(0, total)
	}
	var src io.Reader = stream.Reader
	if opts.Progress != nil {
		src = &countingReader{reader: stream.Reader, total: total, report: opts.Progress}
	}
	tr := tar.NewReader(src)
	if err := os.MkdirAll(dest, 0o755); err != nil {
		return st, err
	}
	type deferred struct {
		path string
		link string
	}
	var hardlinks []deferred
	found := 0
	collected := false
	for {
		hdr, err := tr.Next()
		if err == io.EOF {
			break
		}
		if err != nil {
			return st, fmt.Errorf("tar: %w", err)
		}
		hname := strip(hdr.Name, opts.Strip)
		if hname == "" {
			continue
		}
		rel, ok := clean(hname)
		if !ok {
			continue
		}
		target := filepath.Join(dest, rel)
		if opts.Only != nil {
			if !opts.Only[rel] && !opts.Only[hdr.Name] {
				continue
			}
			found++
			if found >= len(opts.Only) {
				collected = true
			}
		}
		switch hdr.Typeflag {
		case tar.TypeDir:
			if err := os.MkdirAll(target, os.FileMode(hdr.Mode)&os.ModePerm|0o700); err != nil {
				return st, err
			}
			os.Chmod(target, os.FileMode(hdr.Mode)&os.ModePerm)
		case tar.TypeReg, tar.TypeRegA:
			if err := os.MkdirAll(filepath.Dir(target), 0o755); err != nil {
				return st, err
			}
			os.Remove(target)
			out, err := os.OpenFile(target, os.O_CREATE|os.O_TRUNC|os.O_WRONLY, os.FileMode(hdr.Mode)&os.ModePerm|0o600)
			if err != nil {
				return st, err
			}
			n, err := io.Copy(out, tr)
			out.Close()
			if err != nil {
				return st, err
			}
			os.Chmod(target, os.FileMode(hdr.Mode)&os.ModePerm)
			os.Chtimes(target, hdr.ModTime, hdr.ModTime)
			st.Bytes += n
		case tar.TypeSymlink:
			if err := os.MkdirAll(filepath.Dir(target), 0o755); err != nil {
				return st, err
			}
			os.Remove(target)
			if err := os.Symlink(hdr.Linkname, target); err != nil {
				if runtime.GOOS == "windows" {
					src := filepath.Join(filepath.Dir(target), filepath.FromSlash(hdr.Linkname))
					if cerr := copyAsFile(src, target); cerr != nil {
						continue
					}
				} else if !os.IsExist(err) {
					return st, err
				}
			}
		case tar.TypeLink:
			if lrel, ok := clean(hdr.Linkname); ok {
				hardlinks = append(hardlinks, deferred{path: target, link: filepath.Join(dest, lrel)})
			}
		case tar.TypeChar, tar.TypeBlock, tar.TypeFifo:
			if err := os.MkdirAll(filepath.Dir(target), 0o755); err != nil {
				return st, err
			}
		}
		st.Entries++
		if opts.Verbose != nil && st.Entries%2000 == 0 {
			opts.Verbose(rel)
		}
		if collected {
			break
		}
	}
	for _, d := range hardlinks {
		os.Remove(d.path)
		if err := os.Link(d.link, d.path); err != nil {
			if cerr := copyAsFile(d.link, d.path); cerr != nil {
				continue
			}
		}
	}
	if err := stream.Wait(); err != nil && st.Entries == 0 {
		return st, fmt.Errorf("xz stream: %w", err)
	}
	finished = true
	if opts.Progress != nil {
		opts.Progress(total, total)
	}
	return st, nil
}

func copyAsFile(src, dst string) error {
	in, err := os.Open(src)
	if err != nil {
		return err
	}
	defer in.Close()
	out, err := os.OpenFile(dst, os.O_CREATE|os.O_TRUNC|os.O_WRONLY, 0o755)
	if err != nil {
		return err
	}
	defer out.Close()
	_, err = io.Copy(out, in)
	return err
}

func List(tarPath string) ([]string, error) {
	stream, err := OpenXZ(tarPath)
	if err != nil {
		return nil, err
	}
	defer stream.Abort()
	tr := tar.NewReader(stream.Reader)
	var names []string
	for {
		hdr, err := tr.Next()
		if err == io.EOF {
			break
		}
		if err != nil {
			return nil, err
		}
		if rel, ok := clean(hdr.Name); ok {
			names = append(names, rel)
		}
	}
	return names, nil
}

func WriteEntry(tr *tar.Reader, hdr *tar.Header, dest string) error {
	rel, ok := clean(hdr.Name)
	if !ok {
		return nil
	}
	target := filepath.Join(dest, rel)
	switch hdr.Typeflag {
	case tar.TypeDir:
		if err := os.MkdirAll(target, os.FileMode(hdr.Mode)&os.ModePerm|0o700); err != nil {
			return err
		}
		return os.Chmod(target, os.FileMode(hdr.Mode)&os.ModePerm)
	case tar.TypeReg, tar.TypeRegA:
		if err := os.MkdirAll(filepath.Dir(target), 0o755); err != nil {
			return err
		}
		out, err := os.OpenFile(target, os.O_CREATE|os.O_TRUNC|os.O_WRONLY, os.FileMode(hdr.Mode)&os.ModePerm|0o600)
		if err != nil {
			return err
		}
		_, err = io.Copy(out, tr)
		out.Close()
		if err != nil {
			return err
		}
		return os.Chmod(target, os.FileMode(hdr.Mode)&os.ModePerm)
	case tar.TypeSymlink:
		if err := os.MkdirAll(filepath.Dir(target), 0o755); err != nil {
			return err
		}
		os.Remove(target)
		return os.Symlink(hdr.Linkname, target)
	case tar.TypeLink:
		lrel, ok := clean(hdr.Linkname)
		if !ok {
			return nil
		}
		src := filepath.Join(dest, lrel)
		os.Remove(target)
		if err := os.Link(src, target); err != nil {
			return copyAsFile(src, target)
		}
	}
	return nil
}
