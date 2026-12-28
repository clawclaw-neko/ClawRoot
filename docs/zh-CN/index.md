---
layout: home

hero:
  name: ClawRoot
  text: 把 Linux 装进口袋
  tagline: 在 Android 上无 root 运行完整的 Linux 发行版。原生终端、在文件管理器中可见的共享盘，以及一套没有模糊糊玻璃的全新界面。
  image:
    src: /icon.png
    alt: ClawRoot
  actions:
    - theme: brand
      text: 快速开始
      link: /zh-CN/guide/getting-started
    - theme: alt
      text: 下载安卓应用
      link: /zh-CN/guide/app
    - theme: alt
      text: Windows 版
      link: /zh-CN/guide/windows

features:
  - title: 18 个发行版
    details: Alpine、Debian、Ubuntu、Arch、Kali、Fedora、openSUSE、NixOS 等，全部装在应用私有 rootfs 中。
  - title: 共享盘
    details: 打开 ClawRoot 会自动创建系统文件管理器可见的目录，并自动把每个容器镜像进去。
  - title: 国内镜像优先
    details: 自动探测清华、南大、北外、中科院、华为云、腾讯云等镜像源并按速度排序。
  - title: 原生终端
    details: 真正的手写终端模拟器，WebSocket PTY、快捷键栏，默认显示 root@localhost 提示符。
  - title: 完整性工具
    details: 文件清单校验、快速修复、从缓存补全，容器损坏后仍然可用。
  - title: 全新观感
    details: 分层实色卡片、暖橙与青绿点缀、完整深浅色主题和全新应用图标——没有模糊也没有毛玻璃。
---

## 为什么是 ClawRoot？

ClawRoot 是对 TClaw PRoot 的完整重写。Go 引擎负责安装、镜像、完整性校验与 PTY 会话；Android 应用提供原生手绘界面和独立设计系统。

<div class="cr-card">
<strong>无需 root。</strong> PRoot 让每个发行版以普通 Android 应用进程运行。<code>root@localhost</code> 提示符是一套完整的登录 Shell 体验，<code>apt</code>、<code>apk</code>、<code>pacman</code> 都能正常使用。
</div>

<div class="cr-card">
<strong>打开应用，就有一个盘。</strong> ClawRoot 首次启动会在 <code>Download/ClawRoot</code> 准备共享盘并把容器镜像进去，任何文件管理器都能直接浏览容器内的文件。
</div>

::: tip 新版本须知
请先卸载旧的 TClaw 再安装 ClawRoot；新包名是 <code>io.clawroot.app</code>，数据目录使用 <code>~/.clawroot</code>。
:::
