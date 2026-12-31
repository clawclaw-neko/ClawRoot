# Windows（MSYS2 + WSL）

ClawRoot 的 Windows 版是原生 Win32 GUI 加 setup 安裝程式，支援兩條執行路徑：**MSYS2** 作為原生 POSIX 執行環境，不需要 WSL，也不是 proot；**WSL** 用於匯入 Debian、Ubuntu、Alpine、Arch、Fedora 等目錄中的其他發行版。

## 環境需求

- Windows 10 2004 或更新版本，或 Windows 11。
- MSYS2 容器不需要 WSL。若要執行其他發行版，請以系統管理員身分開啟 PowerShell 安裝 WSL 並重新開機：

```powershell
wsl --install
```

建議使用 WSL 2，它需要韌體支援虛擬化。
## 安裝

1. 從 [Releases](https://github.com/clawclaw-neko/ClawRoot/releases) 下載 `ClawRoot-1.0.0-<arch>-setup.exe`（amd64 / arm64 / 386）安裝，或解壓 `clawroot-1.0.0-windows-<arch>.zip` 後執行 `clawroot-gui.exe`。
2. 安裝程式預設使用 `%LOCALAPPDATA%\Programs\ClawRoot`，會建立開始功能表捷徑、把目錄加入使用者 PATH，並在「應用程式與功能」中註冊解除安裝項目。

## 選擇發行版

- **MSYS2** 安裝在 `%USERPROFILE%\.clawroot\containers`，透過內建的 `bash.exe` 原生執行。
- **Debian、Ubuntu、Alpine、Arch、Fedora 等其他目錄中的發行版** 會下載 LXC 映像，並用 `wsl --import` 匯入為名為 `ClawRoot-<容器名稱>` 的 WSL 發行版。ClawRoot 在本機保存中繼資料，透過 `\\wsl$\<發行版>\` 存取 rootfs。

首次啟動後在「安裝」頁選擇發行版；下載來源選擇器控制映像區域。WSL 匯入過程會顯示在安裝記錄和進度列中。

## 使用 GUI

- 容器：開啟終端機、瀏覽檔案和刪除容器；MSYS2 容器還支援完整性檢查和修復。
- 工具箱：依套件管理員執行常用命令、sudo 使用者、修改 root 使用者名稱、時區、清理、中文字型和桌面 VNC 安裝。工具箱可辨識 apt、apk、pacman、dnf、zypper 和 xbps。
- 終端機：MSYS2 使用 `bash.exe`，WSL 容器透過 `wsl.exe` 啟動。
- `clawroot.exe` 與 GUI 位於同一目錄並共用引擎，可在 cmd 或 PowerShell 中使用。

## 資料

ClawRoot 的中繼資料位於 `%USERPROFILE%\.clawroot`，可用 `CLAWROOT_HOME` 覆寫；WSL 發行版的磁碟保存在 `%USERPROFILE%\.clawroot\wsl\<發行版>`。

在 ClawRoot 中刪除 WSL 容器會終止並註銷對應的 WSL 發行版，並刪除該目錄。也可以手動檢查和清理：

```powershell
wsl --list --verbose
wsl --unregister ClawRoot-<容器名稱>
```

## 限制

- WSL 容器暫不支援完整性檢查、修復和備份。
- 安裝非 MSYS2 發行版前必須先安裝並啟用 WSL。如果 `wsl --import` 失敗，請以系統管理員身分執行 `wsl --install`、啟用虛擬化後重新開機。
- setup 和 GUI 未簽章。Windows SmartScreen 彈出警告時選擇「更多資訊 → 仍要執行」，或使用 ZIP 版。
- 如果某個非 MSYS2 發行版映像與 WSL 不相容，安裝記錄會顯示匯入錯誤；可以嘗試其他版本或發行版。
