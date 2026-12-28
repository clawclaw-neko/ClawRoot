//go:build windows && installer

package main

import (
	"archive/zip"
	"bytes"
	_ "embed"
	"fmt"
	"io"
	"os"
	"os/exec"
	"path/filepath"
	"strings"
	"syscall"
	"time"

	"github.com/lxn/walk"
	. "github.com/lxn/walk/declarative"
	"golang.org/x/sys/windows/registry"
)

//go:embed payload.zip
var payload []byte

const appName = "ClawRoot"

var smokeMode bool

func main() {
	if len(os.Args) > 1 {
		switch os.Args[1] {
		case "--uninstall":
			uninstall()
			return
		case "--smoke":
			smokeMode = true
		}
	}
	runInstaller()
}

func defaultDir() string {
	if la := os.Getenv("LOCALAPPDATA"); la != "" {
		return filepath.Join(la, "Programs", "ClawRoot")
	}
	home, _ := os.UserHomeDir()
	return filepath.Join(home, "ClawRoot")
}

func runInstaller() {
	var mw *walk.MainWindow
	var dirEdit *walk.LineEdit
	var logView *walk.TextEdit
	var bar *walk.ProgressBar

	win := MainWindow{
		AssignTo: &mw,
		Title:    appName + " 安装程序",
		Size:     Size{Width: 620, Height: 420},
		Layout:   VBox{Margins: Margins{Left: 14, Right: 14, Top: 12, Bottom: 12}},
		Children: []Widget{
			Label{Text: "ClawRoot —— Windows 上的 MSYS2 容器管理器"},
			Composite{Layout: HBox{}, Children: []Widget{
				Label{Text: "安装目录"},
				LineEdit{AssignTo: &dirEdit, Text: defaultDir()},
			}},
			Composite{Layout: HBox{}, Children: []Widget{
				PushButton{Text: "安装", OnClicked: func() {
					target := strings.TrimSpace(dirEdit.Text())
					if target == "" {
						target = defaultDir()
					}
					go install(mw, target, logView, bar)
				}},
				PushButton{Text: "退出", OnClicked: func() { mw.Close() }},
				HSpacer{},
			}},
			ProgressBar{AssignTo: &bar, MaxValue: 100},
			TextEdit{AssignTo: &logView, ReadOnly: true, VScroll: true, MinSize: Size{Height: 200}},
		},
	}
	if err := win.Create(); err != nil {
		if smokeMode {
			fmt.Fprintf(os.Stderr, "ClawRoot setup smoke test failed: %v\n", err)
			os.Exit(1)
		}
		walk.MsgBox(nil, appName, err.Error(), walk.MsgBoxIconError)
		return
	}
	if ic, iconErr := walk.NewIconFromResourceId(2); iconErr == nil {
		_ = mw.SetIcon(ic)
	}
	if smokeMode {
		time.AfterFunc(1500*time.Millisecond, func() {
			mw.Synchronize(func() { mw.Close() })
		})
	}
	mw.Run()
}

func logf(te *walk.TextEdit, mw *walk.MainWindow, format string, args ...any) {
	s := fmt.Sprintf(format, args...)
	mw.Synchronize(func() { te.AppendText(s + "\r\n") })
}

func install(mw *walk.MainWindow, target string, logView *walk.TextEdit, bar *walk.ProgressBar) {
	logf(logView, mw, "安装到 %s", target)
	if err := os.MkdirAll(target, 0o755); err != nil {
		logf(logView, mw, "创建目录失败: %v", err)
		return
	}
	zr, err := zip.NewReader(bytes.NewReader(payload), int64(len(payload)))
	if err != nil {
		logf(logView, mw, "安装包损坏: %v", err)
		return
	}
	total := len(zr.File)
	for i, f := range zr.File {
		if f.FileInfo().IsDir() {
			continue
		}
		dst := filepath.Join(target, filepath.FromSlash(f.Name))
		if err := os.MkdirAll(filepath.Dir(dst), 0o755); err != nil {
			logf(logView, mw, "创建 %s 失败: %v", dst, err)
			return
		}
		rc, err := f.Open()
		if err != nil {
			logf(logView, mw, "读取 %s 失败: %v", f.Name, err)
			return
		}
		out, err := os.Create(dst)
		if err == nil {
			_, err = io.Copy(out, rc)
			out.Close()
		}
		rc.Close()
		if err != nil {
			logf(logView, mw, "写入 %s 失败: %v", dst, err)
			return
		}
		pct := (i + 1) * 100 / total
		mw.Synchronize(func() { bar.SetValue(pct) })
		logf(logView, mw, "  %s", f.Name)
	}

	addToPath(target)
	createShortcut(target, "ClawRoot", "clawroot-gui.exe", "")
	writeUninstaller(target)
	registerUninstall(target)
	logf(logView, mw, "安装完成。可从开始菜单启动 %s。", appName)
	if walk.MsgBox(mw, appName, "安装完成，立即启动？", walk.MsgBoxIconQuestion|walk.MsgBoxYesNo) == walk.DlgCmdYes {
		startApp(target)
	}
}

func addToPath(dir string) {
	k, err := registry.OpenKey(registry.CURRENT_USER, `Environment`, registry.QUERY_VALUE|registry.SET_VALUE)
	if err != nil {
		return
	}
	defer k.Close()
	cur, _, _ := k.GetStringValue("Path")
	parts := strings.Split(cur, ";")
	for _, p := range parts {
		if strings.EqualFold(strings.TrimSpace(p), dir) {
			return
		}
	}
	next := strings.TrimRight(cur, ";")
	if next != "" {
		next += ";"
	}
	next += dir
	_ = k.SetStringValue("Path", next)
}

func createShortcut(dir, name, exe, args string) {
	programs := os.Getenv("APPDATA")
	if programs == "" {
		return
	}
	lnk := filepath.Join(programs, "Microsoft", "Windows", "Start Menu", "Programs", name+".lnk")
	script := fmt.Sprintf(`$s=(New-Object -ComObject WScript.Shell).CreateShortcut('%s');$s.TargetPath='%s';$s.WorkingDirectory='%s';$s.IconLocation='%s';$s.Save()`,
		lnk, filepath.Join(dir, exe), dir, filepath.Join(dir, exe))
	_ = exec.Command("powershell", "-NoProfile", "-NonInteractive", "-Command", script).Run()
}

func writeUninstaller(dir string) {
	script := `$ErrorActionPreference='SilentlyContinue'
$dir = Split-Path -Parent $MyInvocation.MyCommand.Path
$lnk = Join-Path $env:APPDATA ('Microsoft\Windows\Start Menu\Programs\ClawRoot.lnk')
Remove-Item $lnk -Force
$k = 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\ClawRoot'
Remove-Item $k -Recurse -Force
$p = (Get-ItemProperty 'HKCU:\Environment').Path
$new = ($p.Split(';') | Where-Object { $_ -ne $dir }) -join ';'
Set-ItemProperty 'HKCU:\Environment' -Name Path -Value $new
Start-Sleep -Milliseconds 300
Remove-Item $dir -Recurse -Force
`
	_ = os.WriteFile(filepath.Join(dir, "uninstall.ps1"), []byte(script), 0o644)
}

func registerUninstall(dir string) {
	k, _, err := registry.CreateKey(registry.CURRENT_USER,
		`Software\Microsoft\Windows\CurrentVersion\Uninstall\ClawRoot`, registry.ALL_ACCESS)
	if err != nil {
		return
	}
	defer k.Close()
	_ = k.SetStringValue("DisplayName", appName)
	_ = k.SetStringValue("DisplayVersion", "1.0.0")
	_ = k.SetStringValue("Publisher", "Cyrene-Castorice114")
	_ = k.SetStringValue("InstallLocation", dir)
	_ = k.SetStringValue("UninstallString", fmt.Sprintf(`powershell -NoProfile -ExecutionPolicy Bypass -File "%s"`, filepath.Join(dir, "uninstall.ps1")))
	_ = k.SetStringValue("DisplayIcon", filepath.Join(dir, "clawroot-gui.exe"))
	_ = k.SetDWordValue("NoModify", 1)
	_ = k.SetDWordValue("NoRepair", 1)
}

func startApp(dir string) {
	c := exec.Command(filepath.Join(dir, "clawroot-gui.exe"))
	c.Dir = dir
	c.SysProcAttr = &syscall.SysProcAttr{}
	_ = c.Start()
}

func uninstall() {
	exe, _ := os.Executable()
	dir := filepath.Dir(exe)
	_ = exec.Command("powershell", "-NoProfile", "-ExecutionPolicy", "Bypass",
		"-File", filepath.Join(dir, "uninstall.ps1")).Run()
}
