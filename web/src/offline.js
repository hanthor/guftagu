// Recordings kept for use offline, in a cache of their own that no update clears.
const KEPT = 'kept', open = () => caches.open(KEPT)
export const kept = new Set()
/** Whether the text of all recordings and the dictionary are here. */
export let words = false
export const can = 'caches' in self && 'serviceWorker' in navigator
export async function look() { if (can) for (const r of await (await open()).keys()) { const m = /^\/audio\/(\w+)\.ogg$/.exec(new URL(r.url).pathname); if (m) kept.add(m[1]) }
  words = can && (await Promise.all((await caches.keys()).map(async k => (await (await caches.open(k)).keys()).some(r => r.url.includes('/a/dict-'))))).some(x => x) }

/** Fetches [ids] a few at a time. A recording counts only once its text is here too. */
export async function keep(ids, own, progress, all) {
  await controlled()
  const c = await open(), left = ids.filter(i => !kept.has(i)), many = left.length; let done = 0
  navigator.storage?.persist?.().catch(() => {})
  const get = async url => { const r = await fetch(url); if (!r.ok) throw new Error(r.status); return r }
  await Promise.all([1, 2, 3, 4].map(async () => { for (let id; (id = left.shift());) {
    try { if (!own(id)) await c.put(`/t/${id}.txt`, await get(`/t/${id}.txt`)); await c.put(`/audio/${id}.ogg`, await get(`/audio/${id}.ogg`)) } catch (e) { left.length = 0; throw e }
    kept.add(id); progress(++done / many)
  } }))
  if (!words) { await Promise.all(all.map(get)); words = !!navigator.serviceWorker.controller }   // the service worker keeps it
}
export async function drop(ids) { const c = await open(); for (const id of ids) { kept.delete(id); await c.delete(`/audio/${id}.ogg`); await c.delete(`/t/${id}.txt`) } }
/** Waits a little for the service worker to take charge of the page, so that what's fetched from here on is kept. */
export const controlled = () => navigator.serviceWorker.controller || Promise.race([new Promise(ok => navigator.serviceWorker.addEventListener('controllerchange', ok, { once: true })), new Promise(ok => setTimeout(ok, 3000))])
