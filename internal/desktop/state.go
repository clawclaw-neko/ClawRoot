package desktop

import (
	"strings"
	"sync"

	"clawroot/internal/catalog"
	"clawroot/internal/config"
	"clawroot/internal/container"
)

// Row is one container as shown in the list.
type Row struct {
	Name     string
	Distro   string
	Release  string
	Arch     string
	Size     string
	State    string
	Icon     string
	IconFile string
	Color    string
}

type job struct {
	mu    sync.Mutex
	stage string
	done  int64
	total int64
	err   string
	logs  []string
}

func (j *job) log(format string, args ...any) {
	j.mu.Lock()
	defer j.mu.Unlock()
	j.logs = append(j.logs, fmtSprintf(format, args...))
	if len(j.logs) > 200 {
		j.logs = j.logs[len(j.logs)-200:]
	}
}

func (j *job) stageSet(stage string, done, total int64) {
	j.mu.Lock()
	j.stage, j.done, j.total = stage, done, total
	j.mu.Unlock()
}

func (j *job) snapshot() (string, int64, int64, string, []string) {
	j.mu.Lock()
	defer j.mu.Unlock()
	logs := make([]string, len(j.logs))
	copy(logs, j.logs)
	return j.stage, j.done, j.total, j.err, logs
}

func distroInfo(id string) (icon, iconFile, color string) {
	cat, err := catalog.Load()
	if err != nil {
		return "?", "", "#5b8cff"
	}
	if d, derr := cat.Distro(id); derr == nil {
		icon, iconFile = d.Icon, d.IconFile
		if d.Color != "" {
			color = d.Color
		}
	}
	if icon == "" {
		icon = "?"
	}
	if color == "" {
		color = "#5b8cff"
	}
	return icon, iconFile, color
}

func loadRows() []Row {
	list, err := container.List()
	if err != nil {
		return nil
	}
	rows := make([]Row, 0, len(list))
	for _, c := range list {
		icon, iconFile, color := distroInfo(c.Meta.Distro)
		state := "已停止"
		if c.IsWSL() {
			state = "WSL"
		} else if c.IsRunning() {
			state = "运行中"
		}
		rows = append(rows, Row{
			Name:     c.Name,
			Distro:   c.Meta.Distro,
			Release:  c.Meta.Release,
			Arch:     c.Meta.Arch,
			Size:     humanBytes(c.Meta.TotalSize),
			State:    state,
			Icon:     icon,
			IconFile: iconFile,
			Color:    color,
		})
	}
	return rows
}

func humanBytes(n int64) string {
	const unit = 1024
	if n < unit {
		return fmtSprintf("%d B", n)
	}
	div, exp := int64(unit), 0
	for m := n / unit; m >= unit; m /= unit {
		div *= unit
		exp++
	}
	return fmtSprintf("%.1f %ciB", float64(n)/float64(div), "KMGTPE"[exp])
}

func loadConfig() config.Config {
	cfg, err := config.Load()
	if err != nil {
		return config.Default()
	}
	return cfg
}

func splitList(s string) []string {
	var out []string
	for _, part := range strings.Split(s, ",") {
		if p := strings.TrimSpace(part); p != "" {
			out = append(out, p)
		}
	}
	return out
}
