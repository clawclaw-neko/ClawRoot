# ソースからビルド

## 要件

- Go 1.26 以上（Termux の Go でも可）
- Android アプリ: JDK 17 以上、Android SDK platform 34、build-tools 35.0.0
- ドキュメント: Node 20 以上と npm

## エンジン

```bash
go build -trimpath -ldflags "-s -w" -o build/clawroot .
./build/clawroot version
```

`bash scripts/build-all.sh` ですべてのターゲットをクロスビルドできます。Linux/arm64 の
成果物は Android/arm64 の CLI と共用です。`scripts/build-apk.sh` は先にエンジンの
アセットを更新し、`app/` で `./gradlew assembleRelease` を実行します。

## Android アプリ

```bash
cd app
./gradlew :app:assembleRelease
# app/app/build/outputs/apk/release/app-release.apk
```

リリース署名は環境変数または `app/keystore.properties` から読みます。
キーストアは絶対にコミットしないでください。未設定時はローカル確認用に
debug 署名へフォールバックします。

## ドキュメント

```bash
cd docs
npm install
npm run docs:build
npm run docs:preview
```

VitePress と小さなローカル読み時間プラグイン、独自テーマを使用します。
ビルド結果は `docs/.vitepress/dist` ディレクトリに出力されます。

## チェック

```bash
gofmt -l .
go vet ./...
go test ./...
```
