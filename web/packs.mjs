// Fetches the published packs of recordings for build.mjs, 349 MB in all, and checks each against ../library/catalog.json.
//   node packs.mjs <folder> [ids of packs; all of them if none are named]
// GitHub publishes new packs at the same moment as Cloudflare starts to build, so it waits up to ten minutes for one that isn't there yet.
import { createHash } from 'node:crypto'
import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'

const [to, ...only] = process.argv.slice(2); if (!to) { console.error('Which folder?'); process.exit(1) }
mkdirSync(to, { recursive: true })
const { packs } = JSON.parse(readFileSync(join(import.meta.dirname, '../library/catalog.json'))), right = (b, p) => createHash('sha256').update(b).digest('hex') === p.sha256
const until = Date.now() + (process.env.WAIT ?? 600) * 1000
for (const p of packs) if (!only.length || only.includes(p.id)) {
  const file = join(to, new URL(p.url).pathname.split('/').pop()); if (existsSync(file) && right(readFileSync(file), p)) continue
  let b, why; const get = async () => { try { const r = await fetch(p.url); b = r.ok && Buffer.from(await r.arrayBuffer()); why = r.ok ? "isn't the published pack" : r.status } catch (e) { b = null; why = e.message } return b && right(b, p) }
  while (!await get()) { if (Date.now() > until) { console.error(`${p.id}: ${why}`); process.exit(1) } console.log(`${p.id}: ${why}. Trying again`); await new Promise(r => setTimeout(r, 15_000)) }
  writeFileSync(file, b); console.log(p.id)
}
