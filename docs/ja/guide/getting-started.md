# はじめに

## Termux の場合

```bash
pkg install proot xz
git clone https://github.com/Cyre-Castorice114/ClawRoot.git
cd ClawRoot
./install.sh
clawroot doctor
```

`install.sh` はエンジンを `$PREFIX/bin/clawroot` に導入します。自分でビルドするには:

```bash
pkg install golang proot xz
./build.sh
./build/clawroot version
```

## 最初のコンテナー

```bash
clawroot distros
clawroot install alpine
clawroot login alpine
```

シェルのプロンプトは `root@localhost` で始まります。Debian や Arch も同様です。
ミラーは言語とネットワーク地域から自動選択され、手動でも指定できます:

```bash
clawroot config set region cn
clawroot config set providers tuna,nju
clawroot install debian --mirror tuna
```

## Android アプリ

arm64 端末にリリースページの APK を入れて ClawRoot を開き、エンジンの表示が緑になるまで
待ちます。初回起動で同梱ランタイムを展開し、共有ドライブを作成します。
[Android アプリ](/ja/guide/app) も参照してください。

## データの場所

```text
~/.clawroot
├── containers/<name>/      rootfs、meta.json、manifest.json
├── cache/                  ダウンロードしたイメージ
├── locks/                  インストールや操作のロック
├── sessions/               セッション記録
├── mounts/                 旧エクスポート用メタデータ
├── logs/                   ログ
└── config.json             設定
```

`CLAWROOT_HOME` でデータフォルダーを変更できます。
