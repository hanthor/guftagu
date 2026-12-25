// Reads the app's own sentences aloud with the browser's Hindi voice, or its Urdu one, as the Android app does with the phone's. Hindi voices say even Urdu words better.
// A voice on the device comes first. Some browsers only have one that works online: it sends the sentence to the browser's maker, so the page says so (see [online]).
import * as sound from './player.js'

const synth = self.speechSynthesis, broken = new Set(), listeners = new Set(), GAP = 350
export const now = { id: '', line: -1, at: -1, state: 'still', whole: false }   // still, loading, playing or failed; [at] is the character being said, where the browser tells
let turn = 0, saying = null, wait
const tell = () => listeners.forEach(f => f(now))
/** Calls [f] with every change, until [signal] ends. */
export function watch(f, signal) { listeners.add(f); signal.addEventListener('abort', () => listeners.delete(f)); f(now) }

const tongue = v => v.lang.replace('_', '-').toLowerCase().slice(0, 2)
const MEN = /hemant|madhur|hi-in-x-hi[de]|\bmale/i, manly = v => MEN.test(v.name)
/** The voices that can be used now, the best first. */
function usable() {
  if (!synth) return []
  const rank = v => (v.localService ? 0 : 2) + (tongue(v) === 'hi' ? 0 : 1)
  return synth.getVoices().filter(v => ['hi', 'ur'].includes(tongue(v)) && !broken.has(v.voiceURI) && (v.localService || navigator.onLine)).sort((a, b) => rank(a) - rank(b))
}
export const can = () => usable().length > 0
/** Whether what is read goes out over the internet. */
export const online = () => usable()[0]?.localService === false
/** Which script the voice reads. */
export const script = () => { const v = usable()[0]; return v && tongue(v) === 'ur' ? 'ur' : 'hi' }
/** Browsers name their voices a little after the page opens. */
export async function ready() {
  if (!synth || synth.getVoices().length) return
  await new Promise(ok => { synth.addEventListener?.('voiceschanged', ok, { once: true }); setTimeout(ok, 1000) })
}

/** Reads [lines] one after another. [first] is the number of the first of them, and [whole] says they're the whole text. A line's own [man] asks for a man's or a woman's voice. */
export function say(id, lines, { first = 0, slow = false, whole = false, onEnd = null } = {}) {
  stop(); sound.stop(); const mine = ++turn; Object.assign(now, { id, line: first, at: -1, state: 'loading', whole }); tell()
  const next = i => {
    if (mine !== turn) return
    if (i === lines.length) { stop(); return onEnd?.() }
    const all = usable(); let v = all[0]; if (!v) return fail(mine)
    const l = lines[i]; let pitch = 1
    if (l.man != null && manly(v) !== l.man) { const other = all.find(x => tongue(x) === tongue(v) && x.localService === v.localService && manly(x) === l.man); if (other) v = other; else pitch = l.man ? 0.75 : 1.25 }
    // Kept in [saying], because Chrome forgets one that nothing holds and then never says that it ended.
    const u = saying = new SpeechSynthesisUtterance(tongue(v) === 'ur' ? l.ur : l.hi); Object.assign(u, { voice: v, lang: v.lang, rate: slow ? 0.6 : 0.95, pitch })
    // Some browsers list a voice that never speaks.
    const lost = () => { if (mine !== turn || saying !== u) return; clearTimeout(wait); broken.add(v.voiceURI); saying = null; synth.cancel(); if (can()) next(i); else fail(mine) }
    clearTimeout(wait); wait = setTimeout(lost, 8000)
    u.onstart = () => { if (mine !== turn) return; clearTimeout(wait); Object.assign(now, { line: first + i, at: -1, state: 'playing' }); tell() }
    u.onboundary = e => { if (mine === turn && e.name !== 'sentence') { now.at = e.charIndex; tell() } }
    u.onend = () => { if (mine !== turn || saying !== u) return; clearTimeout(wait); now.at = -1; tell(); if (i + 1 < lines.length) wait = setTimeout(() => next(i + 1), GAP); else next(i + 1) }
    u.onerror = e => { if (mine !== turn || saying !== u) return; if (['not-allowed', 'canceled', 'interrupted'].includes(e.error)) stop(); else lost() }
    synth.speak(u)
  }
  next(0)
}
function fail(mine) { if (mine !== turn) return; stop(); now.state = 'failed'; tell() }
export function stop() { turn++; clearTimeout(wait); saying = null; if (synth?.speaking || synth?.pending) synth.cancel(); if (now.state !== 'still') { now.state = 'still'; now.at = -1; tell() } }
// Never two voices at once.
sound.watch(p => { if (p.state === 'loading') stop() }, new AbortController().signal)
