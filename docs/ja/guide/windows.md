# Windows（MSYS2）

ClawRoot の Windows 版は、ネイティブ Win32 GUI と setup インストーラーです。WSL を使わず、MSYS2 を POSIX ランタイムとして使います。PRoot も使いません。

## インストール

1. [Releases](https://github.com/Cyre-Castorice114/ClawRoot/releases) から `ClawRoot-1.0.0-<arch>-setup.exe`（amd64 / arm64 / 386）をインストールするか、`clawroot-1.0.0-windows-<arch>.zip` を展開して `clawroot-gui.exe` を実行します。
2. インストーラーは既定で `%LOCALAPPDATA%\Programs\ClawRoot` を使い、スタート メニューのショートカット作成、ユーザー PATH への追加、「アプリと機能」へのアンインストール登録を行います。
3. 初回起動後、「インストール」ページで **MSYS2** を選択します。

## GUI の使い方

- コンテナー：端末を開く、ファイル閲覧、検証、修復、削除。
- ツールボックス：ミラー切替、定番コマンド、Xorg + XFCE + TigerVNC デスクトップ、sudo ユーザー、root 名変更、タイムゾーン、掃除、CJK フォント。
- VNC デスクトップ：`127.0.0.1:5901` に接続します。

`clawroot.exe` は GUI と同じディレクトリにあり、同じエンジンを使います。cmd や PowerShell から CLI 操作に使えます。

## データ

Windows のデータは `%USERPROFILE%\.clawroot` に保存されます。`CLAWROOT_HOME` で変更できます。

## トラブルシューティング

setup と GUI は署名されていません。Windows SmartScreen の警告が出たら「詳細情報 → このまま実行」を選ぶか、ZIP 版を使ってください。GUI と setup は Common Controls 6 マニフェストと ClawRoot アイコンを内蔵しています。ウィンドウが起動しない場合は、最新の 1.0.0 ビルドか確認してください。
