// Local-only IndexedDB store and canvas renderer for Phase 2C sketch-anchored life stories.
// Nothing here ever makes a network request or leaves the browser.
import { h } from './dom.js'

const DB_NAME = 'guftagu-private-sketches'
const DB_VERSION = 1
const STORE_NAME = 'sketches'

export const SKETCH_COLORS = ['#1f3a4d', '#b35a36', '#2f6f4e']

export const MAP_TEMPLATES = {
  home: [
    { id: 'gate', label: 'दरवाज़ा · دروازہ', x: 0.18, y: 0.78, atMs: 0 },
    { id: 'courtyard', label: 'आँगन · آنگن', x: 0.50, y: 0.62, atMs: 0 },
    { id: 'kitchen', label: 'रसोई · باورچی خانہ', x: 0.78, y: 0.32, atMs: 0 },
    { id: 'roof', label: 'छत · چھت', x: 0.30, y: 0.24, atMs: 0 },
  ],
  bazaar: [
    { id: 'turn', label: 'मोड़ · موڑ', x: 0.16, y: 0.72, atMs: 0 },
    { id: 'chai', label: 'चाय · چائے', x: 0.44, y: 0.48, atMs: 0 },
    { id: 'shop', label: 'दुकान · دکان', x: 0.74, y: 0.28, atMs: 0 },
    { id: 'square', label: 'चौक · چوک', x: 0.78, y: 0.74, atMs: 0 },
  ],
  village: [
    { id: 'house', label: 'घर · گھر', x: 0.22, y: 0.66, atMs: 0 },
    { id: 'well', label: 'कुआँ · کنواں', x: 0.52, y: 0.42, atMs: 0 },
    { id: 'tree', label: 'पेड़ · پیڑ', x: 0.78, y: 0.26, atMs: 0 },
    { id: 'road', label: 'सड़क · سڑک', x: 0.76, y: 0.76, atMs: 0 },
  ],
}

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
    req.onerror = () => reject(req.error || new Error('Could not open local sketch storage.'))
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
      out.onerror = () => { db.close(); reject(out.error || new Error('Local sketch storage error.')) }
    } else {
      t.oncomplete = () => { db.close(); resolve(out) }
      t.onerror = () => { db.close(); reject(t.error || new Error('Local sketch storage error.')) }
    }
  }))
}

export async function listSketches() {
  const rows = await tx('readonly', store => store.getAll())
  return (rows || []).sort((a, b) => (b.createdAt || 0) - (a.createdAt || 0))
}

export async function saveSketch(item) {
  if (!item || !item.id) throw new Error('Sketch id is required.')
  const record = {
    id: item.id,
    title: String(item.title || '').slice(0, 80),
    speaker: String(item.speaker || '').slice(0, 40),
    promptId: String(item.promptId || ''),
    blob: item.blob || null,
    mimeType: item.mimeType || (item.blob?.type || 'audio/webm'),
    createdAt: Number(item.createdAt) || Date.now(),
    seconds: Number(item.seconds) || 0,
    sketch: item.sketch || { mode: 'live', frameCount: 4, strokes: [], pins: [] },
  }
  await tx('readwrite', store => store.put(record))
  return record
}

export async function deleteSketch(id) {
  await tx('readwrite', store => store.delete(id))
}

export function renderSketchCanvas(canvas, sketch, playingMs = -1, options = {}) {
  const ctx = canvas.getContext('2d')
  if (!ctx || !sketch) return
  const w = canvas.width, h = canvas.height
  ctx.clearRect(0, 0, w, h)
  // Over a picture there is no paper of its own.
  if (!options.bare) { ctx.fillStyle = '#fffdf8'; ctx.fillRect(0, 0, w, h) }

  const mode = sketch.mode || 'live'
  const frameCount = Math.max(4, Math.min(6, Number(sketch.frameCount) || 4))
  const cols = frameCount > 4 ? 3 : 2
  const rows = 2
  const cw = w / cols, ch = h / rows

  if (mode === 'frames') {
    for (let i = 0; i < frameCount; i++) {
      const col = i % cols, row = Math.floor(i / cols)
      const active = options.interactive && i === (options.activeFrame || 0)
      if (active) {
        ctx.fillStyle = 'rgba(31, 58, 77, 0.08)'
        ctx.fillRect(col * cw, row * ch, cw, ch)
      }
      ctx.strokeStyle = active ? '#1f3a4d' : 'rgba(0,0,0,0.22)'
      ctx.lineWidth = active ? 3 : 1.5
      ctx.strokeRect(col * cw, row * ch, cw, ch)
      ctx.fillStyle = '#1f3a4d'
      ctx.font = 'bold 16px sans-serif'
      ctx.fillText(String(i + 1), col * cw + 10, row * ch + 22)
    }
  } else if (mode === 'map') {
    ctx.strokeStyle = 'rgba(0,0,0,0.12)'
    ctx.lineWidth = 1.5
    ctx.beginPath()
    ctx.moveTo(w * 0.5, 0); ctx.lineTo(w * 0.5, h)
    ctx.moveTo(0, h * 0.5); ctx.lineTo(w, h * 0.5)
    ctx.stroke()
  }

  const strokes = (sketch.strokes || []).filter(s => mode !== 'live' || playingMs < 0 || (s.atMs || 0) <= playingMs)
  const extra = options.draftStroke ? [options.draftStroke] : []
  for (const s of [...strokes, ...extra]) {
    const pts = s.points || []
    if (!pts.length) continue
    const col = (s.frame || 0) % cols, row = Math.floor((s.frame || 0) / cols)
    const mapX = p => mode === 'frames' ? col * cw + p[0] * cw : p[0] * w
    const mapY = p => mode === 'frames' ? row * ch + p[1] * ch : p[1] * h
    ctx.strokeStyle = SKETCH_COLORS[s.color || 0] || SKETCH_COLORS[0]
    ctx.fillStyle = ctx.strokeStyle
    ctx.lineWidth = 4
    ctx.lineCap = 'round'
    ctx.lineJoin = 'round'
    if (pts.length === 1) {
      ctx.beginPath()
      ctx.arc(mapX(pts[0]), mapY(pts[0]), 3, 0, Math.PI * 2)
      ctx.fill()
      continue
    }
    ctx.beginPath()
    ctx.moveTo(mapX(pts[0]), mapY(pts[0]))
    for (let i = 1; i < pts.length; i++) ctx.lineTo(mapX(pts[i]), mapY(pts[i]))
    ctx.stroke()
  }

  if (mode === 'map') {
    const pins = sketch.pins || []
    const activePin = playingMs > 0
      ? pins.filter(p => (p.atMs || 0) > 0 && p.atMs <= playingMs).sort((a, b) => b.atMs - a.atMs)[0]
      : null
    for (const pin of pins) {
      const px = pin.x * w, py = pin.y * h
      const isAct = activePin && activePin.id === pin.id
      if (isAct) {
        ctx.fillStyle = 'rgba(179, 90, 54, 0.30)'
        ctx.beginPath(); ctx.arc(px, py, 20, 0, Math.PI * 2); ctx.fill()
      }
      ctx.fillStyle = isAct ? '#b35a36' : '#1f3a4d'
      ctx.beginPath(); ctx.arc(px, py, 10, 0, Math.PI * 2); ctx.fill()
      ctx.fillStyle = '#ffffff'
      ctx.beginPath(); ctx.arc(px, py, 3.5, 0, Math.PI * 2); ctx.fill()
      ctx.fillStyle = '#1f2933'
      ctx.font = '14px sans-serif'
      ctx.textAlign = 'center'
      ctx.fillText(pin.label, Math.max(40, Math.min(w - 40, px)), Math.min(h - 8, py + 26))
    }
    ctx.textAlign = 'start'
  }
}

/** The page where someone draws a story from their life and talks about it. With ?for=guide that is the guide, and the learner tells it back afterwards (theirs.js). Everything it needs from the app comes in with `kit`. */
export async function sketchPage({ tr, quiet, page, button, link, chip, scripts, speak, go, web, here, signal }) {
  const mine = here(), theirs = new URLSearchParams(location.search).get('for') === 'guide'
  const prompts = web.lifePrompts()
  const urls = []
  const revokeAll = () => { while (urls.length) { try { URL.revokeObjectURL(urls.pop()) } catch {} } }
  let activeRec = null, activeStream = null
  const stopRec = () => { if (activeRec && activeRec.state !== 'inactive') { try { activeRec.stop() } catch {} } activeRec = null; activeStream?.getTracks().forEach(t => t.stop()); activeStream = null }
  signal.addEventListener('abort', () => { stopRec(); revokeAll() })

  const asked = new URLSearchParams(location.search).get('q')
  let selectedPrompt = prompts.find(p => p.id === asked) || prompts[0] || null
  let mode = selectedPrompt?.mode || 'live'
  let activeColor = 0, activeFrame = 0, frameCount = 4
  let strokes = [], pins = [], draftStroke = null
  let draftBlob = null, draftName = '', draftSeconds = 0, recOn = false, recStartMs = 0

  const promptBox = h('div', { class: 'row' })
  const promptCard = h('section', { class: 'panel soft' })
  const modeBox = h('div', { class: 'row' })
  const subBox = h('div', { class: 'row' })
  const pinInput = h('input', { type: 'text', maxlength: '24', 'aria-label': tr('Pin label'), placeholder: tr('Pin label') })
  const pinRow = h('div', { class: 'row' })
  const colorBox = h('div', { class: 'row' })
  const canvas = h('canvas', { class: 'sketch-canvas', width: '640', height: '480' })
  const titleEl = h('input', { type: 'text', maxlength: '80', 'aria-label': tr('Story title'), placeholder: tr('Story title') })
  const speakerEl = h('input', { type: 'text', maxlength: '40', 'aria-label': tr('Speaker'), placeholder: tr('Speaker') })
  const fileEl = h('input', { type: 'file', accept: 'audio/*', 'aria-label': tr('Choose audio file') })
  const draftAudioBox = h('div', { class: 'play' })
  const statusEl = h('p', { class: 'quiet', role: 'status' })
  const savedBox = h('div', { class: 'play' })

  const sketchObj = () => ({ mode, promptId: selectedPrompt?.id || '', frameCount, strokes, pins, ...(theirs && { byGuide: true }) })
  const repaint = () => renderSketchCanvas(canvas, sketchObj(), -1, { interactive: true, activeFrame, draftStroke })

  function drawControls() {
    promptBox.replaceChildren(...prompts.map(p => {
      const s = web.settings(), label = s.ur && !s.hindiFirst ? p.line.ur : p.line.hi
      const b = chip(label, selectedPrompt?.id === p.id, () => {
        selectedPrompt = p; mode = p.mode || 'live'
        if (mode === 'map' && !pins.length) pins = MAP_TEMPLATES.home.map(x => ({ ...x }))
        drawControls(); repaint()
      }, s.ur && !s.hindiFirst ? 'ur' : 'hi')
      b.setAttribute('data-prompt-id', p.id)
      return b
    }))
    promptCard.replaceChildren(...(selectedPrompt ? [
      scripts(selectedPrompt.line, { en: !web.settings().only }),
      ...selectedPrompt.cues.map(c => scripts(c, { en: false })),
    ] : []))
    modeBox.replaceChildren(
      chip(tr('Draw as you go'), mode === 'live', () => { mode = 'live'; drawControls(); repaint() }),
      chip(tr('Story frames'), mode === 'frames', () => { mode = 'frames'; drawControls(); repaint() }),
      chip(tr('Setting map'), mode === 'map', () => {
        mode = 'map'
        if (!pins.length) pins = MAP_TEMPLATES.home.map(x => ({ ...x }))
        drawControls(); repaint()
      }),
    )
    if (mode === 'frames') {
      subBox.replaceChildren(...Array.from({ length: frameCount }, (_, i) =>
        chip(String(i + 1), activeFrame === i, () => { activeFrame = i; drawControls(); repaint() })))
      pinRow.replaceChildren()
      colorBox.replaceChildren(
        chip(tr('Ink blue'), activeColor === 0, () => { activeColor = 0; drawControls() }),
        chip(tr('Clay red'), activeColor === 1, () => { activeColor = 1; drawControls() }),
        chip(tr('Leaf green'), activeColor === 2, () => { activeColor = 2; drawControls() }),
      )
    } else if (mode === 'map') {
      subBox.replaceChildren(
        ...[['home', 'Home'], ['bazaar', 'Bazaar'], ['village', 'Village']].map(([k, l]) =>
          button(tr(l), () => { pins = MAP_TEMPLATES[k].map(x => ({ ...x })); repaint() }, 'edge')))
      pinRow.replaceChildren(pinInput)
      colorBox.replaceChildren()
    } else {
      subBox.replaceChildren()
      pinRow.replaceChildren()
      colorBox.replaceChildren(
        chip(tr('Ink blue'), activeColor === 0, () => { activeColor = 0; drawControls() }),
        chip(tr('Clay red'), activeColor === 1, () => { activeColor = 1; drawControls() }),
        chip(tr('Leaf green'), activeColor === 2, () => { activeColor = 2; drawControls() }),
      )
    }
  }

  function normPt(e) {
    const r = canvas.getBoundingClientRect()
    const nx = Math.max(0, Math.min(1, (e.clientX - r.left) / Math.max(1, r.width)))
    const ny = Math.max(0, Math.min(1, (e.clientY - r.top) / Math.max(1, r.height)))
    if (mode === 'frames') {
      const cols = frameCount > 4 ? 3 : 2, cw = 1 / cols, ch = 0.5
      const fc = activeFrame % cols, fr = Math.floor(activeFrame / cols)
      return [Math.max(0, Math.min(1, (nx - fc * cw) / cw)), Math.max(0, Math.min(1, (ny - fr * ch) / ch))]
    }
    return [nx, ny]
  }
  let drawingOn = false
  canvas.addEventListener('pointerdown', e => {
    if (mode === 'map') {
      const r = canvas.getBoundingClientRect()
      const nx = Math.max(0, Math.min(1, (e.clientX - r.left) / Math.max(1, r.width)))
      const ny = Math.max(0, Math.min(1, (e.clientY - r.top) / Math.max(1, r.height)))
      const hit = pins.find(p => Math.hypot(p.x - nx, p.y - ny) <= 0.1)
      const atMs = recOn ? Math.max(1, Date.now() - recStartMs) : 0
      if (hit && recOn) { hit.atMs = atMs; repaint() }
      else if (pinInput.value.trim()) {
        pins = [...pins, { id: `pin_${Date.now()}_${pins.length}`, label: pinInput.value.trim(), x: nx, y: ny, atMs }]
        pinInput.value = ''; repaint()
      }
      return
    }
    drawingOn = true
    canvas.setPointerCapture?.(e.pointerId)
    const atMs = recOn ? Math.max(0, Date.now() - recStartMs) : 0
    draftStroke = { color: activeColor, frame: activeFrame, atMs, points: [normPt(e)] }
    repaint()
  })
  canvas.addEventListener('pointermove', e => {
    if (!drawingOn || !draftStroke) return
    draftStroke.points.push(normPt(e))
    repaint()
  })
  const endStroke = () => {
    if (!drawingOn) return
    drawingOn = false
    if (draftStroke && draftStroke.points.length) strokes = [...strokes, draftStroke]
    draftStroke = null
    repaint()
  }
  canvas.addEventListener('pointerup', endStroke)
  canvas.addEventListener('pointercancel', endStroke)

  fileEl.addEventListener('change', () => {
    const f = fileEl.files?.[0]
    if (f) { draftBlob = f; draftSeconds = 0; draftName = f.name; drawDraftAudio() }
  })
  function drawDraftAudio() {
    if (!draftBlob) { draftAudioBox.replaceChildren(); return }
    const u = URL.createObjectURL(draftBlob); urls.push(u)
    draftAudioBox.replaceChildren(h('p', { class: 'quiet' }, draftName || tr('Import audio')), h('audio', { controls: true, src: u }))
  }
  const recBtn = button(tr('Record a story'), async () => {
    if (recOn) { stopRec(); return }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true })
      const chunks = []
      activeStream = stream
      const mr = new MediaRecorder(stream)
      activeRec = mr; recOn = true; recStartMs = Date.now()
      mr.ondataavailable = e => { if (e.data?.size) chunks.push(e.data) }
      mr.onstop = () => {
        recOn = false; stream.getTracks().forEach(t => t.stop())
        if (signal.aborted) return
        const b = new Blob(chunks, { type: mr.mimeType || 'audio/webm' })
        if (b.size > 0) { draftBlob = b; draftSeconds = (Date.now() - recStartMs) / 1000; draftName = ''; statusEl.textContent = '' } else statusEl.textContent = tr('Nothing was recorded this time.')
        recBtn.textContent = tr('Record a story'); drawDraftAudio()
      }
      recBtn.textContent = tr('Stop recording'); mr.start()
    } catch {
      recOn = false; statusEl.textContent = tr('Could not open the microphone.')
    }
  }, 'tonal', 'mic')

  async function drawSaved() {
    const rows = (await listSketches()).filter(r => !r.sketch?.byGuide)
    if (mine !== here() || signal.aborted) return
    if (!rows.length) { savedBox.replaceChildren(quiet('No sketches saved here yet.')); return }
    savedBox.replaceChildren(...rows.map(item => {
      const cv = h('canvas', { class: 'sketch-canvas', width: '640', height: '480' })
      renderSketchCanvas(cv, item.sketch, -1)
      let audio = null
      if (item.blob) {
        const u = URL.createObjectURL(item.blob); urls.push(u)
        audio = h('audio', { controls: true, src: u })
        audio.addEventListener('timeupdate', () => renderSketchCanvas(cv, item.sketch, audio.currentTime * 1000))
        audio.addEventListener('ended', () => renderSketchCanvas(cv, item.sketch, -1))
      }
      return h('section', { class: 'panel', 'data-sketch-id': item.id },
        h('h3', {}, item.title),
        item.speaker && h('p', { class: 'quiet' }, item.speaker),
        cv,
        audio,
        button(tr('Delete sketch'), async () => { await deleteSketch(item.id); drawSaved() }, 'danger'))
    }))
  }

  const saveBtn = button(tr('Save sketch story'), async () => {
    const t = titleEl.value.trim()
    if (theirs ? !t || !draftBlob || recOn : !t || (!draftBlob && !strokes.length && !pins.length)) {
      statusEl.textContent = theirs ? tr('Give it a title and record the story first.') : tr('Please enter a title and draw or add audio.')
      return
    }
    const id = `private_sk_${Date.now()}_${Math.random().toString(16).slice(2, 8)}`
    await saveSketch({
      id,
      seconds: draftSeconds,
      title: t,
      speaker: speakerEl.value.trim(),
      promptId: selectedPrompt?.id || '',
      blob: draftBlob,
      mimeType: draftBlob?.type || 'audio/webm',
      createdAt: Date.now(),
      sketch: sketchObj(),
    })
    if (theirs) return go(`/theirs?n=${id}`, true)
    web.finished('sketched', selectedPrompt?.id || 'own')
    strokes = []; pins = []; draftBlob = null; draftName = ''; titleEl.value = ''; speakerEl.value = ''; fileEl.value = ''; statusEl.textContent = ''
    drawDraftAudio(); repaint(); await drawSaved()
  }, 'main')

  page({ title: theirs ? tr("Your guide's story, in drawings") : tr('Sketch a life story'), back: theirs ? '/theirs' : '/' },
    quiet('Saved on this browser only. Never uploaded.'),
    theirs && h('section', { class: 'panel soft' }, h('h3', {}, tr('For your guide')), scripts(web.mine.guideDraws(), { big: true }), speak(web.mine.guideDraws())),
    theirs && quiet('Help with the drawing, and ask about what you see. These questions can get a story going.'),
    h('h2', {}, tr('Choose a story prompt')),
    promptBox,
    promptCard,
    modeBox,
    subBox,
    pinRow,
    colorBox,
    canvas,
    h('div', { class: 'row' },
      button(tr('Undo'), () => { if (mode === 'map') pins = pins.slice(0, -1); else strokes = strokes.slice(0, -1); repaint() }, 'edge'),
      button(tr('Clear'), () => { if (mode === 'map') pins = []; else strokes = []; repaint() }, 'edge')),
    h('section', { class: 'panel soft' },
      titleEl,
      speakerEl,
      h('div', { class: 'row' }, recBtn),
      h('label', {}, tr('Import audio'), fileEl),
      draftAudioBox,
      statusEl,
      saveBtn),
    theirs ? false : [link(tr("Your guide's story, in drawings"), '/theirs', 'edge'), h('h2', {}, tr('Saved on this device only')), savedBox])
  drawControls(); repaint(); if (!theirs) await drawSaved()
}
