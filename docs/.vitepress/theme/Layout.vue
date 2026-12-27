<script setup lang="ts">
import DefaultTheme from 'vitepress/theme'
import { useData } from 'vitepress'
import { computed } from 'vue'

const { Layout } = DefaultTheme
const { page, frontmatter, lang } = useData()
const minutes = computed(() => (page.value as any).readingTime || 0)
const readText = computed(() => {
  const m = minutes.value
  if (!m) return ''
  switch (lang.value) {
    case 'zh-CN':
      return `约 ${m} 分钟读完`
    case 'zh-TW':
      return `約 ${m} 分鐘讀完`
    case 'ja':
      return `約 ${m} 分で読了`
    default:
      return `${m} min read`
  }
})
</script>

<template>
  <Layout>
    <template #doc-footer-before>
      <div v-if="minutes" class="cr-reading">{{ readText }} · {{ frontmatter.title || page.title }}</div>
    </template>
  </Layout>
</template>
