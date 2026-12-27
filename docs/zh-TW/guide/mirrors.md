# 映象源與下載

ClawRoot 會探測多個映象源並按當前網路排序。在中國優先使用清華 TUNA、南大、北外、
中科院、華為雲和騰訊雲；海外則使用官方 `images.linuxcontainers.org`。新建容器裡的
`apt`、`apk`、`pacman`、`dnf`、`zypper`、`xbps`、`opkg`、`nix` 軟體源也會同步改成
對應映象。

## 常用命令

```bash
clawroot mirror list
clawroot mirror test
clawroot mirror use tuna,nju
clawroot config set region auto
```

區域可選 `auto`、`cn`、`global`；映象順序儲存在 `providers`。
下載重試次數和單次請求超時也可配置：

```bash
clawroot config set download_retries 4
clawroot config set download_timeout 90
```

## 映象快取

下載的映象儲存在 `~/.clawroot/cache`。`keep_cache` 控制安裝後是否保留映象，
`cache_max_size` 限制快取上限（預設 `8G`）。
