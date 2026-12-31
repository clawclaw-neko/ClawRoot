# CLI reference

Run `clawroot <command> --help` or `clawroot help` for the built-in summary.

## Commands

| Command | Notes |
| --- | --- |
| `list [--json]` | Local containers |
| `distros [--json]` | Distribution catalog |
| `install <distro>[:release]` | `--name`, `--mirror`, `--region`, `--arch` |
| `login <name> [-- cmd]` | Interactive shell or command |
| `exec <name> <cmd...>` | Execute inside a container |
| `ps` / `kill <name>` / `kill --all` | Session control |
| `info <name> [--json]` | Container details |
| `copy <src> <dst>` | Host ↔ container copies |
| `backup` / `restore` | tar.gz archives |
| `check` / `repair` / `complete` | Integrity |
| `config list/get/set/unset` | Configuration |
| `mirror list/test/use` | Mirror selection |
| `drive <name> [--mode ...]` | Shared-drive mirror |
| `drive list` / `drive eject <name>` | Drive status/cleanup |
| `startup <name> [--edit]` | Startup script |
| `serve [--port N] [--token T]` | Local HTTP API |
| `docker status [--json]` | Docker environment status |
| `docker install` | Install Docker Engine on a Linux host |
| `docker env [name]` / `docker wsl <container>` | Windows WSL Docker environment |
| `docker desktop` | Download and launch Docker Desktop (Windows) |
| `docker guide` | Remote Docker access guide |
| `netcheck [--json]` | DNS and mirror connectivity diagnostics |
| `doctor [--json]` | Environment diagnostics |
| `completions bash` | Shell completion |

`mt` remains as a deprecated alias for `drive`. The Android app also exposes the same operations through `http://127.0.0.1:8760/api/*` (token header `X-ClawRoot-Token`). The terminal uses `/ws/terminal?name=...&token=...`.

## Environment

| Variable | Meaning |
| --- | --- |
| `CLAWROOT_HOME` | Data directory (default `~/.clawroot`) |
| `CLAWROOT_PROOT` | Path to the proot binary |
| `CLAWROOT_XZ` | Path to xz |
| `CLAWROOT_LANG` | CLI language |
