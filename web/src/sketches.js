// Local-only IndexedDB store and canvas renderer for Phase 2C sketch-anchored life stories.
// Nothing here ever makes a network request or leaves the browser.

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
