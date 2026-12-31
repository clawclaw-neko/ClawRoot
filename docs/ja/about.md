# ClawRoot について

ClawRoot は Android、Termux、Windows 向けのコンテナー管理ツールです。エンジンは Go で書かれており、小さな CLI とトークン保護されたローカル HTTP API として提供されます。Android アプリはネイティブ View アプリで、WebView もぼかしもガラスも使いません。Windows 版はネイティブ Win32 GUI で、MSYS2 はネイティブに動作し、他の Linux ディストリビューションは WSL にインポートして実行します。

- **パッケージ:** `io.clawroot.app`
- **エンジンバイナリ:** `clawroot`
- **Android のデータ:** アプリ専用領域 `files/home/.clawroot`
- **Termux のデータ:** `~/.clawroot`（`CLAWROOT_HOME` で変更）
- **Windows のデータ:** `%USERPROFILE%\.clawroot`（`CLAWROOT_HOME` で変更）
- **ライセンス:** MIT。サードパーティ表記は `THIRD_PARTY_NOTICES.md`

## 設計方針

1. **信頼できるコンテナー。** インストール時にマニフェストを記録し、起動時に検証と修復を行えます。
2. **見える共有ドライブ。** 初回起動で共有ストレージにフォルダーを作り、システムのファイルマネージャーから開けるようにします。
3. **エンジンを生かし続ける。** フォアグラウンドサービスでエンジンを動かし、設定画面からバッテリー最適化を無視する権限を要求できます。
4. **すっきり読みやすい UI。** グラデーション、線、影、動きで作る暖色系のライト／ダークテーマ。背景ぼかしは使いません。

## クレジット

同梱の `proot`、`loader`、`loader32`、`xz` と共有ライブラリは Termux エコシステム由来です。[THIRD_PARTY_NOTICES.md](https://github.com/clawclaw-neko/ClawRoot/blob/main/THIRD_PARTY_NOTICES.md) を参照してください。
