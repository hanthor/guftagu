// The learner's own talking, and stories from other people's lives: telling something and listening back, topics told three times, the three stories, and one person's story a step at a time.
// The rules are the app's (WebOwn in the core). The sound stays in this browser (tape.js, studio.js).
import market from './market.js'
import { h, icon } from './dom.js'
import * as tape from './tape.js'
import helper from './helper.js'
import more from './more.js'
import listening from './play.js'
import questioning from './questions.js'
import heardFirst from './unseen.js'
import guideStories from './theirs.js'
import plotting from './plots.js'
import charades from './acting.js'
import grouping from './groups.js'
import newcomers from './newer.js'
import following from './news.js'
import wondering from './behind.js'
import returning from './snags.js'
import asks from './asks.js'
import beside from './sentences.js'
import discussing from './discuss.js'
import lookingBack from './lookback.js'
import * as photo from './photos.js'
import passing from './passon.js'
import penning from './writing.js'
import belonging from './lifelists.js'
import staying from './weeks.js'
import looking from './noticing.js'

/** Makes these pages, out of the pieces that all pages are made of (app.js). */
export default function pages(kit) {
  const { tr, k, quiet, page, button, link, chip, scripts, speak, picture, lost, go, timed, said, hush } = kit
  const shown = kit.image; kit.image = p => p.startsWith('mine/') ? photo.address(p) : shown(p)
  const own = () => kit.web().mine, at = () => new URLSearchParams(location.search)
  const FAILED = k("The microphone didn't start. Allow it in the browser's settings and try again."), NOTHING = k('Nothing was recorded this time.'), FULL = k("This browser couldn't keep the recording. Private windows don't, and there may be no room left.")
  // Whatever else is read or played here ends a recording that is playing.
  for (const s of [kit.sound, kit.voice]) s.watch(p => { if (p.state === 'loading' || p.state === 'playing') tape.hush() }, new AbortController().signal)
  const play = (blob, signal, more = {}) => tape.player(blob, { signal, before: hush, words: { play: tr('Play'), stop: tr('Stop'), back: tr('Back a little'), place: tr('Place in the recording'), failed: tr("This recording didn't play.") }, ...more })
  const typed = (label, value, on, more = {}) => h('label', {}, label, h('textarea', { rows: 3, dir: 'auto', maxlength: 1000, ...more, oninput: e => on(e.target.value) }, value))
  const written = text => h('p', { dir: 'auto' }, text)
  const chips = all => h('div', { class: 'row' }, all.map(t => h('span', { class: 'bit', dir: 'auto' }, t)))
  const entry = (to, title, sub, done, pic) => h('li', {}, h('a', { class: 'card' + (pic ? ' pic' : ''), href: to }, pic && picture(pic), h('span', { class: 'part tight' }, h('b', { dir: 'auto' }, title), sub && h('span', { class: 'quiet' }, sub), done && h('span', { class: 'fit' }, tr('Finished')))))
  /** What someone means to say better: what they wrote, and what a helper said, to hear. */
  const meant = (all, signal) => all.map(m => { const box = h('div', { class: 'play' }, m.text && written(m.text)); if (m.sound) tape.find(m.sound).then(b => { if (b && !signal.aborted) box.append(play(b, signal, { seconds: m.sound.seconds })) }); return box })
  const list = rows => h('ul', { class: 'list' }, rows)
  /** A button that asks once more before it does something that can't be undone. */
  function surely(label, ask, yes, act) {
    const box = h('div', { class: 'play' }), still = () => box.replaceChildren(button(label, () => box.replaceChildren(h('div', { class: 'panel' }, h('p', {}, ask), h('div', { class: 'row' }, button(yes, act, 'danger'), button(tr('Cancel'), still)))), 'danger'))
    still(); return box
  }
  /** Hands [text] to whatever they send messages with, and says whether it went. */
  async function pass(text) { try { if (navigator.share) await navigator.share({ text }); else { await navigator.clipboard.writeText(text); said(tr('Copied.')) } return true } catch { return false /* They changed their mind. */ } }

  // ---- Telling something, and listening back.
  /** Has here the texts that what was told is about: an everyday event, or something told to a helper. */
  async function texts(more = '') {
    const all = [more, ...own().rounds()], { load } = kit, need = [all.some(r => r.startsWith('event-')) && [load.interviews, load.roles, load.shared, load.knownPlots], all.some(r => r.startsWith('tale-')) && [load.stories, load.bridge, load.tales, load.stretch, load.turns], all.some(r => own().weeksOf(r)) && [load.interviews], all.some(r => r.startsWith('form-')) && [load.real], all.some(r => r.startsWith('past:')) && [load.sittings]].flat().filter(Boolean)
    await Promise.all(need.map(f => f())).catch(() => {})
  }
  const talking = on => document.querySelector('main')?.classList.toggle('talking', on)
  /** The drawing of the guide's story [id], to tell it from, or null if it's gone. */
  async function sheet(id) {
    try { const mod = await kit.sketches(), row = (await mod.listSketches()).find(r => r.id === id); if (!row) return null
      const canvas = h('canvas', { class: 'sketch-canvas', width: '640', height: '480', role: 'img', 'aria-label': tr('Story sketch') }); mod.renderSketchCanvas(canvas, row.sketch); return canvas } catch { return null }
  }
  async function tell() {
    const mine = location.href; await texts(at().get('q') || ''); if (mine !== location.href) return
    const q = at(), a = own().ask(q.get('q') || '', +q.get('again') || 0); if (!a) return lost(); await photo.ready(a.pages).catch(() => {}); if (mine !== location.href) return
    const their = a.round.startsWith('theirs:'), drawn = their && await sheet(a.round.slice(7)); if (mine !== location.href) return
    const signal = kit.signal(), [time] = timed(), count = h('p', { class: 'clock', role: 'timer' }, '0:00'), problem = h('p', { class: 'hide', role: 'alert' }); let rec = null, busy = false
    const main = button(tr('Start talking'), () => rec ? rec.stop() : start(), 'main', 'mic')
    const wrong = t => { problem.textContent = tr(t); problem.classList.remove('hide') }
    async function start() {
      if (busy) return; busy = true; hush(); tape.hush(); problem.classList.add('hide')
      try { rec = await tape.record({ signal, most: a.most, tick: s => { count.textContent = tape.clock(s) } }) } catch { busy = false; return wrong(FAILED) }
      busy = false; main.replaceChildren(icon('stop'), tr("I've finished")); talking(true)
      const take = await rec.take; rec = null; if (signal.aborted) return
      talking(false); main.replaceChildren(icon('mic'), tr('Start talking')); count.textContent = '0:00'
      if (!take) return wrong(NOTHING)
      try { await tape.keep(own().nextFile(), take, kit.today()) } catch { return wrong(FULL) }
      if (!signal.aborted) go(`/told?n=${own().told(take.seconds, a.round, a.topic, a.first)}`, true)
    }
    kit.leave(time)
    page({ title: a.title, back: a.life ? '/life' : a.round.startsWith('event-') ? `/events?n=${a.round.slice(6)}` : their ? `/theirs?n=${a.round.slice(7)}` : own().stepsOf(0, a.round) ? `/steps?n=${own().stepsOf(0, a.round)}` : a.round.startsWith('form-') ? '/forms' : a.pages.length ? '/pictures' : a.round.startsWith('tale-') ? `/tales?n=${a.round.split('-')[1]}` : own().weeksOf(a.round) ? `/weeks?n=${own().weeksOf(a.round)}` : a.round ? '/topics' : '/', bottom: main },
      h('div', { class: 'look part' }, h('div', { class: 'panel soft' }, scripts(a.line, { big: true }), speak(a.line)), a.pages.length > 0 && h('div', { class: 'whiches' }, a.pages.map((p, i) => h('div', { class: 'which' }, h('img', { src: kit.image(p), alt: tr('Picture %d', i + 1), class: 'leaf' })))), drawn, count, problem), their && quiet('It happened to your guide, so say “they”, not “I”.'),
      a.last ? quiet('Last time you talked for %s. Tell it again, as if to someone new.', a.last) : a.long ? quiet("Take five or ten minutes, or up to fifteen. If you don't know a word, say it another way, or say it in English and go on.") : quiet("A minute or two is enough. If you don't know a word, say it another way, or say it in English and go on."),
      a.fixes.length > 0 && h('div', { class: 'panel soft' }, h('h3', {}, tr('This time, say it like this')), meant(a.fixes, signal)),
      a.words.length > 0 && [h('h3', {}, tr('Your words, if they fit')), chips(a.words)],
      h('h3', {}, tr('Useful along the way')), chips(a.helpers),
      quiet('The recording stays in this browser until you delete it.'))
  }

  /** Everything told so far. */
  async function told() {
    const mine = location.href; await texts(); if (mine !== location.href) return
    const n = +at().get('n'); if (n) return hear(n)
    const all = own().tellings(); tape.tidy(own().sounds())
    page({ title: tr('Recordings of you'), back: '/recordings' }, all.length ? quiet("They stay in this browser until you delete them, and a backup of your progress doesn't hold them.") : quiet('Nothing here yet.'),
      list(all.map(t => entry(`/told?n=${t.id}`, t.gist, t.when + (t.again ? ' · ' + tr('told again') : '')))), own().minutes().all.length > 0 && link(tr('A minute of you, over the months'), '/minutes', 'edge'), link(tr('Tell me about your day'), '/tell', 'tonal', 'mic'))
  }
  /** One of them: hear it and mark it, and say what would be better. */
  async function hear(id) {
    const mine = location.href, t = own().telling(id); if (!t) return lost()
    const [blob, was, next] = await Promise.all([t.it, t.first, t.later].map(x => x && tape.find(x))); if (mine !== location.href) return
    const signal = kit.signal(), [time, to] = timed(); kit.leave(time)
    const gone = () => quiet("This recording isn't in this browser."), again = `/tell?again=${id}`
    const sound = blob && play(blob, signal, { seconds: t.it.seconds }), marks = h('div', { class: 'play' }), slips = t.slips.map(s => button(s.label, () => { own().mark(id, sound.at(), s.id); draw() }, 'edge'))
    sound?.watch(() => slips.forEach(b => { b.disabled = sound.at() <= 0 }))
    function draw() {
      marks.replaceChildren(...own().telling(id).marks.map(m => h('div', { class: 'row' }, h('button', { type: 'button', class: 'grow start', disabled: !sound, onclick: () => sound.play(Math.max(0, m.at - 3)) }, icon('play'), m.label), button(tr('Remove'), () => { own().unmark(id, m.n); draw() }))))
    }
    draw(); slips.forEach(b => { b.disabled = true })
    const write = button(tr('Write down what I said'), () => to(() => put(id, blob)), t.latest && t.ready ? 'edge' : 'main')
    page({ title: tr('Listen back'), back: own().stepsOf(id, '') ? `/steps?n=${own().stepsOf(id, '')}` : '/told', progress: 33, bottom: t.latest && t.ready ? [link(tr('Tell it again'), again, 'main', 'mic'), write] : write },
      h('p', {}, h('b', { dir: 'auto' }, t.it.gist)),
      t.meant.length > 0 && h('div', { class: 'panel soft' }, h('h3', {}, tr('What you meant to say better')), meant(t.meant, signal), quiet('Listen for it below, the first time and this time.')),
      h('div', { class: 'look part' },
        t.first && h('div', { class: 'panel' }, h('h3', {}, tr('The first time')), h('p', { class: 'quiet' }, t.first.when), was ? play(was, signal, { seconds: t.first.seconds }) : gone()),
        h('div', { class: 'panel' }, h('h3', {}, t.first ? tr('This time') : tr('What you said')), h('p', { class: 'quiet' }, t.it.when), sound || gone(), sound && [quiet('Tap one of these as you hear it.'), h('div', { class: 'row' }, slips)]),
        t.later && h('div', { class: 'panel' }, h('h3', {}, tr('When you said it again')), h('p', { class: 'quiet' }, t.later.when), next ? play(next, signal, { seconds: t.later.seconds }) : gone())),
      marks, blob && h('div', { class: 'panel soft' }, h('h3', {}, tr('Sentence by sentence')), t.sentences === 2 ? quiet('How your guide says it is kept beside what you said.') : quiet("Listen with someone who speaks the language, stop after each sentence, and hear how they'd say it."), link(t.over ? tr('Look at it again') : t.sentences ? tr('Go on') : tr('Go through it'), `/sentences?n=${id}`, 'tonal')),
      t.first && quiet("Listen for what came more easily this time, and for one thing you'd still say better."), t.hope && h('p', { class: 'quiet' }, t.hope),
      t.latest && mend(t.fixes, t.most, f => { own().mend(id, f); to(() => hear(id)) }),
      t.again && link(tr('Tell it again'), again, 'edge'),
      surely(tr('Delete this recording'), tr('What you wrote down for it goes too.'), tr('Delete'), async () => { await Promise.all(own().soundsOf(id).map(x => tape.drop(x.file).catch(() => {}))); own().untell(id); go('/told', true) }))
  }
  /** One or two things to say better, between one telling and the next. */
  function mend(fixes, most, save) {
    const text = h('input', { type: 'text', dir: 'auto', maxlength: 200, oninput: () => { add.disabled = !text.value.trim() } }), add = button(tr('Save it'), () => save([...fixes, text.value]), 'tonal'); add.disabled = true
    return h('div', { class: 'panel' }, h('h3', {}, tr('Say one thing better')), fixes.length ? quiet("Now tell it all again. You'll see this while you talk.") : quiet("Pick a place where you got stuck or used English, and write how you'd say it now. One or two is enough. Then tell it all again."),
      fixes.map(f => h('div', { class: 'row' }, h('p', { class: 'grow', dir: 'auto' }, f), button(tr('Remove'), () => save(fixes.filter(x => x !== f))))),
      fixes.length < most && [h('label', {}, fixes.length ? tr('One more, if you like') : tr("How I'd say it now"), text), add])
  }
  function put(id, blob) {
    const t = own().telling(id), signal = kit.signal(), [time, to] = timed(); kit.leave(time)
    const on = button(tr('Make a report'), () => to(() => report(id)), 'main'); on.disabled = !t.text
    page({ title: tr('Write down what I said'), back: '/told', progress: 66, bottom: [on, link(tr('Finish without a report'), '/told')] }, blob && h('div', { class: 'look panel' }, play(blob, signal, { seconds: t.it.seconds })),
      typed(tr('Write it the way you said it, mistakes and all, in any script.'), t.text, v => { own().write(id, v); on.disabled = !v.trim() }, { rows: 8, maxlength: 6000 }), button(tr('Listen back'), () => to(() => hear(id)), 'edge'))
  }
  function report(id) {
    const all = own().lenses(id), text = h('pre', { dir: 'auto' }), row = h('div', { class: 'row', role: 'group', 'aria-label': tr('Focus lens') }); let lens = all.find(l => l.active)?.wire || ''
    const draw = () => { text.textContent = own().report(id, lens); row.replaceChildren(...all.map(l => chip(l.label, lens === l.wire, () => { lens = l.wire; draw() }))) }; draw()
    const copy = button(tr('Copy'), async () => { try { await navigator.clipboard.writeText(text.textContent); said(tr('Copied. Paste it into the assistant you use.')) } catch { getSelection().selectAllChildren(text) } }, navigator.share ? 'edge' : 'main')
    page({ title: tr('Your report'), back: '/told', progress: 100, bottom: [navigator.share && button(tr('Share'), () => pass(text.textContent), 'main', 'share'), copy].filter(Boolean) }, h('h3', {}, tr('This is all of it. Give it to any AI assistant you like.')),
      quiet('Focus lens'), row, quiet("Nothing has been sent. Whoever you give it to can read it, so go back and take out anything private first. Your voice isn't in it. Assistants make mistakes too, so don't take every correction as right."),
      h('div', { class: 'panel' }, text), button(tr('Write down what I said'), async () => { const t = own().telling(id), blob = await tape.find(t.it); put(id, blob) }, 'edge'))
  }

  // ---- Things to talk about: topics to tell three times, and short prompts.
  function topics() {
    const n = at().get('n'); if (n != null) return topic(+n)
    page({ title: tr('Things to talk about'), back: '/practise/speaking' }, quiet('Tell the same story three times, each time with less time. Fluency comes from the repetition.'),
      list(own().topics().map(t => entry(`/topics?n=${t.n}`, t.gist, t.ro, t.done, t.pic))), h('h2', {}, tr('A minute about something')), list(own().prompts().map(p => entry(`/tell?q=${p.id}`, p.gist, '', p.done))))
  }
  function topic(n) {
    const t = own().topic(n); if (!t) return lost()
    const [time, to] = timed(), takes = [], LIMITS = [120, 90, 60]; let round = 0, mending = false, fixes = [], clocked = false; kit.leave(time)
    const top = { title: tr('Speak at length'), back: '/topics' }, heard = signal => takes.map((b, i) => b && h('div', { class: 'panel' }, h('h3', {}, tr('Round %d', i + 1)), play(b.blob, signal, { seconds: b.seconds })))
    const ask = () => h('div', { class: 'panel soft' }, scripts(t.line, { big: true }), speak(t.line))
    const better = () => fixes.length > 0 && h('div', { class: 'panel soft' }, h('h3', {}, tr('This time, say it like this')), fixes.map(written))
    function draw() {
      const signal = kit.signal(), progress = 100 * (round * 2 - (mending ? 1 : 0)) / 6
      if (mending) return page({ ...top, progress, bottom: button(tr('Tell it again'), () => to(() => { mending = false; draw() }), 'main', 'mic') }, h('div', { class: 'look part' }, ask(), heard(signal)), h('h2', {}, tr('Listen to yourself')),
        quiet('Where did you stop to think, or go round a word? Try to put that right yourself before you look anything up.'), mend(fixes, 2, f => { fixes = [...new Set(f.map(x => x.trim()))].slice(0, 2); to(draw) }))
      if (round === 3) return page({ ...top, progress, bottom: button(tr('Finish'), () => { own().topicDone(n); go('/topics') }, 'main') }, h('div', { class: 'look part' }, ask()), h('h2', {}, tr('You told it three times')), quiet('Listen for what came more easily this time.'), heard(signal), quiet('These stay in this page only, and go when you leave.'))
      const count = h('p', { class: 'clock', role: 'timer' }), most = () => clocked ? LIMITS[round] : 180, show = s => { count.textContent = tape.clock(clocked ? Math.max(0, Math.ceil(most() - s)) : s) }, how = h('p', { class: 'quiet' }), problem = h('p', { class: 'hide', role: 'alert' }), against = h('div', { class: 'row' }); let rec = null, busy = false
      const HOW = [[k("Round 1. Think for a moment, then tell it from start to end. Don't stop to fix mistakes."), k("Round 1. Think for a moment, then talk until the clock runs out. Don't stop to fix mistakes.")], [k('Round 2. The same story again. Notice what comes more easily.'), k('Round 2. The same story in less time. Notice what comes more easily.')], [k('Round 3. Once more, as if to someone new.'), k('Round 3. Once more, in one minute. Keep it flowing.')]]
      const set = () => { show(0); how.textContent = tr(HOW[round][+clocked]); against.replaceChildren(chip(tr('Against the clock'), clocked, () => { clocked = !clocked; set() })) }
      const main = button(tr('Start round %d', round + 1), async () => {
        if (rec) return rec.stop(); if (busy) return; busy = true; hush(); tape.hush(); problem.classList.add('hide')
        try { rec = await tape.record({ signal, most: most(), tick: show }) } catch { busy = false; problem.textContent = tr(FAILED); return problem.classList.remove('hide') }
        main.replaceChildren(icon('stop'), tr("I've finished")); talking(true); against.replaceChildren()
        const take = await rec.take; if (signal.aborted) return
        // With nothing to hear there is nothing to mend.
        takes[round] = take; mending = round === 0 && !!take; round++; to(draw)
      }, 'main', 'mic')
      set(); page({ ...top, progress, bottom: main }, h('div', { class: 'look part' }, ask(), count, problem), against, how, better(), h('h3', {}, tr('Useful along the way')), chips(t.helpers), quiet('These stay in this page only, and go when you leave.'))
    }
    draw()
  }

  // ---- Three stories from the learner's own life.
  const life = () => page({ title: tr('Three stories from your life'), back: '/practise/speaking' }, h('p', {}, tr('Tell each one now, and again every three months. Then hear the first time beside the latest. No score, just you.')),
    list(own().life().map(s => entry(s.wait ? `/told?n=${s.last}` : `/tell?q=${s.id}`, s.gist, s.sub))), quiet("The recordings stay in this browser until you delete them. If you change browsers or clear this one, they don't come along."))

  // ---- Asking somebody about their life.
  /** Has the core know which of other people's recordings are here. */
  async function hold() { let rows = []; try { rows = await (await kit.studio()).listStories() } catch { /* A browser that keeps nothing has none. */ } own().holds(rows.map(({ id, title, speaker, seconds, createdAt, apart, talk, friend }) => ({ id, title, speaker, seconds, createdAt, apart: !!apart, talk, friend }))); return new Map(rows.map(r => [r.id, r])) }
  async function asking() {
    const q = at(), mine = location.href; if (q.get('story')) return story(+q.get('story'))
    if (q.get('q')) return ask(q.get('q'), +q.get('n') || 0)
    await hold(); if (mine !== location.href) return
    const a = own().asking()
    page({ title: tr('Ask someone about their life'), back: '/practise/speaking' }, h('p', {}, tr("Call an old friend, a neighbour or a relative. Ask one question, then ask only about what they mention. You're there to listen.")),
      a.next && h('div', { class: 'panel soft' }, h('h3', {}, tr('You wanted to ask next')), written(a.next)),
      moreEntry(), a.going.length > 0 && [h('h2', {}, tr('Carry on with a story')), list(a.going.map(t => entry(`/asking?story=${t.id}`, t.gist, t.sub)))],
      a.done.length > 0 && [h('h2', {}, tr("Stories you've been told")), list(a.done.map(t => entry(`/asking?story=${t.id}`, t.gist, t.sub, true)))],
      h('h2', {}, tr('Pick a question')), list(a.openers.map(o => entry(`/asking?q=${o.id}`, o.gist, '', o.done))),
      a.learned.length > 0 && [h('h2', {}, tr('What you learned')), a.learned.map(t => h('div', { class: 'panel' }, h('p', { class: 'quiet' }, t.ago), t.gist && h('h3', {}, t.gist), t.fresh && written(t.fresh), t.next && [quiet('To ask next'), written(t.next)], link(tr('Change it'), `/asking?q=${t.ask}&n=${t.id}`)))])
  }
  function ask(id, n) {
    const a = own().question(id), old = n ? own().noted(n) : null; if (!a || n && !old) return lost()
    const [time, to] = timed(), title = tr('Ask someone about their life'); let fresh = old?.fresh || '', next = old?.next || ''; kit.leave(time)
    const line = () => h('div', { class: 'look panel soft' }, scripts(a.line, { big: true }), speak(a.line))
    const before = () => page({ title, back: '/asking', bottom: button(tr("I've talked to them"), () => to(after), 'main') }, line(),
      h('div', { class: 'panel soft' }, h('p', {}, tr('Record their answer and get to know it, one step at a time: listen, clear it up, ask for more, and tell it back.')), button(tr('Go step by step'), () => go(`/asking?story=${own().begin(id)}`), 'tonal')),
      h('h2', {}, tr('Then ask about what they said')), quiet('Pick up a word they used and ask about it. If you miss something, say so: it shows that you care.'), says(a.more), quiet('Ask before you record anyone.'))
    function after() {
      const save = button(tr('Save it'), () => { own().note(n, id, fresh, next); go('/asking', !!n) }, 'main'), look = () => { save.disabled = !fresh.trim() && !next.trim() }; look()
      page({ title, back: '/asking', bottom: save }, line(), h('h2', {}, tr('What was new to you?')), typed(tr("Something you didn't know, or a new word"), fresh, v => { fresh = v; look() }), h('h2', {}, tr('What will you ask next time?')), typed(tr("Something they mentioned and you'd like to hear more of"), next, v => { next = v; look() }), PRIVATE(),
        old && surely(tr('Delete'), tr('What you wrote down here goes for good.'), tr('Delete'), () => { own().unnote(n); go('/asking', true) }))
    }
    old ? after() : before()
  }
  const PRIVATE = () => quiet('This stays with your progress in this browser and in your backups. Leave out names and anything private.')
  const says = lines => lines.map(l => h('div', { class: 'panel' }, scripts(l), speak(l)))

  /** The way from the recording [id] to talking about it with a second recording on, and the talks there are. Call hold() first. */
  const talkAbout = id => { const all = own().talks(id); return [link(tr('Talk about it, and record the talk'), `/discuss?n=${id}`, 'edge', 'mic'), all.length > 0 && list(all.map(t => entry(`/discussed?n=${t.id}`, t.title, t.sub)))] }

  /** Under the player [p] of a recording: begins a list from what was just said in it. */
  const listHere = (id, p) => { const b = button(tr('Start a list from this'), () => go(`/lifelists?from=${encodeURIComponent(own().lifeHere(id, p.at()))}`), 'edge'), look = () => { b.disabled = p.at() <= 0 }; p.watch(look); look(); return b }

  const { askmore, moreEntry, hearing, marks, recorder, send, spots } = asks(kit, { talkAbout, own, at, play, entry, list, surely, written, hold, pass, talking, says, FAILED, NOTHING, FULL })

  /** One story from somebody's life, from the first question to telling it back to them. Whatever is done on it is kept at once, so that it can be left at any step. */
  async function story(id) {
    const mine = location.href; let rows = await hold(); if (mine !== location.href) return
    if (!own().story(id)) return lost()
    const say = own().phrases()
    async function draw() {
      const s = own().story(id), signal = kit.signal(), [time, to] = timed(), blob = rows.get(s.story?.id)?.blob; kit.leave(time)
      const next = () => own().story(id), problem = h('p', { class: 'hide', role: 'alert' })
      let listening = s.step === 'LISTEN' && !!blob
      const main = button(s.step === 'TELL' ? tr('Finish') : tr('Next step'), () => { own().onward(id); to(draw) }, 'main'), skip = button(tr('Skip ahead'), () => { listening = false; look() }), later = button(tr("I'll ask them another day"), () => { own().later(id); to(draw) })
      const look = () => { const ready = next().ready; main.disabled = !ready || listening; skip.classList.toggle('hide', !listening); later.classList.toggle('hide', s.step !== 'MORE' || ready) }; look()
      const player = (label, act) => blob ? play(blob, signal, { seconds: s.story.seconds, back: s.back, mark: label && { label, act }, onEnd: () => { listening = false; look() } }) : null

      const note = more => (n, text) => own().spotNote(id, more, n, text)
      const marking = (more, label, hint, after) => marks({ label, hint, after, player, gist: s.gist, note: note(more), all: () => more ? next().more : next().unclear, add: (at, text) => own().spot(id, more, at, text), drop: n => own().unspot(id, more, n) })
      const getting = (have, elsewhere) => recorder({ signal, rows, have, elsewhere, far: s.far, teller: s.story?.speaker, now: next, problem, began: () => { main.disabled = true; later.classList.add('hide') },
        keep: async r => { rows = await hold(); own().recorded(id, r); if (!signal.aborted) to(draw) }, outside: () => { own().elsewhere(id); to(draw) } })
      const heard = tap => s.recordings.map(r => { const count = h('p', { class: 'quiet', role: 'status' }), show = () => { const n = own().askedHere(r.id).count; count.textContent = n ? tr('On your list from this recording: %d', n) : '' }; if (tap) show()
        const p = play(rows.get(r.id).blob, signal, { seconds: r.seconds, mark: tap && { label: tr('Ask more about this'), act: x => { own().askHere(r.id, x); show() } } })
        return h('div', { class: 'panel' }, h('h3', { dir: 'auto' }, r.title), p, count, tap && listHere(r.id, p)) })
      const question = () => s.line && h('div', { class: 'panel soft' }, scripts(s.line, { big: true }), speak(s.line))
      const steps = {
        RECORD: () => [h('p', {}, tr('One question, and then the story is theirs. Whatever they choose to tell is right.')),
          h('div', { class: 'row' }, chip(tr("They're here with me"), !s.far, () => { own().far(id, false); draw() }), chip(tr("They're far away"), s.far, () => { own().far(id, true); draw() })),
          h('div', { class: 'look part' }, question(), !s.far && hearing(say)), s.far ? send([s.line, say.sendMe].filter(Boolean)) : h('div', { class: 'panel' }, quiet('Ask before you record anyone.'), scripts(say.mayI), speak(say.mayI)), getting(s.story, s.elsewhere)],
        LISTEN: () => [h('p', {}, tr("Hear it right through first. Then hear it again, and mark each place you didn't follow. You'll ask them about those.")), marking(false, tr('Not clear here'), tr("Something that wasn't clear"))],
        CLEAR: () => {
          const left = h('p', { class: 'quiet' }), box = h('div', { class: 'part' }), p = player(tr('Not clear here'), at => { own().spot(id, false, at, ''); fill() })
          const fill = () => { const n = next(); left.textContent = !n.unclear.length ? tr("You marked nothing. Play it through together all the same, and stop wherever you'd like to know more.") : n.leftUnclear ? tr('Still to clear up: %d', n.leftUnclear) : tr('Everything you marked is clear now.')
            box.replaceChildren(...spots(n.unclear, note(false), m => chip(tr('Clear now'), m.done, () => { own().spotClear(id, m.n, !m.done); fill() }), p)) }; fill()
          return [h('p', {}, s.far ? tr("Call them, play them each place you marked, and talk until it's clear.") : tr("Play them each place you marked, and talk until it's clear.")), left, h('div', { class: 'look panel' }, h('p', {}, h('b', {}, s.gist)), p || quiet("Play it wherever you kept it, and note here what you'd mark.")), box, blob && !s.far && talkAbout(s.story.id), h('h3', {}, tr('Ways to ask')), says(say.clearing),
            blob && [quiet('New words are worth keeping. Record each one: the word, a sentence that explains it, and the word again.'), link(tr('Keep the new words'), `/studio?story=${s.story.id}`, 'edge')]]
        },
        FIND: () => { const none = quiet('With nothing marked, the next step is to listen again.')
          return [h('p', {}, tr("Listen once more, for what they mentioned and didn't explain: a person, a place, a year. Mark each one you'd like to hear about.")), quiet('Only what they brought up themselves. The rest can wait until they do.'), marking(true, tr('Ask more about this'), tr('Something they mentioned'), () => none.classList.toggle('hide', next().left.length > 0)), none] },
        MORE: () => { const p = player(), open = [...s.left, s.picked].filter((m, i, all) => m && all.findIndex(x => x?.n === m.n) === i)
          return [h('p', {}, tr('Choose one thing they mentioned, and ask about that alone.')), h('div', { class: 'look part' }, p && h('div', { class: 'panel' }, h('p', {}, h('b', {}, s.gist)), p), !s.far && s.picked && hearing(say)), spots(open, note(true), m => chip(tr('Ask about this'), m.n === s.pick, () => { own().pick(id, m.n); draw() }), p),
            s.picked && [s.far ? send([say.mention, say.sendMe], s.picked.note) : says(say.mentioned), getting(s.answer, s.answerElsewhere)]] },
        AGAIN: () => [h('p', {}, tr("Now that it's clear, hear all of it again without stopping. Notice how much more you follow.")), s.recordings.length ? h('div', { class: 'look part' }, heard(true)) : quiet('Play it wherever you kept it.')],
        TELL: () => [h('p', {}, s.far ? tr("Call them, or send them a message, and tell them their story as you understood it. They'll put right what you missed.") : tr("Tell them their story as you understood it. They'll put right what you missed.")), h('div', { class: 'look part' }, says(say.understood)), h('h2', {}, tr('What did you understand?')), typed(tr('A few words are enough'), s.sum, v => { own().sum(id, v); look() }), PRIVATE()],
        DONE: () => [h('div', { class: 'look part' }, question(), heard()), s.sum && written(s.sum), s.left.length > 0 && [h('h3', {}, tr('Still to ask about: %d', s.left.length)), s.left.filter(m => m.note.trim()).map(m => written(m.note))], moreEntry(), s.story && list([entry(`/passon?n=story:${s.story.id}`, tr('May you pass this on?'), tr('Tell it to many people'))])],
      }
      const body = steps[s.step]()
      page({ title: s.title, back: '/asking', progress: s.done ? null : 100 * (s.n - 1) / s.of, bottom: s.done ? [s.left.length > 0 && button(tr('Ask about something else'), () => { own().another(id); to(draw) }, 'edge'), link(tr('Close'), '/asking', 'main')].filter(Boolean) : [skip, later, main] },
        !s.done && h('div', { class: 'row' }, h('span', { class: 'quiet grow' }, tr('Step %d of %d', s.n, s.of)), s.n > 1 && button(tr('Step before'), () => { own().before(id); to(draw) })), body, !['RECORD', 'MORE'].includes(s.step) && problem,
        surely(tr('Remove these steps'), tr('The marks and notes go. The recordings stay in the private recording studio.'), tr('Remove'), () => { own().unlive(id); go('/asking', true) }))
    }
    draw()
  }
  // ---- Learning without a helper: where the level leads, what stands in for a helper on the way, and how to look for people.
  async function alone() {
    const mine = location.href; let failed = false; try { await kit.load.alone() } catch { failed = true }
    if (mine !== location.href) return
    const top = { title: tr('Learning on your own'), back: '/practise/together' }
    if (failed) return page(top, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), alone, 'main'))
    const web = kit.web(), s = web.settings(), a = web.standIns(), text = l => s.only ? l[s.app] : l.en
    page(top, h('p', {}, tr('You can get through every level without a guide. Some things take another road.')),
      s.alone ? quiet('Today leaves out what takes two people.') : button(tr('I have nobody to practise with'), () => { web.alone(true); alone() }, 'edge'),
      h('h2', {}, tr('Level %d: %s', a.level, a.title)), a.end && h('section', { class: 'panel soft' }, h('h3', {}, tr("You're through this level when")), h('p', {}, text(a.end))),
      link(tr('See the activities'), '/path', 'edge'), h('h2', {}, tr('In place of a guide')), list(a.all.map(i => entry(i.to, tr(i.name), text(i.why)))),
      h('h2', {}, tr('Find people to talk to')), quiet('Nothing here replaces people. One person, half an hour a week, already changes a lot.'), list([entry('/meeting', tr('Meet new people'), tr('A few ideas at a time, for where you live'))]),
      s.alone && button(tr("I've found someone to practise with"), () => { web.alone(false); go('/together') }, 'edge'))
  }
  // ---- The learner's own week: which parts could be lived in the language, and small changes to try. It is kept in this browser alone, apart from their progress.
  const ALONE = () => quiet('These notes stay on this device only, and out of every backup.')
  /** Drawn again in place after a choice, with the keyboard still where it was. */
  const redoing = draw => act => () => { const all = () => [...document.querySelectorAll('main button')], n = all().indexOf(document.activeElement); hush(); act(); draw(); all()[n]?.focus({ preventScroll: true }) }
  const changed = c => c.idea ? h('b', {}, c.idea.todo) : h('b', { dir: 'auto' }, c.own)
  const tried = all => list(all.map(c => h('li', {}, h('a', { class: 'card', href: `/week?n=${c.id}` }, h('span', { class: 'quiet' }, tr(c.part.label)), changed(c), c.note && h('span', { dir: 'auto' }, c.note)))))
  async function week() { if (await fetched(tr('Your week in the language'), '/practise/speaking', week)) weekPage() }
  async function room() { if (await fetched(tr('Making room in the week'), '/week', room)) roomPage() }
  /** Gets the changes, and says whether the page is still wanted and they're there. */
  async function fetched(title, back, again) {
    const mine = location.href; let failed = false; try { await kit.load.week() } catch { failed = true }
    if (mine !== location.href) return false
    if (failed) page({ title, back }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), again, 'main'))
    return !failed
  }
  function weekPage() {
    const q = at(), web = kit.web(); if (q.get('n')) return change(+q.get('n')); if (q.get('part')) return part(q.get('part'))
    const all = web.weekChanges(), trying = all.filter(c => !c.kept), kept = all.filter(c => c.kept)
    page({ title: tr('Your week in the language'), back: '/practise/speaking' },
      h('p', {}, tr('Most of what you learn from here on comes from time with people. Open a part of your week and see what could happen in the language there.')),
      trying.length > 0 && [h('h2', {}, tr("What you're trying")), tried(trying)],
      web.weekParts().map(g => g.parts.length > 0 && [h('h2', {}, tr(g.heading)), list(g.parts.map(p => entry(`/week?part=${p.id}`, tr(p.label), tr(p.about), false, p.pic)))]),
      kept.length > 0 && [h('h2', {}, tr('Part of your week now')), tried(kept)],
      list([entry('/room', tr('Making room in the week'), tr('Bigger changes, one at a time: for you, your family or your team'), false, 'family')]), ALONE())
  }
  /** Bigger changes that make room in the week, one at a time, for one person, a family or a team. */
  function roomPage() {
    const web = kit.web(); let where = '', asking = false, shown = web.roomIdeas('')[0]
    const look = () => { shown = web.roomIdeas(where)[0] }, redo = redoing(draw)
    const choice = (title, all, kind = 'row') => [h('h2', {}, tr(title)), h('div', { class: kind, role: 'group', 'aria-label': tr(title) }, all)]
    function idea() {
      if (!shown) return quiet("You've taken up everything here. Look at another part of the week, or come back later.")
      const taken = web.weekHas(shown.id)
      return [h('section', { class: 'panel' }, quiet(shown.where), h('b', {}, shown.todo), h('h3', {}, tr('The first step')), h('p', {}, shown.start), quiet('You could say'), scripts(shown.say), speak(shown.say),
        taken ? quiet("You've chosen this") : h('button', { type: 'button', class: 'edge', disabled: !web.weekRoom(), onclick: redo(() => web.weekChoose(shown.id)) }, tr("I'll try this"))),
        !taken && !web.weekRoom() && quiet("Three at a time is plenty. When one is part of your week, or you let it go, there's room for another."),
        (taken || web.roomIdeas(where).length > 1) && button(tr('Another idea'), redo(() => { if (!taken) web.roomPass(shown.id); look() }), 'edge')]
    }
    function draw() {
      const whose = web.roomFor(), livings = web.livings(), trying = web.weekChanges().filter(c => !c.kept)
      page({ title: tr('Making room in the week'), back: '/week' },
        h('p', {}, tr("You're awake for about a hundred hours a week. One change can give a few more of them to the language, and to the people who speak it.")),
        choice('Whose week is it?', whose.map(w => chip(tr(w.label), w.on, redo(() => { web.roomMake(w.id); look() })))),
        whose.some(w => w.on) && (asking || !livings.some(l => l.on) ? [choice('Where do you live?', livings.map(l => chip(tr(l.label), l.on, redo(() => { web.live(l.id); asking = false; look() }))), 'part'), quiet('It only decides which ideas you see.')]
          : [choice('Where could there be room?', [{ id: '', label: 'Anywhere in the week' }, ...web.roomIn()].map(w => chip(tr(w.label), w.id === where, redo(() => { where = w.id; look() })))), idea(),
            trying.length > 0 && [h('h2', {}, tr("What you're trying")), tried(trying)], button(tr('I live somewhere else'), redo(() => { asking = true }), 'plain')]), ALONE())
    }
    draw()
  }
  /** One part of the week: how it is now, and a few small changes to choose from. */
  function part(id) {
    const web = kit.web(); if (!web.weekPart(id)) return lost()
    // Put in order once, so that one just taken up stays where it is and none is passed over.
    let order = web.weekIdeas(id), turn = 0, own = '', asking = false
    const redo = redoing(draw)
    const idea = i => h('section', { class: 'panel' }, h('b', {}, i.todo), quiet('You could say'), scripts(i.say), speak(i.say),
      web.weekHas(i.id) ? quiet("You've chosen this") : h('button', { type: 'button', class: 'edge', disabled: !web.weekRoom(), onclick: redo(() => web.weekChoose(i.id)) }, tr("I'll try this")))
    function ideas() {
      const mine = web.weekChanges().filter(c => !c.kept && c.part.id === id), add = button(tr("I'll try my own idea"), redo(() => { if (web.weekChooseOwn(id, own)) own = '' }), 'edge'), look = () => { add.disabled = !own.trim() || !web.weekRoom() }; look()
      return [h('h2', {}, tr('Small changes to try')), !web.weekRoom() && quiet("Three at a time is plenty. When one is part of your week, or you let it go, there's room for another."),
        web.meetingFew(order, turn).map(idea), order.length > 3 && button(tr('Other ideas'), redo(() => { turn++ }), 'edge'),
        h('h2', {}, tr('Or something of your own')), typed(tr("What you'd like to do in the language"), own, v => { own = v; look() }, { maxlength: 500, rows: 2 }), add,
        mine.length > 0 && [h('h2', {}, tr("What you're trying")), tried(mine)], id === 'friends' && list([entry('/meeting', tr('Meet new people'), tr('A few ideas at a time, for where you live'))]), id === 'free' && list([entry('/groups', tr('Join a group'), tr('Find people who do what you like, and become one of them'))]),
        button(tr('I live somewhere else'), redo(() => { asking = true }), 'plain')]
    }
    function draw() {
      const p = web.weekPart(id), livings = web.livings()
      page({ title: tr(p.label), back: '/week' }, h('p', { class: 'quiet' }, tr(p.about)), h('h2', {}, tr('How is it now?')),
        h('div', { class: 'part', role: 'group', 'aria-label': tr('How is it now?') }, web.weekHows().map(w => chip(tr(w.label), w.id === p.how, redo(() => web.weekMark(id, w.id))))),
        p.how === 'out' ? quiet("That's fine. You can change your mind whenever you like.") : !asking && livings.some(l => l.on) ? ideas()
          : [h('h2', {}, tr('Where do you live?')), h('div', { class: 'part' }, livings.map(l => chip(tr(l.label), l.on, redo(() => { web.live(l.id); order = web.weekIdeas(id); turn = 0; asking = false })))), quiet('It only decides which ideas you see.')],
        ALONE())
    }
    draw()
  }
  /** One change the learner has chosen: what to say, how it goes, and whether it has become part of the week. */
  function change(id) {
    const web = kit.web(), c = web.weekChanges().find(c => c.id === id); if (!c) return lost()
    let note = c.note; const leave = act => () => { if (note.trim() !== c.note) web.weekNote(id, note); act?.(); go('/week') }
    page({ title: tr(c.part.label), back: '/week', bottom: [button(tr('Save it'), leave(), 'main'), !c.kept && button(tr("It's part of my week now"), leave(() => web.weekKeep(id)), 'plain')] },
      h('section', { class: 'panel soft' }, changed(c), h('p', { class: 'quiet' }, c.ago > 0 ? tr('%d days ago', c.ago) : tr('Today'))),
      c.idea?.start && [h('h2', {}, tr('The first step')), h('p', {}, c.idea.start)], c.idea && [quiet('You could say'), says([c.idea.say])],
      h('h2', {}, tr('How is it going?')), typed(tr('What was easy, what was hard, who was there'), note, v => { note = v }, { maxlength: 500 }), ALONE(),
      button(c.kept ? tr('Remove') : tr('Let it go'), () => { web.weekDrop(id); go('/week') }, 'plain'))
  }

  const sitting = helper(kit, { own, at, play, entry, list, surely, written, chips, hold, PRIVATE, talking, talkAbout, typed, spots, marks, pass, FAILED, NOTHING, FULL })
  return { tell, told, topics, life, asking, askmore, week, room, alone, ...questioning(kit), ...charades(kit, { entry, list }), ...penning(kit, { at, list, typed, surely, pass }), ...grouping(kit, { at, entry, list, typed, surely, ALONE }), ...newcomers(kit, { at, play: () => kit.web().play, entry, list, pass }), ...following(kit, { at, entry, list, typed, surely, own, PRIVATE }), ...wondering(kit, { at, entry, list, typed, surely, own, hold, play, PRIVATE }), ...returning(kit), ...lookingBack(kit, { own, play, entry, list, talking, FAILED, NOTHING, FULL }), ...discussing(kit, { own, at, play, entry, list, surely, hold, says, talking, hearing, spots, talkAbout, listHere, FAILED, NOTHING, FULL }), ...beside(kit, { own, at, play, entry, list, written, texts, talking, FAILED, NOTHING, FULL }), ...passing(kit, { own, at, entry, list, hold }), ...staying(kit, { own, at, entry, list, surely, hold }), ...belonging(kit, { own, at, play, entry, list, surely, hold, says }), ...more(kit, { at, entry, list }), ...listening(kit), ...market(kit, { at, entry, list }), ...sitting, ...looking(kit, { own, at, play, entry, list, surely, written, hold, talking, ...sitting.bits, FAILED, NOTHING, FULL }), ...guideStories(kit, { own, at, play, entry, list, surely, says }), ...plotting(kit, { at, entry, list }), ...heardFirst(kit, { own, at, hold, retell: sitting.retell }) }
}
