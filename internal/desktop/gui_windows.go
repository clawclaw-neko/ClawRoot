//go:build windows

package desktop

import (
	"os"
	"os/exec"
	"path/filepath"
	"strings"
	"sync"
	"syscall"
	"time"

	"github.com/lxn/walk"
	. "github.com/lxn/walk/declarative"

	"clawroot/internal/catalog"
	"clawroot/internal/config"
	"clawroot/internal/container"
	"clawroot/internal/util"
)

type mw struct {
	*walk.MainWindow

	status *walk.Label
	tabs   *walk.TabWidget

	containers *walk.TableView
	model      *containerModel

	installPick *walk.ComboBox
	installRel  *walk.ComboBox
	installName *walk.LineEdit
	installSrc  *walk.ComboBox
	installBtn  *walk.PushButton
	progress    *walk.ProgressBar
	installLog  *walk.TextEdit

	tools     *walk.ListBox
	toolLog   *walk.TextEdit
	toolLabel *walk.Label

	filesPath  *walk.LineEdit
	filesList  *walk.ListBox
	filesModel *stringListModel
	files      []fsItem

	cfgRegion     *walk.ComboBox
	cfgProviders  *walk.LineEdit
	cfgRetries    *walk.NumberEdit
	cfgTimeout    *walk.NumberEdit
	cfgIntegrity  *walk.CheckBox
	cfgDeep       *walk.CheckBox
	cfgAutoRepair *walk.CheckBox
	cfgKeepCache  *walk.CheckBox
	cfgShell      *walk.LineEdit
	cfgUser       *walk.LineEdit
	cfgBinds      *walk.LineEdit
	cfgEnv        *walk.LineEdit

	cfg     config.Config
	distros []catalog.Distro
	jobs    sync.Map
}

type containerModel struct {
	walk.TableModelBase
	walk.ListModelBase
	mu    sync.Mutex
	rows  []Row
	icons []*walk.Icon
}

func (m *containerModel) RowCount() int  { m.mu.Lock(); defer m.mu.Unlock(); return len(m.rows) }
func (m *containerModel) ItemCount() int { return m.RowCount() }

func (m *containerModel) Value(row, col int) interface{} {
	m.mu.Lock()
	defer m.mu.Unlock()
	if row < 0 || row >= len(m.rows) {
		return ""
	}
	r := m.rows[row]
	switch col {
	case 0:
		return r.Name
	case 1:
		return r.Distro + " " + r.Release
	case 2:
		return r.Arch
	case 3:
		return r.Size
	case 4:
		return r.State
	}
	return ""
}

func (m *containerModel) Image(index int) interface{} {
	m.mu.Lock()
	defer m.mu.Unlock()
	if index >= 0 && index < len(m.icons) {
		return m.icons[index]
	}
	return ""
}

func (m *containerModel) set(rows []Row, icons []*walk.Icon) {
	m.mu.Lock()
	m.rows, m.icons = rows, icons
	m.mu.Unlock()
	m.PublishRowsReset()
	m.PublishItemsReset()
}

type stringListModel struct {
	walk.ListModelBase
	mu    sync.Mutex
	items []string
}

func (m *stringListModel) ItemCount() int { m.mu.Lock(); defer m.mu.Unlock(); return len(m.items) }
func (m *stringListModel) Value(i int) interface{} {
	m.mu.Lock()
	defer m.mu.Unlock()
	if i >= 0 && i < len(m.items) {
		return m.items[i]
	}
	return ""
}
func (m *stringListModel) set(items []string) {
	m.mu.Lock()
	m.items = items
	m.mu.Unlock()
	m.PublishItemsReset()
}

type fsItem struct {
	Name string
	Dir  bool
	Size int64
}

func newMainWindow() (*mw, error) {
	m := &mw{cfg: loadConfig()}
	if cat, err := catalog.Load(); err == nil {
		m.distros = cat.Distros
	}
	m.model = &containerModel{}
	m.filesModel = &stringListModel{}

	win := MainWindow{
		AssignTo: &m.MainWindow,
		Title:    appTitle + " · Windows",
		Size:     Size{Width: 1040, Height: 720},
		MinSize:  Size{Width: 860, Height: 560},
		Layout:   VBox{MarginsZero: true, SpacingZero: true},
		Children: []Widget{
			Composite{
				Layout: VBox{Margins: Margins{Left: 10, Right: 10, Top: 8, Bottom: 0}, Spacing: 4},
				Children: []Widget{
					Label{AssignTo: &m.status, Text: "就绪"},
					TabWidget{
						AssignTo: &m.tabs,
						Pages: []TabPage{
							m.containersPage(),
							m.installPage(),
							m.toolsPage(),
							m.filesPage(),
							m.settingsPage(),
						},
					},
				},
			},
		},
	}
	if err := win.Create(); err != nil {
		return nil, err
	}
	m.SetIcon(newAppIcon())
	m.Closing().Attach(func(canceled *bool, reason walk.CloseReason) { m.stopDesktop() })
	m.refreshContainers()
	m.refreshInstall()
	m.fillSettings()
	return m, nil
}

func (m *mw) setStatus(s string) {
	if m.status != nil {
		m.status.SetText(s)
	}
}

func (m *mw) uiCall(fn func())  { m.Synchronize(fn) }
func (m *mw) uiStatus(s string) { m.uiCall(func() { m.setStatus(s) }) }

func versionString() string { return "1.0.0" }

// ---------------------------------------------------------------- containers

func (m *mw) containersPage() TabPage {
	return TabPage{
		Title:  "容器",
		Layout: VBox{},
		Children: []Widget{
			Composite{Layout: HBox{}, Children: []Widget{
				PushButton{Text: "刷新", OnClicked: m.refreshContainers},
				PushButton{Text: "终端", OnClicked: func() { m.withSelected(m.openTerminal) }},
				PushButton{Text: "文件", OnClicked: func() { m.withSelected(m.showFiles) }},
				PushButton{Text: "工具", OnClicked: func() {
					m.withSelected(func(n string) { m.toolLabel.SetText("目标容器：" + n); m.tabs.SetCurrentIndex(2) })
				}},
				PushButton{Text: "检查", OnClicked: func() { m.withSelected(m.runCheck) }},
				PushButton{Text: "修复", OnClicked: func() { m.withSelected(m.runRepair) }},
				PushButton{Text: "删除", OnClicked: func() { m.withSelected(m.runRemove) }},
			}},
			TableView{
				AssignTo: &m.containers,
				Columns: []TableViewColumn{
					{Title: "容器", Width: 170},
					{Title: "发行版", Width: 190},
					{Title: "架构", Width: 90},
					{Title: "大小", Width: 100},
					{Title: "状态", Width: 100},
				},
				Model: m.model,
			},
		},
	}
}

func (m *mw) selectedName() string {
	if m.containers == nil {
		return ""
	}
	idx := m.containers.CurrentIndex()
	m.model.mu.Lock()
	defer m.model.mu.Unlock()
	if idx >= 0 && idx < len(m.model.rows) {
		return m.model.rows[idx].Name
	}
	return ""
}

func (m *mw) withSelected(fn func(string)) {
	name := m.selectedName()
	if name == "" {
		walk.MsgBox(m, appTitle, "请先在列表中选择一个容器", walk.MsgBoxIconInformation)
		return
	}
	fn(name)
}

func (m *mw) refreshContainers() {
	rows := loadRows()
	icons := make([]*walk.Icon, len(rows))
	for i := range rows {
		icons[i] = catalogIcon(rows[i].IconFile, rows[i].Icon, rows[i].Color)
	}
	m.model.set(rows, icons)
	m.setStatus(fmtSprintf("共 %d 个容器 · %s", len(rows), util.HomeDir()))
}

func (m *mw) runCheck(name string) {
	m.setStatus("检查 " + name + " …")
	go func() {
		c, err := container.Load(name)
		if err != nil {
			m.uiStatus("检查失败: " + err.Error())
			return
		}
		res, err := c.Check(container.CheckOptions{})
		if err != nil {
			m.uiStatus("检查失败: " + err.Error())
			return
		}
		if res.OK {
			m.uiStatus(fmtSprintf("%s 完整性通过（%d 个文件）", name, res.Total))
		} else {
			m.uiStatus(fmtSprintf("%s 异常：缺失 %d，变更 %d", name, res.Missing, res.Changed))
		}
	}()
}

func (m *mw) runRepair(name string) {
	m.setStatus("修复 " + name + " …")
	go func() {
		c, err := container.Load(name)
		if err != nil {
			m.uiStatus("修复失败: " + err.Error())
			return
		}
		n, err := c.Repair(container.RepairOptions{Base: true})
		if err != nil {
			m.uiStatus("修复失败: " + err.Error())
			return
		}
		m.uiCall(m.refreshContainers)
		m.uiStatus(fmtSprintf("%s 已恢复 %d 个文件", name, n))
	}()
}

func (m *mw) runRemove(name string) {
	if walk.MsgBox(m, appTitle, "删除容器 "+name+"？", walk.MsgBoxIconQuestion|walk.MsgBoxYesNo) != walk.DlgCmdYes {
		return
	}
	go func() {
		c, err := container.Load(name)
		if err != nil {
			m.uiStatus("删除失败: " + err.Error())
			return
		}
		if err := c.Remove(true, true); err != nil {
			m.uiStatus("删除失败: " + err.Error())
			return
		}
		m.uiCall(m.refreshContainers)
		m.uiStatus("已删除 " + name)
	}()
}

func (m *mw) openTerminal(name string) {
	exe, err := os.Executable()
	if err != nil {
		walk.MsgBox(m, appTitle, err.Error(), walk.MsgBoxIconError)
		return
	}
	// The GUI is a Windows-subsystem binary, so delegate terminal sessions to
	// the console subsystem engine shipped next to it. This also means the GUI
	// can stay console-less when launched from Explorer.
	engine := filepath.Join(filepath.Dir(exe), "clawroot.exe")
	if info, statErr := os.Stat(engine); statErr != nil || info.IsDir() {
		walk.MsgBox(m, appTitle, "找不到同目录下的 clawroot.exe，请重新安装 ClawRoot。", walk.MsgBoxIconError)
		return
	}
	cmd := exec.Command(engine, "login", name)
	cmd.Env = append(os.Environ(), "CLAWROOT_HOME="+util.HomeDir(), "CLAWROOT_LANG=zh-CN")
	cmd.SysProcAttr = &syscall.SysProcAttr{CreationFlags: 0x00000010} // CREATE_NEW_CONSOLE
	if err := cmd.Start(); err != nil {
		walk.MsgBox(m, appTitle, "无法打开终端: "+err.Error(), walk.MsgBoxIconError)
	}
}

// ------------------------------------------------------------------ install

func (m *mw) installPage() TabPage {
	names := make([]string, len(m.distros))
	icons := make([]*walk.Icon, len(m.distros))
	for i, d := range m.distros {
		names[i] = d.Title
		icons[i] = catalogIcon(d.IconFile, d.Icon, d.Color)
	}
	return TabPage{
		Title:  "安装",
		Layout: VBox{},
		Children: []Widget{
			GroupBox{
				Title:  "发行版",
				Layout: Grid{Columns: 4, Spacing: 6},
				Children: []Widget{
					Label{Text: "发行版"},
					ComboBox{AssignTo: &m.installPick, Model: &iconComboModel{names: names, icons: icons}, OnCurrentIndexChanged: m.onPick},
					Label{Text: "容器名"},
					LineEdit{AssignTo: &m.installName},
					Label{Text: "版本"},
					ComboBox{AssignTo: &m.installRel, Editable: true},
					Label{Text: "下载源"},
					ComboBox{AssignTo: &m.installSrc, Model: []string{"自动", "国内镜像", "海外官方"}},
				},
			},
			Composite{Layout: HBox{}, Children: []Widget{
				PushButton{AssignTo: &m.installBtn, Text: "开始安装", OnClicked: m.startInstall},
				PushButton{Text: "启动桌面 VNC", OnClicked: func() { m.withSelected(m.startDesktop) }},
				PushButton{Text: "停止桌面", OnClicked: m.stopDesktop},
				HSpacer{},
			}},
			ProgressBar{AssignTo: &m.progress, MaxValue: 100},
			TextEdit{AssignTo: &m.installLog, ReadOnly: true, VScroll: true, MinSize: Size{Height: 190}},
		},
	}
}

func (m *mw) refreshInstall() {
	if m.installSrc != nil {
		m.installSrc.SetCurrentIndex(0)
	}
	m.onPick()
}

func (m *mw) onPick() {
	if m.installPick == nil || m.installRel == nil || m.installName == nil {
		return
	}
	idx := m.installPick.CurrentIndex()
	if idx < 0 || idx >= len(m.distros) {
		return
	}
	d := m.distros[idx]
	if m.installName.Text() == "" {
		m.installName.SetText(d.ID)
	}
	rels := d.Prefer
	if len(rels) == 0 {
		rels = []string{"base"}
	}
	m.installRel.SetModel(rels)
	m.installRel.SetCurrentIndex(0)
}

func (m *mw) startInstall() {
	idx := m.installPick.CurrentIndex()
	if idx < 0 || idx >= len(m.distros) {
		walk.MsgBox(m, appTitle, "请选择发行版", walk.MsgBoxIconInformation)
		return
	}
	d := m.distros[idx]
	name := strings.TrimSpace(m.installName.Text())
	if name == "" {
		name = d.ID
	}
	if err := container.ValidName(name); err != nil {
		walk.MsgBox(m, appTitle, "名称不合法: "+err.Error(), walk.MsgBoxIconWarning)
		return
	}
	if util.IsDir(container.ContainerDir(name)) {
		walk.MsgBox(m, appTitle, "容器已存在: "+name, walk.MsgBoxIconWarning)
		return
	}
	if _, busy := m.jobs.Load(name); busy {
		walk.MsgBox(m, appTitle, "该容器正在安装", walk.MsgBoxIconInformation)
		return
	}
	region := "auto"
	switch m.installSrc.CurrentIndex() {
	case 1:
		region = "cn"
	case 2:
		region = "global"
	}
	release := strings.TrimSpace(m.installRel.Text())
	if release == "" {
		release = "base"
	}
	j := &job{}
	m.jobs.Store(name, j)
	m.installBtn.SetEnabled(false)
	m.installLog.SetText("")
	m.progress.SetValue(0)
	m.setStatus("安装 " + name + " …")
	go func() {
		_, err := container.Install(container.InstallOptions{
			Name: name, Distro: d.ID, Release: release, Region: region,
			Log: j.log, Stage: j.stageSet,
		})
		j.mu.Lock()
		j.err = ""
		if err != nil {
			j.err = err.Error()
		}
		j.mu.Unlock()
		m.jobs.Delete(name)
		m.uiCall(func() {
			m.installBtn.SetEnabled(true)
			m.refreshContainers()
			if err != nil {
				m.setStatus("安装失败: " + err.Error())
				walk.MsgBox(m, appTitle, "安装失败: "+err.Error(), walk.MsgBoxIconError)
			} else {
				m.setStatus("已安装 " + name)
			}
		})
	}()
	go m.pumpJob(name, j)
}

func (m *mw) pumpJob(name string, j *job) {
	last := int64(-1)
	for {
		stage, done, total, errText, logs := j.snapshot()
		pct := int64(0)
		if total > 0 {
			pct = done * 100 / total
		}
		if pct != last {
			last = pct
			p, s := int(pct), stage
			text := strings.Join(logs, "\n")
			if len(text) > 20000 {
				text = text[len(text)-20000:]
			}
			m.uiCall(func() {
				m.progress.SetValue(p)
				m.installLog.SetText(text)
				m.setStatus(fmtSprintf("%s: %s %d%%", name, stageLabel(s), p))
			})
		}
		if errText != "" {
			break
		}
		if _, active := m.jobs.Load(name); !active {
			break
		}
		time.Sleep(300 * time.Millisecond)
	}
}

func stageLabel(s string) string {
	switch s {
	case "queued":
		return "排队中"
	case "resolve":
		return "解析镜像"
	case "download":
		return "下载"
	case "extract":
		return "解压"
	case "finalize":
		return "配置"
	case "done":
		return "完成"
	case "failed":
		return "失败"
	}
	return s
}

// ------------------------------------------------------------------- desktop

var desktopMu sync.Mutex
var desktopCmd *exec.Cmd

func (m *mw) startDesktop(name string) {
	desktopMu.Lock()
	if desktopCmd != nil {
		desktopMu.Unlock()
		walk.MsgBox(m, appTitle, "桌面已在运行", walk.MsgBoxIconInformation)
		return
	}
	desktopMu.Unlock()
	m.setStatus("启动 VNC 桌面 …")
	go func() {
		c, err := container.Load(name)
		if err != nil {
			m.uiStatus(err.Error())
			return
		}
		script := "command -v vncserver >/dev/null 2>&1 || { echo '请先在工具箱安装可视化桌面'; exit 1; }; " +
			"rm -f /tmp/.X1-lock; vncserver :1 -geometry 1280x720 -depth 24 -localhost no -fg"
		cmd, err := c.Command(container.RunOptions{Command: []string{"/bin/sh", "-c", script}})
		if err != nil {
			m.uiStatus(err.Error())
			return
		}
		hideWindow(cmd)
		if err := cmd.Start(); err != nil {
			m.uiStatus("桌面启动失败: " + err.Error())
			return
		}
		desktopMu.Lock()
		desktopCmd = cmd
		desktopMu.Unlock()
		m.uiStatus("VNC 已启动：127.0.0.1:5901")
		_ = cmd.Wait()
		desktopMu.Lock()
		desktopCmd = nil
		desktopMu.Unlock()
	}()
}

func (m *mw) stopDesktop() {
	desktopMu.Lock()
	cmd := desktopCmd
	desktopCmd = nil
	desktopMu.Unlock()
	if cmd != nil && cmd.Process != nil {
		killTree(cmd.Process.Pid)
		m.setStatus("桌面已停止")
	}
}

func killTree(pid int) {
	c := exec.Command("taskkill", "/PID", fmtSprintf("%d", pid), "/T", "/F")
	c.SysProcAttr = &syscall.SysProcAttr{HideWindow: true}
	_ = c.Run()
}

// --------------------------------------------------------------------- tools

type toolSpec struct {
	Title string
	Desc  string
	Need  []string
	Build func(vals []string) string
}

var toolList = []toolSpec{
	{"配置 pacman 国内镜像", "把 MSYS2 的 pacman 源切换到清华 TUNA。", nil, func([]string) string {
		return "sed -i 's|^Server = .*|Server = https://mirrors.tuna.tsinghua.edu.cn/msys2/mingw/x86_64|' /etc/pacman.d/mirrorlist.mingw64; " +
			"sed -i 's|^Server = .*|Server = https://mirrors.tuna.tsinghua.edu.cn/msys2/msys/$arch|' /etc/pacman.d/mirrorlist.msys; echo 已切换国内镜像"
	}},
	{"安装常用命令", "git vim curl wget unzip nano python。", nil, func([]string) string {
		return "pacman -Sy --noconfirm --needed git vim curl wget unzip nano python; echo 完成"
	}},
	{"安装可视化桌面", "Xorg + XFCE + TigerVNC。", nil, func([]string) string {
		return "pacman -Sy --noconfirm --needed mingw-w64-x86_64-xorg-server mingw-w64-x86_64-tigervnc mingw-w64-x86_64-xfce4 mingw-w64-x86_64-xfce4-terminal; echo 已安装"
	}},
	{"新建 sudo 用户", "创建用户并配置 sudoers。", []string{"user", "pass"}, func(v []string) string {
		return fmtSprintf("id %s >/dev/null 2>&1 || useradd -m -s /bin/bash %s; echo '%s:%s' | chpasswd; "+
			"mkdir -p /etc/sudoers.d; echo '%s ALL=(ALL) ALL' > /etc/sudoers.d/clawroot-%s; echo ok", v[0], v[0], v[0], v[1], v[0], v[0])
	}},
	{"修改 root 用户名", "重命名 UID 0（保留 /root）。", []string{"name"}, func(v []string) string {
		n := v[0]
		return fmtSprintf("cp -a /etc/passwd /etc/passwd.clawroot.bak; sed -i 's/^root:/%s:/' /etc/passwd; sed -i 's/^root:/%s:/' /etc/group; echo 已改名 %s", n, n, n)
	}},
	{"设置时区", "TZ=Asia/Shanghai。", nil, func([]string) string {
		return "export TZ=Asia/Shanghai; date; echo ok"
	}},
	{"清理空间", "pacman 缓存与临时目录。", nil, func([]string) string {
		return "pacman -Sc --noconfirm; rm -rf /tmp/* /var/tmp/*; du -sh / 2>/dev/null; echo ok"
	}},
	{"安装中文环境", "Noto CJK 字体与 locale。", nil, func([]string) string {
		return "pacman -Sy --noconfirm --needed mingw-w64-x86_64-noto-fonts; echo 已安装中文字体"
	}},
}

func (m *mw) toolsPage() TabPage {
	names := make([]string, len(toolList))
	for i, t := range toolList {
		names[i] = t.Title
	}
	return TabPage{
		Title:  "工具箱",
		Layout: VBox{},
		Children: []Widget{
			Label{AssignTo: &m.toolLabel, Text: "目标容器：未选择"},
			ListBox{AssignTo: &m.tools, Model: names, OnCurrentIndexChanged: func() {
				if i := m.tools.CurrentIndex(); i >= 0 && i < len(toolList) {
					m.setStatus(toolList[i].Desc)
				}
			}},
			Composite{Layout: HBox{}, Children: []Widget{
				PushButton{Text: "运行", OnClicked: m.runTool},
				PushButton{Text: "清空", OnClicked: func() { m.toolLog.SetText("") }},
				HSpacer{},
			}},
			TextEdit{AssignTo: &m.toolLog, ReadOnly: true, VScroll: true, HScroll: true, MinSize: Size{Height: 220}},
		},
	}
}

func (m *mw) runTool() {
	idx := m.tools.CurrentIndex()
	if idx < 0 || idx >= len(toolList) {
		walk.MsgBox(m, appTitle, "请选择工具", walk.MsgBoxIconInformation)
		return
	}
	t := toolList[idx]
	name := m.selectedName()
	if name == "" {
		name = strings.TrimPrefix(m.toolLabel.Text(), "目标容器：")
	}
	if name == "" || name == "未选择" {
		walk.MsgBox(m, appTitle, "请先在容器页选择容器", walk.MsgBoxIconInformation)
		return
	}
	vals := []string{}
	for _, need := range t.Need {
		v, err := promptText(m, need)
		if err != nil {
			return
		}
		vals = append(vals, v)
	}
	c, err := container.Load(name)
	if err != nil {
		m.toolLog.AppendText("错误: " + err.Error() + "\n")
		return
	}
	cmd, err := c.Command(container.RunOptions{Command: []string{"/bin/sh", "-c", t.Build(vals)}})
	if err != nil {
		m.toolLog.AppendText("错误: " + err.Error() + "\n")
		return
	}
	hideWindow(cmd)
	out := &safeWriter{m: m}
	cmd.Stdout = out
	cmd.Stderr = out
	m.toolLog.AppendText("\n$ " + t.Title + "\n")
	m.setStatus("运行 " + t.Title + " …")
	go func() {
		err := cmd.Run()
		m.uiCall(func() {
			if err != nil {
				m.toolLog.AppendText("结束: " + err.Error() + "\n")
				m.setStatus("失败: " + err.Error())
			} else {
				m.toolLog.AppendText("完成\n")
				m.setStatus(t.Title + " 完成")
			}
		})
	}()
}

type safeWriter struct{ m *mw }

func (w *safeWriter) Write(p []byte) (int, error) {
	s := string(p)
	w.m.uiCall(func() { w.m.toolLog.AppendText(s) })
	return len(p), nil
}

// --------------------------------------------------------------------- files

func (m *mw) filesPage() TabPage {
	return TabPage{
		Title:  "文件",
		Layout: VBox{},
		Children: []Widget{
			Composite{Layout: HBox{}, Children: []Widget{
				Label{Text: "路径"},
				LineEdit{AssignTo: &m.filesPath, Text: "/"},
				PushButton{Text: "打开", OnClicked: func() { m.loadFiles(m.filesPath.Text()) }},
				PushButton{Text: "上一级", OnClicked: func() {
					p := strings.TrimSuffix(m.filesPath.Text(), "/")
					if i := strings.LastIndex(p, "/"); i > 0 {
						p = p[:i]
					} else {
						p = "/"
					}
					m.loadFiles(p)
				}},
			}},
			ListBox{AssignTo: &m.filesList, Model: m.filesModel, OnItemActivated: m.openFileItem},
		},
	}
}

func (m *mw) showFiles(name string) {
	m.toolLabel.SetText("目标容器：" + name)
	m.tabs.SetCurrentIndex(3)
	m.loadFiles("/")
}

func (m *mw) currentContainer() string {
	return strings.TrimPrefix(strings.TrimSpace(m.toolLabel.Text()), "目标容器：")
}

func (m *mw) loadFiles(p string) {
	name := m.currentContainer()
	if name == "" || name == "未选择" {
		m.filesModel.set(nil)
		return
	}
	c, err := container.Load(name)
	if err != nil {
		m.setStatus("读取失败: " + err.Error())
		return
	}
	clean := "/" + strings.Trim(strings.ReplaceAll(p, "\\", "/"), "/")
	full := filepath.Join(c.Rootfs, filepath.FromSlash(clean))
	entries, err := os.ReadDir(full)
	if err != nil {
		m.setStatus("读取失败: " + err.Error())
		return
	}
	m.files = m.files[:0]
	var names []string
	for _, e := range entries {
		size := int64(0)
		if info, ierr := e.Info(); ierr == nil {
			size = info.Size()
		}
		m.files = append(m.files, fsItem{Name: e.Name(), Dir: e.IsDir(), Size: size})
		if e.IsDir() {
			names = append(names, "[D] "+e.Name())
		} else {
			names = append(names, fmtSprintf("    %s  (%s)", e.Name(), humanBytes(size)))
		}
	}
	m.filesPath.SetText(clean)
	m.filesModel.set(names)
	m.setStatus(fmtSprintf("%s%s · %d 项", name, clean, len(names)))
}

func (m *mw) openFileItem() {
	idx := m.filesList.CurrentIndex()
	if idx < 0 || idx >= len(m.files) {
		return
	}
	it := m.files[idx]
	base := strings.TrimSuffix(m.filesPath.Text(), "/")
	if it.Dir {
		m.loadFiles(base + "/" + it.Name)
		return
	}
	name := m.currentContainer()
	c, err := container.Load(name)
	if err != nil {
		return
	}
	full := filepath.Join(c.Rootfs, filepath.FromSlash(strings.TrimPrefix(base+"/"+it.Name, "/")))
	data, err := os.ReadFile(full)
	if err != nil {
		m.setStatus("读取失败: " + err.Error())
		return
	}
	if len(data) > 64*1024 {
		data = append(data[:64*1024], []byte("\n… 仅显示前 64KB")...)
	}
	walk.MsgBox(m, "预览 "+it.Name, string(data), walk.MsgBoxIconInformation)
}

// ------------------------------------------------------------------ settings

func (m *mw) settingsPage() TabPage {
	return TabPage{
		Title:  "设置",
		Layout: VBox{},
		Children: []Widget{
			GroupBox{Title: "镜像", Layout: Grid{Columns: 2, Spacing: 6}, Children: []Widget{
				Label{Text: "下载区域"}, ComboBox{AssignTo: &m.cfgRegion, Model: []string{"auto", "cn", "global"}},
				Label{Text: "镜像顺序"}, LineEdit{AssignTo: &m.cfgProviders},
				Label{Text: "重试次数"}, NumberEdit{AssignTo: &m.cfgRetries, MinValue: 1, MaxValue: 20},
				Label{Text: "超时(秒)"}, NumberEdit{AssignTo: &m.cfgTimeout, MinValue: 5, MaxValue: 600},
			}},
			GroupBox{Title: "完整性", Layout: VBox{}, Children: []Widget{
				CheckBox{AssignTo: &m.cfgIntegrity, Text: "启动前校验"},
				CheckBox{AssignTo: &m.cfgDeep, Text: "深度校验"},
				CheckBox{AssignTo: &m.cfgAutoRepair, Text: "自动修复"},
				CheckBox{AssignTo: &m.cfgKeepCache, Text: "保留缓存"},
			}},
			GroupBox{Title: "容器", Layout: Grid{Columns: 2, Spacing: 6}, Children: []Widget{
				Label{Text: "默认 Shell"}, LineEdit{AssignTo: &m.cfgShell},
				Label{Text: "默认用户"}, LineEdit{AssignTo: &m.cfgUser},
				Label{Text: "绑定"}, LineEdit{AssignTo: &m.cfgBinds},
				Label{Text: "环境变量"}, LineEdit{AssignTo: &m.cfgEnv},
			}},
			Composite{Layout: HBox{}, Children: []Widget{
				PushButton{Text: "保存", OnClicked: m.saveSettings},
				PushButton{Text: "打开数据目录", OnClicked: func() { openPath(util.HomeDir()) }},
				HSpacer{},
			}},
		},
	}
}

func (m *mw) fillSettings() {
	c := m.cfg
	switch c.Region {
	case "cn":
		m.cfgRegion.SetCurrentIndex(1)
	case "global":
		m.cfgRegion.SetCurrentIndex(2)
	default:
		m.cfgRegion.SetCurrentIndex(0)
	}
	m.cfgProviders.SetText(strings.Join(c.Providers, ","))
	m.cfgRetries.SetValue(float64(c.DownloadRetries))
	m.cfgTimeout.SetValue(float64(c.DownloadTimeout))
	m.cfgIntegrity.SetChecked(c.IntegrityCheck)
	m.cfgDeep.SetChecked(c.IntegrityDeep)
	m.cfgAutoRepair.SetChecked(c.AutoRepair)
	m.cfgKeepCache.SetChecked(c.KeepCache)
	m.cfgShell.SetText(c.DefaultShell)
	m.cfgUser.SetText(c.DefaultUser)
	m.cfgBinds.SetText(strings.Join(c.Binds, ","))
	m.cfgEnv.SetText(strings.Join(c.Env, ","))
}

func (m *mw) saveSettings() {
	c := m.cfg
	switch m.cfgRegion.CurrentIndex() {
	case 1:
		c.Region = "cn"
	case 2:
		c.Region = "global"
	default:
		c.Region = "auto"
	}
	c.Providers = splitList(m.cfgProviders.Text())
	c.DownloadRetries = int(m.cfgRetries.Value())
	c.DownloadTimeout = int(m.cfgTimeout.Value())
	c.IntegrityCheck = m.cfgIntegrity.Checked()
	c.IntegrityDeep = m.cfgDeep.Checked()
	c.AutoRepair = m.cfgAutoRepair.Checked()
	c.KeepCache = m.cfgKeepCache.Checked()
	c.DefaultShell = strings.TrimSpace(m.cfgShell.Text())
	c.DefaultUser = strings.TrimSpace(m.cfgUser.Text())
	c.Binds = splitList(m.cfgBinds.Text())
	c.Env = splitList(m.cfgEnv.Text())
	if err := config.Save(c); err != nil {
		walk.MsgBox(m, appTitle, "保存失败: "+err.Error(), walk.MsgBoxIconError)
		return
	}
	m.cfg = c
	m.setStatus("设置已保存")
}

// ------------------------------------------------------------------ helpers

func promptText(owner walk.Form, need string) (string, error) {
	var dlg *walk.Dialog
	var edit *walk.LineEdit
	var value string
	title := "输入用户名"
	mask := false
	if need == "pass" {
		title, mask = "输入密码", true
	}
	err := Dialog{
		AssignTo: &dlg,
		Title:    title,
		Layout:   VBox{},
		Children: []Widget{
			LineEdit{AssignTo: &edit, PasswordMode: mask},
			Composite{Layout: HBox{}, Children: []Widget{
				PushButton{Text: "确定", OnClicked: func() {
					v := strings.TrimSpace(edit.Text())
					if v == "" {
						return
					}
					value = v
					dlg.Accept()
				}},
				PushButton{Text: "取消", OnClicked: func() { dlg.Cancel() }},
				HSpacer{},
			}},
		},
	}.Create(owner)
	if err != nil {
		return "", err
	}
	dlg.Run()
	if value == "" {
		return "", os.ErrInvalid
	}
	return value, nil
}

func hideWindow(cmd *exec.Cmd) {
	if cmd != nil {
		cmd.SysProcAttr = &syscall.SysProcAttr{HideWindow: true, CreationFlags: 0x08000000}
	}
}

func openPath(p string) {
	c := exec.Command("explorer.exe", p)
	c.SysProcAttr = &syscall.SysProcAttr{HideWindow: true}
	_ = c.Start()
}
