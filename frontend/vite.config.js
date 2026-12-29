import process from 'node:process'
import { fileURLToPath, URL } from 'node:url'
import { readFileSync } from 'node:fs'
import { createHash } from 'node:crypto'
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import vueDevTools from 'vite-plugin-vue-devtools'

const proxy = { '/api': process.env.XI_TEST_API || 'http://127.0.0.1:7070' }
export default defineConfig({
  plugins: [
    vue(),
    vueDevTools(),
    {
      name: 'offline-shell',
      apply: 'build',
      enforce: 'post',
      generateBundle(_, bundle) {
        const worker = readFileSync(new URL('./src/offline-worker.js', import.meta.url), 'utf8')
        const files = Object.keys(bundle)
          .filter((f) => f === 'index.html' || f.startsWith('assets/'))
          .map((f) => '/' + f)
        const version = createHash('sha256')
          .update(JSON.stringify(files) + worker + bundle['index.html'].source)
          .digest('hex')
          .slice(0, 16)
        this.emitFile({
          type: 'asset',
          fileName: 'sw.js',
          source: worker
            .replace('__VERSION__', version)
            .replace(/\[\s*['"]__FILES__['"]\s*\]/, JSON.stringify(files)),
        })
      },
    },
  ],
  resolve: { alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) } },
  server: { proxy },
  preview: {
    proxy,
    headers: {
      'X-Content-Type-Options': 'nosniff',
      'Referrer-Policy': 'no-referrer',
      'X-Frame-Options': 'DENY',
      'Content-Security-Policy':
        "default-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data: blob:; object-src 'none'; base-uri 'none'; frame-ancestors 'none'; form-action 'self'",
    },
  },
})
