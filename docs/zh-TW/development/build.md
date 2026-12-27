# 從原始碼構建

## 環境要求

- Go 1.26+（Termux 的 Go 工具鏈即可）
- Android 應用：JDK 17+、Android SDK platform 34、build-tools 35.0.0
- 文件：Node 20+ 和 npm

## 引擎

```bash
go build -trimpath -ldflags "-s -w" -o build/clawroot .
./build/clawroot version
```

使用 `bash scripts/build-all.sh` 可交叉構建所有目標；Linux/arm64 產物同時用作
Android/arm64 CLI。`scripts/build-apk.sh` 會先重新生成引擎資源，再在 `app/` 裡
執行 `./gradlew assembleRelease`。

## Android 應用

```bash
cd app
./gradlew :app:assembleRelease
# app/app/build/outputs/apk/release/app-release.apk
```

Release 簽名從環境變數或 `app/keystore.properties` 讀取，切勿提交金鑰檔案。
沒有配置金鑰時會回退到 debug 簽名，僅用於本地測試。

## 文件

```bash
cd docs
npm install
npm run docs:build
npm run docs:preview
```

站點使用 VitePress，帶一個本地的閱讀時間外掛和一套自定義主題。
建置產物會產生到 `docs/.vitepress/dist` 目錄。

## 檢查

```bash
gofmt -l .
go vet ./...
go test ./...
```
