# Docker 環境

ClawRoot は Android アプリ、Linux の Web UI、Windows GUI のすべてに Docker セクションを用意しています。Android アプリは Podroid/QEMU VM でローカル Docker を実行し、Linux と Windows は Docker Engine または Docker Desktop を使用します。

## Android と Termux

通常の proot コンテナは Docker デーモンに必要なカーネルの namespace と cgroup 権限を提供できません。そのため ClawRoot の Android アプリはローカルの QEMU 仮想マシンで Docker を実行します。VM リソースは Podroid v1.3.0 の QEMU、カーネル、initramfs、Alpine rootfs（Docker、Podman、LXC を含む）で、ClawRoot APK には含めません。初回利用時に Podroid Release から約 310 MB をダウンロードし、SHA-256 を検証します。

1. Android アプリの Docker タブで「VM リソースを準備」をタップします。
2. ダウンロードと展開が終わったら「VM を起動」をタップします。初回起動では 2 GB のスパースディスクを初期化するため、数分かかることがあります。
3. VM の準備ができたら「Docker ターミナルを開く」をタップし、`root` / `podroid` でログインして `docker ps` を実行します。
4. Linux や Windows ホスト上の Docker に接続するリモート Docker の手順も引き続き利用できます。

```bash
# Android VM のターミナル内
docker ps
docker run --rm alpine echo "hello from the VM"
```

リモート Docker に接続する場合：

```bash
# Debian / Ubuntu コンテナーで CLI をインストール（daemon は proot 内では動きません）
apt-get update && apt-get install -y docker.io

# 一時的な TCP 接続（信頼できる LAN または TLS トンネルでのみ使用）
export DOCKER_HOST=tcp://192.168.1.20:2375
docker ps

# より安全な SSH トンネル
ssh -L 2375:localhost:2375 user@host
docker -H tcp://127.0.0.1:2375 ps
```

Podroid は別プロジェクトの GPLv2 ソフトウェアです。VM リソースには QEMU、Linux カーネル（GPLv2）、および独自のライセンスを持つ Alpine パッケージが含まれます。ClawRoot の VM ランチャーは独自実装です。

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
