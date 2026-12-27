# 完整性与修复

每个容器都会保存一份文件清单。ClawRoot 用它发现缺失文件、大小或权限变化以及
失效的可执行文件，并从缓存的镜像恢复。

```bash
clawroot check debian
clawroot check debian --deep --pkg
clawroot repair debian
clawroot complete debian --download
```

- `check` 将 rootfs 与清单比对，包括动态加载器。
- `repair` 从镜像缓存恢复缺失或变化的文件。
- `complete` 补全所有缺失文件；缓存为空时加 `--download` 重新下载镜像。

配置默认值：

```bash
clawroot config set integrity_check true
clawroot config set integrity_deep false
clawroot config set auto_repair false
```

Android 应用里容器卡片的「更多」中提供了同样的操作。安装完成后的钩子也会恢复
清单里记录的可执行权限。
