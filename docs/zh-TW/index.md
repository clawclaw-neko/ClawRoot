---
layout: home

hero:
  name: ClawRoot
  text: 把 Linux 裝進口袋
  tagline: 在 Android 上無 root 執行完整的 Linux 發行版。原生終端、在檔案管理器中可見的共享盤，以及一套沒有模糊糊玻璃的全新介面。
  image:
    src: /icon.png
    alt: ClawRoot
  actions:
    - theme: brand
      text: 快速開始
      link: /zh-TW/guide/getting-started
    - theme: alt
      text: 下載安卓應用
      link: /zh-TW/guide/app
    - theme: alt
      text: Windows 版
      link: /zh-TW/guide/windows

features:
  - title: 18 個發行版
    details: Alpine、Debian、Ubuntu、Arch、Kali、Fedora、openSUSE、NixOS 等，全部裝在應用私有 rootfs 中。
  - title: 共享盤
    details: 開啟 ClawRoot 會自動建立系統檔案管理器可見的目錄，並自動把每個容器映象進去。
  - title: 國內映象優先
    details: 自動探測清華、南大、北外、中科院、華為雲、騰訊雲等映象源並按速度排序。
  - title: 原生終端
    details: 真正的手寫終端模擬器，WebSocket PTY、快捷鍵欄，預設顯示 root@localhost 提示符。
  - title: 完整性工具
    details: 檔案清單校驗、快速修復、從快取補全，容器損壞後仍然可用。
  - title: 全新觀感
    details: 分層實色卡片、暖橙與青綠點綴、完整深淺色主題和全新應用圖示——沒有模糊也沒有毛玻璃。
---

## 為什麼是 ClawRoot？

ClawRoot 是對 TClaw PRoot 的完整重寫。Go 引擎負責安裝、映象、完整性校驗與 PTY 會話；Android 應用提供原生手繪介面和獨立設計系統。

<div class="cr-card">
<strong>無需 root。</strong> PRoot 讓每個發行版以普通 Android 應用程序執行。<code>root@localhost</code> 提示符是一套完整的登入 Shell 體驗，<code>apt</code>、<code>apk</code>、<code>pacman</code> 都能正常使用。
</div>

<div class="cr-card">
<strong>開啟應用，就有一個盤。</strong> ClawRoot 首次啟動會在 <code>Download/ClawRoot</code> 準備共享盤並把容器映象進去，任何檔案管理器都能直接瀏覽容器內的檔案。
</div>

::: tip 新版本須知
請先解除安裝舊的 TClaw 再安裝 ClawRoot；新包名是 <code>io.clawroot.app</code>，資料目錄使用 <code>~/.clawroot</code>。
:::
