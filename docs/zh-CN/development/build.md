# 从源码构建

## 环境要求

- Go 1.26+（Termux 的 Go 工具链即可）
- Android 应用：JDK 17+、Android SDK platform 34、build-tools 35.0.0
- 文档：Node 20+ 和 npm

## 引擎

```bash
go build -trimpath -ldflags "-s -w" -o build/clawroot .
./build/clawroot version
```

使用 `bash scripts/build-all.sh` 可交叉构建所有目标；Linux/arm64 产物同时用作
Android/arm64 CLI。`scripts/build-apk.sh` 会先重新生成引擎资源，再在 `app/` 里
执行 `./gradlew assembleRelease`。

## Android 应用

```bash
cd app
./gradlew :app:assembleRelease
# app/app/build/outputs/apk/release/app-release.apk
```

Release 签名从环境变量或 `app/keystore.properties` 读取，切勿提交密钥文件。
没有配置密钥时会回退到 debug 签名，仅用于本地测试。

## 文档

```bash
cd docs
npm install
npm run docs:build
npm run docs:preview
```

站点使用 VitePress，带一个本地的阅读时间插件和一套自定义主题。
构建产物会生成到 `docs/.vitepress/dist` 目录。

## 检查

```bash
gofmt -l .
go vet ./...
go test ./...
```
