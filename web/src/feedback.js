// Voluntary, anonymous content feedback client for the Guftagu web app.
// Shares the same Cloudflare Worker endpoint and validation limits as Android.

export const FEEDBACK_ENDPOINT = 'https://guftagu-votes.trogdor30001.workers.dev'

const PHONE_KEY = 'guftagu-feedback-phone'
const QUEUE_KEY = 'guftagu-feedback-queue'
const SENT_KEY = 'guftagu-feedback-sent'
/** What they said of the activities (ratings.js). It goes with the random ID, and is deleted with it. */
export const RATINGS_KEY = 'guftagu-activity-votes'
const MAX_NOTE = 1000
const MAX_TAGS = 4
const MAX_TARGET = 120
const MAX_QUEUE = 50

const FEEDBACK_KINDS = new Set([
  'clip', 'book', 'story', 'talk', 'deck', 'phrase', 'watch', 'show',
  'lesson', 'make', 'round', 'strip', 'together', 'word', 'topic', 'page', 'app',
])
const FEEDBACK_APPS = new Set(['en', 'hi', 'ur'])
const FEEDBACK_SURFACES = new Set(['android', 'ios', 'web'])
const PRIVATE_SEGS = new Set([
  'remember', 'photos', 'remembered', 'noticing', 'explained', 'videos', 'video', 'nurturer', 'pair', 'paired', 'studio', 'sketches', 'theirs', 'friend', 'smalltalk', 'meeting', 'met', 'week', 'room', 'passon', 'weeks', 'lifelists', 'lifelist', 'writing', 'groups', 'news', 'behind', 'askfriend', 'steps', 'tell', 'told', 'life', 'ask', 'asking', 'lifetalk', 'discuss', 'lookback', 'afterchat', 'minutes', 'discussed',
])

export const FEEDBACK_TAGS = [
  ['wrong_word', 'Wrong word or script'],
  ['audio', 'Audio or playback issue'],
  ['unnatural', 'Unnatural Hindi or Urdu'],
  ['too_hard', 'Too hard'],
  ['too_easy', 'Too easy'],
  ['broken', "Something's broken"],
  ['like', 'Really helpful'],
  ['idea', 'Suggestion'],
]
const VALID_TAGS = new Set(FEEDBACK_TAGS.map(([wire]) => wire))

const defaultStorage = () => {
  try { return globalThis.localStorage ?? null } catch { return null }
}
const readKey = (storage, key) => { try { return storage?.getItem(key) ?? null } catch { return null } }
const writeKey = (storage, key, val) => { try { storage?.setItem(key, val); return true } catch { return false } }
const dropKey = (storage, key) => { try { storage?.removeItem(key) } catch {} }

/** Maps a web pathname/search string to a public feedback target, or null on private routes. */
export function targetForPath(pathname, search = '') {
  const clean = String(pathname || '/').replace(/\/+$/, '') || '/'
  if (clean.toLowerCase().includes('private_')) return null
  if (clean === '/') return { kind: 'app', target: 'home' }
  const parts = clean.split('/').filter(Boolean)
  const head = parts[0].toLowerCase()
  const arg = parts[1] || ''
  if (PRIVATE_SEGS.has(head)) return null
  if (head === 'r') return arg ? { kind: 'clip', target: arg.slice(0, MAX_TARGET) } : null
  if (head === 'theme') return { kind: 'topic', target: (arg || 'theme').slice(0, MAX_TARGET) }
  if (head === 'story') return { kind: 'story', target: (arg || 'story').slice(0, MAX_TARGET) }
  if (head === 'talk') return { kind: 'talk', target: (arg || 'talk').slice(0, MAX_TARGET) }
  if (head === 'book') return { kind: 'book', target: (arg || 'book').slice(0, MAX_TARGET) }
  if (head === 'reading') return { kind: 'lesson', target: (arg || 'reading').slice(0, MAX_TARGET) }
  if (head === 'watching') return { kind: 'watch', target: 'watching' }
  if (head === 'stories') return { kind: 'page', target: 'stories' }
  if (head === 'talks') return { kind: 'page', target: 'talks' }
  if (head === 'all') return { kind: 'page', target: 'all' }
  if (head === 'words') return { kind: 'word', target: 'my_words' }
  if (head === 'recall') return { kind: 'phrase', target: 'recall' }
  if (head === 'you') return { kind: 'app', target: 'settings' }
  if (head === 'speaking') {
    const q = new URLSearchParams(search || '').get('q')
    if (q) return q.toLowerCase().includes('private_') ? null : { kind: 'round', target: q.slice(0, MAX_TARGET) }
    return { kind: 'page', target: 'speaking' }
  }
  // Which text it is about, so that a slip in it can be found.
  if (head === 'reads') { const n = new URLSearchParams(search || '').get('n'); return { kind: 'page', target: (n ? `reads:${n}` : 'reads').slice(0, MAX_TARGET) } }
  return { kind: 'page', target: head.slice(0, 40) }
}

/** Returns or creates a random 32-hex device ID kept only in browser storage for deletion. */
export function phoneId(storage = defaultStorage()) {
  const existing = readKey(storage, PHONE_KEY)
  if (existing && /^[0-9a-f]{32}$/.test(existing)) return existing
  const bytes = new Uint8Array(16)
  globalThis.crypto.getRandomValues(bytes)
  const id = [...bytes].map(b => b.toString(16).padStart(2, '0')).join('')
  writeKey(storage, PHONE_KEY, id)
  return id
}

/** Validates and shapes a feedback object matching the Worker's strict allowlist (omits nulls). */
export function buildPayload({ kind, target, tags = [], note = '', phase, spectrum, app, surface = 'web' } = {}) {
  const cleanKind = typeof kind === 'string' ? kind.trim().toLowerCase() : ''
  if (!FEEDBACK_KINDS.has(cleanKind)) return null
  if (typeof target !== 'string') return null
  const cleanTarget = target.replace(/[\x00-\x1f]/g, '').trim().slice(0, MAX_TARGET)
  if (!cleanTarget || cleanTarget.toLowerCase().includes('private_')) return null
  const cleanTags = [...new Set((Array.isArray(tags) ? tags : []).filter(t => VALID_TAGS.has(t)))].slice(0, MAX_TAGS)
  const cleanNote = typeof note === 'string' ? note.trim() : ''
  if (cleanNote.length > MAX_NOTE) return null
  if (cleanTags.length === 0 && cleanNote.length === 0) return null
  const out = { kind: cleanKind, target: cleanTarget }
  if (cleanTags.length > 0) out.tags = cleanTags
  if (cleanNote.length > 0) out.note = cleanNote
  if (Number.isInteger(phase) && phase >= 1 && phase <= 6) out.phase = phase
  if (Number.isInteger(spectrum) && spectrum >= 0 && spectrum <= 4) out.spectrum = spectrum
  if (FEEDBACK_APPS.has(app)) out.app = app
  if (FEEDBACK_SURFACES.has(surface)) out.surface = surface
  return out
}

function readQueue(storage) {
  try {
    const raw = readKey(storage, QUEUE_KEY)
    const parsed = raw ? JSON.parse(raw) : []
    return Array.isArray(parsed) ? parsed : []
  } catch { return [] }
}
function writeQueue(storage, items) {
  if (items.length === 0) dropKey(storage, QUEUE_KEY)
  else writeKey(storage, QUEUE_KEY, JSON.stringify(items.slice(-MAX_QUEUE)))
}

export const hasSentFeedback = (storage = defaultStorage()) => readKey(storage, SENT_KEY) === '1'
export const markSent = (storage = defaultStorage()) => writeKey(storage, SENT_KEY, '1')
export const queuedFeedbackCount = (storage = defaultStorage()) => readQueue(storage).length

/** Flushes queued offline feedback entries sequentially. */
export async function flushFeedback({ storage = defaultStorage(), fetchImpl = globalThis.fetch, endpoint = FEEDBACK_ENDPOINT, online = globalThis.navigator?.onLine ?? true } = {}) {
  const queue = readQueue(storage)
  if (!queue.length || !online || !fetchImpl) return { sent: 0, remaining: queue.length }
  const id = phoneId(storage)
  let sent = 0
  const keep = []
  let blocked = false
  for (const item of queue) {
    if (blocked) { keep.push(item); continue }
    try {
      const res = await fetchImpl(`${endpoint}/feedback`, {
        method: 'POST',
        headers: { 'content-type': 'application/json' },
        body: JSON.stringify({ phone: id, feedback: item }),
      })
      if (res.ok) { sent++; writeKey(storage, SENT_KEY, '1') }
      else if (res.status === 429 || res.status >= 500) { blocked = true; keep.push(item) }
      // Permanent 4xx rejections are dropped so the queue does not stall.
    } catch {
      blocked = true
      keep.push(item)
    }
  }
  writeQueue(storage, keep)
  return { sent, remaining: keep.length }
}

/** Sends one voluntary feedback note, or queues it in localStorage when offline or unreachable. */
export async function submitFeedback(input, { storage = defaultStorage(), fetchImpl = globalThis.fetch, endpoint = FEEDBACK_ENDPOINT, online = globalThis.navigator?.onLine ?? true } = {}) {
  const payload = buildPayload(input)
  if (!payload) return { ok: false, queued: false, invalid: true }
  const id = phoneId(storage)
  if (!online || !fetchImpl) {
    const queue = readQueue(storage)
    queue.push(payload)
    writeQueue(storage, queue)
    return { ok: true, queued: true }
  }
  await flushFeedback({ storage, fetchImpl, endpoint, online })
  try {
    const res = await fetchImpl(`${endpoint}/feedback`, {
      method: 'POST',
      headers: { 'content-type': 'application/json' },
      body: JSON.stringify({ phone: id, feedback: payload }),
    })
    if (res.ok) {
      writeKey(storage, SENT_KEY, '1')
      return { ok: true, queued: false }
    }
    if (res.status === 429 || res.status >= 500) {
      const queue = readQueue(storage)
      queue.push(payload)
      writeQueue(storage, queue)
      return { ok: true, queued: true }
    }
    return { ok: false, queued: false, status: res.status }
  } catch {
    const queue = readQueue(storage)
    queue.push(payload)
    writeQueue(storage, queue)
    return { ok: true, queued: true }
  }
}

/** Requests server-side deletion of all feedback linked to this browser's random ID. */
export async function deleteFeedback({ storage = defaultStorage(), fetchImpl = globalThis.fetch, endpoint = FEEDBACK_ENDPOINT } = {}) {
  const id = readKey(storage, PHONE_KEY)
  if (!id || !/^[0-9a-f]{32}$/.test(id)) {
    dropKey(storage, QUEUE_KEY)
    dropKey(storage, SENT_KEY)
    dropKey(storage, RATINGS_KEY)
    return { ok: true, deleted: false }
  }
  if (!fetchImpl) return { ok: false, deleted: false }
  try {
    const res = await fetchImpl(`${endpoint}/delete`, {
      method: 'POST',
      headers: { 'content-type': 'application/json' },
      body: JSON.stringify({ phone: id }),
    })
    if (!res.ok) return { ok: false, deleted: false, status: res.status }
    dropKey(storage, PHONE_KEY)
    dropKey(storage, QUEUE_KEY)
    dropKey(storage, SENT_KEY)
    dropKey(storage, RATINGS_KEY)
    return { ok: true, deleted: true }
  } catch {
    return { ok: false, deleted: false }
  }
}
