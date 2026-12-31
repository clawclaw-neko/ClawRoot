# 关于 ClawRoot

ClawRoot 是面向 Android、Termux 和 Windows 的容器管理器。引擎使用 Go 编写，通过一个小型 CLI 和带令牌保护的本地 HTTP API 提供能力；Android 应用是纯原生 View 应用——没有 WebView，没有模糊，也没有毛玻璃。Windows 版是原生 Win32 GUI：MSYS2 原生运行，其他 Linux 发行版通过 WSL 导入。

- **包名：** `io.clawroot.app`
- **引擎二进制：** `clawroot`
- **Android 数据：** 应用私有目录 `files/home/.clawroot`
- **Termux 数据：** `~/.clawroot`（可用 `CLAWROOT_HOME` 覆盖）
- **Windows 数据：** `%USERPROFILE%\.clawroot`（可用 `CLAWROOT_HOME` 覆盖）
- **许可证：** MIT，第三方组件声明见 `THIRD_PARTY_NOTICES.md`

## 设计目标

1. **可靠的容器。** 每次安装都会生成清单，每次启动都可以校验和修复 rootfs。
2. **看得见的共享盘。** 首次启动会在共享存储创建一个系统文件管理器可直接浏览的目录。
3. **让引擎活下去。** 前台服务运行引擎，设置页提供忽略电池优化的快捷入口。
4. **干净、清晰的界面。** 深浅色主题共用一套暖色系：渐变、描边、层次、动效，不使用背景模糊。

## 致谢

应用内置的 `proot`、`loader`、`loader32`、`xz` 以及共享库来自 Termux 生态，详见 [THIRD_PARTY_NOTICES.md](https://github.com/clawclaw-neko/ClawRoot/blob/main/THIRD_PARTY_NOTICES.md)。
