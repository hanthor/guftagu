// What was really going on in a recording: who they are to each other, why they say it like that, whether it was right, and what the other person would have done. What only a person can explain is kept, and comes up again.
// Behind in the core has the rules, and core/src/texts/behind.txt the questions.
import { h } from './dom.js'

/** Makes these pages, out of the pieces that all pages are made of (app.js). */
export default function pages(kit, { at, entry, list, typed, surely, own, hold, play, PRIVATE }) {
  const { tr, k, quiet, page, button, link, chip, scripts, speak, lost, go, hush, timed } = kit
  const TITLE = k('What was really going on?'), ASK = k('Ask a friend'), TOP = '/behind', LIST = '/askfriend', main = () => document.querySelector('main')
  const small = text => h('p', { class: 'quiet', dir: 'auto' }, text), named = r => r.title || kit.name(r.recording ?? r.id) || tr("A recording that isn't here any more")
  const from = a => tr('From: %s', named(a))
  /** Opens a page once the questions, and the names of this browser's own recordings, are here. */
  const ready = (title, back, open) => async function again() {
    const here = location.href; let failed = false
    try { await Promise.all([kit.load.behind(), hold()]) } catch { failed = true }
    if (here !== location.href) return
    return failed ? page({ title: tr(title), back }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), again, 'main')) : open(at().get('n'))
  }
  /** The sound of an own recording, or null if it's gone. */
  const blobOf = async id => { try { return (await (await kit.studio()).listStories()).find(r => r.id === id)?.blob ?? null } catch { return null } }

  function start() {
    const a = own().behind()
    page({ title: tr(TITLE), back: '/practise/speaking' }, h('p', {}, tr('You followed the words. Now talk about the people: your guide or a friend knows things that no dictionary has.')),
      a.any && list([entry(LIST, tr('What to ask a friend'), tr('To ask a friend: %d', a.open), !a.open)]),
      h('h2', {}, tr("Recordings you've heard")), a.recent.length ? list(a.recent.map(r => entry(`${TOP}?n=${r.id}`, named(r), r.sub, r.done))) : quiet("Once you've heard a recording to the end, you can talk it over here."),
      h('h2', {}, tr('Something you heard elsewhere')), quiet('In a film, on the radio, or from people beside you on the bus.'), list(a.kinds.map(x => entry(`${TOP}?n=${x.id}`, x.label, x.sub))))
  }

  async function talk(of) {
    const a = own().behindOf(of); if (!a) return lost()
    const here = location.href, blob = a.own && await blobOf(of); if (here !== location.href) return
    const [time, to] = timed(), rec = a.elsewhere ? '' : of; kit.leave(time)
    let kind = a.kind, step = 0, what = '', place = 0
    const count = small(''), told = h('p', { role: 'status', class: 'quiet' }), counted = () => { const n = own().askCount(rec); count.textContent = rec && n ? tr('On your list from this recording: %d', n) : '' }
    const keep = s => { if (own().askKeep(rec, '', '', s)) { told.textContent = tr('On your list. It comes up again another day.'); counted() } }, label = tr('Ask a friend about this place')
    /** The recording, and the way to keep the place they're at. Each page stops listening to the one before, so it is made again for each. */
    function sound() {
      const signal = kit.signal(); if (blob) return h('div', { class: 'panel' }, play(blob, signal, { seconds: a.seconds, mark: { label, act: keep } }), told)
      const mark = button(label, () => keep(place), 'edge'); mark.disabled = place <= 0; kit.sound.watch(p => { if (p.id === of && p.state === 'playing') { place = p.at; mark.disabled = place <= 0 } }, signal)
      return h('div', { class: 'panel' }, kit.bar(of, 0, a.seconds, { whole: true, signal }), mark, told)
    }
    function draw() {
      const sides = own().behindAsks(kind), s = sides[step], last = step === sides.length - 1, looks = []
      const ask = q => { const b = chip(tr(ASK), false, () => { const id = own().askKept(rec, q.id, what); if (id) own().unask(id); else own().askKeep(rec, q.id, what, -1); look(); counted() }), look = () => b.setAttribute('aria-pressed', String(own().askKept(rec, q.id, what) > 0)); look(); looks.push(look)
        return h('section', { class: 'panel' }, scripts(q.line), h('div', { class: 'row' }, speak(q.line), b)) }
      page({ title: tr(TITLE), back: TOP, progress: 100 * (step + 1) / sides.length, bottom: [step > 0 && button(tr('Step before'), () => to(() => { step--; draw() }), 'edge'), last ? button(tr("We've talked it over"), () => { hush(); own().behindDone(of); go(TOP) }, 'main') : button(tr('Next'), () => to(() => { step++; draw() }), 'main')].filter(Boolean) },
        a.elsewhere ? h('label', {}, tr('What did you hear, and where?'), h('input', { type: 'text', dir: 'auto', maxlength: a.most, value: what, oninput: e => { what = e.target.value; looks.forEach(f => f()) } })) : [h('h2', { dir: 'auto' }, named({ id: of, title: a.title })), sound()],
        !step && [!a.elsewhere && h('div', { class: 'row', 'data-kinds': '' }, a.kinds.map((x, i) => chip(x.label, x.id === kind, () => { kind = x.id; draw(); main().querySelectorAll('[data-kinds] .chip')[i]?.focus() }))), quiet("Take the questions that suit it and leave the rest. On your own, say aloud what you think, and keep what you can't know for a friend.")],
        h('h2', {}, s.label), s.asks.map(ask), last && adding(tr('Something else that only a person can explain'), a.long, v => { own().askKeep(rec, '', v, -1); counted() }), count)
      counted()
    }
    draw()
  }
  /** A few words to add, and the button that adds them. */
  function adding(label, most, add) {
    let text = ''; const done = button(tr('Add it'), () => { add(text); text = box.querySelector('textarea').value = ''; done.disabled = true }, 'tonal'), box = typed(label, '', v => { text = v; done.disabled = !v.trim() }, { maxlength: most, rows: 2 }); done.disabled = true
    return h('div', { class: 'part' }, box, done)
  }

  function all() {
    const rows = own().toAsk()
    page({ title: tr('What to ask a friend'), back: TOP }, quiet('Some things only a person can explain. They come up again on Today, and when you sit down with your guide.'),
      rows.length ? [list(rows.map(a => entry(`${LIST}?n=${a.id}`, a.about, `${from(a)} · ${a.how}`, a.clear))), PRIVATE()]
        : [quiet('Nothing here yet. While you talk a recording over, tap “Ask a friend” wherever neither of you knows.'), link(tr(TITLE), TOP, 'edge')])
  }
  async function one(id) {
    const first = own().askOne(id); if (!first) return lost()
    const here = location.href, blob = first.own && await blobOf(first.recording); if (here !== location.href) return
    function draw() {
      const a = own().askOne(id), signal = kit.signal(), player = !a.here ? null : blob ? play(blob, signal, { seconds: a.seconds }) : a.own ? null : kit.bar(a.recording, a.from, a.to, { whole: !a.placed, signal })
      page({ title: tr(ASK), back: LIST, bottom: [!a.clear && button(tr('Not now'), () => { hush(); own().askLater(id); go(LIST) }, 'edge'), button(a.clear ? tr("It isn't clear after all") : tr("It's clear now"), () => { own().askClear(id, !a.clear); draw(); scrollTo(0, 0) }, 'main')].filter(Boolean) },
        h('section', { class: 'panel soft' }, a.line ? [scripts(a.line), speak(a.line)] : h('b', { dir: 'auto' }, a.about), small(`${from(a)} · ${a.how}`)),
        player && [a.placed ? quiet('Play them this place') : quiet('Play it to them'), blob && a.placed && button(tr('Listen'), () => player.play(a.from, a.to), 'tonal', 'play'), player],
        typed(tr('What is it about?'), a.note, v => own().askNote(id, v), { maxlength: a.most, rows: 2 }),
        !a.clear && [h('h2', {}, tr('Ways to ask')), a.asking.map(l => h('section', { class: 'panel' }, scripts(l), speak(l)))],
        h('h2', {}, tr('What they said')), a.said.map(x => h('section', { class: 'panel' }, small(x.when), h('pre', { dir: 'auto' }, x.text))),
        !a.clear && [a.said.length > 0 && quiet("Ask somebody else too. People don't always see it the same way."), adding(tr('What they said, in a few words'), a.most, v => { own().askTold(id, v); draw() })],
        surely(tr('Remove'), tr('Remove this?'), tr('Remove'), () => { hush(); own().unask(id); go(LIST, true) }))
    }
    draw()
  }
  return { behind: ready(TITLE, '/practise/speaking', n => n ? talk(n) : start()), askfriend: ready('What to ask a friend', TOP, n => n ? one(+n) : all()) }
}
