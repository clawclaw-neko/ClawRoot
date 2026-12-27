# Configuration

`~/.clawroot/config.json` holds the settings, edited with:

```bash
clawroot config list
clawroot config set region cn
clawroot config get drive_dir
clawroot config unset providers
clawroot config reset
```

| Key | Default | Notes |
| --- | --- | --- |
| `region` | `auto` | `auto`, `cn`, `global` |
| `providers` | empty | Ordered mirror IDs |
| `integrity_check` | `true` | Verify before launch |
| `integrity_deep` | `false` | Deep check |
| `auto_repair` | `false` | Repair automatically |
| `keep_cache` | `true` | Keep downloaded images |
| `download_retries` | `3` | Retry attempts |
| `download_timeout` | `60` | Seconds |
| `binds` | empty | Extra host:guest mounts |
| `env` | empty | Extra guest variables |
| `expose_sdcard` | `false` | Map `/sdcard` into containers |
| `default_shell` | `/bin/bash` | Login shell |
| `default_user` | `root` | Guest user |
| `no_seccomp` | `true` | Disable proot seccomp |
| `cache_max_size` | `8G` | Cache cap |
| `proot_path` | empty | Override proot binary |
| `app_port` | `8760` | Local API port |
| `app_token` | generated | API token |
| `drive_dir` | `/storage/emulated/0/Download/ClawRoot` | Shared drive directory |
| `drive_mode` | `auto` | `auto`, `bind`, `mirror`, `off` |
| `auto_drive` | `true` | Prepare/sync the drive on app start |
| `theme` | `system` | `system`, `dark`, `light` |

The Android app keeps its own theme preference and pushes `theme` here as well.
