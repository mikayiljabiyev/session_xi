import { defineConfig } from '@playwright/test'
import process from 'node:process'
import { mkdtempSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
const baseURL = 'http://127.0.0.1:4188'
const api = 'http://127.0.0.1:7088'
export default defineConfig({
  testDir: './e2e',
  workers: 1,
  timeout: 45000,
  use: { baseURL, channel: process.env.XI_CHROME || undefined, actionTimeout: 6000 },
  projects: [
    { name: 'desktop', use: { viewport: { width: 1366, height: 860 } } },
    {
      name: 'phone',
      use: {
        viewport: { width: 375, height: 812 },
        hasTouch: true,
        isMobile: true,
        deviceScaleFactor: 2,
      },
    },
  ],
  webServer: [
    {
      command: 'java -cp "../backend/target/classes:../backend/target/dependency/*" WebServer',
      url: api + '/api/health',
      env: {
        PORT: '7088',
        XI_HOST: '127.0.0.1',
        XI_DB: join(mkdtempSync(join(tmpdir(), 'xi-e2e-')), 'test.sqlite'),
      },
    },
    {
      command: 'npm run preview -- --host 127.0.0.1 --port 4188 --strictPort --bypass-lock',
      url: baseURL,
      env: { XI_TEST_API: api },
    },
  ],
})
