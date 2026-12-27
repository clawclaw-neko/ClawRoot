# 容器

## 生命週期命令

| 命令 | 作用 |
| --- | --- |
| `clawroot distros` | 列出可安裝發行版 |
| `clawroot install <distro>[:release]` | 下載、解壓並配置容器 |
| `clawroot list` | 列出本地容器 |
| `clawroot login <name>` | 開啟互動式 Shell |
| `clawroot exec <name> <cmd...>` | 在容器內執行一條命令 |
| `clawroot info <name>` | 檢視大小、版本、路徑和狀態 |
| `clawroot ps` / `kill <name>` | 檢視或停止會話 |
| `clawroot copy <src> <dst>` | 宿主機與容器間複製檔案 |
| `clawroot backup <name> [-o file]` | 匯出 tar.gz 備份 |
| `clawroot restore <file> [--name N]` | 匯入備份 |
| `clawroot rename <old> <new>` | 重新命名容器 |
| `clawroot reset <name>` | 從映象重新安裝 |
| `clawroot remove <name> [--force]` | 刪除容器 |

`copy` 的容器側路徑使用 `name:/path`。預設來賓使用者是 `root`，提示符為 `root@localhost`。

## 共享盤

首次執行 `serve` 或開啟 Android 應用時會準備共享盤：

```bash
clawroot drive list
clawroot drive debian              # 自動模式映象
clawroot drive debian --mode mirror
clawroot drive eject debian
```

`drive_dir` 預設是 `/storage/emulated/0/Download/ClawRoot`。有 root 時可用 `bind` 掛載 rootfs；無 root 使用 mirror，並在 eject 時回寫。Android 11 及以上需要為 ClawRoot 授予「所有檔案訪問許可權」，共享盤才能寫入。

## 啟動檔案

`/root/.clawroot/startup.sh` 會在容器終端啟動時執行。可以在應用工具箱裡編輯，也可以用：

```bash
clawroot startup <name> --edit
clawroot startup <name> --off
```
