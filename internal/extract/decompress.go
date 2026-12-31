package extract

import (
	"fmt"
	"io"
	"os"
)

// DecompressXZTo turns an .xz-compressed tar into a plain tar file. WSL's
// importer needs a normal tar, and streaming it to disk keeps the original
// tar headers (modes, symlinks, hardlinks) without extracting the Linux tree
// onto a Windows filesystem.
func DecompressXZTo(src, dst string, progress func(done, total int64)) (int64, error) {
	stream, err := OpenXZ(src)
	if err != nil {
		return 0, fmt.Errorf("xz reader: %w", err)
	}
	finished := false
	defer func() {
		if !finished {
			stream.Abort()
		}
	}()

	out, err := os.Create(dst)
	if err != nil {
		return 0, err
	}
	closed := false
	defer func() {
		if !closed {
			_ = out.Close()
		}
	}()

	total := int64(0)
	var reader io.Reader = stream.Reader
	if progress != nil {
		total = UncompressedSize(src)
		progress(0, total)
		reader = &countingReader{reader: reader, total: total, report: progress}
	}
	n, copyErr := io.Copy(out, reader)
	closed = true
	closeErr := out.Close()
	waitErr := stream.Wait()
	finished = true
	if copyErr != nil {
		return n, copyErr
	}
	if closeErr != nil {
		return n, closeErr
	}
	if waitErr != nil {
		return n, waitErr
	}
	if progress != nil {
		progress(n, total)
	}
	return n, nil
}
