// "Look closely, then talk it over": quick notes of what somebody saw somewhere, and what one person after another says it meant.
// The rules are the app's (Noticing in the core). The notes have a place of their own in this browser, which no backup takes, and their sounds and photos are beside the learner's others.
import { h } from './dom.js'
import * as tape from './tape.js'
import * as photo from './photos.js'

/** Makes these pages, out of the pieces that all pages are made of (app.js) and those of own.js and helper.js. */
export default function pages(kit, { own, at, play, entry, list, surely, written, hold, talking, recording, oneOf, adding, FAILED, NOTHING, FULL }) {
  const { tr, quiet, page, button, link, chip, scripts, speak, lost, go, hush } = kit, TITLE = 'Look closely, then talk it over', HOME = '/noticing'
  const KEPT = () => quiet('Your notes, drawings and photos stay on this device only, and out of every backup.'), paper = label => h('canvas', { class: 'sketch-canvas', width: '640', height: '480', role: 'img', 'aria-label': label })
  let draws = null   // what draws the drawings (sketches.js), once one is needed
  /** Opens a page once what it needs is here. */
  async function open(act) {
    const mine = location.href, id = +at().get('n'); let rows = null
    try { [rows] = await Promise.all([hold(), kit.load.noticing(), kit.load.interviews()]); const s = id && own().sight(id); if (s) { await photo.ready(s.notes.filter(n => n.sort === 'photo').map(n => n.what)); if (s.notes.some(n => n.sort === 'drawing')) draws ??= await kit.sketches() } } catch { rows = null }
    if (mine !== location.href) return
    if (!rows) return page({ title: tr(TITLE), back: '/practise/speaking' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => open(act), 'main'))
    return act(rows, id)
  }

  /** One note. [remove] takes it out, where it can be. */
  function note(s, n, signal, remove) {
    const body = h('div', { class: 'part grow' })
    if (n.sort === 'seen' || n.sort === 'wonder') body.append(written(n.what))
    else if (n.sort === 'photo') body.append(h('img', { src: photo.address(n.what), alt: tr('Your photo'), class: 'leaf photo', onerror: e => e.target.classList.add('blank') }))
    else if (n.sort === 'drawing') { const c = paper(tr('Your drawing')); draws.renderSketchCanvas(c, JSON.parse(n.what)); body.append(c) }
    else tape.find(n.sound).then(b => { if (!signal.aborted) body.append(b ? play(b, signal, { seconds: n.sound.seconds }) : quiet("This recording isn't in this browser.")) })
    return h('div', { class: 'panel', 'data-note': n.sort }, h('div', { class: 'row' }, body, remove && button(tr('Remove'), remove)))
  }
  const shed = n => n.sort === 'voice' ? tape.drop(n.what).catch(() => {}) : n.sort === 'photo' ? photo.drop([n.what]) : null

  const noticing = () => open((rows, id) => {
    if (id) return own().sight(id) ? sight(rows, id) : lost()
    const a = own().sights(), begin = t => { const n = own().sightBegin(t); if (n) go(`${HOME}?n=${n}`) }
    page({ title: tr(TITLE), back: '/practise/speaking' }, quiet('Sit somewhere for ten minutes and note everything you see. Describe it to someone who knows the place, and let them tell you what was going on.'),
      adding(tr('Where are you?'), a.most, begin), list(a.all.map(s => entry(`${HOME}?n=${s.id}`, s.place, s.sub))),
      h('h2', {}, tr('Good places to sit')), h('div', { class: 'row' }, a.places.map(t => button(t, () => begin(t), 'chip'))), KEPT())
  })

  /** One place the learner watched: taking notes, and afterwards what people said about it. */
  function sight(rows, id) {
    const signal = kit.signal(), notes = h('div', { class: 'part' }), wonders = h('div', { class: 'part' }), ways = h('div', { class: 'part' }), problem = h('p', { class: 'hide', role: 'alert' }), foot = h('div', { class: 'play' }), s = own().sight(id)
    const warn = text => { problem.textContent = tr(text); problem.classList.remove('hide') }, calm = () => problem.classList.add('hide')
    let rec = null, busy = false
    const add = (sort, what, seconds = 0) => { const ok = own().sightNote(id, sort, what, seconds); draw(); return ok }
    const field = (box, label, sort) => adding(tr(label), s.most, t => { add(sort, t); box.querySelector('input')?.focus() })
    const file = h('input', { type: 'file', accept: 'image/*', multiple: true, class: 'hide', 'aria-label': tr('Add photos'), onchange: async () => {
      const some = [...file.files]; file.value = ''; if (!some.length) return; calm()
      const [names, failed] = await photo.keep(some.slice(0, own().sight(id).room.photo), x => own().photoName(x)); await photo.drop(names.filter(n => !own().sightNote(id, 'photo', n, 0))); if (signal.aborted) return
      draw(); if (failed) warn("Some of the photos couldn't be read.")
    } })
    async function talk() {
      if (busy) return; busy = true; hush(); tape.hush(); calm(); const count = h('p', { class: 'clock', role: 'timer' }, '0:00')
      try { rec = await tape.record({ signal, most: own().sightSeconds(), tick: t => { count.textContent = tape.clock(t) } }) } catch { busy = false; return warn(FAILED) }
      talking(true); ways.replaceChildren(count, button(tr('Stop recording'), () => rec.stop(), 'main', 'stop'))
      const take = await rec.take; rec = null; busy = false
      // What was said before the page was left is kept too.
      if (take) try { const name = own().sightSound(id); await tape.keep(name, take, own().sight(id).day); if (!own().sightNote(id, 'voice', name, Math.max(1, take.seconds))) await tape.drop(name) } catch { if (!signal.aborted) warn(FULL) }
      if (signal.aborted) return; talking(false); draw(); if (!take) warn(NOTHING)
    }
    async function sketch() {
      try { draws ??= await kit.sketches() } catch { return warn('Check the connection and try again.') } if (signal.aborted) return; calm()
      const canvas = paper(tr('Your drawing')), colours = h('div', { class: 'row' }); let strokes = [], now = null, colour = 0
      const undo = button(tr('Undo'), () => { strokes = strokes.slice(0, -1); paint() }, 'edge'), keep = button(tr('Keep it'), () => add('drawing', JSON.stringify({ mode: 'live', strokes })), 'main')
      const paint = () => { draws.renderSketchCanvas(canvas, { mode: 'live', strokes }, -1, { draftStroke: now }); undo.disabled = keep.disabled = !strokes.length }
      const pens = () => colours.replaceChildren(...[tr('Ink blue'), tr('Clay red'), tr('Leaf green')].map((c, i) => chip(c, i === colour, () => { colour = i; pens() })))
      const point = e => { const r = canvas.getBoundingClientRect(), to = (v, all) => Math.max(0, Math.min(1, v / Math.max(1, all))); return [to(e.clientX - r.left, r.width), to(e.clientY - r.top, r.height)] }
      const over = () => { if (now) strokes = [...strokes, now]; now = null; paint() }
      canvas.addEventListener('pointerdown', e => { canvas.setPointerCapture?.(e.pointerId); now = { color: colour, frame: 0, atMs: 0, points: [point(e)] }; paint() }); canvas.addEventListener('pointermove', e => { if (now) { now.points.push(point(e)); paint() } }); canvas.addEventListener('pointerup', over); canvas.addEventListener('pointercancel', over)
      pens(); paint(); ways.replaceChildren(colours, canvas, h('div', { class: 'row' }, undo, button(tr('Cancel'), draw, 'plain')), keep)
    }
    function draw() {
      const s = own().sight(id), all = kind => s.notes.filter(n => kind === (n.sort === 'wonder')).map(n => note(s, n, signal, () => { const out = own().sightDrop(id, n.n); shed(out); draw() }))
      if (!busy) ways.replaceChildren(h('div', { class: 'row' }, ...[s.room.voice > 0 && button(tr('Say it'), talk, 'edge', 'mic'), s.room.drawing > 0 && button(tr('Draw it'), sketch, 'edge'), s.room.photo > 0 && button(tr('Add photos'), () => file.click(), 'edge')].filter(Boolean)))
      notes.replaceChildren(...all(false)); wonders.replaceChildren(...all(true)); foot.replaceChildren(...s.next ? [link(s.next, `/explained?n=${id}`, 'main')] : [])
    }
    const seen = h('div', {}), wonder = h('div', {}); seen.append(field(seen, 'What do you see or hear?', 'seen')); wonder.append(field(wonder, 'A guess or a question', 'wonder'))
    page({ title: s.place, back: HOME, bottom: foot }, s.asked.length > 0 && people(rows, id, signal),
      h('h2', {}, tr('What do you notice?')), quiet('Put down what you see and hear, and not yet what you think it means.'), seen, ways, file, problem, quiet("Ask before you take a photo of anyone. If they'd rather not, draw it."), notes,
      h('h3', {}, tr('Something to look for')), oneOf(s.watch, tr('Something else to look for')),
      h('h2', {}, tr('What do you wonder about?')), quiet("Guesses and questions go here. They stay out of the way until you've described what you saw."), wonder, wonders, KEPT(),
      surely(tr('Delete these notes'), tr('Your drawings and photos here go too. What people told you stays among your recordings.'), tr('Delete'), async () => { await Promise.all(own().sightForget(id).map(shed)); go(HOME, true) })); draw()
  }
  /** What each person said was going on, and from the second on, where they agree. */
  function people(rows, id, signal) {
    const box = h('div', { class: 'part' }), draw = () => {
      const s = own().sight(id)
      box.replaceChildren(...s.asked.length ? [h('h2', {}, tr('What people told you')), ...s.asked.map(a => { const row = rows.get(a.story); return h('div', { class: 'panel', 'data-asked': a.at },
        h('div', { class: 'row' }, h('div', { class: 'grow' }, h('b', { dir: 'auto' }, a.who), h('p', { class: 'quiet' }, a.when)), button(tr('Remove'), () => { own().sightUnasked(id, a.at); sight(rows, id) })), row ? play(row.blob, signal, { seconds: row.seconds }) : a.story && quiet("This recording isn't in this browser.")) }),
      s.next && quiet("One person's answer is only the first. Ask another in a day or two: someone older, or from another place."),
      s.people > 1 && h('h3', {}, tr('Where do they agree, and where not?')), s.people > 1 && oneOf(s.compare), s.people > 1 && h('label', {}, tr('A few words'), h('textarea', { rows: 3, dir: 'auto', maxlength: s.most, onchange: e => own().sightCompare(id, e.target.value) }, s.between))].filter(Boolean) : [])
    }; draw(); return box
  }

  /** One person hears what was seen, and only then says what it was. */
  const explained = () => open((rows, id) => {
    const s = own().sight(id); if (!s) return lost(); if (!s.seen) return go(`${HOME}?n=${id}`, true)
    const signal = kit.signal(), back = `${HOME}?n=${id}`, who = h('input', { type: 'text', dir: 'auto', maxlength: 40, oninput: () => look() }), others = s.others.map(o => chip(o, false, () => { who.value = o; look() }))
    const done = button(tr("I've described it"), () => { hush(); tape.hush(); hear() }, 'main'), look = () => { done.disabled = !who.value.trim(); others.forEach((c, i) => c.setAttribute('aria-pressed', String(who.value === s.others[i]))) }
    const wonders = s.notes.filter(n => n.sort === 'wonder'), hear = () => recording({ title: tr('Now they explain it'), back, called: s.place, ask: s.ask, how: tr("Let them say what was going on, from beginning to end. Keep your own guesses to yourself until they've finished."), apart: 'sight', who: who.value.trim(),
      more: h('div', { class: 'part' }, wonders.length > 0 && [h('h3', {}, tr('What you wondered about')), wonders.map(n => note(s, n, signal))], h('h3', {}, tr("To ask when they've finished")), oneOf(s.more)),
      keep: (story, name) => { own().sightAsked(id, name.trim() || who.value, story); go(back, true) } })
    page({ title: tr('Say what you saw'), back, bottom: done }, h('p', { class: 'panel' }, tr("Describe it from beginning to end, and explain nothing. If you don't know what something is called, say what it looks like.")),
      s.asked.length > 0 && quiet("Don't say what others have told you about it, or they may just agree."), h('label', {}, h('b', {}, tr('Who are you telling?')), who), others.length > 0 && h('div', { class: 'row' }, others),
      h('h3', {}, tr('To begin with')), h('div', { class: 'panel soft' }, scripts(s.begin), speak(s.begin)), h('h3', {}, tr('What you noticed')), s.notes.filter(n => n.sort !== 'wonder').map(n => note(s, n, signal)),
      h('h3', {}, tr('Ways to say it')), oneOf(s.describe, tr('Another way to say it')), wonders.length > 0 && quiet("What you wonder about comes up once they've heard it all.")); look()
  })
  return { noticing, explained }
}
