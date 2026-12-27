# Containers

## Lifecycle commands

| Command | What it does |
| --- | --- |
| `clawroot distros` | List installable distributions |
| `clawroot install <distro>[:release]` | Download, extract and configure a container |
| `clawroot list` | List local containers |
| `clawroot login <name>` | Open an interactive shell |
| `clawroot exec <name> <cmd...>` | Run one command inside a container |
| `clawroot info <name>` | Show size, release, path and state |
| `clawroot ps` / `kill <name>` | Show or stop running sessions |
| `clawroot copy <src> <dst>` | Copy between host and container |
| `clawroot backup <name> [-o file]` | Export to tar.gz |
| `clawroot restore <file> [--name N]` | Import an archive |
| `clawroot rename <old> <new>` | Rename a container |
| `clawroot reset <name>` | Reinstall from scratch |
| `clawroot remove <name> [--force]` | Delete a container |

Use `name:/path` as the container side of `copy`. By default the guest prompt is
`root@localhost` and the guest user is `root`.

## Shared drive

The first `serve` or Android launch prepares the shared drive:

```bash
clawroot drive list
clawroot drive debian              # mirror in auto mode
clawroot drive debian --mode mirror
clawroot drive eject debian
```

`drive_dir` defaults to `/storage/emulated/0/Download/ClawRoot`. With root, `bind`
mounts the rootfs; without root a mirror is synced back on eject. Android 11+
requires "All files access" for ClawRoot so the folder stays writable.

## Startup file

`/root/.clawroot/startup.sh` runs when a container terminal starts. Edit it from
the app's toolbox or with:

```bash
clawroot startup <name> --edit
clawroot startup <name> --off
```
