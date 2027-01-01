// Lists that show how people divide up their life: begun from something heard, filled in with one person after another, and given the name they have for it.
// The rules are the app's (LifeLists in the core).
import { h, icon } from './dom.js'

/** Makes these pages, out of the pieces that all pages are made of (app.js) and those of own.js. */
export default function pages(kit, { own, at, play, entry, list, surely, hold, says }) {
  const { tr, quiet, page, button, chip, lost, go, hush } = kit, HOME = '/lifelists', PRIVATE = () => quiet('This stays with your progress in this browser and in your backups. Leave out names and anything private.')
  const ticks = all => h('p', { class: 'ticks' }, all.map(s => h('span', { class: s.on ? 'bit on' : 'bit' }, s.on ? '✓ ' : '', s.label, s.on && h('span', { class: 'sr' }, ', ' + tr('Done')))))
  const field = (label, add) => { const text = h('input', { type: 'text', dir: 'auto', maxlength: own().lifeMost, 'aria-label': tr(label), placeholder: tr(label) })
    return h('form', { class: 'row adding', onsubmit: e => { e.preventDefault(); if (text.value.trim()) add(text.value) } }, text, h('button', { class: 'tonal' }, tr('Add'))) }
  /** Plays the moment in which something on the list was first mentioned. */
  function mentioned(heard, rows) {
    const blob = heard && rows.get(heard.story.id)?.blob; if (!blob) return null
    const all = play(blob, kit.signal(), { seconds: heard.story.seconds })
    return h('div', { class: 'panel' }, quiet('Where you heard it'), h('b', { dir: 'auto' }, heard.story.title), button(tr('Play this part'), () => all.play(heard.from, heard.to), 'tonal', 'play'), all)
  }
  const ties = (chosen, choose) => { const all = own().lifeTies(), says = h('p', {}), chips = all.map(t => chip(t.label, false, () => look(t.id, true))), look = (id, tapped) => { chips.forEach((c, i) => c.setAttribute('aria-pressed', String(all[i].id === id))); says.textContent = all.find(t => t.id === id).example; if (tapped) choose(id) }
    look(chosen); return h('div', { class: 'part', role: 'group', 'aria-label': tr('How do they belong together?') }, h('div', { class: 'row' }, chips), says) }

  async function lifelists() {
    const mine = location.href, title = tr('Lists of life'), back = '/practise/speaking'; let rows
    try { [rows] = await Promise.all([hold(), kit.load.lifelists(), kit.load.interviews()]) } catch { return mine === location.href && page({ title, back }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), lifelists, 'main')) }
    if (mine !== location.href) return
    if (at().get('n')) return one(at().get('n'), rows)
    const from = at().get('from') ?? '', source = own().lifeHeard(from), all = own().lifeLists(), ready = kit.web().interviews().filter(g => g.kind === 'lists'); let tie = own().lifeTies()[0].id
    const about = h('input', { type: 'text', dir: 'auto', maxlength: own().lifeMost, value: source?.about ?? '', oninput: () => look() }), start = button(tr('Start this list'), () => { const id = own().lifeBegin(about.value, tie, Date.now(), from); if (id) { hush(); go(`${HOME}?n=${id}`) } }, 'main'), look = () => { start.disabled = !about.value.trim() }; look()
    const fresh = [h('h2', {}, tr('Start a list')), mentioned(source?.heard, rows), h('label', {}, tr('What is it a list of?'), about), h('h3', {}, tr('How do they belong together?')), ties(tie, t => { tie = t }), start]
    const old = all.length > 0 && list(all.map(l => h('li', {}, h('a', { class: 'card', href: `${HOME}?n=${l.id}` }, h('span', { class: 'part tight' }, h('b', { dir: 'auto' }, l.title), h('span', { class: 'quiet' }, l.sub), ticks(l.steps))))))
    page({ title, back }, source ? [fresh, old && h('h2', {}, tr('Your lists')), old] : [quiet("Someone says that after supper they read or play cards. What else do people do then? Ask one person after another, and you'll see how they divide up their life."), old, fresh,
      h('h2', {}, tr('Questions to begin with')), list(ready.map(g => entry(`/interview/${g.id}`, g.title, '', g.done)))], PRIVATE())
  }
  /** One list: what is on it and who said so, what to ask next, and what people call all of it. */
  function one(id, rows) {
    let by = Infinity, tying = false
    if (!own().lifeList(id, 0)) return lost()
    const redo = (act, focus) => (...a) => { hush(); act(...a); draw(); if (focus) document.querySelector(`[data-add=${focus}] input`)?.focus({ preventScroll: true }) }
    const adding = (name, label, act) => { const f = field(label, redo(act, name)); f.dataset.add = name; return f }
    const off = (what, act) => h('button', { type: 'button', class: 'edge', 'aria-label': `${tr('Remove')}: ${what}`, onclick: redo(act) }, tr('Remove'))
    function draw() {
      const l = own().lifeList(id, Math.min(by, 1e6)); by = l.who
      page({ title: tr('Lists of life'), back: HOME }, h('h2', { dir: 'auto' }, l.title), l.title !== l.about && h('p', { class: 'quiet', dir: 'auto' }, tr('You began it as: %s', l.about)), ticks(l.steps), l.next && h('b', { class: 'next' }, tr('Next: %s', l.next)), mentioned(l.heard, rows),
        tying ? ties(l.tie, redo(t => { own().lifeTie(id, t); tying = false })) : h('div', { class: 'row' }, h('span', { class: 'grow' }, own().lifeTies().find(t => t.id === l.tie)?.label), button(tr('Change'), redo(() => { tying = true }))),
        h('h2', {}, tr('On the list: %d', l.items.length)), !l.items.length && quiet('Put down what they mentioned, in any script.'),
        l.items.length > 0 && h('ul', { class: 'list' }, l.items.map((i, n) => h('li', { class: 'row', 'data-item': n }, h('span', { class: 'grow' }, `${n + 1}. `, h('b', { dir: 'auto' }, i.text), i.by && h('span', { class: 'quiet', dir: 'auto' }, ' · ' + i.by)),
          l.ordered && n > 0 && h('button', { type: 'button', class: 'edge', 'aria-label': tr('Move %s earlier', i.text), onclick: redo(() => own().lifeEarlier(id, n)) }, '↑'), off(i.text, () => own().lifeDrop(id, n))))),
        h('h2', {}, tr('Who are you asking?')), h('div', { class: 'row' }, l.people.map((p, n) => chip(p, n === l.who, redo(() => { by = n })))), adding('who', 'Someone else, without their name', t => { by = own().lifeAsk(id, t) }), l.who > 0 && l.items.length > 0 && quiet('Read them the list first. Then let them add to it.'),
        adding('item', 'Something they added', t => own().lifeAdd(id, t, by)), l.who > 0 && button(tr("I didn't ask them"), redo(() => { own().lifeUnask(id, by); by = 0 })), says(l.more),
        kit.link(tr('Record in Studio'), '/studio', 'edge'),
        l.naming && [h('h2', {}, tr('What is all of it called?')), quiet("Read them the whole list and ask. Their word for it may not be the one you'd choose."), says(l.name), l.names.length > 1 && quiet('Tap the one that most people use.'),
          l.names.map(n => h('div', { class: 'row', 'data-name': n }, h('span', { class: 'grow' }, chip(n, n === l.title, redo(() => own().lifeChoose(id, n)))), off(n, () => own().lifeUnname(id, n)))), adding('name', 'What they call it', t => own().lifeName(id, t)),
          !l.names.length && h('div', { class: 'row' }, chip(tr('They have no one word for it'), l.nameless, redo(() => own().lifeNameless(id, !l.nameless)))), h('h2', {}, tr('To go further')), says(l.differ)],
        PRIVATE(), surely(tr('Delete this list'), tr('Everything on it goes. Recordings stay.'), tr('Delete'), () => { hush(); own().lifeDelete(id); go(HOME, true) }))
    }
    draw()
  }
  return { lifelists }
}
