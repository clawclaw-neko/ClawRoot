# Docker 環境

ClawRoot は Android アプリ、Linux の Web UI、Windows GUI のすべてに Docker セクションを用意しています。Android アプリの通常の proot 環境では Docker daemon を実行できませんが、Linux と Windows では Docker Engine または Docker Desktop をインストールできます。

## Android と Termux

Android アプリは proot を使うため、Docker daemon に必要なカーネルの namespace と cgroup 権限を提供できません。アプリの Docker タブはその制限を明示し、ローカル daemon をインストールするふりをせず、Docker CLI / リモートホストの手順を表示します。

1. Linux または Windows のホストに Docker Engine または Docker Desktop をインストールします。
2. リモート Docker アクセスを有効にするか SSH トンネルを使います。`2375` ポートをインターネットに公開しないでください。
3. ClawRoot の Linux コンテナー内に Docker CLI を入れ、そのホストへ接続します。
4. `docker ps` で確認します。

```bash
# Debian / Ubuntu コンテナーで CLI をインストール（daemon は proot 内では動きません）
apt-get update && apt-get install -y docker.io

# 一時的な TCP 接続（信頼できる LAN または TLS トンネルでのみ使用）
export DOCKER_HOST=tcp://192.168.1.20:2375
docker ps
```

```bash
# より安全な SSH トンネル
ssh -L 2375:localhost:2375 user@host
docker -H tcp://127.0.0.1:2375 ps
```

スマートフォン上でローカルに Docker を動かす場合は、Android アプリの Docker タブから [Podroid](https://github.com/ExTV/Podroid) にもアクセスできます。Podroid は別プロジェクトの GPLv2 アプリで、QEMU/UML の Alpine VM 上に Docker、Podman、LXC を同梱しています。ClawRoot は Podroid やその VM イメージを内蔵していません。

```bash
clawroot docker status
clawroot docker guide
```

## Linux

Linux の Web UI には Docker タブがあり、CLI からも同じ操作ができます。

```bash
clawroot docker status
sudo clawroot docker install
```

`docker install` はディストリビューションのパッケージマネージャーで Docker Engine をインストールし、daemon を起動します。root 権限が必要で、`sudo` で実行するか、エンジンにパスワードなしの sudo 権限が必要です。Web UI のボタンも同じ処理を呼び、root を取得できない場合はエラーを表示します。

Linux の補助処理は apt、apk、pacman、dnf、zypper、xbps に対応し、一部のディストリビューションでは Docker の公式インストールスクリプトを使います。

## Windows

MSYS2 は Windows 上の POSIX 環境であり、Linux Docker は実行できません。Windows GUI の Docker ページまたは CLI を使ってください。

```powershell
# 既存の WSL コンテナーへ Docker Engine をインストール
clawroot.exe docker wsl debian

# Ubuntu の WSL 環境を作成して Docker Engine をインストール
clawroot.exe docker env docker

# Docker Desktop インストーラーをダウンロードして起動
clawroot.exe docker desktop
```

Windows GUI の Docker ページは、Ubuntu の WSL Docker 環境と Docker Desktop の 2 つの入口を提供します。WSL 内の Docker Engine には WSL が必要です。Docker Desktop は公式インストーラー（約 620 MB）をダウンロードし、管理者権限と通常は再起動が必要です。

ClawRoot が作成する WSL コンテナーでは systemd が既定で無効です。補助処理は `dockerd` を自前で起動し、シェル起動用のフックを追加します。後で daemon が利用できない場合は、WSL コンテナーの端末をもう一度開くか、Docker Desktop をインストールしてください。

## セキュリティ

- Docker の暗号化されていない TCP ポート `2375` をインターネットに公開しないでください。SSH トンネルか TLS を使ってください。
- Docker daemon へのアクセス権はホストの root 権限と同等です。
- Docker Desktop には Docker 独自のライセンス条件が適用されます。
- WSL 内の Docker Engine と Docker Desktop は別物です。該当する WSL コンテナーの端末で `docker` を使ってください。
