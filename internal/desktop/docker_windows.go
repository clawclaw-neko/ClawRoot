//go:build windows

package desktop

import (
	"strings"

	"github.com/lxn/walk"
	. "github.com/lxn/walk/declarative"

	"clawroot/internal/container"
	"clawroot/internal/docker"
)

func (m *mw) dockerPage() TabPage {
	return TabPage{
		Title:  "Docker",
		Layout: VBox{},
		Children: []Widget{
			Label{AssignTo: &m.dockerInfo, Text: "Docker 环境"},
			GroupBox{Title: "WSL Docker Engine", Layout: VBox{}, Children: []Widget{
				Composite{Layout: HBox{}, Children: []Widget{
					Label{Text: "目标 WSL 容器"},
					ComboBox{AssignTo: &m.dockerTargets, Model: m.dockerTargetModel},
					PushButton{Text: "刷新", OnClicked: m.refreshDocker},
				}},
				Composite{Layout: HBox{}, Children: []Widget{
					PushButton{AssignTo: &m.dockerWSLBtn, Text: "安装到所选 WSL 容器", OnClicked: m.runDockerWSL},
				}},
				Composite{Layout: HBox{}, Children: []Widget{
					Label{Text: "新环境名"},
					LineEdit{AssignTo: &m.dockerName, Text: "docker"},
					PushButton{AssignTo: &m.dockerEnvBtn, Text: "新建 Ubuntu Docker 环境", OnClicked: m.createDockerEnv},
				}},
			}},
			GroupBox{Title: "Docker Desktop", Layout: VBox{}, Children: []Widget{
				Label{Text: "下载官方安装器并启动；需要管理员权限，安装后通常需要重启。"},
				PushButton{AssignTo: &m.dockerDesktopBtn, Text: "下载并启动 Docker Desktop 安装器", OnClicked: m.installDockerDesktop},
			}},
			Label{Text: "MSYS2 不能运行 Linux Docker；Windows 建议安装 WSL Docker Engine 或 Docker Desktop。"},
			TextEdit{AssignTo: &m.dockerLog, ReadOnly: true, VScroll: true, MinSize: Size{Height: 160}},
		},
	}
}

func (m *mw) refreshDocker() {
	go func() {
		list, err := container.List()
		names := make([]string, 0, len(list))
		if err == nil {
			for _, c := range list {
				if c.IsWSL() {
					names = append(names, c.Name)
				}
			}
		}
		st := docker.Detect()
		m.uiCall(func() {
			if m.dockerTargetModel != nil {
				m.dockerTargetModel.set(names)
			}
			if m.dockerTargets != nil {
				if len(names) > 0 && m.dockerTargets.CurrentIndex() < 0 {
					m.dockerTargets.SetCurrentIndex(0)
				}
			}
			if m.dockerInfo != nil {
				cli := "未安装"
				if st.Installed {
					cli = "已安装"
				}
				daemon := "未运行"
				if st.Running {
					daemon = "运行中"
				}
				text := fmtSprintf("Docker CLI：%s；daemon：%s；WSL 容器：%d 个", cli, daemon, len(names))
				if st.Message != "" {
					text += " · " + st.Message
				}
				m.dockerInfo.SetText(text)
			}
		})
	}()
}

func (m *mw) setDockerButtons(enabled bool) {
	if m.dockerWSLBtn != nil {
		m.dockerWSLBtn.SetEnabled(enabled)
	}
	if m.dockerEnvBtn != nil {
		m.dockerEnvBtn.SetEnabled(enabled)
	}
	if m.dockerDesktopBtn != nil {
		m.dockerDesktopBtn.SetEnabled(enabled)
	}
}

func (m *mw) dockerBegin() bool {
	m.dockerMu.Lock()
	if m.dockerBusy {
		m.dockerMu.Unlock()
		return false
	}
	m.dockerBusy = true
	m.dockerMu.Unlock()
	m.setDockerButtons(false)
	return true
}

func (m *mw) dockerEnd() {
	m.dockerMu.Lock()
	m.dockerBusy = false
	m.dockerMu.Unlock()
	m.uiCall(func() { m.setDockerButtons(true) })
}

func (m *mw) dockerLogf(format string, args ...any) {
	line := fmtSprintf(format, args...)
	m.uiCall(func() {
		if m.dockerLog == nil {
			return
		}
		text := m.dockerLog.Text() + line + "\n"
		if len(text) > 60000 {
			text = text[len(text)-60000:]
		}
		m.dockerLog.SetText(text)
	})
}

func (m *mw) selectedDockerTarget() string {
	if m.dockerTargets == nil || m.dockerTargetModel == nil {
		return ""
	}
	idx := m.dockerTargets.CurrentIndex()
	if idx < 0 {
		return ""
	}
	s, _ := m.dockerTargetModel.Value(idx).(string)
	return s
}

func (m *mw) runDockerWSL() {
	target := m.selectedDockerTarget()
	if target == "" {
		walk.MsgBox(m, appTitle, "请先选择一个 WSL 容器；如果没有，请点「新建 Ubuntu Docker 环境」。", walk.MsgBoxIconInformation)
		return
	}
	if !m.dockerBegin() {
		walk.MsgBox(m, appTitle, "Docker 操作正在进行，请稍候。", walk.MsgBoxIconInformation)
		return
	}
	if m.dockerLog != nil {
		m.dockerLog.SetText("")
	}
	go func() {
		err := docker.InstallWSL(target, m.dockerLogf)
		if err != nil {
			m.dockerLogf("安装失败: %v", err)
			m.uiStatus("Docker 安装失败: " + err.Error())
		} else {
			m.dockerLogf("完成")
			m.uiStatus("Docker Engine 已安装到 " + target)
		}
		m.dockerEnd()
		m.refreshDocker()
	}()
}

func (m *mw) createDockerEnv() {
	name := strings.TrimSpace(m.dockerName.Text())
	if name == "" {
		name = "docker"
	}
	if err := container.ValidName(name); err != nil {
		walk.MsgBox(m, appTitle, "环境名不合法: "+err.Error(), walk.MsgBoxIconWarning)
		return
	}
	if !m.dockerBegin() {
		walk.MsgBox(m, appTitle, "Docker 操作正在进行，请稍候。", walk.MsgBoxIconInformation)
		return
	}
	if m.dockerLog != nil {
		m.dockerLog.SetText("")
	}
	go func() {
		err := docker.InstallWSLEnv(name, m.dockerLogf)
		if err != nil {
			m.dockerLogf("创建失败: %v", err)
			m.uiStatus("Docker 环境创建失败: " + err.Error())
		} else {
			m.dockerLogf("Docker 环境 %s 已就绪", name)
			m.uiStatus("Docker WSL 环境 " + name + " 已创建")
		}
		m.dockerEnd()
		m.uiCall(m.refreshContainers)
		m.refreshDocker()
	}()
}

func (m *mw) installDockerDesktop() {
	if !m.dockerBegin() {
		walk.MsgBox(m, appTitle, "Docker 操作正在进行，请稍候。", walk.MsgBoxIconInformation)
		return
	}
	if m.dockerLog != nil {
		m.dockerLog.SetText("")
	}
	go func() {
		err := docker.InstallDesktop(m.dockerLogf)
		if err != nil {
			m.dockerLogf("启动失败: %v", err)
			m.uiStatus("Docker Desktop 启动失败: " + err.Error())
		} else {
			m.uiStatus("Docker Desktop 安装程序已启动")
		}
		m.dockerEnd()
	}()
}
