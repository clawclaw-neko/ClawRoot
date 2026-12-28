# Windows（MSYS2）

ClawRoot 的 Windows 版是原生 Win32 GUI 加 setup 安裝程式。它使用 MSYS2 作為 POSIX 執行環境，不依賴 WSL，也不是 proot。

## 安裝

1. 從 [Releases](https://github.com/Cyre-Castorice114/ClawRoot/releases) 下載 `ClawRoot-1.0.0-<arch>-setup.exe`（amd64 / arm64 / 386）安裝，或解壓 `clawroot-1.0.0-windows-<arch>.zip` 後執行 `clawroot-gui.exe`。
2. 安裝程式預設使用 `%LOCALAPPDATA%\Programs\ClawRoot`，會建立開始功能表捷徑、把目錄加入使用者 PATH，並在「應用程式與功能」中註冊解除安裝項目。
3. 首次啟動後在「安裝」頁選擇 **MSYS2**。

## 使用 GUI

- 容器：開啟終端機、瀏覽檔案、檢查、修復和刪除。
- 工具箱：切換鏡像、常用命令、Xorg + XFCE + TigerVNC 桌面、sudo 使用者、修改 root 使用者名稱、時區、清理和中文字型。
- VNC 桌面：連線 `127.0.0.1:5901`。

`clawroot.exe` 與 GUI 位於同一目錄並共用引擎，可在 cmd 或 PowerShell 中使用。

## 資料

Windows 的資料目錄是 `%USERPROFILE%\.clawroot`；可用 `CLAWROOT_HOME` 覆寫。

## 疑難排解

setup 和 GUI 沒有簽章。Windows SmartScreen 彈出警告時選擇「更多資訊 → 仍要執行」，或使用 ZIP 版。GUI 和 setup 已內嵌 Common Controls 6 manifest 與 ClawRoot 圖示；如果視窗仍無法啟動，請確認使用的是最新 1.0.0 建置。
