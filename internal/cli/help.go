package cli

import (
	"fmt"

	"clawroot/internal/i18n"
)

const helpText = `clawroot %s - proot container manager for Android and Termux

USAGE
  clawroot <command> [options] [arguments]

CONTAINERS
  list [--json]                  List installed containers
  distros [--json]               List every installable distribution
  install <distro>[:release]     Install a container from a mirror
        [--name N] [--mirror ID] [--region cn|global|auto] [--arch A]
  login <name> [-- user cmd...]  Open an interactive shell inside a container
  exec <name> <command...>       Run a single command inside a container
  ps                             Show running container sessions
  kill <name>|--all              Stop running sessions
  info <name> [--json]           Show container details
  copy <src> <dst>               Copy files between host and container
  backup <name> [-o file]        Export a container as a tar.gz archive
  restore <file> [--name N]      Import a container archive
  reset <name>                   Reinstall a container from scratch
  rename <old> <new>             Rename a container
  remove <name> [--force]        Delete a container

INTEGRITY
  check <name> [--deep] [--pkg]  Verify container files and package database
  repair <name> [--path P]       Restore broken or missing files from cache
  complete <name> [--download]   Fill every missing file of the container

CONFIGURATION
  config list|get|set|unset     Read or change configuration
  mirror list|test|use          Inspect and select download mirrors
  doctor [--json]               Diagnose environment and configuration

INTEGRATION
  drive <name> [--mode auto|bind|mirror]   Expose container files in the shared drive
  drive list                                Show the shared drive and container mirrors
  drive eject <name>                        Remove a container mirror from the shared drive
  serve [--port N] [--token T]              Start the local API for the Android app
  docker status|install                      Docker environment status / Linux host install
  docker env [name]                          Create an Ubuntu WSL Docker environment (Windows)
  docker wsl <container>                     Install Docker Engine in a WSL container (Windows)
  docker desktop                             Install Docker Desktop (Windows)
  docker guide                               Show remote Docker access guidance
  netcheck [--json]                          Diagnose DNS and mirror connectivity

MISC
  help | version | completions <shell>

EXAMPLES
  clawroot install debian
  clawroot install archlinux --mirror nju
  clawroot login debian
  clawroot exec debian apt update
  clawroot config set region cn
  clawroot complete alpine --download

国内镜像: 默认自动识别中国网络并优先使用清华、南大、北外、中科院、华为云、腾讯云
镜像站下载; 使用 'clawroot mirror list' 查看全部下载源。
`

func cmdHelp(args []string) int {
	fmt.Printf(helpText, Version)
	return 0
}

func cmdVersion(args []string) int {
	fmt.Println(i18n.T("app.name"), Version)
	return 0
}
