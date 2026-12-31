package server

import (
	"net/http"

	"clawroot/internal/vm"
)

func (s *Server) handleVM(w http.ResponseWriter, r *http.Request) {
	writeJSON(w, 200, vm.Current())
}

func (s *Server) handleVMInstall(w http.ResponseWriter, r *http.Request) {
	if r.Method != http.MethodPost {
		writeJSON(w, 405, map[string]any{"error": "POST required"})
		return
	}
	if err := vm.Install(); err != nil {
		writeJSON(w, 409, map[string]any{"error": err.Error()})
		return
	}
	writeJSON(w, 200, vm.Current())
}

func (s *Server) handleVMStart(w http.ResponseWriter, r *http.Request) {
	if r.Method != http.MethodPost {
		writeJSON(w, 405, map[string]any{"error": "POST required"})
		return
	}
	if err := vm.Start(); err != nil {
		writeJSON(w, 409, map[string]any{"error": err.Error()})
		return
	}
	writeJSON(w, 200, vm.Current())
}

func (s *Server) handleVMStop(w http.ResponseWriter, r *http.Request) {
	if r.Method != http.MethodPost {
		writeJSON(w, 405, map[string]any{"error": "POST required"})
		return
	}
	if err := vm.Stop(); err != nil {
		writeJSON(w, 409, map[string]any{"error": err.Error()})
		return
	}
	writeJSON(w, 200, vm.Current())
}
