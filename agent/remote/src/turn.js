// A turn is a short signed text that the assistant holds and hands back. The server keeps nothing: what has been heard and where a call has got to are in the turn itself.
const enc = new TextEncoder()
const DAYS = 2 * 86_400
export const now = () => Math.floor(Date.now() / 1000)

async function sign(key, text) {
  if (!key || key.length < 16) throw new Error('TURN_KEY is missing or too short')
  const k = await crypto.subtle.importKey('raw', enc.encode(key), { name: 'HMAC', hash: 'SHA-256' }, false, ['sign', 'verify'])
  return { k, mac: async () => btoa(String.fromCharCode(...new Uint8Array(await crypto.subtle.sign('HMAC', k, enc.encode(text))).slice(0, 12))).replace(/\+/g, '-').replace(/\//g, '_') }
}

/** kind: "new" (nothing heard yet), "heard", or "call". */
export async function seal(key, { kind, clip, part = 0, from = 0, at = 0, since = now() }) {
  const text = [kind, clip, part, from, at, since.toString(36)].join('.')
  return `${text}.${await (await sign(key, text)).mac()}`
}
export async function open(key, turn) {
  const p = String(turn).trim().split('.'); if (p.length !== 7) return null
  const given = p.pop(), want = await (await sign(key, p.join('.'))).mac()
  let diff = given.length ^ want.length
  for (let i = 0; i < want.length; i++) diff |= want.charCodeAt(i) ^ (given.charCodeAt(i) || 0)
  const since = parseInt(p[5], 36)
  if (diff || now() - since > DAYS) return null
  return { kind: p[0], clip: p[1], part: +p[2], from: +p[3], at: +p[4], since }
}
