// Recording and playing what a learner and the people around them say. Everything stays in this browser: this file makes no request, and nothing here can.
import { h, icon } from './dom.js'

const DB = 'guftagu-own-voice', STORE = 'takes'
/** Does one thing with the learner's own recordings, which are kept apart from other people's stories (studio.js). */
const db = (mode, act) => new Promise((ok, no) => {
  const open = indexedDB.open(DB, 1)
  open.onupgradeneeded = () => open.result.createObjectStore(STORE, { keyPath: 'file' })
  open.onerror = () => no(open.error)
  open.onsuccess = () => { const d = open.result, t = d.transaction(STORE, mode), r = act(t.objectStore(STORE)); t.oncomplete = () => { d.close(); ok(r.result) }; t.onerror = t.onabort = () => { d.close(); no(t.error) } }
})
/** Keeps [take] as [file], with the [day] and length that tell it from another of the same number, out of a backup. */
export const keep = (file, take, day) => db('readwrite', s => s.put({ file, day, seconds: take.seconds, blob: take.blob }))
export const drop = file => db('readwrite', s => s.delete(file))
/** The sound of [it], a telling, if it was recorded in this browser. */
export async function find(it) { const r = await db('readonly', s => s.get(it.file)).catch(() => null); return r && r.day === it.day && Math.abs(Math.max(1, r.seconds) - it.seconds) < 1 ? r.blob : null }
/** Lets go of recordings that nothing refers to any more, as after a backup took the place of what was here. */
export async function tidy(all) {
  const had = await db('readonly', s => s.getAll()).catch(() => [])
  for (const r of had) if (!all.some(it => it.file === r.file && it.day === r.day && Math.abs(Math.max(1, r.seconds) - it.seconds) < 1)) await drop(r.file).catch(() => {})
}

export const clock = s => `${Math.floor(s / 60)}:${String(Math.floor(s) % 60).padStart(2, '0')}`

/** Starts recording, for up to [most] seconds, and calls [tick] with the seconds so far. Throws if the microphone won't start.
 * With [room] it takes in all the room hears, the browser's own playing too, which it would otherwise take out.
 * Gives a way to stop, one to hold it for a while, and [take], which comes to the recording or to null. Leaving the page, which ends [signal], stops it too. */
export async function record({ signal, most = Infinity, tick = () => {}, room = false }) {
  const stream = await navigator.mediaDevices.getUserMedia({ audio: room ? { echoCancellation: false, noiseSuppression: false } : true }), off = () => stream.getTracks().forEach(t => t.stop())
  if (signal.aborted) { off(); return { stop() {}, hold() {}, take: Promise.resolve(null), at: () => 0 } }
  let rec; const parts = []
  try { rec = new MediaRecorder(stream) } catch (e) { off(); throw e }
  const awake = await navigator.wakeLock?.request('screen').catch(() => null)
  let since = performance.now(), held = 0; const so = () => ((held || performance.now()) - since) / 1000, stop = () => { if (rec.state !== 'inactive') rec.stop() }
  // Closing the tab would lose somebody's story, so the browser asks first.
  const ask = e => e.preventDefault(); addEventListener('beforeunload', ask)
  const beat = setInterval(() => { tick(so()); if (so() >= most) stop() }, 200)
  const take = new Promise(ok => {
    rec.ondataavailable = e => { if (e.data.size) parts.push(e.data) }
    rec.onstop = () => { const seconds = so(); clearInterval(beat); off(); awake?.release().catch(() => {}); removeEventListener('beforeunload', ask); signal.removeEventListener('abort', stop)
      ok(parts.length ? { blob: new Blob(parts, { type: rec.mimeType || 'audio/webm' }), seconds: Math.min(seconds, most) } : null) }
  })
  signal.addEventListener('abort', stop)
  if (signal.aborted) off(); else rec.start(5000)
  /** Waits, and goes on. What is said meanwhile isn't recorded, and doesn't count. */
  function hold(on) { if (rec.state === 'inactive' || on === !!held) return; if (on) { held = performance.now(); rec.pause() } else { since += performance.now() - held; held = 0; rec.resume() } }
  return { stop, take, hold, at: so }
}

let playing = null   // the one player that sounds
export const hush = () => playing?.stop()
/** A recording with a bar to move along, and buttons to play it, stop it and go back a little. [mark] adds a button that marks the place it has reached.
 * Calls [onEnd] when it has played to its end. [words] are the texts to show. The player also plays a stretch, for a place that was marked. */
export function player(blob, { signal, seconds = 0, words, mark, back = 5, part, onEnd = () => {}, before = () => {} }) {
  const audio = new Audio(), url = URL.createObjectURL(blob), heard = new Set(); let long = seconds, to = Infinity, on = false, failed = false, held = false
  audio.preload = 'metadata'
  const face = h('span', {}), pic = h('span', { class: 'row' }), time = h('time', {}), trouble = h('p', { class: 'quiet hide', role: 'alert' }, words.failed)
  const far = h('input', { type: 'range', min: 0, max: 1000, value: 0, 'aria-label': words.place })
  // A recording made in the browser doesn't say how long it is until it has been gone through once.
  const known = new Promise(ok => {
    audio.addEventListener('error', () => { failed = true; draw(); ok() })
    audio.addEventListener('loadedmetadata', () => {
      if (Number.isFinite(audio.duration)) { long = audio.duration || long; draw(); return ok() }
      const done = () => { if (Number.isFinite(audio.duration)) long = audio.duration; audio.currentTime = 0; audio.addEventListener('seeked', () => { draw(); ok() }, { once: true }) }
      audio.addEventListener('seeked', done, { once: true }); audio.currentTime = 1e7
    }, { once: true })
  })
  audio.src = url
  // Of a [part], from one second to another, nothing else is played or shown.
  const first = part ? part[0] : 0, last = () => part ? part[1] : long, at = () => Math.max(first, Math.min(audio.currentTime, last() || Infinity))
  const main = h('button', { type: 'button', class: 'tonal', onclick: () => on ? stop() : play(at() >= last() - .3 ? first : at()) }, pic, face)
  const less = h('button', { type: 'button', onclick: () => play(Math.max(first, at() - back)) }, words.back)
  const marks = mark && h('button', { type: 'button', class: 'main', onclick: () => mark.act(at()) }, mark.label)
  function draw() {
    if (!held) far.value = long ? 1000 * (at() - first) / (last() - first) : 0
    far.setAttribute('aria-valuetext', clock(at())); time.textContent = `${clock(at())} / ${clock(last())}`
    pic.replaceChildren(icon(on ? 'stop' : 'play')); face.textContent = on ? words.stop : words.play; less.disabled = at() <= first; if (marks) marks.disabled = at() <= first
    trouble.classList.toggle('hide', !failed); heard.forEach(f => f())
  }
  const placed = () => first + far.value / 1000 * (last() - first)
  function stop() { if (playing === me) playing = null; on = false; to = Infinity; audio.pause(); draw() }
  /** Plays from [from], and as far as [until] if that is given. */
  async function play(from, until = Infinity) {
    if (playing !== me) hush(); before(); playing = me; on = true; failed = false; to = part ? Math.min(until, part[1]) : until; draw(); await known
    if (playing !== me || signal.aborted) return
    if (Math.abs(audio.currentTime - from) > .05) audio.currentTime = from
    try { await audio.play() } catch { if (playing === me) { failed = true; stop() } }
  }
  audio.addEventListener('timeupdate', () => { if (on && audio.currentTime >= to) stop(); else if (on) draw() })
  audio.addEventListener('ended', () => { if (!on) return; stop(); onEnd() })
  far.addEventListener('input', () => { held = true; time.textContent = `${clock(placed())} / ${clock(last())}` })
  far.addEventListener('change', () => { held = false; play(placed()) })
  signal.addEventListener('abort', () => { stop(); audio.removeAttribute('src'); URL.revokeObjectURL(url) })
  const me = h('div', { class: 'play tape' }, far, h('div', { class: 'row' }, main, less, time), trouble, marks)
  Object.assign(me, { play, stop, at, watch: f => heard.add(f), on: () => on, until: () => to, failed: () => failed })
  draw(); return me
}
