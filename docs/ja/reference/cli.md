# CLI リファレンス

`clawroot <command> --help` または `clawroot help` に組み込みの説明があります。

## コマンド

| コマンド | 説明 |
| --- | --- |
| `list [--json]` | ローカルのコンテナー |
| `distros [--json]` | ディストリビューション一覧 |
| `install <distro>[:release]` | `--name`、`--mirror`、`--region`、`--arch` |
| `login <name> [-- cmd]` | 対話シェルまたはコマンド |
| `exec <name> <cmd...>` | コンテナー内で実行 |
| `ps` / `kill <name>` / `kill --all` | セッション制御 |
| `info <name> [--json]` | コンテナー情報 |
| `copy <src> <dst>` | ホスト ↔ コンテナー |
| `backup` / `restore` | tar.gz アーカイブ |
| `check` / `repair` / `complete` | 整合性 |
| `config list/get/set/unset` | 設定 |
| `mirror list/test/use` | ミラー選択 |
| `drive <name> [--mode ...]` | 共有ドライブのミラー |
| `drive list` / `drive eject <name>` | 共有ドライブの状態／解除 |
| `startup <name> [--edit]` | 起動スクリプト |
| `serve [--port N] [--token T]` | ローカル HTTP API |
| `docker status [--json]` | Docker 環境の状態 |
| `docker install` | Linux ホストに Docker Engine をインストール |
| `docker env [name]` / `docker wsl <container>` | Windows の WSL Docker 環境 |
| `docker desktop` | Docker Desktop インストーラーのダウンロードと起動（Windows） |
| `docker guide` | リモート Docker アクセスの手順 |
| `netcheck [--json]` | DNS とミラーの接続診断 |
| `doctor [--json]` | 環境診断 |
| `completions bash` | シェル補完 |

`mt` は `drive` の非推奨エイリアスとして残っています。Android アプリは `http://127.0.0.1:8760/api/*` を同じように呼び出します（トークンは `X-ClawRoot-Token` ヘッダー）。端末は `/ws/terminal?name=...&token=...` を使います。

## 環境変数

| 変数 | 意味 |
| --- | --- |
| `CLAWROOT_HOME` | データディレクトリ（既定 `~/.clawroot`） |
| `CLAWROOT_PROOT` | proot バイナリのパス |
| `CLAWROOT_XZ` | xz のパス |
| `CLAWROOT_LANG` | CLI の言語 |
