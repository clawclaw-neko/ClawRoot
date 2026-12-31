package server

import (
	"crypto/rand"
	"crypto/subtle"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"net/http"
	"os"
	"os/exec"
	"path/filepath"
	"runtime"
	"strings"
	"sync"
	"time"

	"clawroot/internal/catalog"
	"clawroot/internal/config"
	"clawroot/internal/container"
	"clawroot/internal/docker"
	"clawroot/internal/netcheck"
	"clawroot/internal/pty"
	"clawroot/internal/util"
	"clawroot/internal/vm"
)

const Version = "1.0.2"

type Job struct {
	ID      string   `json:"id"`
	Name    string   `json:"name"`
	Distro  string   `json:"distro"`
	Stage   string   `json:"stage"`
	Done    int64    `json:"done"`
	Total   int64    `json:"total"`
	Error   string   `json:"error"`
	Running bool     `json:"running"`
	Started string   `json:"started"`
	Logs    []string `json:"logs"`
	mu      sync.Mutex
}

func (j *Job) log(format string, args ...any) {
	j.mu.Lock()
	defer j.mu.Unlock()
	line := fmt.Sprintf(format, args...)
	j.Logs = append(j.Logs, line)
	if len(j.Logs) > 300 {
		j.Logs = j.Logs[len(j.Logs)-300:]
	}
}

type Server struct {
	// cfg is swapped at runtime by POST /api/settings, so every access goes
	// through config()/setConfig(). Reading the field directly races with that
	// handler and can hand a torn Config to a concurrent request.
	cfgMu sync.RWMutex
	cfg   config.Config
	token string
	mu    sync.Mutex
	jobs  map[string]*Job
}

func New(cfg config.Config, token string) *Server {
	return &Server{cfg: cfg, token: token, jobs: map[string]*Job{}}
}

func (s *Server) config() config.Config {
	s.cfgMu.RLock()
	defer s.cfgMu.RUnlock()
	return s.cfg
}

func (s *Server) setConfig(cfg config.Config) {
	s.cfgMu.Lock()
	s.cfg = cfg
	s.cfgMu.Unlock()
}

func Run(port int, token string) error {
	cfg, err := config.Load()
	if err != nil {
		return err
	}
	// Prepare the shared drive early so the folder exists as soon as the app opens.
	_, _ = container.EnsureDrive()
	if port <= 0 {
		port = cfg.AppPort
	}
	if token == "" {
		token = cfg.AppToken
	}
	// Never serve the API without a token: it binds 127.0.0.1 and sends
	// Access-Control-Allow-Origin: *, so an open port is reachable from any web
	// page the user has open. Mint one once and persist it.
	if token == "" {
		token = newToken()
		cfg.AppToken = token
		if err := config.Save(cfg); err != nil {
			return err
		}
	}
	s := New(cfg, token)
	mux := http.NewServeMux()
	s.routes(mux)
	addr := fmt.Sprintf("127.0.0.1:%d", port)
	// Print the tokenised URL so the bundled web UI still works.
	fmt.Printf("clawroot api listening on http://%s/?token=%s\n", addr, token)
	srv := &http.Server{Addr: addr, Handler: mux, ReadHeaderTimeout: 15 * time.Second}
	return srv.ListenAndServe()
}

func newToken() string {
	raw := make([]byte, 24)
	if _, err := rand.Read(raw); err != nil {
		return fmt.Sprintf("%d", time.Now().UnixNano())
	}
	return hex.EncodeToString(raw)
}

// tokenOK compares the presented token with the configured one in constant
// time, so the API does not leak the secret through response timing.
func (s *Server) tokenOK(got string) bool {
	if s.token == "" {
		return true
	}
	return subtle.ConstantTimeCompare([]byte(got), []byte(s.token)) == 1
}

func (s *Server) auth(next http.HandlerFunc) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		if s.token != "" {
			got := r.Header.Get("X-ClawRoot-Token")
			if got == "" {
				got = r.URL.Query().Get("token")
			}
			if !s.tokenOK(got) {
				writeJSON(w, http.StatusUnauthorized, map[string]any{"error": "invalid token"})
				return
			}
		}
		cors(w)
		next(w, r)
	}
}

func cors(w http.ResponseWriter) {
	w.Header().Set("Access-Control-Allow-Origin", "*")
	w.Header().Set("Access-Control-Allow-Headers", "Content-Type, X-ClawRoot-Token")
	w.Header().Set("Access-Control-Allow-Methods", "GET, POST, DELETE, OPTIONS")
}

func writeJSON(w http.ResponseWriter, code int, v any) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.WriteHeader(code)
	enc := json.NewEncoder(w)
	enc.SetIndent("", "  ")
	enc.Encode(v)
}

func (s *Server) routes(mux *http.ServeMux) {
	mux.HandleFunc("/api/ping", func(w http.ResponseWriter, r *http.Request) {
		cors(w)
		writeJSON(w, 200, map[string]any{
			"name":     "clawroot",
			"version":  Version,
			"arch":     catalog.Arch(),
			"home":     util.HomeDir(),
			"region":   container.EffectiveRegion(s.config()),
			"auth":     s.token != "",
			"platform": runtime.GOOS,
		})
	})
	mux.HandleFunc("/api/distros", s.auth(func(w http.ResponseWriter, r *http.Request) {
		cat, err := catalog.Load()
		if err != nil {
			writeJSON(w, 500, map[string]any{"error": err.Error()})
			return
		}
		writeJSON(w, 200, map[string]any{"distros": cat.Distros, "arch": catalog.Arch()})
	}))
	mux.HandleFunc("/api/distro-icons", s.auth(func(w http.ResponseWriter, r *http.Request) {
		names := catalog.IconNames()
		out := make(map[string]string, len(names))
		for _, n := range names {
			if svg, ok := catalog.IconSVG(n); ok {
				out[n] = svg
			}
		}
		writeJSON(w, 200, map[string]any{"icons": out})
	}))
	mux.HandleFunc("/api/mirrors", s.auth(func(w http.ResponseWriter, r *http.Request) {
		cat, err := catalog.Load()
		if err != nil {
			writeJSON(w, 500, map[string]any{"error": err.Error()})
			return
		}
		writeJSON(w, 200, map[string]any{"providers": cat.Providers, "region": s.config().Region})
	}))
	mux.HandleFunc("/api/containers", s.auth(func(w http.ResponseWriter, r *http.Request) {
		if r.Method == http.MethodPost {
			s.handleInstall(w, r)
			return
		}
		list, err := container.List()
		if err != nil {
			writeJSON(w, 500, map[string]any{"error": err.Error()})
			return
		}
		out := make([]map[string]any, 0, len(list))
		for _, c := range list {
			out = append(out, c.InfoMap())
		}
		writeJSON(w, 200, map[string]any{"containers": out})
	}))
	mux.HandleFunc("/api/containers/", s.auth(func(w http.ResponseWriter, r *http.Request) {
		s.handleContainer(w, r)
	}))
	mux.HandleFunc("/api/jobs/", s.auth(func(w http.ResponseWriter, r *http.Request) {
		id := strings.TrimPrefix(r.URL.Path, "/api/jobs/")
		s.mu.Lock()
		job, ok := s.jobs[id]
		s.mu.Unlock()
		if !ok {
			writeJSON(w, 404, map[string]any{"error": "job not found"})
			return
		}
		writeJSON(w, 200, job.snapshot())
	}))
	mux.HandleFunc("/api/drive", s.auth(func(w http.ResponseWriter, r *http.Request) {
		if r.Method == http.MethodPost {
			var req struct {
				MountAll bool   `json:"mount_all"`
				Mode     string `json:"mode"`
			}
			json.NewDecoder(io.LimitReader(r.Body, 1<<16)).Decode(&req)
			var st container.DriveStatus
			var derr error
			if req.MountAll {
				st, derr = container.MountAllDrive(req.Mode)
			} else {
				st, derr = container.DriveOverview()
			}
			if derr != nil {
				writeJSON(w, 500, map[string]any{"error": derr.Error(), "status": st})
				return
			}
			writeJSON(w, 200, st)
			return
		}
		st, derr := container.DriveOverview()
		if derr != nil {
			writeJSON(w, 500, map[string]any{"error": derr.Error(), "status": st})
			return
		}
		writeJSON(w, 200, st)
	}))
	mux.HandleFunc("/api/sessions", s.auth(func(w http.ResponseWriter, r *http.Request) {
		writeJSON(w, 200, map[string]any{"sessions": container.Sessions()})
	}))
	mux.HandleFunc("/api/settings", s.auth(func(w http.ResponseWriter, r *http.Request) {
		switch r.Method {
		case http.MethodPost:
			var cfg config.Config
			if err := json.NewDecoder(io.LimitReader(r.Body, 1<<20)).Decode(&cfg); err != nil {
				writeJSON(w, 400, map[string]any{"error": err.Error()})
				return
			}
			if err := config.Save(cfg); err != nil {
				writeJSON(w, 500, map[string]any{"error": err.Error()})
				return
			}
			s.setConfig(cfg)
			writeJSON(w, 200, cfg)
		default:
			writeJSON(w, 200, s.config())
		}
	}))
	mux.HandleFunc("/api/docker", s.auth(func(w http.ResponseWriter, r *http.Request) {
		writeJSON(w, 200, docker.Detect())
	}))
	mux.HandleFunc("/api/docker/install", s.auth(s.handleDockerInstall))
	mux.HandleFunc("/api/netcheck", s.auth(func(w http.ResponseWriter, r *http.Request) {
		writeJSON(w, 200, netcheck.Run())
	}))
	mux.HandleFunc("/api/vm", s.auth(s.handleVM))
	mux.HandleFunc("/api/vm/install", s.auth(s.handleVMInstall))
	mux.HandleFunc("/api/vm/start", s.auth(s.handleVMStart))
	mux.HandleFunc("/api/vm/stop", s.auth(s.handleVMStop))
	mux.HandleFunc("/ws/terminal", s.authTerminal)
	mux.Handle("/", staticHandler())
}

func (s *Server) handleDockerInstall(w http.ResponseWriter, r *http.Request) {
	if r.Method != http.MethodPost {
		writeJSON(w, 405, map[string]any{"error": "POST required"})
		return
	}
	var req struct {
		Target    string `json:"target"`
		Container string `json:"container"`
		Name      string `json:"name"`
	}
	if err := json.NewDecoder(io.LimitReader(r.Body, 1<<20)).Decode(&req); err != nil {
		writeJSON(w, 400, map[string]any{"error": err.Error()})
		return
	}
	if req.Target == "" {
		req.Target = "host"
	}
	var mu sync.Mutex
	logs := make([]string, 0, 64)
	logf := func(format string, args ...any) {
		line := fmt.Sprintf(format, args...)
		mu.Lock()
		logs = append(logs, line)
		if len(logs) > 200 {
			logs = logs[len(logs)-200:]
		}
		mu.Unlock()
	}
	var err error
	switch req.Target {
	case "host":
		err = docker.InstallHost(logf)
	case "wsl":
		err = docker.InstallWSL(req.Container, logf)
	case "env":
		err = docker.InstallWSLEnv(req.Name, logf)
	case "desktop":
		err = docker.InstallDesktop(logf)
	default:
		writeJSON(w, 400, map[string]any{"error": "unknown target: " + req.Target})
		return
	}
	mu.Lock()
	outLogs := append([]string{}, logs...)
	mu.Unlock()
	st := docker.Detect()
	if err != nil {
		writeJSON(w, 500, map[string]any{"error": err.Error(), "status": st, "logs": outLogs})
		return
	}
	writeJSON(w, 200, map[string]any{"status": st, "logs": outLogs})
}

func (s *Server) handleInstall(w http.ResponseWriter, r *http.Request) {
	var req struct {
		Distro  string `json:"distro"`
		Release string `json:"release"`
		Name    string `json:"name"`
		Mirror  string `json:"mirror"`
		Region  string `json:"region"`
	}
	if err := json.NewDecoder(io.LimitReader(r.Body, 1<<20)).Decode(&req); err != nil || req.Distro == "" {
		writeJSON(w, 400, map[string]any{"error": "distro is required"})
		return
	}
	job := &Job{
		ID:      fmt.Sprintf("job-%d", time.Now().UnixNano()),
		Distro:  req.Distro,
		Stage:   "queued",
		Running: true,
		Started: util.Now(),
	}
	if req.Name == "" {
		req.Name = req.Distro
	}
	job.Name = req.Name
	s.mu.Lock()
	s.jobs[job.ID] = job
	s.mu.Unlock()
	// Snapshot the job before the worker starts, so the response body is not
	// encoded from a struct the goroutine is concurrently mutating.
	first := job.snapshot()
	go func() {
		_, err := container.Install(container.InstallOptions{
			Name:     req.Name,
			Distro:   req.Distro,
			Release:  req.Release,
			Region:   req.Region,
			MirrorID: req.Mirror,
			Log:      job.log,
			Stage: func(stage string, done, total int64) {
				job.mu.Lock()
				job.Stage = stage
				job.Done = done
				job.Total = total
				job.mu.Unlock()
			},
		})
		job.mu.Lock()
		job.Running = false
		if err != nil {
			job.Error = err.Error()
			job.Stage = "failed"
		} else {
			job.Stage = "done"
		}
		job.mu.Unlock()
		if err != nil {
			job.log("error: %v", err)
		} else {
			job.log("container %s ready", job.Name)
		}
	}()
	writeJSON(w, 200, map[string]any{"job": first})
}

// snapshot returns a copy of the job state that is safe to encode outside the
// lock. The mutex itself is deliberately not copied.
func (j *Job) snapshot() map[string]any {
	j.mu.Lock()
	defer j.mu.Unlock()
	logs := make([]string, len(j.Logs))
	copy(logs, j.Logs)
	return map[string]any{
		"id":      j.ID,
		"name":    j.Name,
		"distro":  j.Distro,
		"stage":   j.Stage,
		"done":    j.Done,
		"total":   j.Total,
		"error":   j.Error,
		"running": j.Running,
		"started": j.Started,
		"logs":    logs,
	}
}

func (s *Server) handleContainer(w http.ResponseWriter, r *http.Request) {
	rest := strings.TrimPrefix(r.URL.Path, "/api/containers/")
	parts := strings.Split(strings.Trim(rest, "/"), "/")
	name := parts[0]
	c, err := container.Load(name)
	if err != nil {
		writeJSON(w, 404, map[string]any{"error": err.Error()})
		return
	}
	action := ""
	if len(parts) > 1 {
		action = parts[1]
	}
	switch {
	case action == "" && r.Method == http.MethodDelete:
		force := r.URL.Query().Get("force") == "1"
		if err := c.Remove(force, true); err != nil {
			writeJSON(w, 500, map[string]any{"error": err.Error()})
			return
		}
		writeJSON(w, 200, map[string]any{"ok": true})
	case action == "":
		writeJSON(w, 200, c.InfoMap())
	case action == "check":
		res, cerr := c.Check(container.CheckOptions{
			Deep:     r.URL.Query().Get("deep") == "1",
			Packages: r.URL.Query().Get("packages") == "1",
		})
		if cerr != nil {
			writeJSON(w, 500, map[string]any{"error": cerr.Error()})
			return
		}
		writeJSON(w, 200, res)
	case action == "repair":
		n, rerr := c.Repair(container.RepairOptions{Base: true})
		if rerr != nil {
			writeJSON(w, 500, map[string]any{"error": rerr.Error()})
			return
		}
		writeJSON(w, 200, map[string]any{"restored": n})
	case action == "complete":
		n, cerr := c.Complete(true, func(f string, a ...any) {})
		if cerr != nil {
			writeJSON(w, 500, map[string]any{"error": cerr.Error()})
			return
		}
		writeJSON(w, 200, map[string]any{"restored": n})
	case action == "files":
		s.handleFiles(w, r, c)
	case action == "file":
		s.handleFile(w, r, c)
	case action == "ready":
		repaired, rerr := c.Ready()
		if rerr != nil {
			writeJSON(w, 200, map[string]any{"ok": false, "error": rerr.Error()})
			return
		}
		writeJSON(w, 200, map[string]any{"ok": true, "repaired": repaired})
	case action == "mt" || action == "drive":
		if r.Method == http.MethodPost {
			var req struct {
				Mode string `json:"mode"`
			}
			json.NewDecoder(io.LimitReader(r.Body, 1<<16)).Decode(&req)
			st, merr := c.MTMount(req.Mode)
			if merr != nil {
				writeJSON(w, 500, map[string]any{"error": merr.Error(), "status": st})
				return
			}
			writeJSON(w, 200, st)
			return
		}
		writeJSON(w, 200, c.MTStatus())
	case action == "startup" && r.Method == http.MethodPost:
		path := filepath.Join(c.Rootfs, ".clawroot", "startup.sh")
		if err := os.MkdirAll(filepath.Dir(path), 0o755); err != nil {
			writeJSON(w, 500, map[string]any{"error": err.Error()})
			return
		}
		body, _ := io.ReadAll(io.LimitReader(r.Body, 1<<20))
		if err := os.WriteFile(path, body, 0o755); err != nil {
			writeJSON(w, 500, map[string]any{"error": err.Error()})
			return
		}
		writeJSON(w, 200, map[string]any{"ok": true, "path": path})
		return
	case action == "startup":
		path := filepath.Join(c.Rootfs, ".clawroot", "startup.sh")
		data, err := os.ReadFile(path)
		if os.IsNotExist(err) {
			writeJSON(w, 200, map[string]any{"script": "", "exists": false})
			return
		}
		if err != nil {
			writeJSON(w, 500, map[string]any{"error": err.Error()})
			return
		}
		writeJSON(w, 200, map[string]any{"script": string(data), "exists": true})
		return
	case action == "reset":
		_, rerr := c.Reset(name, func(string, ...any) {})
		if rerr != nil {
			writeJSON(w, 500, map[string]any{"error": rerr.Error()})
			return
		}
		writeJSON(w, 200, map[string]any{"ok": true})
	default:
		writeJSON(w, 404, map[string]any{"error": "unknown action"})
	}
}

func (s *Server) handleFiles(w http.ResponseWriter, r *http.Request, c *container.Container) {
	rel := r.URL.Query().Get("path")
	if rel == "" {
		rel = "/"
	}
	clean := filepath.Clean("/" + rel)
	full, err := resolveInRoot(c.Rootfs, clean)
	if err != nil {
		writeJSON(w, pathStatus(err), map[string]any{"error": err.Error()})
		return
	}
	entries, err := os.ReadDir(full)
	if err != nil {
		writeJSON(w, 500, map[string]any{"error": err.Error()})
		return
	}
	type item struct {
		Name  string `json:"name"`
		Dir   bool   `json:"dir"`
		Link  string `json:"link"`
		Size  int64  `json:"size"`
		Mode  string `json:"mode"`
		MTime string `json:"mtime"`
	}
	out := make([]item, 0, len(entries))
	for _, e := range entries {
		info, ierr := e.Info()
		if ierr != nil {
			continue
		}
		it := item{Name: e.Name(), Dir: e.IsDir(), Size: info.Size(), Mode: info.Mode().String(), MTime: info.ModTime().Format(time.RFC3339)}
		if e.Type()&os.ModeSymlink != 0 {
			if link, lerr := os.Readlink(filepath.Join(full, e.Name())); lerr == nil {
				it.Link = link
			}
		}
		out = append(out, it)
	}
	writeJSON(w, 200, map[string]any{
		"path":   clean,
		"rootfs": c.Rootfs,
		"host":   full,
		"items":  out,
	})
}

func (s *Server) handleFile(w http.ResponseWriter, r *http.Request, c *container.Container) {
	rel := r.URL.Query().Get("path")
	clean := filepath.Clean("/" + rel)
	full, err := resolveInRoot(c.Rootfs, clean)
	if err != nil {
		writeJSON(w, pathStatus(err), map[string]any{"error": err.Error()})
		return
	}
	info, err := os.Lstat(full)
	if err != nil {
		writeJSON(w, 404, map[string]any{"error": err.Error()})
		return
	}
	if info.IsDir() {
		writeJSON(w, 400, map[string]any{"error": "is a directory"})
		return
	}
	// Only regular files can be previewed. A FIFO or a device node inside the
	// rootfs would make os.ReadFile block forever and wedge the request.
	if !info.Mode().IsRegular() {
		writeJSON(w, 400, map[string]any{"error": "not a regular file"})
		return
	}
	if info.Size() > 2<<20 {
		writeJSON(w, 413, map[string]any{"error": "file too large to preview"})
		return
	}
	data, rerr := os.ReadFile(full)
	if rerr != nil {
		writeJSON(w, 500, map[string]any{"error": rerr.Error()})
		return
	}
	text := true
	for _, b := range data {
		if b == 0 {
			text = false
			break
		}
	}
	writeJSON(w, 200, map[string]any{
		"path": clean,
		"size": info.Size(),
		"text": text,
		"data": string(data),
		"host": full,
	})
}

func (s *Server) authTerminal(w http.ResponseWriter, r *http.Request) {
	if s.token != "" {
		got := r.URL.Query().Get("token")
		if got == "" {
			got = r.Header.Get("X-ClawRoot-Token")
		}
		if !s.tokenOK(got) {
			writeJSON(w, http.StatusUnauthorized, map[string]any{"error": "invalid token"})
			return
		}
	}
	name := r.URL.Query().Get("name")
	cols := uint16(parseUint(r.URL.Query().Get("cols"), 100))
	rows := uint16(parseUint(r.URL.Query().Get("rows"), 30))
	if name == vm.TerminalName {
		s.serveVMTerminal(w, r, cols, rows)
		return
	}
	c, err := container.Load(name)
	if err != nil {
		writeJSON(w, 404, map[string]any{"error": err.Error()})
		return
	}
	cmd, err := c.Command(container.RunOptions{KillOnExit: true})
	if err != nil {
		writeJSON(w, 500, map[string]any{"error": err.Error()})
		return
	}
	t, err := pty.Open()
	if err != nil {
		writeJSON(w, 500, map[string]any{"error": err.Error()})
		return
	}
	if err := pty.Start(cmd, t, cols, rows); err != nil {
		t.Close()
		writeJSON(w, 500, map[string]any{"error": err.Error()})
		return
	}
	sess := container.Session{Name: c.Name, PID: t.Pid(), Started: util.Now(), Command: "terminal"}
	data, _ := json.Marshal(sess)
	util.EnsureDir(container.SessionsDir())
	os.WriteFile(filepath.Join(container.SessionsDir(), c.Name+".json"), data, 0o600)
	s.streamTerminal(w, r, t)
	os.Remove(filepath.Join(container.SessionsDir(), c.Name+".json"))
}

func (s *Server) serveVMTerminal(w http.ResponseWriter, r *http.Request, cols, rows uint16) {
	if !vm.TerminalReady() {
		writeJSON(w, 409, map[string]any{"error": "Docker VM 尚未启动或尚未就绪"})
		return
	}
	bridge, terminalSock, ctrlSock, err := vm.Bridge()
	if err != nil {
		writeJSON(w, 409, map[string]any{"error": err.Error()})
		return
	}
	cmd := exec.Command(bridge, terminalSock, ctrlSock)
	cmd.Dir = filepath.Dir(filepath.Dir(bridge))
	cmd.Env = vm.EnvWith(map[string]string{
		"LD_LIBRARY_PATH": filepath.Dir(bridge),
		"TERM":            "xterm-256color",
	})
	t, err := pty.Open()
	if err != nil {
		writeJSON(w, 500, map[string]any{"error": err.Error()})
		return
	}
	if err := pty.Start(cmd, t, cols, rows); err != nil {
		t.Close()
		writeJSON(w, 500, map[string]any{"error": err.Error()})
		return
	}
	time.AfterFunc(700*time.Millisecond, func() { _, _ = t.Write([]byte("\r")) })
	s.streamTerminal(w, r, t)
}

func (s *Server) streamTerminal(w http.ResponseWriter, r *http.Request, t *pty.PTY) {
	ws, err := upgrade(w, r)
	if err != nil {
		t.Kill()
		t.Close()
		return
	}
	go func() {
		buf := make([]byte, 32*1024)
		for {
			n, rerr := t.Read(buf)
			if n > 0 {
				if werr := ws.WriteMessage(wsBinary, buf[:n]); werr != nil {
					break
				}
			}
			if rerr != nil {
				break
			}
		}
		ws.WriteMessage(wsClose, []byte{})
		t.Wait()
		ws.Close()
	}()
	for {
		opcode, payload, rerr := ws.ReadMessage()
		if rerr != nil {
			break
		}
		if opcode == wsText {
			var msg struct {
				T    string `json:"t"`
				Data string `json:"data"`
				Cols int    `json:"cols"`
				Rows int    `json:"rows"`
			}
			if json.Unmarshal(payload, &msg) == nil {
				if msg.T == "resize" {
					t.SetSize(uint16(msg.Cols), uint16(msg.Rows))
					continue
				}
				if msg.T == "data" {
					t.Write([]byte(msg.Data))
					continue
				}
			}
			t.Write(payload)
			continue
		}
		t.Write(payload)
	}
	t.Kill()
	t.Close()
	ws.Close()
}
func parseUint(s string, def int) int {
	if s == "" {
		return def
	}
	var v int
	if _, err := fmt.Sscanf(s, "%d", &v); err != nil || v <= 0 {
		return def
	}
	return v
}

// resolveInRoot maps a path inside a container rootfs to a host path and
// guarantees the result is still inside that rootfs.
//
// filepath.Clean alone is not enough: a symlink planted inside the rootfs
// (say /etc/alternatives -> /data/data/com.termux) would pass a naive prefix
// check and let the request read arbitrary host files. Resolving symlinks and
// then comparing against the resolved root closes that hole. The comparison
// appends a separator so a sibling directory such as "<name>-evil" cannot be
// mistaken for a child of the root either.
func resolveInRoot(root, clean string) (string, error) {
	realRoot, err := filepath.EvalSymlinks(filepath.Clean(root))
	if err != nil {
		return "", fmt.Errorf("rootfs unavailable: %w", err)
	}
	full, err := filepath.EvalSymlinks(filepath.Join(realRoot, clean))
	if err != nil {
		return "", fmt.Errorf("no such path: %w", err)
	}
	if full != realRoot && !strings.HasPrefix(full, realRoot+string(filepath.Separator)) {
		return "", fmt.Errorf("path escapes the container rootfs")
	}
	return full, nil
}

// pathStatus picks a response code for a failed rootfs path resolution: a missing
// path is a 404, while an escape attempt or an unusable rootfs is a 400.
func pathStatus(err error) int {
	if errors.Is(err, os.ErrNotExist) {
		return http.StatusNotFound
	}
	return http.StatusBadRequest
}
