<script setup lang="ts">
import DefaultTheme from 'vitepress/theme'
import { useData } from 'vitepress'
import { computed } from 'vue'

const { Layout } = DefaultTheme
const { page, frontmatter } = useData()
const repo = 'https://github.com/Cyre-Castorice114/ClawRoot'
const minutes = computed(() => (page.value as any).readingTime || 0)
</script>

<template>
  <Layout>
    <template #nav-bar-content-before>
      <a class="cr-brand" :href="repo" target="_blank" rel="noreferrer">
        <img src="/logo.svg" alt="" width="24" height="24" />
        <span>ClawRoot <em>/ docs</em></span>
      </a>
    </template>

    <template #nav-bar-content-after>
      <a class="cr-gh" :href="repo" target="_blank" rel="noreferrer">GitHub ↗</a>
    </template>

    <template #doc-footer-before>
      <div v-if="minutes" class="cr-reading">约 {{ minutes }} 分钟读完 · {{ frontmatter.title || page.title }}</div>
    </template>
  </Layout>
</template>
