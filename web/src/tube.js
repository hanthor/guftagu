// YouTube's own player, in a frame from youtube-nocookie.com. No script of YouTube's runs in this page: the two only send each other messages, in the form YouTube's IFrame API uses.
const HOME = 'https://www.youtube-nocookie.com', num = x => typeof x === 'number' && Number.isFinite(x) && x >= 0 ? x : null
/** Puts the player for [video] in [box], from [at] seconds on, and starts it. [tell] hears of every change until [signal] ends it. */
export function watch(box, video, at, lang, tell, signal) {
  const p = { ready: false, playing: false, length: 0, problem: 0, get at() { return time + (p.playing ? (performance.now() - since) / 1000 : 0) }, play, rest }
  let time = at, since = performance.now(), end = 0
  const ask = new URLSearchParams({ enablejsapi: 1, playsinline: 1, rel: 0, origin: location.origin, start: Math.floor(at), ...lang && { hl: lang } })
  const f = document.createElement('iframe')
  Object.assign(f, { src: `${HOME}/embed/${video}?${ask}`, title: 'YouTube', allow: 'autoplay; encrypted-media; fullscreen', referrerPolicy: 'strict-origin-when-cross-origin' })
  const send = m => f.contentWindow?.postMessage(JSON.stringify({ ...m, id: 1, channel: 'widget' }), HOME), call = (func, ...args) => send({ event: 'command', func, args })
  /** Plays one stretch and stops. */
  function play(from, to = 0) { if (p.ready) { end = to; time = from; since = performance.now(); call('seekTo', from, true); call('playVideo') } }
  function rest() { end = 0; call('pauseVideo') }
  function problem(n) { p.problem = n; p.playing = false; tell(p) }
  addEventListener('message', e => {
    if (e.origin !== HOME || e.source !== f.contentWindow) return
    let m; try { m = JSON.parse(e.data) } catch { return }
    if (m?.event === 'onError') return problem(num(m.info) || 5)
    if (m?.event === 'onReady' && !p.ready) { p.ready = true; call('addEventListener', 'onError'); call('playVideo') }
    const i = m?.info; if (!i || typeof i !== 'object') return tell(p)
    const t = num(i.currentTime); if (t != null) { time = t; since = performance.now() }
    p.length = num(i.duration) || p.length
    if (typeof i.playerState === 'number') { if (t == null) time = p.at; since = performance.now(); p.playing = i.playerState === 1 }
    tell(p)
  }, { signal })
  const hello = setInterval(() => p.ready ? clearInterval(hello) : send({ event: 'listening' }), 250), late = setTimeout(() => p.ready || p.problem || problem(-1), 20000)
  const stop = setInterval(() => { if (end && p.playing && p.at >= end) rest(); if (p.playing) tell(p) }, 100)
  signal.addEventListener('abort', () => { for (const x of [hello, stop]) clearInterval(x); clearTimeout(late); f.remove() })
  box.replaceChildren(f); return p
}
