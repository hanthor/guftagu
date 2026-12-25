// Choosing recordings, judging role-play replies and looking phrases up. Follows agent/server.py; keep the two in step.
import { clips, rights } from './data/index.json'
import { phrases, tasks } from './data/talk.json'
export { rights, tasks }

export const byId = new Map(clips.map(c => [c.id, c]))
const shared = clips.filter(c => !c.checked)   // the built-in ones have a title of their own in place of a topic
export const topics = [...new Set((shared.length ? shared : clips).map(c => c.topic))].sort()
export const callTopics = [...new Set(clips.filter(c => c.call).map(c => c.topic))].sort()

/** One of the best few that fit, so that two learners, or two days, don't always get the same recording. */
export function choose({ topic, register, call, note, spectrum, phase }) {
  const heard = new Set(note.heard), t = topic?.toLowerCase().trim()
  const effPhase = phase ?? note.phase ?? null
  const effSpectrum = spectrum ?? note.spectrum ?? null
  const levelHint = effPhase != null ? Math.max(0, Math.min(3, effPhase <= 2 ? 0 : effPhase - 2)) : (2 + note.level)
  const ideal = call ? 60_000 : (effPhase != null ? [10_000, 15_000, 22_000, 35_000, 60_000, 90_000][Math.max(0, Math.min(5, effPhase - 1))] : 15_000 + Math.min(heard.size, 20) * 2_000 + note.level * 5_000)
  const fits = clips.filter(c => (!call || c.call) && (!t || (c.topic + c.hint).toLowerCase().includes(t)) && (!register || c.register === register))
  const spectrumPenalty = c => {
    if (effSpectrum == null) return -.2 * c.lucknow - .1 * (c.register === 'lakhnawi_polite')
    const urduClip = c.lucknow || c.register === 'lakhnawi_polite' || c.register === 'formal_urdu'
    const hindiClip = c.register === 'formal_hindi' || /hindi/i.test(c.hint || '')
    if (effSpectrum <= 1) return hindiClip ? -.25 : urduClip ? .25 : 0
    if (effSpectrum >= 3) return urduClip ? -.25 : hindiClip ? .25 : 0
    return 0
  }
  const score = c => Math.abs(c.level - levelHint) * .5 + Math.abs(c.ms - ideal) / 60_000 + 3 * heard.has(c.id) - .2 * c.checked + spectrumPenalty(c)
  const best = fits.map(c => [score(c), c]).sort((a, b) => a[0] - b[0]).filter(([s], i, all) => i < 8 && s < all[0][0] + 1)
  return best.length ? best[Math.floor(Math.random() * best.length)][1] : null
}

// The learner's own note of how it is going. They keep it, not us.
export function readNote(text = '') {
  const get = k => text.match(new RegExp(`${k}=([^;]*)`))?.[1].split(',').map(x => x.trim()).filter(Boolean) ?? []
  const optInt = (k, lo, hi) => { const v = parseInt(get(k)[0]); return Number.isFinite(v) ? Math.max(lo, Math.min(hi, v)) : undefined }
  const out = { level: Math.max(-1, Math.min(1, parseInt(get('level')[0]) || 0)), heard: get('heard').filter(id => byId.has(id)).slice(-60), practise: get('practise').slice(-15) }
  const phase = optInt('phase', 1, 6), speak_phase = optInt('speak_phase', 1, 6), spectrum = optInt('spectrum', 0, 4), lo = get('listen_only')[0]
  if (phase !== undefined) out.phase = phase
  if (speak_phase !== undefined) out.speak_phase = speak_phase
  if (spectrum !== undefined) out.spectrum = spectrum
  if (lo === 'true' || lo === 'false') out.listen_only = lo === 'true'
  return out
}
export const writeNote = n => {
  const parts = [`level=${n.level}`, `heard=${n.heard.slice(-60).join(',')}`, `practise=${n.practise.slice(-15).join(',')}`]
  if (n.phase !== undefined) parts.push(`phase=${n.phase}`)
  if (n.speak_phase !== undefined) parts.push(`speak_phase=${n.speak_phase}`)
  if (n.listen_only !== undefined) parts.push(`listen_only=${n.listen_only}`)
  if (n.spectrum !== undefined) parts.push(`spectrum=${n.spectrum}`)
  return `guftagu ${parts.join('; ')};`
}

const fold = t => t.normalize('NFC').replaceAll('़', '').toLowerCase().split(/[^\p{L}\p{N}_\u0900-\u0963]+/u).filter(Boolean)
const overlap = (a, b) => { const x = new Set(a), y = new Set(b); let n = 0; for (const w of x) n += y.has(w); return 2 * n / Math.max(x.size + y.size, 1) }
const scriptOf = t => /[\u0900-\u097f]/.test(t) ? 'devanagari' : /[\u0600-\u06ff]/.test(t) ? 'nastaliq' : 'roman'

export function lookUp(phrase) {
  const k = scriptOf(phrase), said = fold(phrase)
  let near = 0, best = null
  for (const p of phrases) { const s = Math.max(overlap(said, fold(p[k])), overlap(said, fold(k === 'roman' ? p.english : p['plain_' + k]))); if (s > near) [near, best] = [s, p] }
  return near < .45 ? null : best
}

const CASUAL = / (tu|tum|tumhe|tumhen|tumhara|tumhari|tera|teri|tujhe|yaar|तू|तुम|तुम्हें|तुम्हारा|तेरा|तुझे|यार|تو|تم|تمہیں|تمہارا|یار) /
const POLITE = / (aap|aapka|aapki|aapke|aapko|aapne|janaab|shukriya|meherbani|\w+iye|\w+iyega|आप[\u0900-\u0963]*|जनाब|शुक्रिया|مہربانی|آپ|شکریہ) |इए |یے /
export function judge(task, said, register, agentSays) {
  const k = scriptOf(said), words = fold(said), w = ` ${words.join(' ')} `
  let near = -1, turn, reply
  for (const t of task.turns) for (const r of t.replies) { const s = overlap(words, fold(r[k])); if (s > near) [near, turn, reply] = [s, t, r] }
  const known = near >= .6, casual = CASUAL.test(w), polite = POLITE.test(w)
  const best = near >= .2 ? turn.replies.find(r => r.kind === 'best') : null
  return {
    met: agentSays ?? (known && reply.kind !== 'off' ? true : null),
    fit: register === 'street_hindustani' ? (casual || !polite ? 'natural' : 'stiff') : casual || known && reply.kind === 'off' ? 'too_informal' : polite ? 'natural' : null,
    recast: best && { natural_phrase: best.roman, script_variants: { devanagari: best.devanagari, nastaliq: best.nastaliq }, why_brief: best.why || '' },
  }
}

/** Who speaks in a call: the first speaker, then the second. */
const roles = segs => [...new Set(segs.map(s => s.speaker))].sort((a, b) => a.includes('Second') - b.includes('Second'))
/** The stretch to play from [start] until it is the learner's turn, passing over a bare "haan" from either side. */
export function stretch(segs, part, start) {
  const mine = roles(segs)[part % 2]; let i = start, words = 0
  while (i < segs.length && (segs[i].speaker !== mine || words < 3 && i + 1 < segs.length)) { if (segs[i].speaker !== mine) words += segs[i].devanagari.split(/\s+/).length; i++ }
  return { mine, at: i, play: start < segs.length ? { start_ms: segs[start].start_ms, end_ms: Math.max(...segs.slice(start, i).map(s => s.end_ms)) } : null }
}
/** What the real speaker said from [at]. */
export function realReply(segs, mine, at) { let i = at; while (i < segs.length && segs[i].speaker === mine) i++; return segs.slice(at, i) }
