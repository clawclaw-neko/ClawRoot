# ミラーとダウンロード

ClawRoot は複数のミラーを調べ、現在のネットワークに合わせて順番を決めます。中国では
TUNA、NJU、BFSU、ISCAS、Huawei、Tencent が優先され、海外では公式の
`images.linuxcontainers.org` を使います。新しいコンテナー内の `apt`、`apk`、`pacman`、
`dnf`、`zypper`、`xbps`、`opkg`、`nix` のソースも対応するミラーに書き換えられます。

## コマンド

```bash
clawroot mirror list
clawroot mirror test
clawroot mirror use tuna,nju
clawroot config set region auto
```

地域は `auto`、`cn`、`global` のいずれかです。ミラーの順番は `providers` に保存されます。
再試行回数とタイムアウトも設定できます:

```bash
clawroot config set download_retries 4
clawroot config set download_timeout 90
```

## イメージキャッシュ

イメージは `~/.clawroot/cache` に保存されます。`keep_cache` でインストール後の保持を、
`cache_max_size` で上限（既定 `8G`）を制御します。
