# Windows（MSYS2 + WSL）

ClawRoot の Windows 版は、ネイティブ Win32 GUI と setup インストーラーです。**MSYS2** は WSL も PRoot も使わずにネイティブ動作し、**WSL** は Debian、Ubuntu、Alpine、Arch、Fedora などのカタログ上のディストリビューションをインポートするために使います。

## 要件

- Windows 10 バージョン 2004 以降、または Windows 11。
- MSYS2 コンテナーは WSL 不要です。それ以外のディストリビューションを使う場合は、管理者 PowerShell で WSL をインストールして再起動します：

```powershell
wsl --install
```

WSL 2 を推奨します。ファームウェアで仮想化が有効になっている必要があります。
## インストール

1. [Releases](https://github.com/clawclaw-neko/ClawRoot/releases) から `ClawRoot-1.0.1-<arch>-setup.exe`（amd64 / arm64 / 386）をインストールするか、`clawroot-1.0.1-windows-<arch>.zip` を展開して `clawroot-gui.exe` を実行します。
2. インストーラーは既定で `%LOCALAPPDATA%\Programs\ClawRoot` を使い、スタート メニューのショートカット作成、ユーザー PATH への追加、「アプリと機能」へのアンインストール登録を行います。

## ディストリビューションの選択

- **MSYS2** は `%USERPROFILE%\.clawroot\containers` にインストールされ、同梱の `bash.exe` でネイティブに動作します。
- **Debian、Ubuntu、Alpine、Arch、Fedora などのカタログ上のディストリビューション** は LXC イメージをダウンロードし、`wsl --import` で `ClawRoot-<コンテナー>` という WSL ディストリビューションとしてインポートします。ClawRoot のメタデータはローカルに保存され、rootfs は `\\wsl$\<ディストリビューション>\` 経由で参照されます。

初回起動後、「インストール」ページでディストリビューションを選択します。ダウンロード元の選択でミラー/地域を切り替えられます。WSL のインポート状況はインストール ログとプログレス バーに表示されます。

## GUI の使い方

- コンテナー：端末を開く、ファイルを閲覧する、コンテナーを削除する。MSYS2 コンテナーは整合性チェックと修復にも対応します。
- ツールボックス：パッケージ マネージャーごとの定番コマンド、sudo ユーザー、root 名変更、タイムゾーン、掃除、CJK フォント、デスクトップ VNC の導入。apt、apk、pacman、dnf、zypper、xbps を認識します。
- 端末：MSYS2 は `bash.exe`、WSL コンテナーは `wsl.exe` 経由で起動します。
- `clawroot.exe` は GUI と同じディレクトリにあり、同じエンジンを使います。cmd や PowerShell から CLI 操作に使えます。

## データ

ClawRoot のメタデータは `%USERPROFILE%\.clawroot` に保存されます。`CLAWROOT_HOME` で変更できます。WSL ディストリビューションのディスクは `%USERPROFILE%\.clawroot\wsl\<ディストリビューション>` に保存されます。

ClawRoot から WSL コンテナーを削除すると、対応する WSL ディストリビューションを終了して登録解除し、そのディレクトリを削除します。手動で確認・削除することもできます：

```powershell
wsl --list --verbose
wsl --unregister ClawRoot-<コンテナー>
```

## 制限事項

- WSL コンテナーは整合性チェック、修復、バックアップにまだ対応していません。
- MSYS2 以外のディストリビューションをインストールする前に、WSL をインストールして有効にする必要があります。`wsl --import` が失敗する場合は、管理者 PowerShell で `wsl --install` を実行し、仮想化を有効にして再起動してください。
- setup と GUI は署名されていません。Windows SmartScreen の警告が出たら「詳細情報 → このまま実行」を選ぶか、ZIP 版を使ってください。
- 非 MSYS2 のディストリビューション イメージが WSL と互換性がない場合、インポート エラーがインストール ログに表示されます。別のリリースまたはディストリビューションを試してください。
