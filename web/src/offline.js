// Recordings kept for use offline, in a cache of their own that no update clears.
const KEPT = 'kept', open = () => caches.open(KEPT)
export const kept = new Set()
export const can = 'caches' in self && 'serviceWorker' in navigator
export async function look() { if (can) for (const r of await (await open()).keys()) { const m = /^\/audio\/(\w+)\.ogg$/.exec(new URL(r.url).pathname); if (m) kept.add(m[1]) } }

/** Fetches [ids] a few at a time. A recording counts only once its text is here too. */
export async function keep(ids, own, progress) {
  const c = await open(), left = ids.filter(i => !kept.has(i)), all = left.length; let done = 0
  navigator.storage?.persist?.().catch(() => {})
  const get = async url => { const r = await fetch(url); if (!r.ok) throw new Error(r.status); return r }
  await Promise.all([1, 2, 3, 4].map(async () => { for (let id; (id = left.shift());) {
    try { if (!own(id)) await c.put(`/t/${id}.txt`, await get(`/t/${id}.txt`)); await c.put(`/audio/${id}.ogg`, await get(`/audio/${id}.ogg`)) } catch (e) { left.length = 0; throw e }
    kept.add(id); progress(++done / all)
  } }))
}
export async function drop(ids) { const c = await open(); for (const id of ids) { kept.delete(id); await c.delete(`/audio/${id}.ogg`); await c.delete(`/t/${id}.txt`) } }
/** Waits a little for the service worker to take charge of the page, so that what's fetched from here on is kept. */
export const controlled = () => navigator.serviceWorker.controller || Promise.race([new Promise(ok => navigator.serviceWorker.addEventListener('controllerchange', ok, { once: true })), new Promise(ok => setTimeout(ok, 3000))])
