# 镜像源与下载

ClawRoot 会探测多个镜像源并按当前网络排序。在中国优先使用清华 TUNA、南大、北外、中科院、华为云和腾讯云；海外则使用官方 `images.linuxcontainers.org`。新建容器里的 `apt`、`apk`、`pacman`、`dnf`、`zypper`、`xbps`、`opkg`、`nix` 软件源也会同步改成对应镜像。

## 常用命令

```bash
clawroot mirror list
clawroot mirror test
clawroot mirror use tuna,nju
clawroot config set region auto
```

区域可选 `auto`、`cn`、`global`；镜像顺序保存在 `providers`。下载重试次数和单次请求超时也可配置：

```bash
clawroot config set download_retries 4
clawroot config set download_timeout 90
```

## 镜像缓存

下载的镜像保存在 `~/.clawroot/cache`。`keep_cache` 控制安装后是否保留镜像，`cache_max_size` 限制缓存上限（默认 `8G`）。

## 网络诊断

使用 `clawroot netcheck` 检查所有已配置镜像站的 DNS 解析和 HTTP 连通性；Android 设置页、Windows 设置页和网页设置页也提供同一个诊断入口。

```bash
clawroot netcheck
clawroot netcheck --json
```

Android 的应用沙盒没有 `/etc/resolv.conf`，引擎在没有可用 DNS 配置时会使用公共解析器回退。`netcheck` 会显示当前 DNS 服务器和每个镜像站的具体错误。
