# 配置

配置保存在 `~/.clawroot/config.json`，使用命令修改：

```bash
clawroot config list
clawroot config set region cn
clawroot config get drive_dir
clawroot config unset providers
clawroot config reset
```

| 键 | 默认值 | 说明 |
| --- | --- | --- |
| `region` | `auto` | `auto`、`cn`、`global` |
| `providers` | 空 | 有序镜像 ID |
| `integrity_check` | `true` | 启动前校验 |
| `integrity_deep` | `false` | 深度校验 |
| `auto_repair` | `false` | 自动修复 |
| `keep_cache` | `true` | 保留下载镜像 |
| `download_retries` | `3` | 重试次数 |
| `download_timeout` | `60` | 秒 |
| `binds` | 空 | 额外宿主:容器挂载 |
| `env` | 空 | 额外容器环境变量 |
| `expose_sdcard` | `false` | 把 `/sdcard` 映射进容器 |
| `default_shell` | `/bin/bash` | 默认 Shell |
| `default_user` | `root` | 默认用户 |
| `no_seccomp` | `true` | 关闭 proot seccomp |
| `cache_max_size` | `8G` | 缓存上限 |
| `proot_path` | 空 | 指定 proot 二进制 |
| `app_port` | `8760` | 本地 API 端口 |
| `app_token` | 自动生成 | API 令牌 |
| `drive_dir` | `/storage/emulated/0/Download/ClawRoot` | 共享盘目录 |
| `drive_mode` | `auto` | `auto`、`bind`、`mirror`、`off` |
| `auto_drive` | `true` | 启动时准备/同步共享盘 |
| `theme` | `system` | `system`、`dark`、`light` |

Android 应用会保存自己的主题偏好，并同步写回这里的 `theme`。
