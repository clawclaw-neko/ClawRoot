# 命令列參考

執行 `clawroot <command> --help` 或 `clawroot help` 可檢視內建幫助。

## 命令

| 命令 | 說明 |
| --- | --- |
| `list [--json]` | 本地容器 |
| `distros [--json]` | 發行版目錄 |
| `install <distro>[:release]` | `--name`、`--mirror`、`--region`、`--arch` |
| `login <name> [-- cmd]` | 互動 Shell 或單條命令 |
| `exec <name> <cmd...>` | 在容器內執行 |
| `ps` / `kill <name>` / `kill --all` | 會話控制 |
| `info <name> [--json]` | 容器詳情 |
| `copy <src> <dst>` | 宿主機 ↔ 容器複製 |
| `backup` / `restore` | tar.gz 歸檔 |
| `check` / `repair` / `complete` | 完整性 |
| `config list/get/set/unset` | 配置 |
| `mirror list/test/use` | 映象選擇 |
| `drive <name> [--mode ...]` | 共享盤映象 |
| `drive list` / `drive eject <name>` | 共享盤狀態/清理 |
| `startup <name> [--edit]` | 啟動檔案 |
| `serve [--port N] [--token T]` | 本地 HTTP API |
| `docker status [--json]` | Docker 環境狀態 |
| `docker install` | 在 Linux 主機安裝 Docker Engine |
| `docker env [name]` / `docker wsl <container>` | Windows WSL Docker 環境 |
| `docker desktop` | 下載並啟動 Docker Desktop 安裝程式（Windows） |
| `docker guide` | 遠端 Docker 存取指引 |
| `netcheck [--json]` | DNS 與鏡像站連線診斷 |
| `doctor [--json]` | 環境診斷 |
| `completions bash` | Shell 補全 |

`mt` 仍作為 `drive` 的相容別名保留。Android 應用透過 `http://127.0.0.1:8760/api/*` 呼叫同一批能力（令牌請求頭 `X-ClawRoot-Token`）。終端使用 `/ws/terminal?name=...&token=...`。

## 環境變數

| 變數 | 含義 |
| --- | --- |
| `CLAWROOT_HOME` | 資料目錄（預設 `~/.clawroot`） |
| `CLAWROOT_PROOT` | proot 二進位制路徑 |
| `CLAWROOT_XZ` | xz 路徑 |
| `CLAWROOT_LANG` | CLI 語言 |
