import { defineConfig } from 'vitepress'
import { readingTimeFor } from './plugins/readingTime'

// GitHub Pages serves project sites under /<repo>/. DOCS_BASE overrides the base.
const repoSlug = process.env.GITHUB_REPOSITORY || 'Cyrene-Castorice114/ClawRoot'
const repoName = repoSlug.split('/')[1] || 'ClawRoot'
const siteBase = process.env.DOCS_BASE || (process.env.GITHUB_ACTIONS ? `/${repoName}/` : '/')
const siteUrl = process.env.DOCS_SITE || `https://${repoSlug.split('/')[0].toLowerCase()}.github.io/${repoName}/`

const GUIDE = '/guide/'
const REF = '/reference/'
const DEV = '/development/'

const pages = [
  { key: 'getting-started', link: 'getting-started' },
  { key: 'mirrors', link: 'mirrors' },
  { key: 'containers', link: 'containers' },
  { key: 'integrity', link: 'integrity' },
  { key: 'app', link: 'app' },
]

const labels = {
  en: {
    label: 'English', lang: 'en', guide: 'Guide', intro: 'Introduction',
    install: 'Installation', about: 'About', reference: 'Reference',
    development: 'Development',
    pages: ['Getting started', 'Mirrors', 'Containers', 'Integrity', 'Android app'],
    cli: 'CLI reference', config: 'Configuration', build: 'Build from source',
    outline: 'On this page', prev: 'Previous page', next: 'Next page',
    notFound: 'Page not found', returnToHome: 'Return to home',
    edit: 'Edit this page on GitHub',
  },
  'zh-CN': {
    label: '简体中文', lang: 'zh-CN', guide: '指南', intro: '介绍',
    install: '开始使用', about: '关于', reference: '参考', development: '开发',
    pages: ['快速开始', '镜像源', '容器管理', '完整性', '安卓应用'],
    cli: '命令行参考', config: '配置项', build: '从源码构建',
    outline: '本页目录', prev: '上一页', next: '下一页',
    notFound: '页面不存在', returnToHome: '返回首页',
    edit: '在 GitHub 上编辑此页',
  },
  'zh-TW': {
    label: '繁體中文', lang: 'zh-TW', guide: '指南', intro: '介紹',
    install: '開始使用', about: '關於', reference: '參考', development: '開發',
    pages: ['快速開始', '鏡像來源', '容器管理', '完整性', '安卓應用'],
    cli: '命令列參考', config: '設定項目', build: '從原始碼建置',
    outline: '本頁目錄', prev: '上一頁', next: '下一頁',
    notFound: '找不到頁面', returnToHome: '回到首頁',
    edit: '在 GitHub 上編輯此頁',
  },
  ja: {
    label: '日本語', lang: 'ja', guide: 'ガイド', intro: '紹介',
    install: 'はじめに', about: '概要', reference: 'リファレンス', development: '開発',
    pages: ['はじめに', 'ミラー', 'コンテナ', '整合性', 'Android アプリ'],
    cli: 'CLI リファレンス', config: '設定', build: 'ソースからビルド',
    outline: 'このページ', prev: '前のページ', next: '次のページ',
    notFound: 'ページが見つかりません', returnToHome: 'ホームに戻る',
    edit: 'GitHub でこのページを編集',
  },
}

const base = (prefix) => (prefix ? '/' + prefix : '')

const themeFor = (key) => {
  const l = labels[key]
  const b = base(key === 'en' ? '' : key)
  return {
    label: l.label,
    lang: l.lang,
    title: 'ClawRoot',
    description: 'Linux containers on Android and Termux, with a shared drive and a native terminal',
    themeConfig: {
      nav: [
        { text: l.intro, link: b + '/' },
        { text: l.install, link: b + GUIDE + 'getting-started' },
        { text: l.about, link: b + '/about' },
      ],
      sidebar: [
        {
          text: l.intro,
          items: [
            { text: l.intro, link: b + '/' },
            { text: l.pages[0], link: b + GUIDE + 'getting-started' },
          ],
        },
        {
          text: l.guide,
          items: [
            ...pages.map((p, i) => ({ text: l.pages[i], link: b + GUIDE + p.link })),
            { text: l.cli, link: b + REF + 'cli' },
            { text: l.config, link: b + REF + 'config' },
          ],
        },
        {
          text: l.development,
          items: [
            { text: l.about, link: b + '/about' },
            { text: l.build, link: b + DEV + 'build' },
          ],
        },
      ],
      outline: { level: [2, 3], label: l.outline },
      editLink: {
        pattern: 'https://github.com/Cyre-Castorice114/ClawRoot/edit/main/docs/:path',
        text: l.edit,
      },
      docFooter: { prev: l.prev, next: l.next },
      notFound: {
        title: l.notFound, quote: '',
        linkLabel: l.returnToHome, linkText: l.returnToHome,
      },
      langMenuLabel: l.label,
      returnToTopLabel: l.label,
    },
  }
}

export default defineConfig({
  title: 'ClawRoot',
  sitemap: { hostname: siteUrl },
  description: 'ClawRoot — Linux containers on Android and Termux, with an auto-created shared drive',
  base: siteBase,
  cleanUrls: false,
  lastUpdated: false,
  head: [
    ['link', { rel: 'icon', type: 'image/svg+xml', href: `${siteBase}logo.svg` }],
    ['meta', { name: 'theme-color', content: '#0A0D14' }],
    ['meta', { name: 'viewport', content: 'width=device-width,initial-scale=1' }],
    ['meta', { name: 'author', content: 'ClawRoot' }],
    ['meta', { property: 'og:type', content: 'website' }],
    ['meta', { property: 'og:site_name', content: 'ClawRoot' }],
    ['meta', { property: 'og:title', content: 'ClawRoot documentation' }],
    ['meta', { property: 'og:image', content: `${siteUrl}icon.png` }],
  ],
  locales: {
    root: themeFor('en'),
    'zh-CN': themeFor('zh-CN'),
    'zh-TW': themeFor('zh-TW'),
    ja: themeFor('ja'),
  },
  transformPageData(pageData) {
    const rel = pageData.relativePath.replace(/\.md$/, '')
    const slug = rel.endsWith('index') ? rel.slice(0, -'index'.length) : rel + '.html'
    const href = siteUrl + slug.replace(/^\/+/, '')
    pageData.frontmatter.head = (pageData.frontmatter.head || []).concat([
      ['link', { rel: 'canonical', href }],
    ])
    // Local plugin: estimated reading time, rendered by the custom Layout.
    ;(pageData as any).readingTime = readingTimeFor(pageData)
    pageData.frontmatter.lastUpdated = false
  },
  themeConfig: {
    logo: '/logo.svg',
    socialLinks: [{ icon: 'github', link: 'https://github.com/Cyre-Castorice114/ClawRoot' }],
    search: { provider: 'local' },
    footer: { message: 'MIT licensed · ClawRoot', copyright: 'ClawRoot contributors' },
  },
})
