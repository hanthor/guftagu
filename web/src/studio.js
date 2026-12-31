// Local-only IndexedDB store for private nurturer stories and learner-imported audio.
// Nothing here ever makes a network request or leaves the browser.

const DB_NAME = 'guftagu-private-studio'
const DB_VERSION = 1
const STORE_NAME = 'stories'

function openDb() {
  return new Promise((resolve, reject) => {
    const req = indexedDB.open(DB_NAME, DB_VERSION)
    req.onupgradeneeded = () => {
      const db = req.result
      if (!db.objectStoreNames.contains(STORE_NAME)) {
        db.createObjectStore(STORE_NAME, { keyPath: 'id' })
      }
    }
    req.onsuccess = () => resolve(req.result)
    req.onerror = () => reject(req.error || new Error('Could not open local storage.'))
  })
}

function tx(mode, fn) {
  return openDb().then(db => new Promise((resolve, reject) => {
    const t = db.transaction(STORE_NAME, mode)
    const store = t.objectStore(STORE_NAME)
    let out
    try { out = fn(store) } catch (err) { db.close(); reject(err); return }
    if (out && typeof out.onsuccess !== 'undefined') {
      out.onsuccess = () => { db.close(); resolve(out.result) }
      out.onerror = () => { db.close(); reject(out.error || new Error('Local storage error.')) }
    } else {
      t.oncomplete = () => { db.close(); resolve(out) }
      t.onerror = () => { db.close(); reject(t.error || new Error('Local storage error.')) }
    }
  }))
}

export async function listStories() {
  const rows = await tx('readonly', store => store.getAll())
  return (rows || []).sort((a, b) => (b.createdAt || 0) - (a.createdAt || 0))
}

export async function getStory(id) {
  return (await tx('readonly', store => store.get(id))) || null
}

export async function saveStory(story) {
  if (!story || !story.id) throw new Error('Story id is required.')
  const record = {
    id: story.id,
    title: String(story.title || '').slice(0, 80),
    speaker: String(story.speaker || '').slice(0, 40),
    transcript: String(story.transcript || ''),
    script: story.script === 'ur' ? 'ur' : 'hi',
    blob: story.blob || null,
    mimeType: story.mimeType || (story.blob?.type || 'audio/webm'),
    seconds: Number(story.seconds) || 0,
    createdAt: Number(story.createdAt) || Date.now(),
    clarifications: Array.isArray(story.clarifications) ? story.clarifications : [],
    // Recorded for one activity, which has its own place for it.
    apart: story.apart || null,
    // What it is of a picture story: a new word or a telling, of which sitting, and where in the pictures.
    about: story.about || null,
    // Set when it is a talk about another recording: which one, and the stories told inside it.
    talk: story.talk || null,
    // Where each step of it begins and ends, for hearing it a piece at a time.
    pieces: Array.isArray(story.pieces) ? story.pieces : [],
  }
  await tx('readwrite', store => store.put(record))
  return record
}

export async function deleteStory(id) {
  await tx('readwrite', store => store.delete(id))
}

export async function addClarification(storyId, clar) {
  const story = await getStory(storyId)
  if (!story) throw new Error('Story not found.')
  const entry = {
    id: clar.id || `wsw_${Date.now()}_${Math.random().toString(16).slice(2, 8)}`,
    word: String(clar.word || '').trim().slice(0, 40),
    startMs: Number(clar.startMs) || 0,
    endMs: Number(clar.endMs) || 0,
    blob: clar.blob || null,
    mimeType: clar.mimeType || (clar.blob?.type || 'audio/webm'),
    seconds: Number(clar.seconds) || 0,
  }
  if (!entry.word || !entry.blob) throw new Error('Word and audio clip are required.')
  story.clarifications = [...(story.clarifications || []).filter(c => c.id !== entry.id), entry]
  await saveStory(story)
  return story
}

export async function deleteClarification(storyId, clarId) {
  const story = await getStory(storyId)
  if (!story) return null
  story.clarifications = (story.clarifications || []).filter(c => c.id !== clarId)
  await saveStory(story)
  return story
}
