# 容器

## 生命周期命令

| 命令 | 作用 |
| --- | --- |
| `clawroot distros` | 列出可安装发行版 |
| `clawroot install <distro>[:release]` | 下载、解压并配置容器 |
| `clawroot list` | 列出本地容器 |
| `clawroot login <name>` | 打开交互式 Shell |
| `clawroot exec <name> <cmd...>` | 在容器内执行一条命令 |
| `clawroot info <name>` | 查看大小、版本、路径和状态 |
| `clawroot ps` / `kill <name>` | 查看或停止会话 |
| `clawroot copy <src> <dst>` | 宿主机与容器间拷贝文件 |
| `clawroot backup <name> [-o file]` | 导出 tar.gz 备份 |
| `clawroot restore <file> [--name N]` | 导入备份 |
| `clawroot rename <old> <new>` | 重命名容器 |
| `clawroot reset <name>` | 从镜像重新安装 |
| `clawroot remove <name> [--force]` | 删除容器 |

`copy` 的容器侧路径使用 `name:/path`。默认来宾用户是 `root`，提示符为
`root@localhost`。

## 共享盘

首次执行 `serve` 或打开 Android 应用时会准备共享盘：

```bash
clawroot drive list
clawroot drive debian              # 自动模式镜像
clawroot drive debian --mode mirror
clawroot drive eject debian
```

`drive_dir` 默认是 `/storage/emulated/0/Download/ClawRoot`。有 root 时可用 `bind`
挂载 rootfs；无 root 使用 mirror，并在 eject 时回写。Android 11 及以上需要为
ClawRoot 授予「所有文件访问权限」，共享盘才能写入。

## 启动文件

`/root/.clawroot/startup.sh` 会在容器终端启动时执行。可以在应用工具箱里编辑，也可以用：

```bash
clawroot startup <name> --edit
clawroot startup <name> --off
```
