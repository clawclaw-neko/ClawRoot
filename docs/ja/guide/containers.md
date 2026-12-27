# コンテナー

## ライフサイクル

| コマンド | 内容 |
| --- | --- |
| `clawroot distros` | 導入可能なディストリビューション一覧 |
| `clawroot install <distro>[:release]` | ダウンロード・展開・設定 |
| `clawroot list` | ローカルのコンテナー一覧 |
| `clawroot login <name>` | 対話シェルを開く |
| `clawroot exec <name> <cmd...>` | コンテナー内でコマンド実行 |
| `clawroot info <name>` | サイズ・バージョン・パス・状態 |
| `clawroot ps` / `kill <name>` | セッションの確認・停止 |
| `clawroot copy <src> <dst>` | ホストとコンテナーの間でコピー |
| `clawroot backup <name> [-o file]` | tar.gz へ書き出し |
| `clawroot restore <file> [--name N]` | アーカイブを読み込み |
| `clawroot rename <old> <new>` | 名前を変更 |
| `clawroot reset <name>` | 再インストール |
| `clawroot remove <name> [--force]` | 削除 |

`copy` のコンテナー側は `name:/path` と書きます。既定のユーザーは `root`、
プロンプトは `root@localhost` です。

## 共有ドライブ

最初の `serve` または Android アプリの起動で共有ドライブが用意されます:

```bash
clawroot drive list
clawroot drive debian              # 自動モードでミラー
clawroot drive debian --mode mirror
clawroot drive eject debian
```

`drive_dir` の既定値は `/storage/emulated/0/Download/ClawRoot` です。root があれば
`bind` で rootfs をマウントし、なければ mirror を使い eject 時に書き戻します。
Android 11 以降では ClawRoot に「すべてのファイルへのアクセス」を許可してください。

## 起動スクリプト

`/root/.clawroot/startup.sh` はコンテナーの端末を開くと実行されます。アプリのツールボックス
または次のコマンドで編集します:

```bash
clawroot startup <name> --edit
clawroot startup <name> --off
```
