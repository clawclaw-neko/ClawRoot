# 配置

配置儲存在 `~/.clawroot/config.json`，使用命令修改：

```bash
clawroot config list
clawroot config set region cn
clawroot config get drive_dir
clawroot config unset providers
clawroot config reset
```

| 鍵 | 預設值 | 說明 |
| --- | --- | --- |
| `region` | `auto` | `auto`、`cn`、`global` |
| `providers` | 空 | 有序映象 ID |
| `integrity_check` | `true` | 啟動前校驗 |
| `integrity_deep` | `false` | 深度校驗 |
| `auto_repair` | `false` | 自動修復 |
| `keep_cache` | `true` | 保留下載映象 |
| `download_retries` | `3` | 重試次數 |
| `download_timeout` | `60` | 秒 |
| `binds` | 空 | 額外宿主:容器掛載 |
| `env` | 空 | 額外容器環境變數 |
| `expose_sdcard` | `false` | 把 `/sdcard` 對映進容器 |
| `default_shell` | `/bin/bash` | 預設 Shell |
| `default_user` | `root` | 預設使用者 |
| `no_seccomp` | `true` | 關閉 proot seccomp |
| `cache_max_size` | `8G` | 快取上限 |
| `proot_path` | 空 | 指定 proot 二進位制 |
| `app_port` | `8760` | 本地 API 埠 |
| `app_token` | 自動生成 | API 令牌 |
| `drive_dir` | `/storage/emulated/0/Download/ClawRoot` | 共享盤目錄 |
| `drive_mode` | `auto` | `auto`、`bind`、`mirror`、`off` |
| `auto_drive` | `true` | 啟動時準備/同步共享盤 |
| `theme` | `system` | `system`、`dark`、`light` |

Android 應用會儲存自己的主題偏好，並同步寫回這裡的 `theme`。
