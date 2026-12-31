// Serves public/ the way Cloudflare does: /all finds all.html, unknown addresses get 404.html, _headers apply (a later rule's header takes the place of an earlier one's, which needs a line with ! there), text is compressed, and there are no byte ranges.
//   node serve.mjs [port]
import { createServer } from 'node:http'
import { readFile } from 'node:fs/promises'
import { existsSync, readFileSync } from 'node:fs'
import { extname, join, normalize } from 'node:path'
import { brotliCompressSync, constants } from 'node:zlib'
const OUT = join(import.meta.dirname, 'public')
const TYPE = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript', '.css': 'text/css', '.json': 'application/json', '.txt': 'text/plain; charset=utf-8', '.svg': 'image/svg+xml', '.png': 'image/png', '.ogg': 'audio/ogg', '.woff2': 'font/woff2', '.webmanifest': 'application/manifest+json', '.wasm': 'application/wasm' }
const rules = []; for (const l of readFileSync(join(OUT, '_headers'), 'utf8').split('\n').filter(Boolean)) if (l[0] === '/') rules.push([l, []]); else if (l.trim()[0] !== '!') rules.at(-1)[1].push([l.slice(0, l.indexOf(':')).trim(), l.slice(l.indexOf(':') + 1).trim()])
const squeezed = new Map()
export function serve(port = 0) {
  const s = createServer(async (q, r) => {
    let p = normalize(decodeURIComponent(new URL(q.url, 'http://x').pathname)), code = 200
    let f = p === '/' ? '/index.html' : extname(p) ? p : p + '.html'
    if (f === '/_headers' || !existsSync(join(OUT, f))) { f = '/404.html'; code = 404 }
    let body = await readFile(join(OUT, f)); const h = { 'Content-Type': TYPE[extname(f)] || 'application/octet-stream', 'Cache-Control': 'public, max-age=0, must-revalidate' }
    for (const [at, set] of rules) if (at.endsWith('*') ? p.startsWith(at.slice(0, -1)) : p === at) for (const [k, v] of set) h[k] = v
    if (p !== '/sw.js' && /text|json|javascript|svg/.test(h['Content-Type']) && /\bbr\b/.test(q.headers['accept-encoding'] || '')) { if (!squeezed.has(f)) squeezed.set(f, brotliCompressSync(body, { params: { [constants.BROTLI_PARAM_QUALITY]: 4 } })); body = squeezed.get(f); h['Content-Encoding'] = 'br' }
    h['Content-Length'] = body.length; r.writeHead(code, h); r.end(body)
  })
  return new Promise(ok => s.listen(port, '127.0.0.1', () => ok(s)))
}
if (process.argv[1] === import.meta.filename) { const s = await serve(+process.argv[2] || 8790); console.log(`http://127.0.0.1:${s.address().port}`) }
