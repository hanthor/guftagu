// Plays one recording at a time, or a stretch of it. The whole file is fetched first (the longest is 1.6 MB): Cloudflare's plain files can't be asked for in parts,
// which Safari insists on for a sound address, and a kept recording plays the same way offline.
const SILENCE = 'data:audio/wav;base64,UklGRiQAAABXQVZFZm10IBAAAAABAAEAQB8AAEAfAAABAAgAZGF0YQAAAAA='
const el = new Audio(), files = new Map(), listeners = new Set()
export const playable = !!el.canPlayType('audio/ogg; codecs="opus"')
export const now = { id: '', from: 0, to: 0, at: 0, state: 'still', whole: false }   // still, loading, playing or failed
let turn = 0, end = null
const tell = () => listeners.forEach(f => f(now))
/** Calls [f] with every change, until [signal] ends. */
export function watch(f, signal) { listeners.add(f); signal.addEventListener('abort', () => listeners.delete(f)); f(now) }

/** Fetches a recording ahead of time. */
export function ready(id) {
  if (!files.has(id)) {
    files.set(id, fetch(`/audio/${id}.ogg`).then(r => { if (!r.ok) throw new Error(r.status); return r.blob() }).then(b => URL.createObjectURL(b)))
    files.get(id).catch(() => files.delete(id))
    if (files.size > 8) { const [old, url] = files.entries().next().value; if (old !== now.id) { files.delete(old); url.then(URL.revokeObjectURL, () => {}) } }
  }
  return files.get(id)
}

export async function play(id, from, to, { slow = false, whole = false, onEnd = null } = {}) {
  stop(); const mine = ++turn; end = onEnd
  Object.assign(now, { id, from, to, at: from, state: 'loading', whole }); tell()
  try {
    if (!files.has(id) || el.dataset.id !== id) { el.src = SILENCE; el.play().catch(() => {}) }   // inside the tap, so that iPhones let the real sound start later
    const url = await ready(id); if (mine !== turn) return
    if (el.src !== url) { el.src = url; el.dataset.id = id; await new Promise((ok, no) => { el.onloadedmetadata = ok; el.onerror = () => no(new Error('unplayable')) }); if (mine !== turn) return }
    el.onerror = () => fail(mine); el.defaultPlaybackRate = el.playbackRate = slow ? 0.75 : 1; el.currentTime = from
    await el.play(); if (mine !== turn) return
    now.state = 'playing'; tell(); step(mine)
  } catch (e) { fail(mine, e) }
}
function fail(mine, e) { if (mine !== turn) return; turn++; el.pause(); now.state = e?.name === 'NotAllowedError' ? 'still' : 'failed'; tell() }
/** Moves the time on; true while there's more to come. */
function tick() {
  if (now.state !== 'playing') return false
  now.at = el.currentTime
  if (now.at >= now.to || el.ended) { const f = end; now.at = now.to; stop(); f?.(); return false }
  tell(); return true
}
function step(mine) { if (mine === turn && tick()) document.hidden ? setTimeout(() => step(mine), 100) : requestAnimationFrame(() => step(mine)) }
// Timers slow down in a hidden page, and a phone call or headphones coming out can pause the sound.
el.addEventListener('timeupdate', () => { if (document.hidden) tick() })
document.addEventListener('visibilitychange', () => { if (!document.hidden) step(turn) })
el.addEventListener('ended', () => { tick() })
el.addEventListener('pause', () => { if (now.state === 'playing' && !el.ended) stop() })
export function stop() { turn++; end = null; if (now.state !== 'still') { now.state = 'still'; el.pause(); tell() } }
