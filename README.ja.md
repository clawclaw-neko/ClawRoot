# ClawRoot

[简体中文](README.md) | [English](README.en.md) | **日本語**

[![Docs](https://img.shields.io/badge/docs-GitHub%20Pages-F0783D?style=flat-square&logo=github)](https://clawclaw-neko.github.io/ClawRoot/)
[![Platform](https://img.shields.io/badge/platform-Android%20%7C%20Termux%20%7C%20Windows-35D0BA?style=flat-square)](https://github.com/clawclaw-neko/ClawRoot)
[![Go](https://img.shields.io/badge/Go-1.26%2B-00ADD8?style=flat-square&logo=go&logoColor=white)](go.mod)
[![License](https://img.shields.io/badge/license-MIT-1f883d?style=flat-square)](LICENSE)

<img src="docs/public/icon.png" width="112" alt="ClawRoot icon">

Android と Termux 向けの proot コンテナー管理アプリです。Go のエンジン（インストール・ミラー・整合性・PTY・共有ドライブ）と、新しく書き直したネイティブ Android アプリで構成されています。Windows 版は MSYS2 ネイティブランタイムとネイティブ GUI を提供し、WSL 経由で Debian、Ubuntu、Alpine などの他のディストリビューションも実行できます。

> アプリを開くと、システムのファイルマネージャーから見える共有ドライブが作成されます。既定のプロンプトは `root@localhost`.

## 特長

- **18 のディストリビューション** — Alpine、Arch、Debian、Ubuntu、Kali、Fedora、CentOS Stream、AlmaLinux、Rocky Linux、Oracle Linux、openEuler、openSUSE、Devuan、Void Linux、NixOS、OpenWrt、ALT、BusyBox。
- **共有ドライブ** — 初回起動で `Download/ClawRoot` を自動作成し、Android のファイルマネージャーから閲覧できます。`auto_drive` は既定でオンです。
- **中国向けミラー優先** — tuna → nju → bfsu → iscas → huawei → tencent の順で測定し、海外では `images.linuxcontainers.org` にフォールバックします。
- **高速展開** — `xz` を優先し、なければ純 Go のデコーダーを使用します。
- **パッケージソース同期** — コンテナー内の apt / apk / pacman / dnf / zypper / xbps / opkg / nix のリポジトリーを選択ミラーに書き換えます。
- **整合性** — インストール時のマニフェスト、`check`、キャッシュからの `repair`、`complete`。
- **ライフサイクル** — バックアップ、復元、コピー、名前変更、リセット、プロセス表示、掃除。
- **ネイティブ端末** — WebSocket PTY、自作の端末エミュレーター、ソフトキー。
- **新しい UI** — レイヤー状の実色カード、暖色アクセント、ライト／ダーク／システム追従テーマ。グラデーション・線・影・動きで構成し、ぼかしとガラスは使いません。
- **バックグラウンド維持** — 設定画面でバッテリー最適化の状態を確認し、無視権限を要求できます。
- **ツールボックス** — sudo ユーザー、root 改名、定番ツール、ミラー、XFCE + VNC デスクトップ、タイムゾーン、ホスト名、掃除、ロケール、バックアップをすべて維持しています。
- **Windows デスクトップ版** — ネイティブ Win32 GUI と setup インストーラー。MSYS2 は WSL なしでネイティブ実行でき、他の Linux ディストリビューションは WSL で実行します。
- **Docker 環境** — Android 版には Podroid / QEMU のローカル Docker VM を組み込みました（初回は約 310 MB をダウンロード。リモート Docker の手順も利用可能）。Linux 版はホストの Docker Engine をインストールでき、Windows 版は WSL Docker Engine と Docker Desktop の入口を提供します。
- **ネットワーク診断** — `clawroot netcheck` と Android / Windows / Web の設定画面で DNS とミラーへの到達性を確認し、実際のエラーを表示します。
- **高速起動** — Android では起動時にメイン画面を直接表示し、全画面の起動スプラッシュは表示しません。
- **新しいアイコン** — 爪痕と端末プロンプトを重ねたベクターのアダプティブアイコン。

## Android アプリ

[Releases](https://github.com/clawclaw-neko/ClawRoot/releases) から `ClawRoot-1.0.2-arm64.apk`（arm64）をダウンロードしてインストールします。初回起動で同梱ランタイムを展開し、共有ドライブを準備します。

### 権限

| 権限 | 用途 |
| --- | --- |
| ストレージ / すべてのファイルへのアクセス | コンテナーを `Download/ClawRoot` にミラーし、ファイルマネージャーから開けるようにします |
| 通知 | フォアグラウンドのエンジンサービスの常駐通知 |
| バッテリー最適化の無視 | エンジンと端末セッションを維持します |

Android 11 以降では **設定 → 共有ドライブ → 許可** から「すべてのファイルへのアクセス」を有効にします。Android 10 以下は通常のストレージ権限だけです。

### 共有ドライブとバックグラウンド維持

- **設定 → 共有ドライブ** — パスと方式を表示し、全コンテナーの同期やファイルマネージャーの起動ができます。
- **設定 → バックグラウンド維持** — バッテリー最適化の状態を表示し、システムの許可画面へ移動します。
- **設定 → 外観** — ライト／ダーク／システム追従、背景画像（ぼかしなし）。

## インストール（Termux）

```bash
pkg install proot xz
git clone https://github.com/clawclaw-neko/ClawRoot.git
cd ClawRoot
./install.sh
clawroot doctor
```

自分でビルドする場合:

```bash
pkg install golang proot xz
./build.sh
./build/clawroot version
```

## Windows（MSYS2 + WSL）

Windows 版には 2 つの実行環境があります。**MSYS2** は WSL も PRoot も使わずネイティブに動作し、**WSL** は Debian、Ubuntu、Alpine、Arch、Fedora などのディストリビューションをインポートします。MSYS2 以外を使う場合は、管理者 PowerShell で `wsl --install` を実行して Windows を再起動してください（Windows 10 2004 以降 / Windows 11、WSL 2 推奨）。

1. [Releases](https://github.com/clawclaw-neko/ClawRoot/releases) から `ClawRoot-1.0.2-<arch>-setup.exe`（amd64 / arm64 / 386）をインストールするか、`clawroot-1.0.2-windows-<arch>.zip` を展開して `clawroot-gui.exe` を実行します。
2. インストーラーは既定で `%LOCALAPPDATA%\Programs\ClawRoot` を使い、スタート メニューのショートカット作成、ユーザー PATH への追加、「アプリと機能」へのアンインストール登録を行います。
3. 初回起動後、「インストール」ページで **MSYS2** を選ぶとネイティブに導入できます。Debian、Ubuntu、Alpine、Arch、Fedora などを選ぶと、ClawRoot が LXC イメージをダウンロードして `wsl --import` で `ClawRoot-<コンテナー>` という WSL ディストリビューションとしてインポートします。
4. 「コンテナー」ページでは端末を開く、ファイルを閲覧する、削除するといった操作ができます。WSL コンテナーのファイルは `\\wsl$\<ディストリビューション>\` で参照されます。ツールボックスは apt / apk / pacman / dnf / zypper / xbps を検出し、定番コマンド、sudo ユーザー、root 名変更、タイムゾーン、掃除、フォント、デスクトップ VNC などを提供します。
5. VNC デスクトップには `127.0.0.1:5901` で接続します。`clawroot.exe` は cmd / PowerShell 用の CLI で、GUI と同じエンジンを使います。
6. 「Docker」ページでは Ubuntu Docker 環境の作成、既存の WSL コンテナーへの Docker Engine のインストール、Docker Desktop インストーラーのダウンロードと起動ができます。

WSL コンテナーは現時点で整合性チェック／修復とバックアップに対応していません。署名のない setup は SmartScreen に止められる場合があります。「詳細情報 → このまま実行」を選ぶか ZIP 版を使ってください。GUI と setup は Windows GUI サブシステムと Common Controls 6 マニフェスト、ClawRoot アイコンを内蔵しています。

## はじめに

```bash
clawroot distros
clawroot install alpine
clawroot login alpine       # プロンプトは root@localhost
```

中国のネットワークでは:

```bash
clawroot config set region cn
clawroot config set providers tuna,nju
clawroot install debian --mirror tuna
```

## 主なコマンド

| コマンド | 説明 |
| --- | --- |
| `list` | ローカルのコンテナー一覧 |
| `distros` | 導入可能なディストリビューション |
| `install <distro>[:release]` | コンテナーのインストール |
| `login <name>` | シェルに入る |
| `exec <name> <cmd>` | コマンドを実行 |
| `check` / `repair` / `complete` | 整合性の確認と修復 |
| `backup` / `restore` | バックアップと復元 |
| `copy` | ホストとコンテナーのコピー |
| `config` / `mirror` | 設定とミラー |
| `drive <name> [--mode auto\|bind\|mirror]` | 共有ドライブにミラー |
| `drive list` / `drive eject <name>` | 共有ドライブの状態／解除 |
| `startup <name> --edit` | 起動スクリプトの編集 |
| `serve [--port N] [--token T]` | ローカル API と Web UI |
| `docker status` / `docker install` | Docker 環境の確認 / Linux ホストへのインストール |
| `docker env [name]` / `docker wsl <container>` | Windows の WSL Docker 環境 |
| `docker desktop` | Docker Desktop インストーラーのダウンロードと起動 |
| `netcheck [--json]` | DNS とミラーの接続診断 |
| `doctor` | 環境診断 |

多言語の完全なドキュメントは [ドキュメントサイト](https://clawclaw-neko.github.io/ClawRoot/) にあります（English / 简体中文 / 繁體中文 / 日本語）。変更履歴は [CHANGELOG.md](CHANGELOG.md) にあります。

## Android のビルド

```bash
cd app
./gradlew :app:assembleRelease
```

成果物: `app/app/build/outputs/apk/release/app-release.apk`。`./scripts/build-apk.sh` は先に内蔵エンジンを更新します。

### リリース署名

署名鍵やパスワードはリポジトリーに含めません。`app/app/build.gradle.kts` は環境変数またはバージョン管理外の `app/keystore.properties` から読み取ります:

```properties
storeFile=clawroot.jks
storePassword=...
keyAlias=clawroot
keyPassword=...
```

環境変数は `CLAWROOT_STORE_FILE`、`CLAWROOT_STORE_PASSWORD`、`CLAWROOT_KEY_ALIAS`、`CLAWROOT_KEY_PASSWORD` です。未設定時はローカル確認用に debug 署名へフォールバックします。

## ビルドとチェック

```bash
go build -trimpath -ldflags "-s -w" -o build/clawroot .
./build/clawroot version

gofmt -l .
go vet ./...
go test ./...

cd docs && npm install && npm run docs:build
```

## データと設定

データは既定で `~/.clawroot`（`CLAWROOT_HOME` で変更可能、Windows では `%USERPROFILE%\.clawroot`）です:

```text
~/.clawroot
├── containers/<name>/      rootfs、meta.json、manifest.json
├── cache/                  ダウンロードしたイメージ
├── locks/                  インストールと操作のロック
├── sessions/               セッション記録
├── logs/                   ログ
├── mounts/                 旧エクスポート用メタデータ
└── config.json             設定
```

共有ドライブの既定値は `/storage/emulated/0/Download/ClawRoot`（`drive_dir`）です。

```bash
clawroot config set region cn
clawroot config set providers tuna,huawei
clawroot config set integrity_check true
clawroot config set drive_mode auto
clawroot config set auto_drive true
```

キー: `region`、`providers`、`integrity_check`、`integrity_deep`、`auto_repair`、`keep_cache`、`download_retries`、`download_timeout`、`expose_sdcard`、`default_shell`、`default_user`、`drive_dir`、`drive_mode`、`auto_drive`、`theme`、`app_port`、`app_token`。`mt` は `drive` の互換エイリアスです。

## ローカル API

`serve` は `127.0.0.1` でのみ待ち受けます。`/api/ping` を除く `/api/*` は `X-ClawRoot-Token` ヘッダーまたは `?token=` が必要で、比較は定時間です。ファイル API はシンボリックリンクを解決して rootfs の外を拒否し、通常ファイルのみプレビューします。共有ドライブは `GET/POST /api/drive` です。

## FAQ

**ストレージ権限がないと言われる**

Android 11 以降は設定 → 共有ドライブ → 許可で「すべてのファイルへのアクセス」を有効にし、「すべて同期」を押してください。

**プロンプトが root@localhost にならない**

新しく作成したコンテナーには自動で設定されます。古いコンテナーはプロンプトが残るため、作り直すかツールボックスで root 名を変更してください。

**root なしで動くか**

はい。PRoot は `-0` で動作し、共有ドライブは mirror 方式で eject 時に書き戻します。

**古いアプリが残っている**

ClawRoot は新しいパッケージ `io.clawroot.app` を使います。必要なければ旧 TClaw をアンインストールしてください。

## リポジトリー構成

```text
main.go              CLI エントリー
internal/            Go エンジン（catalog、cli、container、download、extract、i18n、
                     manifest、mirror、proot、pty、server、util）
app/                 Android アプリ（Java + ネイティブ端末、io.clawroot.app）
docs/                VitePress 多言語ドキュメント
scripts/             ビルドとスモークテスト
```

## ライセンス

MIT — [LICENSE](LICENSE) を参照。同梱の `proot` は Termux 由来で GPL-2.0、`libtalloc` は LGPL-3.0、その他は [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) に記載しています。
