// Ten steps through a recording of people talking: heard once, said back as far as it was understood, gone through bit by bit, and told in the end. A long one takes several days.
// TenSteps in the core has the rules, and core/src/texts/steps.txt says what to do at each step, with a guide and without one.
import { h } from './dom.js'

/** Makes this page, out of the pieces that all pages are made of (app.js), those for recording and playing (own.js) and those for two at one screen (helper.js). */
export default function pages(kit, { own, at, play, entry, list, typed, surely, hold, spots, marks, talkAbout, say, recording, oneOf, PRIVATE }) {
  const { tr, k, quiet, page, button, link, chip, scripts, go, timed, hush } = kit, HOME = '/steps', TITLE = k('Ten steps through a recording'), FEW = 5
  const to = id => `${HOME}?n=${encodeURIComponent(id)}`, sounds = new Map()
  /** The sound of a recording from the library, fetched once. */
  const fetched = async id => { if (!sounds.has(id)) { const r = await fetch(`/audio/${id}.ogg`); if (!r.ok) throw new Error(r.status); sounds.set(id, await r.blob()) } return sounds.get(id) }
  const again = f => page({ title: tr(TITLE), back: '/practise/ear' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), f, 'main'))

  async function steps() {
    const id = at().get('n'), here = location.href, rows = await hold(); let failed = false
    try { await kit.load.steps() } catch { failed = true }
    if (here !== location.href) return
    if (failed) return again(steps)
    if (id && at().get('begin')) { own().stepsBegin(id); return go(to(id), true) }
    return !id ? choose(rows) : at().get('answer') ? answer(id, rows) : one(id, rows)
  }
  /** The first step: the recordings being gone through, and those to choose from. */
  function choose(rows) {
    const a = own().steps([...rows.values()].filter(r => r.blob && !r.about && !r.apart).map(r => r.id)), box = h('div', { class: 'part' }), row = w => entry(to(w.id), w.name, w.sub, w.done), offer = r => entry(to(r.id) + '&begin=1', r.name, r.sub)
    const draw = all => box.replaceChildren(...[a.own.length > 0 && [h('h3', {}, tr('Your own recordings')), list((all ? a.own : a.own.slice(0, FEW)).map(offer))], a.library.length > 0 && [h('h3', {}, tr('From the library')), list((all ? a.library : a.library.slice(0, FEW)).map(offer))],
      !all && (a.own.length > FEW || a.library.length > FEW) && button(tr('Show more'), () => draw(true), 'edge')].flat().filter(Boolean)); draw(false)
    page({ title: tr(TITLE), back: '/practise/ear' }, quiet('Recordings of people talking to each other are hard at first. Ten small steps take you from a first hearing to telling it back. A long one is spread over several days.'),
      a.going.length > 0 && [h('h2', {}, tr('Go on with')), list(a.going.map(row))], h('h2', {}, a.label), a.todo.map(t => h('p', { class: 'quiet' }, t)), a.say.map(say),
      list([entry('/studio', tr('Record or bring in a story'), tr('Speak into the microphone, or choose a sound file'), false, 'friends')]), box, a.done.length > 0 && [h('h2', {}, tr('Finished')), list(a.done.map(row))])
  }
  const panel = (title, ...more) => h('section', { class: 'panel' }, h('h3', {}, tr(title)), ...more)

  /** One recording, at the step it has reached. Whatever is done is kept at once, so that it can be left anywhere. */
  async function one(id, rows) {
    const here = location.href, mine = rows.get(id); let blob = mine?.blob, lines = []
    try { if (!mine && own().stepsOne(id)) { const [b] = await Promise.all([fetched(id), kit.fetched(id)]); blob = b; lines = kit.web().open(id).lines } } catch { return here === location.href && again(steps) }
    if (here !== location.href) return
    if (mine?.transcript) lines = [{ text: mine.transcript, start: 0, end: Infinity }]
    let on = false, heard = false
    function draw() {
      const s = own().stepsOne(id), back = HOME
      if (!s || !blob) return page({ title: tr(TITLE), back }, quiet("This recording isn't in this browser."), s && forget())
      const signal = kit.signal(), [time, move] = timed(), step = s.step; kit.leave(time)
      const turn = f => move(() => { hush(); f(); on = heard = false; draw(); scrollTo(0, 0) }), sound = more => play(blob, signal, { seconds: s.seconds, ...more }), whole = () => panel('The recording', sound())
      const before = (step !== 'listen' || s.over) && button(tr('Step before'), () => turn(() => own().stepsBack(id)))
      const told = (t, title) => t && panel(title, quietly(t.when), link(tr('Listen back'), `/told?n=${t.id}`, 'edge'))
      const aloud = (round, label) => s.speaks && link(tr(label), `/tell?q=${encodeURIComponent(round)}`, 'tonal', 'mic')
      const reply = () => rows.get(s.answer)?.blob && h('section', { class: 'panel soft' }, h('h3', {}, tr('What your guide said')), play(rows.get(s.answer).blob, signal, { seconds: rows.get(s.answer).seconds }))
      const top = { title: s.name, back, progress: s.progress }
      if (s.over) return page({ ...top, bottom: link(tr('Close'), HOME, 'main') }, h('h2', {}, tr('You went all the way through it')), quiet('Hear it again now and then. Each time a little more of it is easy.'), whole(), told(s.first, 'What you said at first'), told(s.end, 'What you said at the end'), reply(),
        s.life.length > 0 && [h('h3', {}, tr('To ask someone who knows')), s.life.map(m => m.note ? h('p', { dir: 'auto' }, m.note) : quiet('Something they said at %s', m.clock))], before, forget())
      if (s.rests && !on) return page({ ...top, bottom: [link(tr('Finish'), HOME, 'main'), button(tr('Go on now'), () => move(() => { on = true; draw(); scrollTo(0, 0) }))] },
        h('h2', {}, step === 'ask' ? tr("You've been through all of it") : s.passed ? tr('That part is done') : tr("You've heard all of it")), h('p', {}, step === 'ask' ? tr('Tomorrow you tell it back.') : s.passed ? tr('The next part is for tomorrow. Tonight, hear this one again.') : tr('Tomorrow you go through the first part of it, bit by bit.')),
        h('section', { class: 'panel' }, sound(s.passed ? { part: [s.lastFrom, s.lastTo] } : {})), before)

      const next = button(step === 'tell' ? tr('Finish') : tr('Next step'), () => turn(() => own().stepsNext(id)), 'main'), skip = button(tr("I've heard it"), () => ready()), ready = () => { heard = true; next.disabled = false; skip.remove() }; next.disabled = step === 'listen' && !heard
      const part = [s.from, s.to], player = (label, act) => sound({ part, mark: label && { label, act } }), note = (n, text) => own().stepsNote(id, n, text), now = () => own().stepsOne(id)
      const tick = (m, label, fill) => chip(tr(label), m.done, () => { own().stepsTick(id, m.n, !m.done); fill() })
      const marking = (label, hint, ticked) => marks({ label: tr(label), hint: tr(hint), player, gist: s.name, note, all: () => now().marks, add: (x, text) => own().stepsMark(id, x, text), drop: n => own().stepsDrop(id, n),
        beside: (m, fill) => h('div', { class: 'row' }, ticked && tick(m, ticked, fill), button(tr('Delete'), () => { own().stepsDrop(id, m.n); fill() })) })
      const open = n => n > 0 && quiet('Still open: %d. They can wait until you meet someone who knows.', n)
      /** What is said in this part, where somebody wrote it down. It is the last thing to look at. */
      function read(later) {
        const all = lines.filter(l => l.start < s.to && l.end > s.from), box = h('div', { class: 'part' }); let shown = false, p = null; if (!all.length) return null
        const fill = () => { p?.stop(); p = shown && !mine ? player() : null
          box.replaceChildren(...[later && !shown && quiet('Ask your guide first. The words are here if you need them.'), button(shown ? tr('Hide the words') : tr('Show me the words'), () => { shown = !shown; fill() }, 'edge'), ...shown ? [p, ...all.map(l => l.text ? h('p', { dir: 'auto' }, l.text) : h('div', { class: 'panel' }, scripts(l.line), button(tr('Play'), () => p.play(l.start, l.end), 'edge', 'play')))] : []].filter(Boolean)) }; fill()
        return box
      }
      const does = {
        listen: () => { const p = sound({ onEnd: ready }); return [h('div', { class: 'look panel' }, p), !heard && skip] },
        say: () => [aloud(s.round, 'Record what you say'), told(s.now, 'What you said'), typed(tr('What did you understand?'), s.sum, v => own().stepsSum(id, v), { maxlength: s.most })],
        answer: () => [s.sum && panel('What you understood at first', h('p', { dir: 'auto' }, s.sum)), told(s.first, 'What you said at first'), whole(),
          s.alone ? typed(tr('What looks different to you now?'), s.found, v => own().stepsFound(id, v), { maxlength: s.most }) : [reply(), link(s.answer ? tr('Record again') : tr("Record your guide's answer"), to(id) + '&answer=1', 'edge', 'mic')], read(!s.alone)],
        clear: () => [s.passed > 0 && h('section', { class: 'panel soft' }, h('h3', {}, tr('First, the part before this')), h('p', {}, s.partAsk), aloud(s.round, 'Record what you say')), s.passed > 0 && told(s.now, 'What you said'), marking('Not clear here', "Something that wasn't clear", 'Clear now'), read(!s.alone)],
        words: () => [marking('A new word', 'A new word or saying', 'I have it'), !s.alone && mine && link(tr('Record the talk about a word'), `/studio?story=${id}`, 'edge', 'mic'), link(tr('Look up a word'), '/look', 'edge'), read(false)],
        notice: () => marking("I don't know about this", "Something you didn't know about"),
        expand: () => { const box = h('div', { class: 'part' }), p = s.marks.some(m => m.placed) && player(), left = h('div', { role: 'status' })
          const fill = () => { const t = now().marks; box.replaceChildren(...spots(t, note, m => tick(m, 'I know now', fill), p)); left.replaceChildren(...[open(t.filter(m => !m.done).length)].filter(Boolean)) }; fill()
          return [!s.marks.length && quiet("You marked nothing here, so there's nothing to look into. Go on, or go back a step and listen once more."), p && h('div', { class: 'look panel' }, p), box, left] },
        // The people in it, and why they say what they say.
        ask: () => [list([entry(`/behind?n=${id}`, tr('What was really going on?'), tr("Who they are, why they say it like that, and what you'd have done"), s.behind, 'voices')]), open(s.open)],
        tell: () => [aloud(s.round, 'Record your telling'), told(s.end, 'What you said at the end'), told(s.first, 'What you said at first'), whole()],
      }
      page({ ...top, bottom: next }, h('div', { class: 'row' }, h('p', { class: 'quiet grow' }, tr('Step %d of %d', s.n, 10) + (s.long && ['clear', 'words', 'notice', 'expand'].includes(step) ? ' · ' + tr('Part %d of %d', s.part + 1, s.parts) : '')), before), h('h2', {}, s.label),
        h('div', { class: 'row' }, chip(tr('With my guide'), !s.alone, () => { own().stepsAlone(id, false); draw() }), chip(tr('On my own'), s.alone, () => { own().stepsAlone(id, true); draw() })),
        s.todo.map(t => h('p', {}, t)), does[step](), s.say.length > 0 && [h('h3', {}, tr('You could say')), oneOf(s.say, tr('Another sentence'))], !s.alone && mine && ['clear', 'words', 'notice', 'expand', 'ask'].includes(step) && talkAbout(id), PRIVATE(), forget())
    }
    const quietly = text => h('p', { class: 'quiet' }, text), forget = () => surely(tr('Remove these steps'), tr('The recording stays.'), tr('Remove'), () => { hush(); own().stepsForget(id); go(HOME, true) })
    draw()
  }
  /** The guide says in easy words what is in the recording, and what the learner got right. It is kept as a talk about that recording. */
  async function answer(id, rows) {
    const here = location.href, s = own().stepsOne(id); let blob = rows.get(id)?.blob
    try { blob ??= s && await fetched(id) } catch { return here === location.href && again(steps) }
    if (here !== location.href) return
    if (!s || !blob) return go(HOME, true)
    recording({ title: tr(TITLE), back: to(id), called: tr('Talk: %s', s.name).slice(0, 80), ask: s.ask, how: tr('Play it to them first, and tell them what you understood. Then record what they say.'), more: panel('The recording', play(blob, kit.signal(), { seconds: s.seconds })), apart: 'talk', mark: { talk: { of: id, stories: [] } },
      keep: made => { if (made) own().stepsAnswer(id, made); go(to(id), true) } })
  }
  return { steps }
}
