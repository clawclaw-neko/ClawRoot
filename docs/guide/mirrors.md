# Mirrors and downloads

ClawRoot probes several mirrors and orders them for the current network. In China,
TUNA, NJU, BFSU, ISCAS, Huawei and Tencent are preferred; outside China the official
`images.linuxcontainers.org` is used. `apt`, `apk`, `pacman`, `dnf`, `zypper`, `xbps`,
`opkg` and `nix` sources inside new containers are rewritten to the matching mirror.

## Commands

```bash
clawroot mirror list
clawroot mirror test
clawroot mirror use tuna,nju
clawroot config set region auto
```

Regions are `auto`, `cn` and `global`. Mirror order is stored in `providers`.
Download retries and the per-request timeout are configurable:

```bash
clawroot config set download_retries 4
clawroot config set download_timeout 90
```

## Cached images

Images are downloaded to `~/.clawroot/cache`. `keep_cache` controls whether the image
is retained after installation; `cache_max_size` caps cache growth (`8G` by default).
