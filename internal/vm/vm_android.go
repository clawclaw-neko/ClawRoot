//go:build android

package vm

import (
	"archive/zip"
	"errors"
	"fmt"
	"io"
	"os"
	"os/exec"
	"path"
	"path/filepath"
	"runtime"
	"strings"
	"sync"
	"time"

	"clawroot/internal/download"
	"clawroot/internal/util"
)

const (
	podroidURL  = "https://github.com/ExTV/Podroid/releases/download/v1.3.0/Podroid-v1.3.0-release.apk"
	podroidSHA  = "705d7f400e32d8e0b0f49b52c97dc25cd20bc8719bcecc1d24eb070b4456d6a3"
	podroidSize = int64(325165405)
)

// Some networks cannot reliably reach GitHub's large asset endpoint. These
// mirrors are only fallbacks; the APK is always verified against podroidSHA.
var podroidMirrors = []string{
	podroidURL,
	"https://ghproxy.net/" + podroidURL,
	"https://gh-proxy.com/" + podroidURL,
}

const (
	rootfsName  = "alpine-rootfs.squashfs"
	kernelName  = "vmlinuz-virt"
	initrdName  = "initrd.img"
	storageName = "storage.img"
	readyMarker = "Ready!"
)

var (
	mu          sync.Mutex
	installBusy bool
	process     *exec.Cmd
	running     bool
	ready       bool
	phase       = ""
	message     = ""
	lastErr     = ""
	progress    int
	downloaded  int64
	total       = podroidSize
)

type paths struct {
	dir     string
	apk     string
	kernel  string
	initrd  string
	rootfs  string
	qemu    string
	native  string
	storage string
	console string
	serial  string
	term    string
	ctrl    string
	host    string
	qmp     string
	qemuBin string
	qemuLib string
	bridge  string
	launch  string
	stderr  string
	stdout  string
}

func layout() paths {
	dir := filepath.Join(util.HomeDir(), "vm")
	return paths{
		dir:     dir,
		apk:     filepath.Join(dir, "podroid.apk"),
		kernel:  filepath.Join(dir, kernelName),
		initrd:  filepath.Join(dir, initrdName),
		rootfs:  filepath.Join(dir, rootfsName),
		qemu:    filepath.Join(dir, "qemu"),
		native:  filepath.Join(dir, "native"),
		storage: filepath.Join(dir, storageName),
		console: filepath.Join(dir, "console.log"),
		serial:  filepath.Join(dir, "serial.sock"),
		term:    filepath.Join(dir, "terminal.sock"),
		ctrl:    filepath.Join(dir, "ctrl.sock"),
		host:    filepath.Join(dir, "host.sock"),
		qmp:     filepath.Join(dir, "qmp.sock"),
		qemuBin: filepath.Join(dir, "native", "libqemu-system-aarch64.so"),
		qemuLib: filepath.Join(dir, "native", "libslirp.so"),
		bridge:  filepath.Join(dir, "native", "libpodroid-bridge.so"),
		launch:  filepath.Join(dir, "native", "libpodroid-launcher.so"),
		stderr:  filepath.Join(dir, "qemu.err.log"),
		stdout:  filepath.Join(dir, "qemu.out.log"),
	}
}

func Supported() bool { return runtime.GOOS == "android" }

func assetsReadyLocked() bool {
	p := layout()
	required := []string{
		p.kernel, p.initrd, p.rootfs, p.qemuBin, p.qemuLib, p.bridge, p.launch,
	}
	for _, f := range required {
		fi, err := os.Stat(f)
		if err != nil || fi.Size() == 0 {
			return false
		}
	}
	return true
}

// Current returns a snapshot of the VM state without triggering any work.
func Current() Status {
	mu.Lock()
	defer mu.Unlock()
	p := layout()
	st := Status{
		Supported:  true,
		Platform:   runtime.GOOS,
		Installed:  assetsReadyLocked(),
		Running:    running,
		Ready:      ready,
		Phase:      phase,
		Message:    message,
		Error:      lastErr,
		Progress:   progress,
		Downloaded: downloaded,
		Total:      total,
	}
	if fi, err := os.Stat(p.storage); err == nil {
		st.StorageSize = fi.Size()
	}
	if st.Phase == "" {
		if st.Installed {
			st.Phase = "stopped"
			st.Message = "Docker VM 已准备，可以启动。"
		} else {
			st.Phase = "not-installed"
			st.Message = "首次使用需要下载 Podroid v1.3.0 的 VM 资源（约 310 MB）。"
		}
	}
	if st.Running && st.Ready {
		st.Phase = "running"
	}
	return st
}

// Install starts a background download/extraction. It is safe to call again
// while a previous install is in progress.
func Install() error {
	if !Supported() {
		return errors.New("not supported")
	}
	mu.Lock()
	if installBusy {
		mu.Unlock()
		return nil
	}
	if running {
		mu.Unlock()
		return errors.New("Docker VM 正在运行，请先停止")
	}
	if assetsReadyLocked() {
		phase, message, lastErr = "stopped", "Docker VM 已准备，可以启动。", ""
		mu.Unlock()
		return nil
	}
	installBusy = true
	phase = "downloading"
	message = "正在下载 Podroid VM 资源（约 310 MB）…"
	lastErr = ""
	progress = 0
	downloaded = 0
	mu.Unlock()
	go prepare()
	return nil
}

func prepare() {
	p := layout()
	err := os.MkdirAll(p.dir, 0o755)
	if err == nil {
		err = prepareAPK(p)
	}
	if err == nil {
		mu.Lock()
		phase = "extracting"
		message = "正在解压 QEMU、内核与 Alpine rootfs…"
		progress = 0
		mu.Unlock()
		err = extractAPK(p)
	}
	if err == nil {
		_ = os.Remove(p.apk)
		mu.Lock()
		phase = "stopped"
		message = "Docker VM 已准备，可以启动。"
		lastErr = ""
		progress = 100
		installBusy = false
		mu.Unlock()
		return
	}
	mu.Lock()
	phase = "error"
	message = "VM 资源准备失败"
	lastErr = err.Error()
	installBusy = false
	mu.Unlock()
}

func prepareAPK(p paths) error {
	for _, url := range podroidMirrors {
		_, err := download.Download(download.Task{
			URL:      url,
			Dest:     p.apk,
			Retries:  2,
			Timeout:  30 * time.Minute,
			WantSHA:  podroidSHA,
			WantSize: podroidSize,
			Progress: func(done, all int64) {
				mu.Lock()
				downloaded = done
				if all > 0 {
					total = all
					progress = int(done * 100 / all)
				}
				mu.Unlock()
			},
		})
		if err == nil {
			return nil
		}
		mu.Lock()
		lastErr = err.Error()
		mu.Unlock()
	}
	return fmt.Errorf("cannot download Podroid VM resources: %s", lastErr)
}

func extractAPK(p paths) error {
	zr, err := zip.OpenReader(p.apk)
	if err != nil {
		return err
	}
	defer zr.Close()
	for _, f := range zr.File {
		name := ""
		mode := os.FileMode(0o644)
		switch {
		case f.Name == "assets/"+kernelName:
			name = p.kernel
		case f.Name == "assets/"+initrdName:
			name = p.initrd
		case f.Name == "assets/"+rootfsName:
			name = p.rootfs
		case strings.HasPrefix(f.Name, "assets/qemu/"):
			rel := strings.TrimPrefix(f.Name, "assets/qemu/")
			if rel == "" || strings.Contains(rel, "..") || strings.HasPrefix(rel, "/") {
				continue
			}
			name = filepath.Join(p.qemu, filepath.FromSlash(rel))
		case strings.HasPrefix(f.Name, "lib/arm64-v8a/"):
			base := path.Base(f.Name)
			switch base {
			case "libqemu-system-aarch64.so", "libslirp.so", "libpodroid-bridge.so", "libpodroid-launcher.so":
				name = filepath.Join(p.native, base)
				mode = 0o755
			default:
				continue
			}
		default:
			continue
		}
		if f.FileInfo().IsDir() {
			if err := os.MkdirAll(name, 0o755); err != nil {
				return err
			}
			continue
		}
		if err := extractZipFile(f, name, mode); err != nil {
			return err
		}
	}
	if !assetsReadyLocked() {
		return errors.New("Podroid APK is missing VM files")
	}
	_ = os.Chmod(p.qemuBin, 0o755)
	_ = os.Chmod(p.launch, 0o755)
	_ = os.Chmod(p.bridge, 0o755)
	return nil
}

func extractZipFile(f *zip.File, dest string, mode os.FileMode) error {
	if err := os.MkdirAll(filepath.Dir(dest), 0o755); err != nil {
		return err
	}
	rc, err := f.Open()
	if err != nil {
		return err
	}
	defer rc.Close()
	out, err := os.OpenFile(dest, os.O_CREATE|os.O_WRONLY|os.O_TRUNC, mode)
	if err != nil {
		return err
	}
	if _, err := io.Copy(out, rc); err != nil {
		out.Close()
		return err
	}
	return out.Close()
}

func ensureStorage(p paths) error {
	const want = int64(2 * 1024 * 1024 * 1024)
	if fi, err := os.Stat(p.storage); err == nil {
		if fi.Size() < want {
			return os.Truncate(p.storage, want)
		}
		return nil
	}
	f, err := os.OpenFile(p.storage, os.O_CREATE|os.O_RDWR, 0o644)
	if err != nil {
		return err
	}
	defer f.Close()
	return f.Truncate(want)
}

// Start launches QEMU and returns as soon as the process has been spawned.
// Boot completion is reported through Status.Ready.
func Start() error {
	if !Supported() {
		return errors.New("not supported")
	}
	mu.Lock()
	defer mu.Unlock()
	if installBusy {
		return errors.New("VM 资源仍在准备中")
	}
	if running {
		return nil
	}
	if !assetsReadyLocked() {
		return errors.New("请先准备 VM 资源")
	}
	p := layout()
	if err := os.Remove(p.console); err != nil && !os.IsNotExist(err) {
		return err
	}
	for _, s := range []string{p.serial, p.term, p.ctrl, p.host, p.qmp} {
		_ = os.Remove(s)
	}
	if err := ensureStorage(p); err != nil {
		phase, message, lastErr = "error", "无法创建 VM 磁盘", err.Error()
		return err
	}
	args := qemuArgs(p)
	var cmd *exec.Cmd
	if _, err := os.Stat(p.launch); err == nil {
		cmd = exec.Command(p.launch, append([]string{p.qemuBin}, args...)...)
	} else {
		cmd = exec.Command(p.qemuBin, args...)
	}
	cmd.Dir = p.dir
	cmd.Env = EnvWith(map[string]string{"LD_LIBRARY_PATH": p.native})
	outLog, errLog := openLog(p.stdout), openLog(p.stderr)
	cmd.Stdout, cmd.Stderr = outLog, errLog
	if err := cmd.Start(); err != nil {
		phase, message, lastErr = "error", "VM 启动失败", err.Error()
		return err
	}
	if outLog != nil {
		outLog.Close()
	}
	if errLog != nil {
		errLog.Close()
	}
	process = cmd
	running, ready = true, false
	phase = "starting"
	message = "正在启动 Docker VM（首次启动会初始化磁盘，可能需要 1–3 分钟）…"
	lastErr = ""
	progress = 100
	go monitorVM(cmd, p)
	return nil
}

func openLog(name string) *os.File {
	f, err := os.OpenFile(name, os.O_CREATE|os.O_WRONLY|os.O_TRUNC, 0o644)
	if err != nil {
		return nil
	}
	return f
}

func qemuArgs(p paths) []string {
	const ram = "1024"
	const cpus = "2"
	const tb = "256"
	appendLine := "console=ttyAMA0 mitigations=off arm64.nompam androidip=10.0.2.15 podroid.dns=223.5.5.5,119.29.29.29 podroid.x11.dpi=96 podroid.tty=hvc0"
	return []string{
		"-M", "virt,gic-version=3",
		"-cpu", "max,pauth-impdef=on",
		"-accel", "tcg,thread=multi,tb-size=" + tb,
		"-smp", cpus,
		"-m", ram,
		"-kernel", p.kernel,
		"-initrd", p.initrd,
		"-append", appendLine,
		"-object", "iothread,id=iothread0",
		"-device", "virtio-blk-pci,drive=drive1,num-queues=2,iothread=iothread0",
		"-drive", "file=" + p.storage + ",if=none,id=drive1,format=raw,cache=writeback,aio=threads,discard=unmap,detect-zeroes=unmap",
		"-object", "iothread,id=iothread1",
		"-device", "virtio-blk-pci,drive=drive2,num-queues=2,iothread=iothread1",
		"-drive", "file=" + p.rootfs + ",if=none,id=drive2,format=raw,readonly=on,cache=writeback,aio=threads",
		"-netdev", "user,id=net0,ipv6=off",
		"-device", "virtio-net-pci,netdev=net0,romfile=",
		"-serial", "file:" + p.console,
		"-device", "virtio-serial-pci",
		"-chardev", "socket,id=term0,path=" + p.term + ",server=on,wait=off",
		"-device", "virtconsole,chardev=term0,name=org.podroid.term",
		"-chardev", "socket,id=ctrl0,path=" + p.ctrl + ",server=on,wait=off",
		"-device", "virtconsole,chardev=ctrl0,name=org.podroid.ctrl",
		"-chardev", "socket,id=host0,path=" + p.host + ",server=on,wait=off",
		"-device", "virtconsole,chardev=host0,name=org.podroid.host",
		"-display", "none",
		"-qmp", "unix:" + p.qmp + ",server,nowait",
	}
}

func monitorVM(cmd *exec.Cmd, p paths) {
	exited := make(chan error, 1)
	go func() { exited <- cmd.Wait() }()
	ticker := time.NewTicker(500 * time.Millisecond)
	defer ticker.Stop()
	for {
		select {
		case err := <-exited:
			mu.Lock()
			if process == cmd {
				process = nil
				running, ready = false, false
				if phase == "stopping" {
					phase = "stopped"
					message = "Docker VM 已停止。"
					lastErr = ""
				} else {
					phase = "stopped"
					message = "Docker VM 已停止。"
					if err != nil {
						phase = "error"
						message = "Docker VM 意外退出"
						lastErr = err.Error()
					}
				}
			}
			mu.Unlock()
			return
		case <-ticker.C:
			mu.Lock()
			if process != cmd || ready {
				mu.Unlock()
				continue
			}
			data, _ := os.ReadFile(p.console)
			if strings.Contains(string(data), readyMarker) {
				ready = true
				phase = "running"
				message = "Docker VM 已就绪。"
				lastErr = ""
			}
			mu.Unlock()
		}
	}
}

// Stop kills the VM process. The guest disk remains untouched.
func Stop() error {
	if !Supported() {
		return errors.New("not supported")
	}
	mu.Lock()
	defer mu.Unlock()
	if !running || process == nil {
		phase, message = "stopped", "Docker VM 未运行。"
		return nil
	}
	phase, message = "stopping", "正在停止 Docker VM…"
	ready = false
	cmd := process
	if cmd.Process != nil {
		_ = cmd.Process.Kill()
	}
	return nil
}

// TerminalReady reports whether the guest login console is reachable.
func TerminalReady() bool {
	mu.Lock()
	defer mu.Unlock()
	return ready
}

// Bridge returns the Podroid terminal bridge and its two Unix sockets.
func Bridge() (string, string, string, error) {
	p := layout()
	if !assetsReadyLocked() {
		return "", "", "", errors.New("VM resources are not ready")
	}
	return p.bridge, p.term, p.ctrl, nil
}
