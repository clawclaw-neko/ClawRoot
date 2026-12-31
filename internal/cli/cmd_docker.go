package cli

import (
	"encoding/json"
	"fmt"

	"clawroot/internal/docker"
)

func cmdDocker(args []string) int {
	if len(args) == 0 {
		return dockerUsage()
	}
	switch args[0] {
	case "status":
		return dockerStatus(args[1:])
	case "install":
		return dockerInstall(args[1:])
	case "wsl":
		return dockerWSL(args[1:])
	case "env":
		return dockerEnv(args[1:])
	case "desktop":
		return dockerDesktop(args[1:])
	case "guide":
		return dockerGuide()
	case "help", "-h", "--help":
		return dockerUsage()
	default:
		errf("unknown docker command: %s", args[0])
		return dockerUsage()
	}
}

func dockerUsage() int {
	fmt.Println(`usage: clawroot docker <command>

  status [--json]          Show Docker availability on this platform
  install                  Install Docker Engine on a Linux host (root)
  env [name]               Create an Ubuntu WSL Docker environment (Windows)
  wsl <container>          Install Docker Engine in an existing WSL container (Windows)
  desktop                  Download and launch Docker Desktop installer (Windows)
  guide                    Show how to connect to a remote Docker host`)
	return 2
}

func dockerLogf(format string, args ...any) {
	fmt.Println(dim(fmt.Sprintf(format, args...)))
}

func dockerStatus(args []string) int {
	jsonOut := false
	for _, a := range args {
		if a == "--json" {
			jsonOut = true
			continue
		}
		if a == "-h" || a == "--help" {
			return dockerUsage()
		}
	}
	st := docker.Detect()
	if jsonOut {
		b, _ := json.MarshalIndent(st, "", "  ")
		fmt.Println(string(b))
		return 0
	}
	fmt.Printf("platform: %s\nsupported: %t\ninstalled: %t\nrunning: %t\n", st.Platform, st.Supported, st.Installed, st.Running)
	if st.Version != "" {
		fmt.Printf("version: %s\n", st.Version)
	}
	if st.Message != "" {
		fmt.Printf("message: %s\n", st.Message)
	}
	if st.NeedsRoot {
		fmt.Println("note: installing on this host requires root (sudo)")
	}
	if !st.Supported && len(st.Guide) > 0 {
		fmt.Println("\nRemote Docker guide:")
		for _, line := range st.Guide {
			fmt.Printf("  %s\n", line)
		}
	}
	return 0
}

func dockerInstall(args []string) int {
	if len(args) > 0 {
		if args[0] == "-h" || args[0] == "--help" {
			return dockerUsage()
		}
		errf("usage: clawroot docker install")
		return 2
	}
	if err := docker.InstallHost(dockerLogf); err != nil {
		errf("%v", err)
		return 1
	}
	okf("Docker Engine 安装完成")
	return 0
}

func dockerWSL(args []string) int {
	if len(args) < 1 || args[0] == "-h" || args[0] == "--help" {
		errf("usage: clawroot docker wsl <container>")
		return 2
	}
	if err := docker.InstallWSL(args[0], dockerLogf); err != nil {
		errf("%v", err)
		return 1
	}
	okf("Docker Engine 已安装到 WSL 容器 %s", args[0])
	return 0
}

func dockerEnv(args []string) int {
	name := ""
	if len(args) > 0 {
		name = args[0]
	}
	if err := docker.InstallWSLEnv(name, dockerLogf); err != nil {
		errf("%v", err)
		return 1
	}
	if name == "" {
		name = "docker"
	}
	okf("Docker WSL 环境 %s 已创建", name)
	return 0
}

func dockerDesktop(args []string) int {
	if len(args) > 0 && (args[0] == "-h" || args[0] == "--help") {
		return dockerUsage()
	}
	if err := docker.InstallDesktop(dockerLogf); err != nil {
		errf("%v", err)
		return 1
	}
	return 0
}

func dockerGuide() int {
	for _, line := range docker.Detect().Guide {
		fmt.Println(line)
	}
	return 0
}
