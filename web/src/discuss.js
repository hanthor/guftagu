// Playing somebody's recording to them and talking it through, while a second recording keeps all of it, and the stories that were told inside such a talk.
// The rules are the app's (WebOwn in the core). Both recordings and every mark stay in this browser (studio.js).
import { h, icon } from './dom.js'
import * as tape from './tape.js'

/** Makes these pages, out of the pieces that all pages are made of (app.js) and those for recording and playing (own.js). */
export default function pages(kit, bits) {
  const { own, at, play, entry, list, surely, hold, says, talking, hearing, spots, talkAbout, listHere, FAILED, NOTHING, FULL } = bits
  const { tr, quiet, page, button, chip, scripts, speak, lost, go, timed, hush } = kit
  const part = (s, player) => button(`${s.label} · ${s.long}`, () => player.play(s.from, s.to), 'edge', 'play')

  /** Talks about one recording with a second one on. Where they begin a story of their own, everything else makes way for it, and one tap marks it. */
  async function discuss() {
    const id = at().get('n'), mine = location.href, rows = await hold(); if (mine !== location.href) return
    const d = own().discuss(id), say = own().phrases(); if (!d || !rows.get(id).blob) return lost()
    const signal = kit.signal(), [time] = timed(); kit.leave(time)
    let rec = null, busy = false, marks = { of: id, stories: [], open: -1 }
    const mark = act => { marks = own().marked(marks, act, rec.at(), 0, '') }, show = (e, on) => e.classList.toggle('hide', !on)
    const problem = h('p', { class: 'hide', role: 'alert' }), wrong = t => { problem.textContent = tr(t); show(problem, true) }
    const count = h('p', { class: 'quiet', role: 'status' }), listed = () => { const n = own().askedHere(id).count; count.textContent = n ? tr('On your list from this recording: %d', n) : '' }; listed()
    const p = play(rows.get(id).blob, signal, { seconds: d.it.seconds, back: d.back, mark: { label: tr('Ask more about this'), act: x => { own().askHere(id, x); listed() } } })
    const clock = h('p', { class: 'clock hide', role: 'timer' }, '0:00')
    const ask = h('div', { class: 'part' }, h('p', {}, tr("Play it to them, stop wherever you'd like to know more, and talk. A second recording keeps all of it: their story, your questions and what they say.")), h('div', { class: 'panel' }, quiet('Ask before you record anyone.'), scripts(say.mayI), speak(say.mayI)), quiet('Play it out loud and not through headphones, so that it can be heard in the new recording too.'))
    const first = h('div', { class: 'panel' }, h('h3', { dir: 'auto' }, d.it.title), p, count, d.inside.map(s => part(s, p))), listen = h('div', { class: 'part hide' }, hearing(say), quiet('This story is marked, so that you can hear it by itself.'))
    const left = h('p', { class: 'quiet', role: 'status' }), places = h('div', { class: 'part' })
    const fill = () => { const n = own().discuss(id); left.textContent = !n.unclear.length ? '' : n.left ? tr('Still to clear up: %d', n.left) : tr('Everything you marked is clear now.')
      places.replaceChildren(...spots(n.unclear, (m, text) => own().spotNote(n.story, false, m, text), m => chip(tr('Clear now'), m.done, () => { own().spotClear(n.story, m.n, !m.done); fill() }), p)) }; fill()
    const hint = h('div', { class: 'hide' }, quiet('When they begin a story of their own, let them tell it, and tap the button below.')), rest = h('div', { class: 'part' }, left, places, hint, h('h3', {}, tr('Ways to ask')), says(say.clearing))
    const earlier = h('div', { class: 'part' }, d.talks.length > 0 && [h('h3', {}, tr('Your talks about it')), list(d.talks.map(t => entry(`/discussed?n=${t.id}`, t.title, t.sub)))])
    const main = button(tr('Record our talk'), () => rec ? turn() : start(), 'main', 'mic'), stop = button(tr('Stop recording'), () => { p.stop(); rec?.stop() }, 'edge hide', 'stop')
    function look() {
      const on = !!rec, telling = marks.open >= 0
      talking(on); show(clock, on); show(stop, on); show(ask, !on); show(earlier, !on); show(hint, on); show(first, !telling); show(rest, !telling); show(listen, telling)
      main.replaceChildren(...on ? [telling ? tr('The story is over') : tr("They've begun a story")] : [icon('mic'), tr('Record our talk')])
    }
    function turn() { if (marks.open >= 0) mark('end'); else { p.stop(); mark('begin') } look() }
    async function start() {
      if (busy) return; busy = true; hush(); tape.hush(); show(problem, false)
      try { rec = await tape.record({ signal, room: true, most: d.most, tick: t => { clock.textContent = tape.clock(t) } }) } catch { busy = false; return wrong(FAILED) }
      look(); scrollTo(0, 0)
      // A talk can't be had twice, so it is kept even if the page is left before Stop.
      const take = await rec.take; rec = null; busy = false; p.stop()
      if (!take) { marks = { of: id, stories: [], open: -1 }; if (!signal.aborted) { look(); wrong(NOTHING) } return }
      const it = { id: `private_${Date.now()}_${Math.random().toString(16).slice(2, 8)}`, title: d.name, speaker: d.it.speaker, script: kit.web().settings().hindiFirst ? 'hi' : 'ur', blob: take.blob, mimeType: take.blob.type, seconds: take.seconds, createdAt: Date.now(), apart: 'talk', talk: clean(own().marked(marks, 'end', take.seconds, 0, '')) }
      try { await (await kit.studio()).saveStory(it) } catch { if (!signal.aborted) { marks.open = -1; look(); wrong(FULL) } return }
      if (!signal.aborted) go(`/discussed?n=${it.id}${take.seconds >= d.most ? '&full=1' : ''}`)
    }
    page({ title: tr('Talk about the recording'), back: '/recordings', bottom: [main, stop] }, ask, problem, h('div', { class: 'look part' }, clock, first, listen), rest, earlier)
  }
  /** The marks as they are kept, with no story still going on. */
  const clean = ({ of, stories }) => ({ of, stories })

  /** One talk about a recording: hear all of it, or only the stories told inside it, and mark those that weren't marked at the time. */
  async function discussed() {
    const id = at().get('n'), mine = location.href, rows = await hold(); if (mine !== location.href) return
    const d = own().discussed(id), row = rows.get(id); if (!d) return lost()
    const signal = kit.signal(), [time] = timed(), studio = await kit.studio(); if (mine !== location.href) return; kit.leave(time)
    let talk = d.talk, begun = -1
    const keep = async next => { talk = next; await studio.saveStory({ ...row, talk: clean(talk) }).catch(() => { problem.textContent = tr(FULL); problem.classList.remove('hide') }); await hold() }
    const change = async (act, x, n, name = '') => { await keep(own().marked(talk, act, x, n, name)); if (!signal.aborted) draw() }
    const problem = h('p', { class: 'hide', role: 'alert' }), box = h('div', { class: 'part' }), going = h('div', { role: 'status' })
    const label = () => begun >= 0 ? tr('The story ends here') : tr('A story begins here')
    const p = play(row.blob, signal, { seconds: d.it.seconds, back: d.back })
    const tap = button(label(), () => { const x = p.at(); if (begun >= 0) { const from = begun; begun = -1; talk = { ...talk, open: from }; change('end', x, 0) } else { begun = own().marked(talk, 'begin', x, 0, '').open; draw() } }, 'main')
    p.watch(() => { tap.disabled = p.at() <= 0 }); tap.disabled = true
    function draw() {
      tap.textContent = label(); going.replaceChildren(...begun >= 0 ? [h('div', { class: 'row' }, h('span', { class: 'grow' }, tr('It begins at %s. Listen on to its end.', tape.clock(begun))), button(tr('Cancel'), () => { begun = -1; draw() }))] : [])
      const all = own().discussed(id).stories
      box.replaceChildren(...all.length ? all.map(s => { const hear = part(s, p); return h('div', { class: 'panel', 'data-story': s.n }, hear,
        h('label', {}, tr('What is it about?'), h('input', { type: 'text', dir: 'auto', maxlength: d.letters, value: s.name, oninput: async e => { await keep(own().marked(talk, 'name', 0, s.n, e.target.value)); const now = own().discussed(id)?.stories[s.n]; if (now) hear.replaceChildren(...part(now, p).childNodes) } })),
        h('div', { class: 'row' }, button(tr('Begin a little earlier'), () => { p.stop(); change('earlier', 0, s.n) }), button(tr('End a little later'), () => { p.stop(); change('later', d.it.seconds, s.n) }), button(tr('Remove the mark'), () => { p.stop(); change('drop', 0, s.n) }))) }) : [quiet('None marked yet. Where they begin a story of their own, tap “A story begins here”.')])
    }
    draw()
    const gone = async all => { for (const x of [...all ? own().talksWith(id) : [], id]) { await studio.deleteStory(x); own().passForget(x) } go('/recordings', true) }
    page({ title: d.it.title, back: '/recordings' }, at().get('full') && h('p', {}, tr('A recording can be half an hour long. This one is full and is kept. Start another, and go on talking.')),
      h('div', { class: 'look part' }, h('div', { class: 'panel' }, p, tap, going, listHere(id, p))), problem, d.of && list([entry(d.ofTalk ? `/discussed?n=${d.of.id}` : '/studio', d.of.title, tr('This talk is about it'))]),
      h('h2', {}, tr('Stories inside')), box, talkAbout(id), quiet('The talk stays in this browser only, with the names you give the stories.'),
      own().talksWith(id).length ? [surely(tr('Delete recording'), tr('Pieces of it can still be heard in the talks you recorded about it.'), tr('Delete only this'), () => gone(false)), surely(tr('Delete it and the talks about it'), tr('They will be removed from this browser.'), tr('Delete'), () => gone(true))]
        : surely(tr('Delete recording'), tr('It will be removed from this browser.'), tr('Delete'), () => gone(false)))
  }
  return { discuss, discussed }
}
