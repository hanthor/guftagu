// The learner's own photos of days they shared with a guide. They stay in this browser: this file makes no request, and nothing here can.
// What is kept is a smaller copy drawn afresh, so it carries nothing of where and with what the photo was taken.
const DB = 'guftagu-photos', STORE = 'photos', SIDE = 1280
const db = (mode, act) => new Promise((ok, no) => {
  const open = indexedDB.open(DB, 1)
  open.onupgradeneeded = () => open.result.createObjectStore(STORE, { keyPath: 'name' })
  open.onerror = () => no(open.error)
  open.onsuccess = () => { const d = open.result, t = d.transaction(STORE, mode), r = act(t.objectStore(STORE)); t.oncomplete = () => { d.close(); ok(r?.result) }; t.onerror = t.onabort = () => { d.close(); no(t.error) } }
})
const shown = new Map()
const show = (name, blob) => shown.set(name, URL.createObjectURL(blob))

/** Keeps a copy of each of [files], in the order they were taken, and calls each by what [name] makes of an id. Gives the names, and whether any couldn't be read or kept. */
export async function keep(files, name) {
  const names = []; let failed = false
  for (const f of [...files].sort((a, b) => a.lastModified - b.lastModified)) try {
    const n = name([...crypto.getRandomValues(new Uint8Array(12))].map(b => b.toString(16).padStart(2, '0')).join('')), blob = await smaller(f)
    await db('readwrite', s => s.put({ name: n, blob })); show(n, blob); names.push(n)
  } catch { failed = true }
  return [names, failed]
}
async function smaller(file) {
  const url = URL.createObjectURL(file), img = new Image()
  try {
    img.src = url; await img.decode(); const by = Math.min(1, SIDE / Math.max(img.naturalWidth, img.naturalHeight)), c = document.createElement('canvas')
    c.width = Math.max(1, Math.round(img.naturalWidth * by)); c.height = Math.max(1, Math.round(img.naturalHeight * by)); c.getContext('2d').drawImage(img, 0, 0, c.width, c.height)
    return await new Promise((ok, no) => c.toBlob(b => b ? ok(b) : no(new Error('no picture')), 'image/jpeg', .85))
  } finally { URL.revokeObjectURL(url) }
}
/** Has [names] ready for [address]. One that isn't in this browser is left out. */
export async function ready(names) {
  const need = names.filter(n => n.startsWith('mine/') && !shown.has(n)); if (!need.length) return
  await Promise.all(need.map(async n => { const r = await db('readonly', s => s.get(n)).catch(() => null); if (r && !shown.has(n)) show(n, r.blob) }))
}
export const address = name => shown.get(name) ?? ''
export async function drop(names) {
  for (const n of names) { if (shown.has(n)) { URL.revokeObjectURL(shown.get(n)); shown.delete(n) } }
  if (names.length) await db('readwrite', s => { names.forEach(n => s.delete(n)) }).catch(() => {})
}
