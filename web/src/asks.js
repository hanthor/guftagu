// What to ask more about: the list that grows out of other people's stories, and the way through each line of it. Also the pieces it shares with the steps of one story (own.js).
// The rules are the app's (WebOwn in the core), and every recording stays in this browser (studio.js).
import { h, icon } from './dom.js'
import * as tape from './tape.js'

/** Makes these pages and pieces, out of those that all pages are made of (app.js) and those for recording and playing (own.js). */
export default function pages(kit, bits) {
  const { talkAbout, own, at, play, entry, list, surely, written, hold, pass, talking, says, FAILED, NOTHING, FULL } = bits
  const { tr, quiet, page, button, link, chip, scripts, speak, lost, go, timed, hush } = kit
  const PAGE = '/askmore', plain = text => h('p', { class: 'quiet', dir: 'auto' }, text), sound = (rows, r, signal, more) => play(rows.get(r.id).blob, signal, { seconds: r.seconds, ...more })

  // ---- Shared with the steps of one story.
  /** The marked places, which can be played with what is around them, and named with [note]. */
  function spots(all, note, beside, player) {
    return all.map(m => {
      const hear = m.placed && player && h('button', { type: 'button', class: 'edge', 'aria-label': `${tr('Play')} ${m.clock}` }, icon('play'), m.clock); if (hear) hear.addEventListener('click', () => player.play(m.from, m.to))
      return h('div', { class: 'panel', 'data-spot': m.n }, h('div', { class: 'row' }, hear, h('span', { class: 'grow' }), beside(m)), h('label', {}, tr('What is it about?'), h('input', { type: 'text', dir: 'auto', maxlength: 200, value: m.note, oninput: e => note(m.n, e.target.value) })))
    })
  }
  /** The recording with a button that marks a place, the places marked, and a way to add one in words. */
  function marks({ label, hint, after, player, gist, note, all, add, drop, beside = m => button(tr('Delete'), () => { drop(m.n); fill() }), extra }) {
    const box = h('div', { class: 'part' }), words = h('input', { type: 'text', dir: 'auto', maxlength: 200 }), p = player(label, x => { add(x, ''); fill() })
    function fill() { box.replaceChildren(...spots(all(), note, m => beside(m, fill), p)); after?.() } fill()
    return [h('div', { class: 'look panel' }, h('p', {}, h('b', { dir: 'auto' }, gist)), p || quiet("Play it wherever you kept it, and note here what you'd mark."), extra), box,
      h('form', { class: 'play', onsubmit: e => { e.preventDefault(); if (words.value.trim()) { add(-1, words.value.trim()); words.value = ''; fill() } } }, h('label', {}, hint, words), h('button', { class: 'edge' }, tr('Add it')))]
  }
  /** How to listen, and small words that show it. While somebody is talking this is all there is to read. */
  const hearing = say => h('div', { class: 'panel soft' }, h('h3', {}, tr("You're there to listen")), h('p', {}, tr("Look at them, nod, and let a silence be. Don't correct, and don't tell your own story yet.")), h('div', { class: 'replies' }, say.hearing.map(l => h('div', { class: 'row' }, h('div', { class: 'grow' }, scripts(l)), speak(l)))))
  const send = (lines, about = '') => h('div', { class: 'panel' }, lines.slice(1).map(l => scripts(l)), button(tr('Send them the question'), () => pass([about.trim(), ...lines.map(l => kit.web().settings().hindiFirst ? l.hi : l.ur)].filter(Boolean).join('\n\n')), 'tonal', 'share'))
  /** Gets a recording of somebody: made here, sent by whoever told it, or kept somewhere else. [have] is the one there is, [now] tells what a new one is called and which others could be chosen, and [keep] gets the id of the one to use. */
  function recorder({ signal, rows, have, elsewhere, far, teller, now, problem, began, keep, outside }) {
    const box = h('div', { class: 'part', 'data-recorder': '' }), name = h('input', { type: 'text', maxlength: 40, dir: 'auto', value: teller ?? '' }), file = h('input', { type: 'file', accept: 'audio/*,.opus,.m4a,.amr' }); let busy = false
    const wrong = t => { problem.textContent = tr(t); problem.classList.remove('hide') }
    const save = async (b, seconds) => {
      const it = { id: `private_${Date.now()}_${Math.random().toString(16).slice(2, 8)}`, title: now().name, speaker: name.value.trim(), script: kit.web().settings().hindiFirst ? 'hi' : 'ur', blob: b, mimeType: b.type, seconds, createdAt: Date.now() }
      try { await (await kit.studio()).saveStory(it) } catch { return wrong(FULL) }
      await keep(it.id)
    }
    file.addEventListener('change', () => { const f = file.files[0]; if (f) save(f, 0) })
    async function start() {
      if (busy) return; busy = true; hush(); tape.hush(); const count = h('p', { class: 'clock', role: 'timer' }, '0:00'); let rec
      try { rec = await tape.record({ signal, tick: t => { count.textContent = tape.clock(t) } }) } catch { busy = false; return wrong(FAILED) }
      talking(true); began?.(); box.replaceChildren(h('p', { role: 'status' }, tr('Recording…')), count, button(tr('Stop recording'), rec.stop, 'main', 'stop')); box.scrollIntoView({ block: 'nearest' })
      // Somebody's story is kept even if the page is left before Stop.
      const take = await rec.take; if (take) await save(take.blob, take.seconds); else if (!signal.aborted) { busy = false; talking(false); idle(); wrong(NOTHING) }
    }
    function idle() {
      const free = now().free
      box.replaceChildren(...[have && h('div', { class: 'panel' }, h('h3', {}, tr('The recording')), sound(rows, have, signal)),
        !far && [h('label', {}, tr('Who is telling it? This stays in this browser.'), name), button(have ? tr('Record again') : tr('Start recording'), start, have ? 'edge' : 'main', 'mic')],
        free.length > 0 && [h('h3', {}, far ? tr('Choose what they sent') : tr('Or choose one you have')), free.map(r => h('button', { type: 'button', class: 'pick', dir: 'auto', onclick: () => keep(r.id) }, r.title, h('span', {}, [r.speaker, r.seconds ? tape.clock(r.seconds) : ''].filter(Boolean).join(' · '))))],
        h('label', {}, tr('Import a recording'), file), problem,
        elsewhere ? quiet("You have it outside the app. Play it there, and note here in words what you'd mark.") : !have && button(tr("I have it outside the app, or they'd rather not be recorded"), outside)].flat(9).filter(Boolean))
    }
    idle(); return box
  }

  // ---- The list.
  /** The way in, once there is something on the list. Call hold() first, so that the core knows which recordings are here. */
  function moreEntry() { const a = own().asks(); return a.length > 0 && list([entry(PAGE, tr('What to ask more about'), tr('Still to ask about: %d', a.filter(l => l.step === 'RECORDED').length) + ' · ' + tr('Being worked through: %d', a.filter(l => l.step && l.step !== 'RECORDED').length), a.every(l => !l.step), 'friends')]) }
  const ticks = all => h('p', { class: 'ticks' }, all.map(s => h('span', { class: s.on ? 'bit on' : 'bit' }, s.on ? '✓ ' : '', s.label, s.on && h('span', { class: 'sr' }, ', ' + tr('Done')))))
  async function askmore() {
    const n = at().get('n'), mine = location.href; await hold(); if (mine !== location.href) return
    if (n) return line(n)
    const all = own().asks(), done = all.filter(l => !l.step), going = all.filter(l => l.step)
    const row = (l, first) => h('li', {}, h('a', { class: 'card', href: `${PAGE}?n=${l.key}` }, h('span', { class: 'part tight' }, first && h('b', { class: 'next' }, tr('Do this next')), h('b', { dir: 'auto' }, l.about), h('span', { class: 'quiet', dir: 'auto' }, tr('From: %s', l.source)), ticks(l.steps))))
    page({ title: tr('What to ask more about'), back: '/asking' }, h('div', { class: 'panel soft' }, h('h3', {}, tr('Ask only about what they brought up')), h('p', {}, tr('Each story mentions things that open the next one. Take one line at a time. This is your plan for the weeks ahead.'))),
      !all.length && [quiet("Nothing here yet. While you listen to somebody's recording, tap “Ask more about this” wherever they mention something you'd like to hear about."), link(tr('Ask someone about their life'), '/asking', 'tonal')],
      going.length > 0 && list(going.map((l, i) => row(l, i === 0))), done.length > 0 && [h('h2', {}, tr('Finished')), list(done.map(l => row(l)))],
      all.length > 0 && quiet('The list stays with your progress in this browser and in your backups. Leave out names and anything private.'))
  }
  /** One line, from asking about it to hearing the answer again. The answer is marked like any other story, so it adds lines of its own. */
  async function line(key) {
    const mine = location.href; let rows = await hold(); if (mine !== location.href) return
    if (!own().line(key)) return lost()
    const say = own().phrases()
    function draw() {
      const l = own().line(key), signal = kit.signal(), [time, to] = timed(), now = () => own().line(key), problem = h('p', { class: 'hide', role: 'alert' }); kit.leave(time)
      const player = (label, act) => l.answer ? sound(rows, l.answer, signal, { back: l.back, mark: label && { label, act } }) : null
      const note = more => (n, text) => own().spotNote(l.story, more, n, text), add = more => (x, text) => own().spot(l.story, more, x, text, l.place)
      const before = l.from && sound(rows, l.from, signal), main = l.label && button(l.label, () => { own().askOver(key, l.step); to(draw) }, 'main')
      const from = () => [plain(tr('From: %s', l.source)), spots([l.moment], note(true), () => null, before), l.moment.placed && before && h('div', { class: 'panel' }, before)]
      const heard = all => all.filter(Boolean).map(r => h('div', { class: 'panel' }, h('h3', { dir: 'auto' }, r.title), sound(rows, r, signal)))
      const opened = () => l.more.length > 0 && [h('h2', {}, tr('What this one opened')), list(l.more.map(m => entry(`${PAGE}?n=${l.story}:${m.n}`, m.about, '', m.over)))]
      const steps = {
        RECORDED: () => [h('p', {}, tr('Ask about this alone, and then let them talk.')), quiet('Only what they brought up themselves. The rest can wait until they do.'), h('div', { class: 'look part' }, from(), !l.far && hearing(say)), l.far ? send([say.mention, say.sendMe], l.moment.note) : says(say.mentioned),
          recorder({ signal, rows, have: l.answer, elsewhere: l.elsewhere, far: l.far, teller: l.from?.speaker, now, problem, keep: async r => { rows = await hold(); own().askAnswer(key, r); if (!signal.aborted) to(draw) }, outside: () => { own().askAnswer(key, ''); to(draw) } })],
        CLEARED: () => {
          const left = h('p', { class: 'quiet', role: 'status' }), after = () => { const n = now().unclear.filter(m => !m.done).length; left.textContent = n ? tr('Still to clear up: %d', n) : ''; main.disabled = n > 0 }
          return [h('p', {}, tr("Listen on your own first, and mark each place you didn't follow. Then play them those places, and talk until it's clear.")), marks({ label: tr('Not clear here'), hint: tr("Something that wasn't clear"), after, player, gist: l.about, note: note(false), all: () => now().unclear, add: add(false),
            beside: (m, fill) => [chip(tr('Clear now'), m.done, () => { own().spotClear(l.story, m.n, !m.done); fill() }), button(tr('Remove'), () => { own().unspot(l.story, false, m.n); fill() })] }), left, l.answer && !l.far && talkAbout(l.answer.id), h('h3', {}, tr('Ways to ask')), says(say.clearing)] },
        WORDS: () => [quiet('New words are worth keeping. Record each one: the word, a sentence that explains it, and the word again.'), l.answer && [h('div', { class: 'look panel' }, player()), link(tr('Keep the new words'), `/studio?story=${l.answer.id}`, 'edge')]],
        LOOKED: () => [h('p', {}, tr("Listen once more, for what they mentioned and didn't explain: a person, a place, a year. Mark each one you'd like to hear about.")), quiet('Only what they brought up themselves. The rest can wait until they do.'),
          marks({ label: tr('Ask more about this'), hint: tr('Something they mentioned'), player, gist: l.about, note: note(true), all: () => now().more, add: add(true), drop: n => own().unspot(l.story, true, n) })],
        HEARD: () => [h('p', {}, tr("Now that it's clear, hear all of it again without stopping. Notice how much more you follow.")), h('div', { class: 'look part' }, heard([l.from, l.answer])), !l.answer && quiet('Play it wherever you kept it.'), opened()],
      }
      page({ title: tr('Ask more about this'), back: PAGE, bottom: l.step ? main : link(tr('Close'), PAGE, 'main') }, l.step !== 'RECORDED' && [h('h2', { dir: 'auto' }, l.about), plain(tr('From: %s', l.source))], ticks(l.steps),
        l.undo && button(tr('Step before'), () => { own().askBack(key); to(draw) }), l.step ? steps[l.step]() : [h('div', { class: 'look part' }, heard([l.answer])), opened()],
        link(tr('Start a list from this'), `/lifelists?from=${encodeURIComponent(own().lifeLine(key))}`, 'edge'), surely(tr('Take it off the list'), tr('What you put down about it goes too. A recording of it stays.'), tr('Remove'), () => { own().unspot(l.story, true, l.moment.n); go(PAGE, true) }))
    }
    draw()
  }
  return { askmore, moreEntry, hearing, marks, recorder, send, spots }
}
