// Fetches the published packs of recordings for build.mjs, 303 MB in all, and checks each against ../library/catalog.json.
//   node packs.mjs <folder> [ids of packs; all of them if none are named]
import { createHash } from 'node:crypto'
import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'

const [to, ...only] = process.argv.slice(2); if (!to) { console.error('Which folder?'); process.exit(1) }
mkdirSync(to, { recursive: true })
const { packs } = JSON.parse(readFileSync(join(import.meta.dirname, '../library/catalog.json'))), right = (b, p) => createHash('sha256').update(b).digest('hex') === p.sha256
for (const p of packs) if (!only.length || only.includes(p.id)) {
  const file = join(to, new URL(p.url).pathname.split('/').pop()); if (existsSync(file) && right(readFileSync(file), p)) continue
  const r = await fetch(p.url), b = r.ok && Buffer.from(await r.arrayBuffer()); if (!b || !right(b, p)) { console.error(`${p.id}: ${r.ok ? "isn't the published pack" : r.status}`); process.exit(1) }
  writeFileSync(file, b); console.log(p.id)
}
