import fs from 'node:fs'

/**
 * Local VitePress helper: estimates reading time for a page.
 * Used by the custom theme to show a small reading-time chip.
 */
export function readingTimeFor(pageData: any): number {
  try {
    const file = pageData.filePath
    if (!file || !fs.existsSync(file)) return 0
    const text = fs.readFileSync(file, 'utf8')
    const words = text.replace(/```[\s\S]*?```/g, '').split(/\s+/).filter(Boolean).length
    return Math.max(1, Math.ceil(words / 220))
  } catch {
    return 0
  }
}
