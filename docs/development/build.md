# Build from source

## Requirements

- Go 1.26+ (the Termux Go toolchain is fine)
- For the Android app: JDK 17+, Android SDK platform 34, build-tools 35.0.0
- For the docs: Node 20+ and npm

## Engine

```bash
go build -trimpath -ldflags "-s -w" -o build/clawroot .
./build/clawroot version
```

Cross-build all targets with `bash scripts/build-all.sh`; the shared Linux/arm64
binary doubles as the Android/arm64 CLI. `scripts/build-apk.sh` rebuilds the engine
asset first and then runs `./gradlew assembleRelease` in `app/`.

## Android app

```bash
cd app
./gradlew :app:assembleRelease
# app/app/build/outputs/apk/release/app-release.apk
```

Release signing reads environment variables or `app/keystore.properties`; never
commit a keystore. Without a keystore the build falls back to debug signing for
local testing.

## Docs

```bash
cd docs
npm install
npm run docs:build
npm run docs:preview
```

The site uses VitePress with a small local reading-time plugin and a custom theme.
The production build is generated into the `docs/.vitepress/dist` directory.

## Checks

```bash
gofmt -l .
go vet ./...
go test ./...
```
