# 快速開始

## 在 Termux 中

```bash
pkg install proot xz
git clone https://github.com/Cyre-Castorice114/ClawRoot.git
cd ClawRoot
./install.sh
clawroot doctor
```

`install.sh` 會把引擎安裝到 `$PREFIX/bin/clawroot`。也可以自行構建：

```bash
pkg install golang proot xz
./build.sh
./build/clawroot version
```

## 第一個容器

```bash
clawroot distros
clawroot install alpine
clawroot login alpine
```

登入後的提示符是 `root@localhost`。Debian、Arch 等發行版的安裝方式相同。
映象源會根據語言和網路區域自動排列，也可以手動指定：

```bash
clawroot config set region cn
clawroot config set providers tuna,nju
clawroot install debian --mirror tuna
```

## Android 應用

在 arm64 裝置上安裝釋出頁的 APK，開啟 ClawRoot 等待引擎狀態變成綠色。
首次啟動會釋放內建執行時並建立共享盤。詳見 [安卓應用](/zh-CN/guide/app)。

## 資料目錄

```text
~/.clawroot
├── containers/<name>/      rootfs、meta.json、manifest.json
├── cache/                  下載的映象
├── locks/                  安裝與操作鎖
├── sessions/               活動會話記錄
├── mounts/                 舊版匯出後設資料
├── logs/                   日誌
└── config.json             配置檔案
```

可用 `CLAWROOT_HOME` 覆蓋資料目錄。
