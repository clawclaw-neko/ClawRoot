# 關於 ClawRoot

ClawRoot 是面向 Android、Termux 和 Windows 的容器管理器。引擎使用 Go 編寫，透過一個小型 CLI 和帶令牌保護的本地 HTTP API 提供能力；Android 應用是純原生 View 應用——沒有 WebView，沒有模糊，也沒有毛玻璃。Windows 版是原生 Win32 GUI：MSYS2 原生執行，其他 Linux 發行版透過 WSL 匯入。

- **包名：** `io.clawroot.app`
- **引擎二進位制：** `clawroot`
- **Android 資料：** 應用私有目錄 `files/home/.clawroot`
- **Termux 資料：** `~/.clawroot`（可用 `CLAWROOT_HOME` 覆蓋）
- **Windows 資料：** `%USERPROFILE%\.clawroot`（可用 `CLAWROOT_HOME` 覆蓋）
- **許可證：** MIT，第三方元件宣告見 `THIRD_PARTY_NOTICES.md`

## 設計目標

1. **可靠的容器。** 每次安裝都會生成清單，每次啟動都可以校驗和修復 rootfs。
2. **看得見的共享盤。** 首次啟動會在共享儲存建立一個系統檔案管理器可直接瀏覽的目錄。
3. **讓引擎活下去。** 前臺服務執行引擎，設定頁提供忽略電池最佳化的快捷入口。
4. **乾淨、清晰的介面。** 深淺色主題共用一套暖色系：漸變、描邊、層次、動效，不使用背景模糊。

## 致謝

應用內建的 `proot`、`loader`、`loader32`、`xz` 以及共享庫來自 Termux 生態，詳見 [THIRD_PARTY_NOTICES.md](https://github.com/clawclaw-neko/ClawRoot/blob/main/THIRD_PARTY_NOTICES.md)。
