---
layout: home

hero:
  name: ClawRoot
  text: Linux をポケットに
  tagline: root なしで Android 上に本物の Linux ディストリビューションを。ネイティブ端末、ファイルマネージャーから見える共有ドライブ、そしてぼかしを使わない新しい UI。
  image:
    src: /icon.png
    alt: ClawRoot
  actions:
    - theme: brand
      text: はじめる
      link: /ja/guide/getting-started
    - theme: alt
      text: Android アプリを入手
      link: /ja/guide/app
    - theme: alt
      text: Windows 版
      link: /ja/guide/windows

features:
  - title: 18 ディストリビューション
    details: Alpine、Debian、Ubuntu、Arch、Kali、Fedora、openSUSE、NixOS などを専用 rootfs に導入できます。
  - title: 共有ドライブ
    details: ClawRoot を開くと Android のファイルマネージャーに見えるフォルダーが作られ、各コンテナーが自動でミラーされます。
  - title: 中国向けミラー優先
    details: TUNA、NJU、BFSU、ISCAS、Huawei、Tencent などを実測して並べ替えます。
  - title: ネイティブ端末
    details: WebSocket PTY を使う本格的な端末エミュレーター。ソフトキーと root@localhost のプロンプト付き。
  - title: 整合性チェック
    details: マニフェスト検証、高速な修復、キャッシュからの補完でコンテナーを守ります。
  - title: 新しい外観
    details: レイヤー状の実色カード、暖かいオレンジと青緑、ライト／ダークテーマ、新しいアイコン。ぼかしもガラスもありません。
---

## なぜ ClawRoot？

ClawRoot は TClaw PRoot を一から書き直したコンテナー管理ツールです。Go のエンジンが導入・ミラー・整合性・PTY セッションを担当し、Android アプリが独自のデザインシステムでネイティブに描画します。

<div class="cr-card">
<strong>root 不要。</strong> PRoot はすべてのディストリビューションを通常の Android アプリプロセスとして動かします。<code>root@localhost</code> はログインシェルのように振る舞い、<code>apt</code>、<code>apk</code>、<code>pacman</code> もそのまま利用できます。
</div>

<div class="cr-card">
<strong>アプリを開けばドライブができる。</strong> ClawRoot は初回起動時に <code>Download/ClawRoot</code> を用意し、コンテナーをミラーします。root なしでも任意のファイルマネージャーから Linux のファイルを開けます。
</div>

::: tip 新しいバージョンについて
古い TClaw をアンインストールしてから ClawRoot を導入してください。パッケージ名は <code>io.clawroot.app</code>、データは <code>~/.clawroot</code> に移ります。
:::
