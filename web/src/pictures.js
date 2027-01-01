// Stories and everyday situations a learner and a helper make up from pictures, and what the helper records at the end: each new word, and the whole story told in the past.
// The rules are the app's (WebOwn in the core), and every recording stays in this browser (studio.js).
import { h, icon } from './dom.js'
import * as tape from './tape.js'

/** Makes these pages, out of the pieces that all pages are made of (app.js) and those the other pages for two share (helper.js). */
export default function pages(kit, { own, at, play, entry, list, surely, hold, talking, FAILED, NOTHING, FULL, say, trouble, warn, recording }) {
  const { tr, k, quiet, page, button, link, chip, scripts, speak, lost, go, timed, hush, voice, image } = kit
  const HOME = '/practise/together', picture = n => tr('Picture %d', n)
  /** A button for the helper, who may not read the learner's language. */
  const theirs = (l, act, cls, pic) => button([h('span', { lang: l.hi ? 'hi' : 'ur', dir: 'auto' }, l.said), l.gist && h('span', { class: 'gist' }, l.gist)], act, cls, pic)
  function dot(n, m) { const e = h('span', { class: 'dot' }, String(n)); if (m) { e.style.left = `${m.x * 100}%`; e.style.top = `${m.y * 100}%` } return e }
  /** A picture with the numbers of its new words on it. [tap] gets the place that was tapped. */
  function marked(p, marks, label, tap) {
    const img = h('img', { src: image(p), alt: label, class: 'leaf' }), box = h('div', { class: 'marked' }, img, marks.filter(([, m]) => m.x >= 0).map(([n, m]) => dot(n, m)))
    if (tap) img.addEventListener('click', e => { const r = img.getBoundingClientRect(), part = v => Math.max(0, Math.min(1, v)); tap(part((e.clientX - r.left) / r.width), part((e.clientY - r.top) / r.height)) })
    return box
  }
  const grid = (pages, now = -1, act) => h('div', { class: 'whiches' }, pages.map((p, i) => act?.(i) ? h('button', { type: 'button', class: 'which', 'aria-label': picture(i + 1), 'aria-pressed': String(i === now), onclick: act(i) }, h('img', { src: image(p), alt: '', class: 'leaf' }))
    : h('div', { class: 'which' }, h('img', { src: image(p), alt: picture(i + 1), class: 'leaf' }))))
  const named = part => `private_${part}_${Date.now()}_${Math.random().toString(16).slice(2, 8)}`
  /** What was recorded in one sitting, or in all of them, newest first. */
  const kept = (rows, what, set) => [...rows.values()].filter(r => r.about?.what === what && r.blob && (!set || r.about.set === set))
  const sets = (rows, what) => Object.values(kept(rows, what).reduce((all, r) => { (all[r.about.set] ??= []).push(r); return all }, {})).map(l => l.sort((a, b) => a.about.number - b.about.number)).sort((a, b) => b[0].createdAt - a[0].createdAt)
  const wordRows = (rows, set) => kept(rows, 'word', set).sort((a, b) => a.about.number - b.about.number)
  const pastRows = (rows, set) => kept(rows, 'past', set).sort((a, b) => a.about.number - b.about.number)
  /** Keeps [take] in the place of one like it from the same sitting. */
  async function save(rows, take, title, about) {
    const same = kept(rows, about.what, about.set).filter(r => r.about.number === about.number), studio = await kit.studio()
    await studio.saveStory({ id: named(about.what), title, script: kit.web().settings().hindiFirst ? 'hi' : 'ur', blob: take.blob, mimeType: take.blob.type, seconds: take.seconds, createdAt: Date.now(), apart: about.what, about })
    for (const r of same) await studio.deleteStory(r.id)
    return hold()
  }
  const erase = all => surely(tr('Delete these recordings'), tr('They will be removed from this browser.'), tr('Delete'), async () => { const studio = await kit.studio(); for (const r of all) await studio.deleteStory(r.id); go('/pictures', true) })
  const gone = title => page({ title, back: '/pictures' }, quiet("These recordings aren't in this browser any more."))
  /** The last sitting, for coming back to its end after hearing what was recorded. */
  let last = null

  async function pictures() {
    const q = at(), mine = location.href, strip = q.get('kind') === 'strip'; const [rows] = await Promise.all([hold(), strip || Promise.all([kit.load.books(), kit.load.tales()]).catch(() => {})]); if (mine !== location.href) return
    if (last && q.get('of') === last.set) return ending(last, rows)
    let skip = 0, byEar = false
    const words = sets(rows, 'word'), told = sets(rows, 'past'), top = strip ? tr('Everyday situations') : tr('Make up a story from pictures')
    const draw = () => { const s = own().sitting(strip, skip)
      page({ title: top, back: HOME, bottom: [button(tr('Another one'), () => { skip++; draw() }, 'edge'), button(tr('Start'), () => sit(s, byEar), 'main', 'play')] }, s.title && h('h2', {}, s.title), h('div', { class: 'look' }, marked(s.pages[0], [], picture(1))),
        h('p', {}, tr('Sit down with someone who speaks it: a teacher, a friend, a relative. The page tells each of you what to do.')), !strip && quiet('There is no right answer: the story is yours, and you make it up as you go.'),
        voice.can() && h('label', { class: 'tick' }, h('input', { type: 'checkbox', checked: byEar, onchange: e => { byEar = e.target.checked } }), h('span', {}, h('b', {}, tr('By ear (no reading)')), h('br'), h('span', { class: 'quiet' }, tr('Speak every prompt for the guide aloud and hide the text.')))),
        !strip && words.length + told.length > 0 && [h('h2', {}, tr('From your picture stories')), list([...told.map(l => entry(`/past?of=${l[0].about.set}`, tr('A picture story, told in the past'), tape.clock(l.reduce((n, r) => n + r.seconds, 0)), own().heardAll(l.map(r => r.id)))),
          ...words.map(l => entry(`/newwords?of=${l[0].about.set}`, tr('New words from a picture story'), tr('Words: %d', l.length), own().wordsKnown(l.map(r => r.id))))])]) }
    draw()
  }

  /** The sitting itself: what happens in each picture, all of it, and all of it again without them. */
  function sit(s, byEar) {
    const [time, to] = timed(), of = { ...s, set: `set_${Date.now()}_${Math.random().toString(16).slice(2, 8)}`, marks: [] }, title = s.strip ? s.title : tr('Make up a story from pictures'); kit.leave(time)
    const hear = l => voice.say('together', [l], { whole: true })
    function show(n) {
      const st = s.steps[n], now = st.pages[0], see = st.part === 'SEE', fresh = n === 0 || s.steps[n - 1].part !== st.part, look = h('div', { class: 'look part' }), tools = h('div', { class: 'part tight' }), help = h('section', { class: 'panel soft' }); let read = !byEar, seen = st.part !== 'RECALL'
      const cues = () => help.replaceChildren(...[h('h3', {}, tr('For the guide')), read && scripts(st.helper, { big: true }), read && fresh && scripts(st.tip), h('div', { class: 'row' }, voice.can() && button(tr('Hear it again'), () => hear(st.helper), 'tonal', 'play'), byEar && button(read ? tr('Hide the words') : tr('Show the words'), () => { read = !read; cues() }))].filter(Boolean))
      const add = (x, y) => { of.marks.push({ page: now, x, y }); draw() }
      const draw = () => {
        const here = of.marks.map((m, i) => [i + 1, m]).filter(([, m]) => m.page === now), room = of.marks.length < s.most
        look.replaceChildren(seen ? see ? marked(now, here, picture(st.pages.length > 1 ? 1 : s.pages.indexOf(now) + 1), room && add) : st.pages.length > 1 ? grid(st.pages) : marked(now, [], picture(1)) : button(st.pages.length > 1 ? tr('Show the pictures') : tr('Show the picture'), () => { seen = true; draw() }, 'edge'))
        tools.replaceChildren(...see ? [quiet('A new word? Tap where it is in the picture, and it gets a number.'), h('div', { class: 'row' }, here.map(([n]) => h('button', { type: 'button', class: 'chip', 'aria-label': tr('Take away new word %d', n), onclick: () => { of.marks.splice(n - 1, 1); draw() } }, `${n} ✕`)), room && button(tr("Add a word you can't point at"), () => add(-1, -1)))] : [])
      }
      cues(); draw()
      page({ title, back: s.strip ? '/pictures?kind=strip' : '/pictures', progress: 100 * n / s.steps.length, bottom: button(tr('Next'), () => to(() => { if (n < s.steps.length - 1) return show(n + 1); own().satDown(s.tale); last = of; go(`/pictures?${s.strip ? 'kind=strip&' : ''}of=${of.set}`, true) }), 'main') },
        help, look, tools, h('section', { class: 'panel' }, h('h3', {}, tr('For you')), scripts(st.learner), see && [quiet('To ask for a word:'), scripts(s.word), speak(s.word)]))
      if (byEar) hear(st.helper)
    }
    show(0)
  }

  /** The end of a sitting: the helper records the new words, and the story in the past or a recap. */
  function ending(of, rows) {
    const words = wordRows(rows, of.set), told = pastRows(rows, of.set), [time, to] = timed(), again = r => ending(of, r); kit.leave(time)
    const way = (title, sub, act, done) => h('button', { type: 'button', class: 'pick', onclick: act }, h('b', {}, title), h('span', {}, sub), done && h('span', { class: 'fit' }, done))
    page({ title: of.strip ? of.title : tr('Make up a story from pictures'), back: HOME, progress: 100, bottom: [link(tr('Another one'), of.strip ? '/pictures?kind=strip' : '/pictures', 'edge'), own().looked() ? link(tr('Finish'), HOME, 'main') : link(tr('Look back together'), '/lookback', 'main')] },
      h('h2', {}, tr('Well done, both of you.')), h('div', { class: 'look' }, say(of.thanks)),
      of.marks.length > 0 && [way(tr('Record the new words'), tr("Your guide says each new word in a sentence, and you'll hear them all again."), () => to(() => record(of, rows, again)), words.length > 0 && tr('%d of %d', words.length, of.marks.length)), words.length > 0 && link(tr('Hear them and find the picture'), `/newwords?of=${of.set}`, 'edge')],
      of.strip ? way(tr('Record session recap'), tr('Your guide tells what happened, in a minute.'), () => go('/recap')) : [way(tr('Tell the whole story in the past'), tr("Your guide tells the whole story three times, as something that happened. Then it's your turn."), () => to(() => retell(of, rows, again)), told.length > 0 && tr('%d of %d', told.length, 3)), told.length > 0 && link(tr('Hear the story, then tell it'), `/past?of=${of.set}`, 'edge')],
      of.from && link(of.pages.length > 1 ? tr('The pictures come from a book. See how it tells the story.') : tr('The picture comes from an old tale. See how it goes.'), of.from, 'plain'))
  }

  /** One recording after another with the same microphone. [turn] is called whenever something starts or stops, and [done] gets each take. */
  function recorder(signal, problem, turn, done) {
    const me = { rec: null, busy: false, async start() {
      if (me.busy || me.rec) return; me.busy = true; hush(); tape.hush(); problem.classList.add('hide')
      try { me.rec = await tape.record({ signal, tick: t => { me.clock.textContent = tape.clock(t) } }) } catch { me.busy = false; return warn(problem, FAILED) }
      me.busy = false; me.clock.textContent = '0:00'; talking(true); turn(); const take = await me.rec.take; me.rec = null; if (signal.aborted) return; talking(false)
      if (!take) { turn(); return warn(problem, NOTHING) }
      try { await done(take) } catch { warn(problem, FULL) } if (!signal.aborted) turn()
    }, clock: h('p', { class: 'clock', role: 'timer' }, '0:00') }
    return me
  }
  function record(of, rows, back) {
    const signal = kit.signal(), says = own().wordSays(), [time, to] = timed(), problem = trouble(), look = h('div', { class: 'look part' }), rest = h('div', { class: 'part' }), foot = h('div', { class: 'play' }), many = of.marks.length; let n = 1; kit.leave(time)
    const had = i => wordRows(rows, of.set).find(r => r.about.number === i)
    const rec = recorder(signal, problem, draw, async take => { const now = n, { page: p, x, y } = of.marks[now - 1]; rows = await save(rows, take, `${tr('New word from a picture story')} · ${now}`, { what: 'word', set: of.set, number: now, page: p, x, y }); const left = [...Array(many).keys()].map(i => i + 1).filter(i => !had(i)); n = left.find(i => i > now) ?? left[0] ?? now })
    function draw() {
      const on = !!rec.rec, m = of.marks[n - 1], one = had(n), all = wordRows(rows, of.set).length === many
      look.replaceChildren(...[many > 1 && h('div', { class: 'row' }, of.marks.map((_, i) => { const c = chip(`${i + 1}${had(i + 1) ? ' ●' : ''}`, n === i + 1, () => { n = i + 1; tape.hush(); draw() }); c.disabled = on; c.setAttribute('aria-label', tr('New word %d', i + 1)); return c })), m.x < 0 && dot(n), marked(m.page, [[n, m]], tr('New word %d', n))].filter(Boolean))
      rest.replaceChildren(...on ? [rec.clock] : [say(says.say), one && h('div', { class: 'panel' }, play(one.blob, signal, { seconds: one.seconds })), all && scripts(says.done)].filter(Boolean))
      foot.replaceChildren(...on ? [theirs(says.stop, () => rec.rec.stop(), 'main', 'stop')] : [all && button(tr('Next'), () => to(() => back(rows)), 'main'), theirs(one ? says.again : says.record, rec.start, all ? 'edge' : 'main', 'mic')].filter(Boolean))
    }
    draw(); page({ title: tr('Record the new words'), back: `/pictures?${of.strip ? 'kind=strip&' : ''}of=${of.set}`, bottom: foot }, scripts(says.title), look, rest, problem, quiet('The recording stays in this browser until you delete it.'))
  }
  function retell(of, rows, back) {
    const signal = kit.signal(), a = own().past(of.pages[0]), { says } = a, [time, to] = timed(), problem = trouble(), look = h('div', { class: 'look part' }), rest = h('div', { class: 'part' }), foot = h('div', { class: 'play' }); let n = 0, turns = [], held = false; kit.leave(time)
    const had = i => pastRows(rows, of.set).find(r => r.about.number === i)
    const rec = recorder(signal, problem, draw, async take => { const now = n, w = a.ways[now]; rows = await save(rows, take, `${a.title} · ${w.label}`, { what: 'past', set: of.set, number: now, page: of.pages[0], turns }); n = [0, 1, 2].find(i => !had(i)) ?? now })
    function draw() {
      const on = !!rec.rec, w = a.ways[n], one = had(n), all = pastRows(rows, of.set).length === 3, many = of.pages.length, more = on && !w.blind && turns.length < many - 1; if (!on) { held = false }
      look.replaceChildren(...[h('div', { class: 'row' }, a.ways.map((x, i) => { const c = chip(`${i + 1}${had(i) ? ' ●' : ''}`, n === i, () => { n = i; tape.hush(); draw() }); c.disabled = on; c.setAttribute('aria-label', x.label); return c })), !w.blind && marked(of.pages[on ? turns.length : 0], [], picture(on ? turns.length + 1 : 1))].filter(Boolean))
      rest.replaceChildren(...on ? [rec.clock, !w.blind && many > 1 && h('p', { class: 'quiet' }, tr('Picture %d of %d', turns.length + 1, many)), held && scripts(says.held)].filter(Boolean) : [scripts(says.past), say(w.how), one && h('div', { class: 'panel' }, play(one.blob, signal, { seconds: one.seconds })), all && scripts(says.done)].filter(Boolean))
      // Slowly, there is time between the pictures to go over the next one. Straight through, there isn't.
      foot.replaceChildren(...on ? [held ? theirs(says.on, () => { rec.rec.hold(false); held = false; draw() }, 'main', 'mic') : more && theirs(says.next, () => { turns.push(rec.rec.at()); if (w.slow) { rec.rec.hold(true); held = true } draw() }, 'main'), theirs(says.end, () => rec.rec.stop(), more || held ? 'edge' : 'main', 'stop')].filter(Boolean)
        : [all && button(tr('Next'), () => to(() => back(rows)), 'main'), theirs(one ? own().wordSays().again : own().wordSays().record, () => { turns = []; rec.start() }, all ? 'edge' : 'main', 'mic')].filter(Boolean))
    }
    draw(); page({ title: tr('Tell the whole story in the past'), back: of.home ?? `/pictures?of=${of.set}`, bottom: foot }, scripts(says.title), look, rest, problem, quiet('The recording stays in this browser until you delete it.'))
  }

  /** The learner hears each new word in its sentence, and points at the page it came from. */
  async function newwords() {
    const set = at().get('of') || '-', mine = location.href, title = tr('New words from a picture story'), rows = await hold(); if (mine !== location.href) return
    const words = wordRows(rows, set); if (!words.length) return gone(title)
    const back = last?.set === set ? `/pictures?${last.strip ? 'kind=strip&' : ''}of=${set}` : '/pictures', signal = kit.signal(), [time, to] = timed(), seed = Math.floor(Math.random() * 2 ** 31), abouts = words.map(r => r.about), taps = []; kit.leave(time)
    const player = n => { const r = words.find(x => x.about.number === n); return play(r.blob, signal, { seconds: r.seconds }) }
    function show() {
      const q = own().hunt(abouts, seed, taps); if (!q.number) return over(q)
      const sound = player(q.number), m = abouts.find(a => a.number === q.number), answer = h('div', { class: 'part tight', role: 'status' }), next = button(tr('Next'), () => to(show), 'main'); next.disabled = true
      const which = (key, label, inside, cls) => h('button', { type: 'button', class: cls, 'aria-label': label, onclick: e => choose(key, e.currentTarget) }, inside), box = h('div', { class: 'look part' })
      function choose(key, el) {
        if (!next.disabled) return; taps.push(key); next.disabled = false; const ok = key === q.right
        for (const b of box.querySelectorAll('button')) { b.setAttribute('aria-disabled', 'true'); const good = b.dataset.key === q.right; if (good || b === el) { b.classList.add(good ? 'right' : 'wrong'); if (q.byPage) b.append(h('i', { 'aria-hidden': 'true' }, good ? '✓' : '✗')) } if (good && q.byPage && m.x >= 0) b.append(dot(m.number, m)) }
        answer.replaceChildren(ok ? quiet("Yes, that's the one.") : quiet('It was the marked one. Listen once more.')); if (!ok) sound.play(0)
      }
      const key = (b, v) => { b.dataset.key = v; return b }
      box.append(q.byPage ? h('div', { class: 'whiches' }, q.pages.map((p, i) => key(which(p, picture(i + 1), h('img', { src: image(p), alt: '', class: 'leaf' }), 'which'), p))) : marked(m.page, abouts.map(a => [a.number, a]), picture(1)), !q.byPage ? h('div', { class: 'row' }, abouts.map(a => key(which(String(a.number), tr('New word %d', a.number), String(a.number), 'chip'), String(a.number)))) : '')
      page({ title, back, progress: 100 * q.done / (q.done + q.left), bottom: next }, h('h2', {}, q.byPage ? tr('Listen. Which picture is it from?') : tr('Listen. Which number is it?')), sound, answer, box); sound.play(0)
    }
    function over(q) {
      const line = h('div', { class: 'part' }), hear = n => { const p = player(n); line.replaceChildren(p); p.play(0) }
      page({ title, back, progress: 100, bottom: button(tr('Finish'), () => { own().wordsHeard(words.map(r => r.id)); go(back) }, 'main') }, h('h2', {}, tr('You found %d of %d by ear', q.found, words.length)), quiet('Here they are in the order they came up. Tap a picture to hear its word again.'), line,
        h('div', { class: 'look' }, h('div', { class: 'whiches' }, abouts.map(a => h('button', { type: 'button', class: 'which', 'aria-label': tr('New word %d', a.number), onclick: () => hear(a.number) }, h('img', { src: image(a.page), alt: '', class: 'leaf' }), dot(a.number, a.x >= 0 ? a : { x: .5, y: .88 }))))), erase(words))
    }
    show()
  }

  /** The learner hears the story told in the past, each way in turn, while the pictures follow the voice, and then tells it back. */
  async function past() {
    const set = at().get('of') || '-', mine = location.href, rows = await hold(), all = pastRows(rows, set); if (mine !== location.href) return
    if (!all.length) return gone(tr('A picture story, told in the past'))
    const a = own().past(all[0].about.page), back = last?.set === set ? `/pictures?of=${set}` : set.startsWith('unseen') ? '/unseen' : '/pictures', [time, to] = timed(); kit.leave(time)
    function show(i) {
      const r = all[i], w = a.ways[r.about.number], turns = r.about.turns || [], sound = play(r.blob, kit.signal(), { seconds: r.seconds }), look = h('div', { class: 'look part' }), heard = () => own().heardPast(r.id); let now = -1
      const starts = n => n === 0 ? 0 : turns[n - 1], follow = () => { const n = Math.min(turns.filter(t => t <= sound.at()).length, a.pages.length - 1); if (n === now) return; now = n
        look.replaceChildren(...[marked(a.pages[n], [], picture(n + 1)), turns.length > 0 && [quiet('Tap a picture to hear its part.'), h('div', { class: 'strip' }, a.pages.map((p, x) => h('button', { type: 'button', class: 'which', disabled: starts(x) == null, 'aria-label': picture(x + 1), 'aria-current': x === n ? 'true' : null, onclick: () => sound.play(starts(x)) }, h('img', { src: image(p), alt: '', class: 'leaf' }))))]].flat().filter(Boolean)) }
      if (w.blind) look.replaceChildren(a.pages.length > 1 ? grid(a.pages) : marked(a.pages[0], [], picture(1))); else { sound.watch(follow); follow() }
      const end = i === all.length - 1
      page({ title: a.title, back, progress: 100 * (i + 1) / all.length, bottom: !end ? button(tr('Hear the next telling'), () => { heard(); to(() => show(i + 1)) }, 'main') : [a.speak && button(a.mine ? tr('Tell it again') : tr('Now tell it yourself'), () => { heard(); go(`/tell?q=${encodeURIComponent(a.round)}`) }, 'main', 'mic'), button(tr('Finish'), () => { heard(); go(back) }, a.speak ? 'edge' : 'main')] },
        h('div', { class: 'row' }, all.map((x, n) => chip(a.ways[x.about.number].label, n === i, () => to(() => show(n))))), h('p', { class: 'quiet' }, w.hint), sound, look, a.mine && link(`${tr('Your own telling')} · ${a.mine.when}`, `/told?n=${a.mine.id}`), erase(all))
    }
    show(0)
  }

  /** A minute at the end of any sitting, kept among the learner's stories. */
  function recap() { recording({ title: tr('Record session recap'), back: HOME, called: tr('Session recap'), ask: own().recap(), how: tr('It is kept with your stories, to hear again.'), keep: s => go(s ? '/recordings' : HOME) }) }
  return { pictures, newwords, past, recap, retell }
}
