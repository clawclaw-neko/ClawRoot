import { defineConfig } from 'vitepress'
import { readingTimeFor } from './plugins/readingTime'

// GitHub Pages serves project sites under /<repo>/. DOCS_BASE overrides the base.
const repoSlug = process.env.GITHUB_REPOSITORY || 'clawclaw-neko/ClawRoot'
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
  { key: 'windows', link: 'windows' },
  { key: 'docker', link: 'docker' },
]

const labels = {
  en: {
    label: 'English', lang: 'en', guide: 'Guide', intro: 'Introduction',
    install: 'Installation', about: 'About', reference: 'Reference',
    development: 'Development',
    pages: ['Getting started', 'Mirrors', 'Containers', 'Integrity', 'Android app', 'Windows', 'Docker'],
    cli: 'CLI reference', config: 'Configuration', build: 'Build from source',
    outline: 'On this page', prev: 'Previous page', next: 'Next page',
    notFound: 'Page not found', returnToHome: 'Return to home',
    edit: 'Edit this page on GitHub',
    search: 'Search', searchNoResults: 'No results for', searchReset: 'Reset search',
    searchDetails: 'Display detailed list', searchBack: 'Close search',
    searchSelect: 'to select', searchNavigate: 'to navigate', searchClose: 'to close',
    menu: 'Menu', appearance: 'Appearance',
    switchLight: 'Switch to light theme', switchDark: 'Switch to dark theme',
    returnTop: 'Return to top', changeLang: 'Change language', skip: 'Skip to content',
    footerMessage: 'MIT licensed · ClawRoot documentation', footerCopyright: 'ClawRoot contributors',
  },
  'zh-CN': {
    label: '简体中文', lang: 'zh-CN', guide: '指南', intro: '介绍',
    install: '开始使用', about: '关于', reference: '参考', development: '开发',
    pages: ['快速开始', '镜像源', '容器管理', '完整性', '安卓应用', 'Windows', 'Docker'],
    cli: '命令行参考', config: '配置项', build: '从源码构建',
    outline: '本页目录', prev: '上一页', next: '下一页',
    notFound: '页面不存在', returnToHome: '返回首页',
    edit: '在 GitHub 上编辑此页',
    search: '搜索', searchNoResults: '没有找到结果：', searchReset: '清除搜索条件',
    searchDetails: '显示详细列表', searchBack: '关闭搜索',
    searchSelect: '选择', searchNavigate: '切换', searchClose: '关闭',
    menu: '菜单', appearance: '外观',
    switchLight: '切换到浅色模式', switchDark: '切换到深色模式',
    returnTop: '返回顶部', changeLang: '切换语言', skip: '跳到主要内容',
    footerMessage: 'MIT 许可 · ClawRoot 文档', footerCopyright: 'ClawRoot 贡献者',
  },
  'zh-TW': {
    label: '繁體中文', lang: 'zh-TW', guide: '指南', intro: '介紹',
    install: '開始使用', about: '關於', reference: '參考', development: '開發',
    pages: ['快速開始', '鏡像來源', '容器管理', '完整性', '安卓應用', 'Windows', 'Docker'],
    cli: '命令列參考', config: '設定項目', build: '從原始碼建置',
    outline: '本頁目錄', prev: '上一頁', next: '下一頁',
    notFound: '找不到頁面', returnToHome: '回到首頁',
    edit: '在 GitHub 上編輯此頁',
    search: '搜尋', searchNoResults: '找不到結果：', searchReset: '清除搜尋條件',
    searchDetails: '顯示詳細清單', searchBack: '關閉搜尋',
    searchSelect: '選擇', searchNavigate: '切換', searchClose: '關閉',
    menu: '選單', appearance: '外觀',
    switchLight: '切換到淺色模式', switchDark: '切換到深色模式',
    returnTop: '回到頂端', changeLang: '切換語言', skip: '跳至主要內容',
    footerMessage: 'MIT 授權 · ClawRoot 文件', footerCopyright: 'ClawRoot 貢獻者',
  },
  ja: {
    label: '日本語', lang: 'ja', guide: 'ガイド', intro: '紹介',
    install: 'はじめに', about: '概要', reference: 'リファレンス', development: '開発',
    pages: ['はじめに', 'ミラー', 'コンテナ', '整合性', 'Android アプリ', 'Windows', 'Docker'],
    cli: 'CLI リファレンス', config: '設定', build: 'ソースからビルド',
    outline: 'このページ', prev: '前のページ', next: '次のページ',
    notFound: 'ページが見つかりません', returnToHome: 'ホームに戻る',
    edit: 'GitHub でこのページを編集',
    search: '検索', searchNoResults: '該当する結果：', searchReset: '検索をリセット',
    searchDetails: '詳細リストを表示', searchBack: '検索を閉じる',
    searchSelect: '選択', searchNavigate: '移動', searchClose: '閉じる',
    menu: 'メニュー', appearance: '外観',
    switchLight: 'ライトテーマに切り替え', switchDark: 'ダークテーマに切り替え',
    returnTop: 'トップへ戻る', changeLang: '言語を変更', skip: 'コンテンツへスキップ',
    footerMessage: 'MIT ライセンス · ClawRoot ドキュメント', footerCopyright: 'ClawRoot コントリビューター',
  },
}

const searchLocale = (l) => ({
  translations: {
    button: { buttonText: l.search, buttonAriaLabel: l.search },
    modal: {
      noResultsText: l.searchNoResults,
      resetButtonTitle: l.searchReset,
      backButtonTitle: l.searchBack,
      displayDetails: l.searchDetails,
      footer: {
        selectText: l.searchSelect,
        navigateText: l.searchNavigate,
        closeText: l.searchClose,
      },
    },
  },
})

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
        pattern: 'https://github.com/clawclaw-neko/ClawRoot/edit/main/docs/:path',
        text: l.edit,
      },
      docFooter: { prev: l.prev, next: l.next },
      notFound: {
        title: l.notFound, quote: '',
        linkLabel: l.returnToHome, linkText: l.returnToHome,
      },
      footer: { message: l.footerMessage, copyright: l.footerCopyright },
      sidebarMenuLabel: l.menu,
      darkModeSwitchLabel: l.appearance,
      lightModeSwitchTitle: l.switchLight,
      darkModeSwitchTitle: l.switchDark,
      returnToTopLabel: l.returnTop,
      langMenuLabel: l.changeLang,
      skipToContentLabel: l.skip,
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
    ['link', { rel: 'apple-touch-icon', href: `${siteBase}icon.png` }],
    ['link', { rel: 'mask-icon', href: `${siteBase}logo.svg`, color: '#D9631A' }],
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
  markdown: {
    // Local markdown-it plugins: external links open in a new tab and only
    // absolute http(s) URLs are touched, so relative links stay inside the site.
    config(md) {
      // Inline code should not be machine-translated; browser translators tend
      // to move punctuation around untranslated inline code.
      const codeInline = md.renderer.rules.code_inline
      if (codeInline) {
        md.renderer.rules.code_inline = (tokens, idx, options, env, self) => {
          tokens[idx].attrSet('translate', 'no')
          tokens[idx].attrJoin('class', 'notranslate')
          return codeInline(tokens, idx, options, env, self)
        }
      }
      md.core.ruler.push('clawroot-external-links', (state) => {
        for (const token of state.tokens) {
          if (token.type !== 'inline' || !token.children) continue
          const children = token.children
          for (let i = 0; i < children.length; i++) {
            const open = children[i]
            if (open.type !== 'link_open') continue
            const href = open.attrGet('href') || ''
            if (/^https?:\/\//i.test(href)) {
              open.attrSet('target', '_blank')
              open.attrSet('rel', 'noopener noreferrer')
            }
          }
        }
      })
    },
  },
  themeConfig: {
    logo: '/logo.svg',
    socialLinks: [{ icon: 'github', link: 'https://github.com/clawclaw-neko/ClawRoot' }],
    search: {
      provider: 'local',
      options: {
        locales: {
          root: searchLocale(labels.en),
          'zh-CN': searchLocale(labels['zh-CN']),
          'zh-TW': searchLocale(labels['zh-TW']),
          ja: searchLocale(labels.ja),
        },
      },
    },
  },
})
