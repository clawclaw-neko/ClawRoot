# 命令行参考

运行 `clawroot <command> --help` 或 `clawroot help` 可查看内置帮助。

## 命令

| 命令 | 说明 |
| --- | --- |
| `list [--json]` | 本地容器 |
| `distros [--json]` | 发行版目录 |
| `install <distro>[:release]` | `--name`、`--mirror`、`--region`、`--arch` |
| `login <name> [-- cmd]` | 交互 Shell 或单条命令 |
| `exec <name> <cmd...>` | 在容器内执行 |
| `ps` / `kill <name>` / `kill --all` | 会话控制 |
| `info <name> [--json]` | 容器详情 |
| `copy <src> <dst>` | 宿主机 ↔ 容器拷贝 |
| `backup` / `restore` | tar.gz 归档 |
| `check` / `repair` / `complete` | 完整性 |
| `config list/get/set/unset` | 配置 |
| `mirror list/test/use` | 镜像选择 |
| `drive <name> [--mode ...]` | 共享盘镜像 |
| `drive list` / `drive eject <name>` | 共享盘状态/清理 |
| `startup <name> [--edit]` | 启动文件 |
| `serve [--port N] [--token T]` | 本地 HTTP API |
| `docker status [--json]` | Docker 环境状态 |
| `docker install` | 在 Linux 宿主机安装 Docker Engine |
| `docker env [name]` / `docker wsl <container>` | Windows WSL Docker 环境 |
| `docker desktop` | 下载并启动 Docker Desktop 安装器（Windows） |
| `docker guide` | 远程 Docker 访问指引 |
| `netcheck [--json]` | DNS 与镜像站连通性诊断 |
| `doctor [--json]` | 环境诊断 |
| `completions bash` | Shell 补全 |

`mt` 仍作为 `drive` 的兼容别名保留。Android 应用通过 `http://127.0.0.1:8760/api/*` 调用同一批能力（令牌请求头 `X-ClawRoot-Token`）。终端使用 `/ws/terminal?name=...&token=...`。

## 环境变量

| 变量 | 含义 |
| --- | --- |
| `CLAWROOT_HOME` | 数据目录（默认 `~/.clawroot`） |
| `CLAWROOT_PROOT` | proot 二进制路径 |
| `CLAWROOT_XZ` | xz 路径 |
| `CLAWROOT_LANG` | CLI 语言 |
