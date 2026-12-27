# 快速开始

## 在 Termux 中

```bash
pkg install proot xz
git clone https://github.com/Cyre-Castorice114/ClawRoot.git
cd ClawRoot
./install.sh
clawroot doctor
```

`install.sh` 会把引擎安装到 `$PREFIX/bin/clawroot`。也可以自行构建：

```bash
pkg install golang proot xz
./build.sh
./build/clawroot version
```

## 第一个容器

```bash
clawroot distros
clawroot install alpine
clawroot login alpine
```

登录后的提示符是 `root@localhost`。Debian、Arch 等发行版的安装方式相同。
镜像源会根据语言和网络区域自动排列，也可以手动指定：

```bash
clawroot config set region cn
clawroot config set providers tuna,nju
clawroot install debian --mirror tuna
```

## Android 应用

在 arm64 设备上安装发布页的 APK，打开 ClawRoot 等待引擎状态变成绿色。
首次启动会释放内置运行时并创建共享盘。详见 [安卓应用](/zh-CN/guide/app)。

## 数据目录

```text
~/.clawroot
├── containers/<name>/      rootfs、meta.json、manifest.json
├── cache/                  下载的镜像
├── locks/                  安装与操作锁
├── sessions/               活动会话记录
├── mounts/                 旧版导出元数据
├── logs/                   日志
└── config.json             配置文件
```

可用 `CLAWROOT_HOME` 覆盖数据目录。
