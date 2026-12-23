import { createMcpHandler } from '@modelcontextprotocol/server'
import { byId, rights } from './talk.js'
import { server } from './tools.js'
import PLAYER from './player.html?raw'

const SAFE = { 'X-Content-Type-Options': 'nosniff', 'Referrer-Policy': 'no-referrer' }
const PAGE = { ...SAFE, 'Content-Type': 'text/html; charset=utf-8', 'Content-Security-Policy': "default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; media-src 'self'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'" }
const plain = (status, text, headers = {}) => new Response(text + '\n', { status, headers: { ...SAFE, 'Content-Type': 'text/plain; charset=utf-8', ...headers } })
const OPEN = { 'Access-Control-Allow-Origin': '*', 'Access-Control-Allow-Methods': 'GET, HEAD, POST, OPTIONS', 'Access-Control-Allow-Headers': '*', 'Access-Control-Expose-Headers': '*' }   // public, no cookies, no accounts

const HOME = origin => `<!DOCTYPE html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Guftagu for AI assistants</title>
<style>:root{color-scheme:light dark}body{max-width:36rem;margin:3rem auto;padding:0 1rem;font:17px/1.55 system-ui,sans-serif}code{word-break:break-all}</style>
<h1>Practise Hindustani with your AI assistant</h1>
<p>Add this address to your assistant as a custom connector, with no sign-in:</p><p><code>${origin}/mcp</code></p>
<p>Then say: <em>Lead me through a 15-minute Hindustani session with Guftagu.</em></p>
<p><a href="https://github.com/hanthor/guftagu/blob/main/agent/README.md">Which assistants work, and how to add it</a></p>
<h2>What we keep</h2>
<p>Nothing about you. There is no account. We never receive your voice. When your assistant checks a role-play reply or looks up a phrase, the words are compared and forgotten. Your internet address, or your assistant's, is used for a minute to limit overuse. Your assistant's maker has its own rules for what you say to it.</p>
<h2>The recordings</h2>
<p>From <a href="https://huggingface.co/datasets/ai4bharat/IndicVoices">IndicVoices by AI4Bharat</a>, <a href="https://creativecommons.org/licenses/by/4.0/">CC BY 4.0</a>, shortened, cleaned of noise and compressed. If one of them is you, or shouldn't be here, <a href="https://github.com/hanthor/guftagu/issues">tell us</a> and we will take it out.</p>`

/** One recording. Assets ignore Range, and iPhones refuse sound without it, so the slice is made here. */
async function sound(request, env, id) {
  if (!byId.has(id)) return plain(404, 'No such recording')
  const file = await env.ASSETS.fetch(new Request(`https://localhost/audio/${id}.ogg`)); if (!file.ok) return plain(404, 'No such recording')
  const all = await file.arrayBuffer(), size = all.byteLength, headers = { ...SAFE, ...OPEN, 'Content-Type': 'audio/ogg', 'Accept-Ranges': 'bytes', 'Cache-Control': 'public, max-age=86400', 'Cross-Origin-Resource-Policy': 'cross-origin' }
  const send = (status, body, more) => new Response(request.method === 'HEAD' ? null : body, { status, headers: { ...headers, 'Content-Length': String(body.byteLength), ...more } })
  const m = /^bytes=(\d*)-(\d*)$/.exec(request.headers.get('Range') || '')
  if (!m || !m[1] && !m[2]) return send(200, all)
  const a = m[1] ? +m[1] : Math.max(0, size - m[2]), z = m[1] && m[2] ? Math.min(+m[2], size - 1) : size - 1
  if (a > z) return new Response(null, { status: 416, headers: { ...headers, 'Content-Range': `bytes */${size}` } })
  return send(206, all.slice(a, z + 1), { 'Content-Range': `bytes ${a}-${z}/${size}` })
}

/** A page with one button, for voice mode and for apps that can't show the player. */
function listen(url, id) {
  const c = byId.get(id); if (!c) return plain(404, 'No such recording')
  const at = (k, or) => { const v = url.searchParams.get(k); return v && /^\d{1,7}$/.test(v) ? Math.min(+v, c.ms) : or }
  const start = at('from', 0), end = at('to', c.ms), clip = { audio_url: `/audio/${id}.ogg`, duration_ms: c.ms, rights: rights[c.rights], ...(end > start && { play: { start_ms: start, end_ms: end } }) }
  return new Response(PLAYER.replace('const CLIP=null', () => `const CLIP=${JSON.stringify(clip).replace(/</g, '\\u003c')}`), { headers: PAGE })
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url), who = request.headers.get('CF-Connecting-IP') || 'unknown', get = request.method === 'GET' || request.method === 'HEAD'
    try {
      if (url.pathname === '/mcp') {
        if (request.method === 'OPTIONS') return new Response(null, { status: 204, headers: { ...OPEN, 'Access-Control-Max-Age': '86400' } })
        if (!(await env.CALLS.limit({ key: who })).success) return plain(429, 'Too many requests. Wait a minute.', { ...OPEN, 'Retry-After': '60' })
        const handler = createMcpHandler(() => server(env, url.origin), { maxRequestBodySize: 32_768, maxSubscriptions: 0, onerror: () => {} })
        const r = await handler.fetch(request), out = new Response(r.body, r); for (const k in OPEN) out.headers.set(k, OPEN[k]); return out
      }
      if (!get) return plain(405, 'Method not allowed', { Allow: 'GET, HEAD' })
      if (url.pathname === '/') return new Response(HOME(url.origin), { headers: PAGE })
      if (url.pathname === '/robots.txt') return plain(200, 'User-agent: *\nAllow: /$\nDisallow: /')
      const [, kind, id] = /^\/(audio|listen)\/(\w{1,40})(?:\.ogg)?$/.exec(url.pathname) || []
      if (!kind) return plain(404, 'Not found')
      if (!(await env.FILES.limit({ key: who })).success) return plain(429, 'Too many requests. Wait a minute.', { 'Retry-After': '60' })
      return kind === 'audio' ? await sound(request, env, id) : listen(url, id)
    } catch (e) {
      console.error(JSON.stringify({ at: url.pathname.split('/')[1], error: e.message }))   // never the words or the address
      return plain(500, 'Something went wrong')
    }
  },
}
