// Keeps the pages themselves for use offline. FILES and VERSION are filled in by build.mjs.
const SHELL = 'shell-' + VERSION
self.addEventListener('install', e => e.waitUntil((async () => {
  const c = await caches.open(SHELL), before = (await caches.keys()).filter(k => k.startsWith('shell-') && k !== SHELL)
  await c.addAll(['/', ...FILES.first].map(u => new Request(u, { cache: u === '/' ? 'reload' : 'default' })))
  // Someone who has searched before, or kept recordings, gets the new text of them all too, and the dictionary.
  for (const k of before) for (const r of await (await caches.open(k)).keys()) for (const f of ['all', 'dict']) if (r.url.includes(`/a/${f}-`)) await c.add(FILES[f]).catch(() => {})
})()))
self.addEventListener('activate', e => e.waitUntil((async () => {
  for (const k of await caches.keys()) if (k.startsWith('shell-') && k !== SHELL) await caches.delete(k)
  await self.clients.claim()
  // A kept recording's text may have been corrected, and one that was taken out goes here as well.
  const c = await caches.open('kept')
  for (const r of await c.keys()) if (new URL(r.url).pathname.startsWith('/t/')) {
    const n = await fetch(r, { cache: 'reload' }).catch(() => null)
    if (n?.ok) await c.put(r, n); else if (n?.status === 404) { await c.delete(r); await c.delete(r.url.replace('/t/', '/audio/').replace('.txt', '.ogg')) }
  }
})()))
self.addEventListener('message', e => { if (e.data === 'go') self.skipWaiting() })
self.addEventListener('fetch', e => {
  const u = new URL(e.request.url)
  if (e.request.method !== 'GET' || u.origin !== location.origin) return
  // Pairing may reach addresses that no other page may, which its own headers say, so it can't be the kept page.
  if (e.request.mode === 'navigate' && u.pathname === '/pair') return e.respondWith(fetch(e.request).catch(() => caches.match('/', { cacheName: SHELL })))
  if (e.request.mode === 'navigate' && !u.pathname.includes('.')) return e.respondWith(caches.match('/', { cacheName: SHELL }).then(r => r || fetch(e.request)))
  if (u.pathname.startsWith('/a/')) return e.respondWith((async () => {
    const c = await caches.open(SHELL), had = await c.match(e.request); if (had) return had
    const r = await fetch(e.request); if (r.ok) await c.put(e.request, r.clone()).catch(() => {}); return r
  })())
  if (/^\/(audio|t)\//.test(u.pathname)) e.respondWith(caches.match(e.request, { cacheName: 'kept' }).then(r => r || fetch(e.request)))
})
