// Vite substitutes a build-specific key and the exact list of public shell assets.
const key = 'session-xi-shell-__VERSION__'
const files = ['__FILES__']
self.addEventListener('install', (event) => {
  event.waitUntil(caches.open(key).then((cache) => cache.addAll(files)))
})
self.addEventListener('activate', (event) => {
  event.waitUntil(
    (async () => {
      for (const old of await caches.keys())
        if (old.startsWith('session-xi-shell-') && old !== key) await caches.delete(old)
      await self.clients.claim()
    })(),
  )
})
self.addEventListener('fetch', (event) => {
  const url = new URL(event.request.url)
  if (url.origin !== self.location.origin || event.request.method !== 'GET') return
  const path = url.pathname === '/' ? '/index.html' : url.pathname
  if (!files.includes(path)) return
  event.respondWith(
    caches.open(key).then(async (cache) => (await cache.match(path)) || fetch(event.request)),
  )
})
