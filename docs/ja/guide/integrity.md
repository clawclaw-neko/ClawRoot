# 整合性と修復

各コンテナーはファイルのマニフェストを保持します。ClawRoot はそれを用いて欠落ファイル、
サイズや権限の変化、動かない実行ファイルを見つけ、キャッシュされたイメージから復元します。

```bash
clawroot check debian
clawroot check debian --deep --pkg
clawroot repair debian
clawroot complete debian --download
```

- `check` は動的ローダーを含めて rootfs をマニフェストと比較します。
- `repair` は欠落・変更されたファイルをイメージキャッシュから戻します。
- `complete` はすべての欠落ファイルを補完します。キャッシュが空なら `--download` を付けます。

設定の既定値:

```bash
clawroot config set integrity_check true
clawroot config set integrity_deep false
clawroot config set auto_repair false
```

Android アプリではコンテナーカードの「その他」から同じ操作を実行できます。
インストール後の処理でもマニフェストの実行権限を復元します。
