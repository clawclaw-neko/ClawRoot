# 設定

設定は `~/.clawroot/config.json` に保存され、次のように変更します:

```bash
clawroot config list
clawroot config set region cn
clawroot config get drive_dir
clawroot config unset providers
clawroot config reset
```

| キー | 既定値 | 説明 |
| --- | --- | --- |
| `region` | `auto` | `auto`、`cn`、`global` |
| `providers` | 空 | 順序付けされたミラー ID |
| `integrity_check` | `true` | 起動前に検証 |
| `integrity_deep` | `false` | 詳細チェック |
| `auto_repair` | `false` | 自動修復 |
| `keep_cache` | `true` | イメージを保持 |
| `download_retries` | `3` | 再試行回数 |
| `download_timeout` | `60` | 秒 |
| `binds` | 空 | 追加のホスト:ゲストマウント |
| `env` | 空 | 追加の環境変数 |
| `expose_sdcard` | `false` | `/sdcard` をコンテナーに公開 |
| `default_shell` | `/bin/bash` | ログインシェル |
| `default_user` | `root` | 既定ユーザー |
| `no_seccomp` | `true` | proot の seccomp を無効化 |
| `cache_max_size` | `8G` | キャッシュ上限 |
| `proot_path` | 空 | proot のパスを上書き |
| `app_port` | `8760` | ローカル API ポート |
| `app_token` | 自動生成 | API トークン |
| `drive_dir` | `/storage/emulated/0/Download/ClawRoot` | 共有ドライブ |
| `drive_mode` | `auto` | `auto`、`bind`、`mirror`、`off` |
| `auto_drive` | `true` | 起動時に共有ドライブを準備／同期 |
| `theme` | `system` | `system`、`dark`、`light` |

Android アプリは独自のテーマ設定を持ち、`theme` にも書き戻します。
