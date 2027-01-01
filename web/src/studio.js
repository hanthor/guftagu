// Local-only IndexedDB store for private nurturer stories and learner-imported audio.
// Nothing here ever makes a network request or leaves the browser.
import { h } from './dom.js'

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
    // Set when it tells another recording's story once more, to a friend: which one.
    friend: String(story.friend || ''),
    // Where each step of it begins and ends, for hearing it a piece at a time.
    pieces: Array.isArray(story.pieces) ? story.pieces : [],
    // The learner's own photos that were looked at, by name (photos.js), with the second each was come to.
    photos: Array.isArray(story.photos) ? story.photos : [],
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

/** The page where stories are recorded, kept and played. Everything it needs from the app comes in with `kit`. */
export async function studioPage({ tr, quiet, page, button, link, chip, web, here, askHere, signal }) {
  const mine = here()
  const urls = []
  const revokeAll = () => { while (urls.length) { try { URL.revokeObjectURL(urls.pop()) } catch {} } }
  let activeRec = null, activeStream = null, activeAudio = null
  const stopAudio = () => { if (activeAudio) { try { activeAudio.pause(); activeAudio.src = '' } catch {} activeAudio = null } }
  const stopRec = () => { if (activeRec && activeRec.state !== 'inactive') { try { activeRec.stop() } catch {} } activeRec = null; activeStream?.getTracks().forEach(t => t.stop()); activeStream = null }
  signal.addEventListener('abort', () => { stopRec(); stopAudio(); revokeAll() })

  let draftBlob = null, draftName = '', draftScript = web.settings().hindiFirst ? 'hi' : 'ur', recStory = false, status = ''
  const titleEl = h('input', { type: 'text', maxlength: '80', 'aria-label': tr('Story title'), placeholder: tr('Story title') })
  const speakerEl = h('input', { type: 'text', maxlength: '40', 'aria-label': tr('Speaker'), placeholder: tr('Speaker') })
  const textEl = h('textarea', { rows: '3', dir: 'auto', 'aria-label': tr('Transcript'), placeholder: tr('Transcript') })
  const fileEl = h('input', { type: 'file', accept: 'audio/*', 'aria-label': tr('Choose audio file') })
  const statusEl = h('p', { class: 'quiet', role: 'status' })
  const listBox = h('div', { class: 'play' })
  const draftBox = h('div', { class: 'play' })

  fileEl.addEventListener('change', () => {
    const f = fileEl.files?.[0]
    if (f) { draftBlob = f; draftName = f.name; status = ''; drawDraft() }
  })

  function drawDraft() {
    statusEl.textContent = status
    const parts = []
    if (draftBlob) {
      const u = URL.createObjectURL(draftBlob); urls.push(u)
      parts.push(h('p', { class: 'quiet' }, draftName || tr('Import audio')), h('audio', { controls: true, src: u }))
    }
    draftBox.replaceChildren(...parts)
  }

  async function toggleRecordStory() {
    if (recStory) { stopRec(); return }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true })
      const chunks = []
      activeStream = stream
      const mr = new MediaRecorder(stream)
      activeRec = mr
      recStory = true
      mr.ondataavailable = e => { if (e.data?.size) chunks.push(e.data) }
      mr.onstop = () => {
        recStory = false
        stream.getTracks().forEach(t => t.stop())
        if (signal.aborted) return
        const b = new Blob(chunks, { type: mr.mimeType || 'audio/webm' })
        if (b.size > 0) { draftBlob = b; draftName = ''; status = '' } else status = tr('Nothing was recorded this time.')
        recBtn.textContent = tr('Record a story')
        drawDraft()
      }
      recBtn.textContent = tr('Stop recording')
      mr.start()
    } catch {
      recStory = false
      status = tr('Could not open the microphone.')
      statusEl.textContent = status
    }
  }
  const recBtn = button(tr('Record a story'), toggleRecordStory, 'tonal', 'mic')

  async function drawStories() {
    stopAudio()
    const rows = (await listStories()).filter(s => !s.about) // What is of a picture story is on a page of its own, and so is a talk about a recording.
    if (mine !== here() || signal.aborted) return
    web.mine.holds(rows.map(({ id, title, speaker, seconds, createdAt, apart, talk, friend }) => ({ id, title, speaker, seconds, createdAt, apart: !!apart, talk, friend })))
    const told = rows.filter(s => !s.talk)
    if (!told.length) {
      listBox.replaceChildren(quiet('No stories saved here yet.'))
      return
    }
    listBox.replaceChildren(...told.map(st => {
      const u = st.blob ? URL.createObjectURL(st.blob) : ''
      if (u) urls.push(u)
      const clarWord = h('input', { type: 'text', maxlength: '40', 'aria-label': tr('Word to clarify'), placeholder: tr('Word to clarify') })
      const clarFile = h('input', { type: 'file', accept: 'audio/*', 'aria-label': tr('Choose audio file') })
      const clarStatus = h('p', { class: 'quiet', role: 'status' })
      let clarBlob = null, clarRec = false
      clarFile.addEventListener('change', () => { clarBlob = clarFile.files?.[0] || null })
      const clarRecBtn = button(tr('Record word clip (W · S · W)'), async () => {
        if (clarRec) { stopRec(); return }
        try {
          const stream = await navigator.mediaDevices.getUserMedia({ audio: true })
          const chunks = []
          activeStream = stream
          const mr = new MediaRecorder(stream)
          activeRec = mr
          clarRec = true
          mr.ondataavailable = e => { if (e.data?.size) chunks.push(e.data) }
          mr.onstop = () => {
            clarRec = false
            stream.getTracks().forEach(t => t.stop())
            if (signal.aborted) return
            const b = new Blob(chunks, { type: mr.mimeType || 'audio/webm' })
            if (b.size > 0) { clarBlob = b; clarStatus.textContent = tr('Word clip') } else clarStatus.textContent = tr('Nothing was recorded this time.')
            clarRecBtn.textContent = tr('Record word clip (W · S · W)')
          }
          clarRecBtn.textContent = tr('Stop word clip')
          mr.start()
        } catch {
          clarRec = false
          clarStatus.textContent = tr('Could not open the microphone.')
        }
      }, 'edge', 'mic')

      const clarChips = (st.clarifications || []).map(c => {
        const cu = c.blob ? URL.createObjectURL(c.blob) : ''
        if (cu) urls.push(cu)
        return h('div', { class: 'row' },
          button(`● ${c.word}`, () => {
            stopAudio()
            if (cu) { activeAudio = new Audio(cu); activeAudio.play().catch(() => {}) }
          }, 'chip'),
          button(tr('Delete'), async () => {
            await deleteClarification(st.id, c.id)
            drawStories()
          }, 'edge'))
      })

      return h('section', { class: 'panel', 'data-story-id': st.id },
        h('h3', {}, st.title),
        st.speaker && h('p', { class: 'quiet' }, st.speaker),
        u && askHere(st, h('audio', { controls: true, src: u })),
        st.transcript && h('p', { dir: 'auto' }, st.transcript),
        clarChips.length > 0 && h('div', { class: 'play' }, h('b', {}, tr('Clarifying words (Word · Sentence · Word)')), ...clarChips),
        h('details', {},
          h('summary', {}, tr('Add word clip')),
          h('div', { class: 'play' },
            quiet('Add a short word explanation clip'),
            clarWord,
            clarRecBtn,
            clarFile,
            clarStatus,
            button(tr('Save'), async () => {
              const w = clarWord.value.trim()
              if (!w || !clarBlob) { clarStatus.textContent = tr('Please enter a word and record or choose a clip.'); return }
              await addClarification(st.id, { word: w, blob: clarBlob, mimeType: clarBlob.type || 'audio/webm' })
              drawStories()
            }, 'tonal'))),
        u && [link(tr('Talk about it, and record the talk'), `/discuss?n=${st.id}`, 'edge', 'mic'), web.mine.talks(st.id).map(t => h('a', { class: 'card', href: `/discussed?n=${t.id}` }, h('b', { dir: 'auto' }, t.title), h('span', { class: 'quiet' }, t.sub))), !st.about && !st.apart && link(web.mine.stepsOffer(st.id) === 'on' ? tr('Go on with the ten steps') : tr('Take it in ten steps'), `/steps?n=${st.id}&begin=1`, 'edge')],
        removing(st.id))
    }))
  }

  /** The button that deletes a recording. Talks about it have pieces of it in them, so where there are any it asks whether they go too. */
  function removing(id) {
    const box = h('div', { class: 'play' }), gone = async all => { for (const x of [...all ? web.mine.talksWith(id) : [], id]) { await deleteStory(x); web.mine.passForget(x) } drawStories() }
    const still = () => box.replaceChildren(button(tr('Delete story'), () => web.mine.talksWith(id).length ? box.replaceChildren(h('div', { class: 'panel' }, h('p', {}, tr('Pieces of it can still be heard in the talks you recorded about it.')), h('div', { class: 'row' }, button(tr('Delete the talks too'), () => gone(true), 'danger'), button(tr('Delete only this'), () => gone(false), 'danger'), button(tr('Cancel'), still)))) : gone(false), 'danger'))
    still(); return box
  }

  const hiChip = chip('हिन्दी', draftScript === 'hi', () => { draftScript = 'hi'; hiChip.setAttribute('aria-pressed', 'true'); urChip.setAttribute('aria-pressed', 'false') }, 'hi')
  const urChip = chip('اردو', draftScript === 'ur', () => { draftScript = 'ur'; urChip.setAttribute('aria-pressed', 'true'); hiChip.setAttribute('aria-pressed', 'false') }, 'ur')

  const saveBtn = button(tr('Save story'), async () => {
    const t = titleEl.value.trim()
    if (!draftBlob || !t) { status = tr('Please choose an audio file and enter a title.'); statusEl.textContent = status; return }
    const id = `private_${Date.now()}_${Math.random().toString(16).slice(2, 8)}`
    await saveStory({
      id,
      title: t,
      speaker: speakerEl.value.trim(),
      transcript: textEl.value.trim(),
      script: draftScript,
      blob: draftBlob,
      mimeType: draftBlob.type || 'audio/webm',
      createdAt: Date.now(),
      clarifications: [],
    })
    draftBlob = null; draftName = ''; titleEl.value = ''; speakerEl.value = ''; textEl.value = ''; fileEl.value = ''; status = ''
    drawDraft()
    await drawStories()
  }, 'main')

  page({ title: tr('Private recording studio'), back: '/' },
    quiet('Saved on this browser only. Never uploaded.'),
    h('section', { class: 'panel soft' },
      h('h2', {}, tr('Record a story')),
      h('div', { class: 'row' }, hiChip, urChip),
      titleEl,
      speakerEl,
      textEl,
      h('div', { class: 'row' }, recBtn),
      h('label', {}, tr('Import audio'), fileEl),
      draftBox,
      statusEl,
      saveBtn),
    h('h2', {}, tr('Saved on this device only')),
    listBox)
  await drawStories()
  // Coming from the steps of somebody's story, to keep the new words in it.
  const wanted = new URLSearchParams(location.search).get('story'), found = wanted && listBox.querySelector(`[data-story-id="${CSS.escape(wanted)}"]`)
  if (found) { found.querySelector('details').open = true; setTimeout(() => found.scrollIntoView()) }
}
