// What a learner and a helper do side by side at one screen: the learner tells something at length and the helper tells it back, everyday events told step by step, and the lists the two of them choose from.
// The rules are the app's (WebOwn in the core), and every recording stays in this browser (studio.js).
import { h, icon } from './dom.js'
import * as tape from './tape.js'
import pictures from './pictures.js'
import swaps from './swaps.js'
import toFriend from './friend.js'
import tenSteps from './steps.js'
import remembering from './remember.js'
import chatted from './afterchat.js'

/** Makes these pages, out of the pieces that all pages are made of (app.js) and those for recording and playing (own.js). */
export default function pages(kit, bits) {
  const { own, at, play, entry, list, surely, written, chips, hold, PRIVATE, talking, FAILED, NOTHING, FULL } = bits
  const { tr, quiet, page, button, link, chip, scripts, speak, picture, lost, go, timed, hush } = kit
  const say = line => h('div', { class: 'panel soft' }, scripts(line), speak(line)), trouble = () => h('p', { class: 'hide', role: 'alert' })
  const warn = (box, text) => { box.textContent = tr(text); box.classList.remove('hide') }
  /** One question at a time, so that the page stays short. */
  function oneOf(lines, another = tr('Another question')) {
    const box = h('div', { class: 'panel soft' }); let n = 0
    const draw = () => box.replaceChildren(...[scripts(lines[n % lines.length]), speak(lines[n % lines.length]), lines.length > 1 && button(another, () => { hush(); n++; draw() })].filter(Boolean)); if (lines.length) draw()
    return lines.length > 0 && box
  }
  /** A place to write one thing and add it. */
  function adding(label, most, add) {
    const text = h('input', { type: 'text', dir: 'auto', maxlength: most, 'aria-label': label, placeholder: label })
    return h('form', { class: 'row adding', onsubmit: e => { e.preventDefault(); const t = text.value.trim(); if (!t) return; text.value = ''; add(t) } }, text, h('button', { class: 'tonal' }, tr('Add')))
  }
  const loadGuides = () => Promise.all([kit.load.interviews(), kit.load.roles(), kit.load.shared(), kit.load.knownPlots()])
  const { bits: shared, ...days } = remembering(kit, { ...bits, loadGuides, oneOf, adding })
  const cue = (n, text, off) => h('div', { class: 'row cue' }, h('b', {}, String(n)), h('p', { class: 'grow', dir: 'auto' }, text), off && button(tr('Remove'), off))

  /** A helper tells something from beginning to end. [ask] is what to say to them, [how] what to know before it, [cues] are the steps they go through, if any, and [more] is what stays in sight all along. [mark] is anything else to keep with it. With [photos] of it, they go from one to the next instead, and the recording knows when. [keep] gets the id of what was recorded, or "" if they'd rather not be, and who is speaking, which [who] may have said already. */
  function recording({ title, back, called, ask, how, cues = [], more = '', photos = [], apart, mark = {}, who: by = '', keep }) {
    const signal = kit.signal(), [time] = timed(), count = h('p', { class: 'clock hide', role: 'timer' }, '0:00'), problem = trouble(), steps = h('div', { class: 'part' }), done = h('div', { class: 'part' }), about = h('div', { class: 'part' }, say(ask), h('p', { class: 'quiet' }, how))
    const face = h('div', { class: 'part' }), turns = () => (photos.length ? photos : cues).length - 1, who = h('input', { type: 'text', maxlength: 40, dir: 'auto', value: by }), foot = h('div', { class: 'play' }); let rec = null, take = null, starts = [], busy = false; kit.leave(time)
    const draw = () => {
      steps.replaceChildren(...cues.map((c, i) => { const e = cue(i + 1, c); if (rec && !photos.length && i === starts.length) { e.classList.add('now'); e.setAttribute('aria-current', 'step') } return e }))
      if (photos.length) { const n = rec ? starts.length : 0; face.classList.toggle('hide', !!take); face.replaceChildren(shared.img(photos[n], tr('Photo %d', n + 1)), photos.length > 1 ? h('p', { class: 'quiet', role: 'status' }, tr('Photo %d of %d', n + 1, photos.length)) : '') }
      about.classList.toggle('hide', !!rec); count.classList.toggle('hide', !rec)
      done.replaceChildren(...rec ? [photos.length > 1 ? quiet('Tap Next photo when your guide goes on to it. Then the photos can follow their voice.') : !photos.length && cues.length > 1 && quiet('Tap Next step as your guide goes on to it. Then you can listen a piece at a time.')].filter(Boolean) : take ? [h('div', { class: 'panel' }, play(take.blob, signal, { seconds: take.seconds })), h('label', {}, tr('Who is speaking?'), who)] : [button(tr("Go on without a recording"), () => keep('', by))])
      foot.replaceChildren(...(rec ? [starts.length < turns() && button(photos.length ? tr('Next photo') : tr('Next step'), () => { starts.push(rec.at()); draw() }, 'edge'), button(tr('Stop recording'), () => rec.stop(), 'main', 'stop')]
        : take ? [button(tr('Keep this recording'), save, 'main'), button(tr('Record again'), start, 'edge', 'mic')] : [button(tr('Start recording'), start, 'main', 'mic')]).filter(Boolean))
    }
    async function start() {
      if (busy) return; busy = true; hush(); tape.hush(); problem.classList.add('hide')
      try { rec = await tape.record({ signal, tick: t => { count.textContent = tape.clock(t) } }) } catch { busy = false; return warn(problem, FAILED) }
      busy = false; take = null; starts = []; count.textContent = '0:00'; talking(true); draw()
      const got = await rec.take; rec = null; if (signal.aborted) return; talking(false); take = got; draw(); if (!got) warn(problem, NOTHING)
    }
    async function save() {
      const id = `private_${Date.now()}_${Math.random().toString(16).slice(2, 8)}`
      try { await (await kit.studio()).saveStory({ id, title: called, speaker: who.value, script: kit.web().settings().hindiFirst ? 'hi' : 'ur', blob: take.blob, mimeType: take.blob.type, seconds: take.seconds, createdAt: Date.now(), apart, pieces: own().pieces(starts, take.seconds), photos: own().photosShown(photos, starts), ...mark }) } catch { return warn(problem, FULL) }
      await hold(); keep(id, who.value)
    }
    page({ title, back, bottom: foot }, h('div', { class: 'look part' }, about, more, photos.length > 0 && face, steps), count, done, problem, quiet('The recording stays in this browser until you delete it.')); draw()
  }

  /** Goes through a recording with the helper and puts down its new words. [id] is what they are kept under, [row] is the recording, [photos] those it was made with and when each was come to, and [ask] what to ask about it. */
  function clearing({ back, id, row, cues = [], photos = [], how, ask, plot = false, pace = 0, over }) {
    const signal = kit.signal(), whole = play(row.blob, signal, { seconds: row.seconds }), named = !photos.length && row.pieces?.length === cues.length, about = x => photos[own().photoAt(photos.map(p => p.at), x.from, true)]?.photo, words = h('div', { class: 'part' })
    const draw = () => { const n = own().newWords(id); words.replaceChildren(...n.all.map((w, i) => cue(i + 1, w, () => { own().unword(id, w); draw() })), n.room ? adding(tr('A new word'), n.most, t => { own().newWord(id, t); draw(); words.querySelector('input')?.focus() }) : '') }; draw()
    let nowPace = pace
    const paceBox = plot && h('div', { class: 'panel' })
    const drawPace = () => {
      if (!paceBox) return
      const pick = (val, label) => {
        const b = button(tr(label), () => { nowPace = nowPace === val ? 0 : val; own().clearPace(id, nowPace); drawPace() }, 'chip')
        b.setAttribute('aria-pressed', nowPace === val ? 'true' : 'false')
        return b
      }
      paceBox.replaceChildren(h('h3', {}, tr('How long did clearing up take?')), h('div', { class: 'row' }, pick(1, 'Under thirty minutes'), pick(2, 'More than thirty minutes')))
    }
    drawPace()
    page({ title: tr('Clear it up'), back, bottom: button(tr("It's all clear now"), over, 'main') }, quiet(how),
      h('div', { class: 'look part' }, h('div', { class: 'panel' }, h('h3', {}, tr('The whole recording')), whole), row.pieces?.length > 1 && h('div', { class: 'pieces' }, row.pieces.map((x, i) => h('button', { type: 'button', class: 'pick', onclick: () => whole.play(x.from, x.to) }, photos.length > 0 && shared.img(about(x), ''), h('span', { class: 'row' }, icon('play'), h('b', { dir: 'auto' }, named ? `${i + 1}. ${cues[i]}` : tr('Part %d of %d', i + 1, row.pieces.length))))))),
      oneOf(ask), paceBox, h('h2', {}, tr('New words')), quiet('Put down the ones you want to keep. Your guide explains them in the next step.'), words)
  }
  /** The helper explains each new word, and that is kept with the recording [story]. */
  function wording({ back, id, story, rows, over }) {
    const signal = kit.signal(), box = h('div', { class: 'part' }), problem = trouble(), on = button(tr("That's all of them"), over, 'main'), first = own().newWords(id); let rec = null, saying = ''
    async function explain(w) {
      if (rec) return; hush(); tape.hush(); problem.classList.add('hide'); saying = w
      try { rec = await tape.record({ signal, most: 60 }) } catch { saying = ''; return warn(problem, FAILED) }
      talking(true); draw(); const take = await rec.take; rec = null; saying = ''; if (signal.aborted) return; talking(false); if (!take) { draw(); return warn(problem, NOTHING) }
      try { const studio = await kit.studio(), was = (await studio.getStory(story)).clarifications.find(c => c.word === w); if (was) await studio.deleteClarification(story, was.id); await studio.addClarification(story, { word: w, blob: take.blob, seconds: take.seconds }) } catch { warn(problem, FULL) }
      rows.set(story, (await hold()).get(story)); if (!signal.aborted) draw()
    }
    const draw = () => { const n = own().newWords(id); on.disabled = !!rec
      box.replaceChildren(...n.all.map((w, i) => { const had = rows.get(story).clarifications.find(c => c.word === w)
        return h('div', { class: 'panel' + (saying === w ? ' soft' : '') }, cue(i + 1, w), had && saying !== w && play(had.blob, signal, { seconds: had.seconds }), saying === w ? button(tr('Stop recording'), () => rec.stop(), 'main', 'stop') : !rec && button(had ? tr('Record again') : tr('Record the explanation'), () => explain(w), 'edge', 'mic')) }),
        n.room && !rec ? adding(tr('A new word'), n.most, t => { own().newWord(id, t); draw() }) : '') }; draw()
    page({ title: tr('Keep the new words'), back, bottom: on }, first.all.length ? [h('div', { class: 'look part' }, say(first.explain)), quiet('Record a short explanation of each word.')] : quiet('No new words this time. If one comes to mind, add it here.'), problem, box)
  }

  // ---- Telling a helper something at length.
  const TALES = '/tales', STRETCH = '/stretch', loadTales = () => Promise.all(['stories', 'bridge', 'tales', 'stretch', 'turns'].map(x => kit.load[x]()))
  async function tales() {
    const q = at(), mine = location.href; await Promise.all([hold(), loadTales()]); if (mine !== location.href) return
    if (q.get('n')) return tale(q.get('n')); if (q.get('kind')) return taleKind(q.get('kind'))
    const a = own().tales()
    page({ title: tr('Tell it to your guide'), back: '/practise/together' }, quiet("You do the talking. When you've got it all across, your guide tells the same thing their own way, and you keep the recording."),
      a.going.length > 0 && [h('h2', {}, tr('Go on with')), list(a.going.map(t => entry(`/tales?n=${t.id}`, t.name, t.sub))), h('h2', {}, tr('Something new'))], list(a.kinds.map(x => entry(`/tales?kind=${x.id}`, x.label, x.sub, false, x.pic))))
  }
  /** Longer talk about the same subjects for days on end: arguing, explaining, giving a talk, and the long story. */
  async function stretch() {
    const mine = location.href; await Promise.all([hold(), loadTales()]); if (mine !== location.href) return
    const a = own().stretch()
    page({ title: tr('Talks that stretch you'), back: '/practise/together' }, quiet('Give this twenty or thirty minutes each time you meet. Keep two or three subjects going, and come back to them for days: each day has a new question about them.'),
      a.going.length > 0 && [h('h2', {}, tr('Go on with')), list(a.going.map(t => entry(`/tales?n=${t.id}`, t.name, t.sub))), h('h2', {}, tr('Something new'))], list(a.kinds.map(x => entry(`/tales?kind=${x.id}`, x.label, x.sub, false, x.pic))))
  }
  function taleKind(kind) {
    const a = own().taleKind(kind); if (!a) return lost()
    const begin = (text, about = '') => { const id = own().taleNew(kind, text, about, Date.now()); if (id) go(`/tales?n=${id}`) }, some = [...a.heard, ...a.ideas]
    page({ title: a.label, back: a.stretch ? STRETCH : TALES }, quiet_(a.sub), adding(a.hint, a.most, t => begin(t)), a.heard.length ? h('h3', {}, tr("Stories you've heard here")) : some.length > 0 && h('h3', {}, tr('Or begin with one of these')),
      h('div', { class: 'row' }, some.map(x => button(x.name, () => begin('', x.about), 'chip'))), a.all.length > 0 && [h('h2', {}, tr('Begun already')), list(a.all.map(t => entry(`/tales?n=${t.id}`, t.name, t.sub, t.done)))], PRIVATE())
  }
  const quiet_ = text => h('p', { class: 'quiet' }, text)
  async function tale(id) {
    const mine = location.href, rows = await hold(); if (mine !== location.href) return
    const t = own().tale(id); if (!t) return lost()
    const TOP = t.stretch ? STRETCH : TALES
    const signal = kit.signal(), [time, to] = timed(), again = () => tale(id), step = f => to(f), news = t.kind === 'news', sound = r => r && rows.get(r.id)?.blob && play(rows.get(r.id).blob, signal, { seconds: r.seconds }); kit.leave(time)
    const WAYS = { TELL: () => t.turns ? turnsPart(id) : tellPart(id), RECORD: record, CLEAR: clear }
    function record() { recording({ title: tr('Your guide tells it'), back: TOP, called: t.called, ask: t.retell, how: tr("Let them say it the way they'd say it to anyone. Don't stop them. You can ask about it afterwards."), cues: t.turns?.cues, apart: 'tale', keep: s => { own().taleKept(id, s); step(again) } }) }
    function clear() {
      const signal = kit.signal(), s = t.parts.at(-1).story, row = rows.get(s.id), cues = t.turns?.cues ?? [], whole = play(row.blob, signal, { seconds: s.seconds })
      page({ title: tr('Clear it up'), back: TOP, bottom: button(tr("It's all clear now"), () => { own().taleClear(id); step(again) }, 'main') }, quiet("You know what it's about: it's your own story, or one you've just talked over. Listen for how your guide says the things that were hard for you."),
        h('div', { class: 'look panel' }, h('h3', {}, tr('The whole recording')), whole), cues.length > 1 && row.pieces?.length === cues.length && h('div', { class: 'pieces' }, row.pieces.map((x, i) => h('button', { type: 'button', class: 'pick', onclick: () => whole.play(x.from, x.to) }, h('span', { class: 'row' }, icon('play'), h('b', { dir: 'auto' }, `${i + 1}. ${cues[i]}`))))), oneOf(own().unclear()))
    }
    const parts = t.parts.map((p, i) => h('div', { class: 'panel' + (i === t.parts.length - 1 && t.step ? ' soft' : ''), 'data-part': p.n }, h('div', { class: 'row' }, h('h3', { class: 'grow', dir: 'auto' }, t.stretch ? tr('Day %d', p.n) : t.more ? tr('Part %d', p.n) : t.name), p.whole && h('span', { class: 'fit' }, tr('Done'))),
      p.ask && quiet_(p.ask), p.told ? quiet_(p.when) : quiet('Not told yet'), p.told && t.turns && turnList(t.turns), p.note && [quiet('It stopped here:'), written(p.note)], p.story && [quiet_([tr("Your guide's telling"), p.story.speaker].filter(Boolean).join(' · ')), sound(p.story)], p.mine && [link(`${t.stretch ? tr('Listen to yourself and mark it') : tr('Your own telling')} · ${p.mine.when}`, `/told?n=${p.mine.id}`), t.stretch && link(tr('Give it again'), `/tell?again=${p.mine.id}`, 'edge', 'mic')],
      i === t.parts.length - 1 && p.told && h('div', { class: 'row' }, t.kind === 'parts' && button(p.note ? tr('Change where it stopped') : tr('Write down where it stopped'), () => step(WAYS.TELL)), p.story && button(tr('Record your guide again'), () => step(record))))).reverse()
    page({ title: t.name, back: TOP, bottom: t.step ? button(t.next, () => step(WAYS[t.step]), 'main') : t.goesOn && button(news ? tr("What's new about it?") : t.stretch ? tr('Go on with the next question') : tr('Tell the next part'), () => { own().taleOn(id); step(() => tellPart(id)) }, 'main') },
      quiet_(t.label), t.over && (t.stretch ? quiet("You've finished with this subject.") : quiet('This story is finished.')), parts, t.goesOn && button(news ? tr('Nobody talks about it any more') : t.stretch ? tr("We've finished with this subject") : tr('That was the end of the story'), () => { own().taleOver(id, true); step(again) }, 'edge'), t.over && button(tr("There's more to it after all"), () => { own().taleOver(id, false); step(again) }, 'edge'),
      t.turns && !t.step && link(tr('Tell all of it yourself'), `/tell?q=${encodeURIComponent(t.round)}`, 'edge', 'mic'), (t.done || t.goesOn) && link(tr('Now tell it to someone else too. It gets better every time.'), `/passon?n=tale:${id}`, 'edge'), surely(tr('Remove'), tr('What you put down about it goes. The recordings stay.'), tr('Remove'), () => { own().untale(id); go(TOP, true) }))
  }
  /** What was said in a story made up by turns, and by whom. */
  const turnList = s => h('div', { class: 'part' }, s.all.map((x, i) => h('div', { 'data-turn': i + 1 }, quiet_(`${i + 1} · ${x.mine ? tr('You') : tr('Your guide')}`), x.words && written(x.words))))
  /** The two of them make up a story, a sentence each: whose turn it is, and a few words for each sentence if they like. */
  async function turnsPart(id) {
    const mine = location.href; await hold(); if (mine !== location.href) return
    const t = own().tale(id), s = t.turns, [time, to] = timed(), again = () => to(() => turnsPart(id)); kit.leave(time)
    const words = h('input', { type: 'text', dir: 'auto', maxlength: t.most }), said = () => own().turnSaid(id, words.value), hint = h('div', { class: 'part' }); let more = 0
    const draw = () => { const [way, ask] = s.hint(more); hint.replaceChildren(quiet('You could begin with this:'), scripts(way), quiet('Or think about this:'), scripts(ask), speak(ask), button(tr('Another idea'), () => { hush(); more++; draw() })) }; if (s.mine && !s.full) draw()
    page({ title: tr('Make it up'), back: TALES, bottom: h('div', { class: 'play' }, !s.full && button(tr('Said it'), () => { said(); again() }, 'main'), s.canEnd && button(tr('That was the end of the story'), () => { if (words.value.trim()) said(); own().taleTold(id); to(() => tale(id)) }, 'edge')) },
      !s.all.length && [quiet_(t.how), h('h3', {}, tr('For your guide')), say(t.help)], s.first && [h('h3', {}, tr('It begins like this')), say(s.first)],
      s.full ? quiet("That's a long story! Bring it to its end.") : h('div', { class: 'panel' }, h('h2', {}, s.mine ? tr('Your turn') : tr("Your guide's turn")), s.mine ? hint : !s.all.length && !s.first ? quiet('They begin the story with one sentence.') : quiet('They go on from your sentence with one of their own.'), h('label', {}, tr('A few words to remember it by, if you like'), words)),
      !s.canEnd && quiet_(tr('It can end once there are %d sentences.', s.least)), s.all.length > 0 && [h('h3', {}, tr('The story so far')), turnList(s), button(tr('Take back the last sentence'), () => { own().turnUndo(id); again() })])
  }
  /** The learner tells it, face to face. Recording themselves is up to them. */
  async function tellPart(id) {
    const mine = location.href, rows = await hold(); if (mine !== location.href) return
    const t = own().tale(id), signal = kit.signal(), [time, to] = timed(), news = t.kind === 'news', now = t.parts.at(-1), before = t.before && rows.get(t.before.id)?.blob; kit.leave(time)
    page({ title: t.stretch ? t.label : news ? tr('Talk it over') : tr('Tell it'), back: t.stretch ? STRETCH : TALES, bottom: button(news || t.kind === 'view' ? tr("We've talked it over") : tr("I've told it"), () => { own().taleTold(id); to(() => tale(id)) }, 'main') },
      h('div', { class: 'look part' }, t.prompt && h('div', { class: 'panel soft' }, scripts(t.prompt, { big: true }), speak(t.prompt)),
        t.parts.length > 1 && (t.stopped || before) && h('div', { class: 'panel' }, h('h3', {}, tr('Where you had got to')), t.stopped && written(t.stopped), before && [quiet('Hear the last part again before you go on.'), play(before, signal, { seconds: t.before.seconds })])),
      quiet_(t.how), t.ways.length > 0 && [h('h3', {}, tr('Useful along the way')), chips(t.ways)], h('h3', {}, tr('For your guide')), say(t.help),
      t.kind === 'parts' && h('label', {}, tr('Where did it stop today? A few words'), h('input', { type: 'text', dir: 'auto', maxlength: t.most, value: now.note, oninput: e => own().taleNote(id, e.target.value) })),
      link(now.mine ? tr('Record myself again') : t.stretch ? tr('Record myself talking') : tr('Record myself telling it'), `/tell?q=${encodeURIComponent(t.round)}`, 'edge', 'mic'), now.mine && link(`${t.stretch ? tr('Listen to yourself and mark it') : tr('Your own telling')} · ${now.mine.when}`, `/told?n=${now.mine.id}`))
  }

  // ---- Everyday events, a step at a time.
  async function events() {
    const q = at(), mine = location.href; await Promise.all([hold(), loadGuides()]); if (mine !== location.href) return
    if (q.get('n')) return event(q.get('n')); let marking = false
    const draw = () => page({ title: tr('How a day goes'), back: '/practise/together' }, marking ? quiet("Tap everything you've done yourself, here or anywhere else.") : quiet("Choose something you've done yourself. Then sit down with someone who speaks the language, and let them tell you how it goes."),
      button(marking ? tr('Back to the list') : tr("Mark what you've done yourself"), () => { marking = !marking; draw() }, 'edge'),
      own().events().filter(a => a.all.length).map(a => [h('h2', {}, a.label), marking ? h('div', { class: 'row' }, a.all.map(e => { const c = chip(e.name, e.lived, () => { e.lived = !e.lived; own().lived(e.id, e.lived); c.setAttribute('aria-pressed', e.lived) }); return c })) : list(a.all.map(e => entry(`/events?n=${e.id}`, e.name, e.sub, e.done)))]))
    draw()
  }
  /** Places and things the two of them both know. They go through the same steps. */
  async function known() {
    const mine = location.href; await Promise.all([hold(), loadGuides()]); if (mine !== location.href) return
    const k = own().known()
    page({ title: tr('Places and things we both know'), back: '/practise/together' }, quiet("Choose a place you've both been to, or something you can both hold. You know it already, so you'll follow more of what your guide says about it."),
      k.spots.map(s => [h('h2', {}, s.label), list(s.all.map(e => entry(`/events?n=${e.id}`, e.name, e.sub, e.done, e.pic)))]),
      h('h2', {}, tr('Somewhere or something else')), quiet('Put a place or a thing of your own on your lists, and go through it in the same way.'), k.lists.map(l => link(l.label, `/lists?kind=${l.id}`, 'edge')))
  }
  async function event(id) {
    const mine = location.href, rows = await hold(); await shared.ready(own().photosOf(id)).catch(() => {}); if (mine !== location.href) return
    const e = own().event(id), day = e?.list === 'day'; if (!e) return lost()
    const back = day ? '/remember' : /^(own|play|plot)-/.test(id) ? `/lists?kind=${e.list}` : e.known ? '/known' : '/events', [time, to] = timed(), over = step => { own().eventOver(id, step); to(() => event(id)) }; kit.leave(time)
    const open = step => step === 'TELL' ? go(`/tell?q=${encodeURIComponent(e.round)}`) : to(WAYS[step])
    /** The steps, in a box that is drawn again whenever one changes. */
    const cues = (box, draw, off = true) => box.replaceChildren(...own().event(id).cues.map((c, i) => cue(i + 1, c, off && (() => { own().uncue(id, i); draw() }))))
    const named = step => e.steps.find(s => s.id === step).label, doing = () => e.doings.length > 0 && [h('h3', {}, tr('One of you says it, the other does it')), oneOf(e.doings, tr('Something else to do'))]
    const WAYS = {
      LIST() {
        const box = h('div', { class: 'part' }), on = button(tr("That's the short version"), () => over('LIST'), 'main'), few = h('p', { class: 'quiet' }, e.says.fewest), draw = () => { cues(box, draw); const { enough } = own().event(id); on.disabled = !enough; few.classList.toggle('hide', enough) }; draw()
        page({ title: named('LIST'), back, bottom: on }, h('div', { class: 'look panel soft' }, scripts(e.ask, { big: true }), speak(e.ask)), h('p', { class: 'quiet' }, e.says.put), day && shared.pictures(e), box, adding(e.says.next, e.most, t => { own().cue(id, 999, t); draw() }), few)
      },
      EXPAND() {
        const box = h('div', { class: 'part' }), on = button(tr('Nothing is missing now'), () => over('EXPAND'), 'main'); let where = e.cues.length
        const draw = focus => {
          const { cues, full, enough } = own().event(id), all = []; on.disabled = !enough
          for (let i = 0; i <= cues.length; i++) {
            if (!full) all.push(Math.min(where, cues.length) === i ? adding(e.says.missing, e.most, t => { own().cue(id, i, t); where = i + 1; draw(true) }) : button('+ ' + e.says.here, () => { where = i; draw(true) }, 'start'))
            if (i < cues.length) all.push(cue(i + 1, cues[i], () => { own().uncue(id, i); if (where > i) where--; draw() }))
          }
          box.replaceChildren(...all); if (focus) box.querySelector('input')?.focus()
        }; draw()
        page({ title: named('EXPAND'), back, bottom: on }, h('p', { class: 'quiet' }, e.says.gaps), h('div', { class: 'look part' }, doing(), day && shared.pictures(e, false), oneOf([...e.photos.length ? e.asks : [], ...e.between])), box)
      },
      RECORD() {
        const { cues } = own().event(id)
        recording({ title: tr('Record it'), back, called: e.called, ask: e.whole, cues, apart: 'event', how: e.says.record, more: doing(), photos: [...e.photos],
          keep: s => { if (s) { own().eventKept(id, s); to(() => event(id)) } else go(`/tell?q=${encodeURIComponent(e.round)}`) } })
      },
      CLEAR() { clearing({ back, id, row: rows.get(e.story.id), cues: e.cues, photos: shared.still(rows.get(e.story.id), e), how: "Listen right through first. Then go piece by piece with your guide, and stop wherever something isn't clear.", ask: own().unclear(), plot: e.plot, pace: e.clearPace, over: () => over('CLEAR') }) },
      WORDS() { wording({ back, id, story: e.story.id, rows, over: () => over('WORDS') }) },
    }
    page({ title: e.name, back, bottom: e.before ? button(tr("We've done it"), () => { own().lived(id, true); to(() => event(id)) }, 'main') : e.next && button(e.nextLabel, () => open(e.next), 'main') }, !e.own && h('div', { class: 'panel soft' }, scripts(e.line), speak(e.line)), e.play && link(tr('Act it out with the cards first'), `/role/${e.play}`, 'edge'),
      (e.events || e.known) && [h('label', { class: 'tick' }, h('input', { type: 'checkbox', checked: e.lived, onchange: x => { own().lived(id, x.target.checked); x.target.closest('label').nextElementSibling.classList.toggle('hide', x.target.checked) } }), h('b', {}, e.livedLabel)), h('p', { class: 'quiet' + (e.lived ? ' hide' : '') }, e.notYet)],
      day && shared.day(e, id, rows),
      e.steps.map(s => h('button', { type: 'button', class: 'pick', disabled: !s.open, 'data-step': s.id, 'aria-current': s.id === e.next ? 'step' : null, onclick: () => open(s.id) }, h('b', {}, `${s.n}. ${s.label}`), h('span', {}, s.sub), s.over && h('span', { class: 'fit' }, tr('Done')))), e.map && link(tr('Draw a map of it together'), `/sketches?q=${e.map}`, 'edge'), !e.before && !e.shelved && quiet('You can stop after any step and go on another day.'))
  }

  // ---- Lists to choose from.
  const marks = l => h('div', { class: 'row' }, l.marks.map(m => h('span', { class: 'quiet', role: 'img', 'aria-label': m.said }, (m.done ? '● ' : '○ ') + m.label)))
  async function lists() {
    const kind = at().get('kind'), mine = location.href; await Promise.all([hold(), loadGuides()]); if (mine !== location.href) return
    if (kind) return one(kind)
    const a = own().lists(), n = a.next
    page({ title: tr('Lists to draw on'), back: '/practise/together', bottom: n && link(n.next, `/events?n=${n.id}`, 'main') }, quiet("Keep these lists with your guide. Whenever something comes to mind, put it down, and you'll always have something to do together."),
      n && h('div', { class: 'panel soft' }, h('h3', {}, tr('Do this next')), h('b', { dir: 'auto' }, n.name), quiet_(n.list), marks(n), a.others && button(tr('Something else instead'), () => { own().other(); lists() })), list(a.kinds.map(x => entry(`/lists?kind=${x.id}`, x.label, x.sub, false, x.pic))))
  }
  function one(kind) {
    const a = own().list(kind), draw = () => one(kind); if (!a) return lost()
    page({ title: a.label, back: '/lists' }, quiet_(a.sub), adding(a.hint, a.most, t => { own().listAdd(kind, t, Date.now()); draw(); document.querySelector('.adding input')?.focus() }), a.events && link(tr('Choose from everyday events'), '/events', 'edge'), a.known && link(tr('Choose from places and things'), '/known', 'edge'), kind === 'day' && link(tr('Ideas, and how it goes'), '/remember', 'edge'),
      list(a.all.map(l => h('li', {}, h('div', { class: 'panel grow', 'data-idea': l.id }, h('a', { href: `/events?n=${l.id}`, dir: 'auto' }, h('b', {}, l.name)), marks(l),
        h('div', { class: 'row' }, l.id === a.next ? h('b', { class: 'grow' }, tr('This is next')) : h('span', { class: 'grow' }, !l.told && button(tr('Do this next'), () => { own().choose(l.id); draw() })), l.begun || l.told || own().photosOf(l.id).length ? surely(tr('Remove'), tr('What you put down about it goes too. A recording of it stays.') + (own().photosOf(l.id).length ? ' ' + tr('Its photos go from Guftagu. Your own copies stay where they are.') : ''), tr('Remove'), () => { shared.drop(own().unlist(l.id)); draw() }) : button(tr('Remove'), () => { own().unlist(l.id); draw() })))))),
      a.plots && quiet("Tap one that you've both seen or read, in any language. Your guide can watch it again beforehand."),
      a.fit && h('div', { class: 'panel soft' }, h('h3', {}, tr('Good fit for now')), h('b', { dir: 'auto' }, a.fit.name), quiet_(a.fit.reason), button(tr('Put on the list'), () => { own().listOffer(kind, a.fit.id, Date.now()); draw() }, 'edge')),
      a.offers.map(o => [h('h3', {}, o.label), h('div', { class: 'row' }, o.all.map(p => button(p.name, () => { own().listOffer(kind, p.id, Date.now()); draw() }, 'chip')))]), a.plots && link(tr('Watch a film together'), '/cinema', 'edge'), PRIVATE())
  }
  return { bits: { recording, oneOf, adding }, ...days, ...toFriend(kit, { ...bits, say, trouble, warn, recording, oneOf }), ...tenSteps(kit, { ...bits, say, recording, oneOf }), tales, stretch, events, known, lists, ...pictures(kit, { ...bits, say, trouble, warn, recording }), ...swaps(kit, { ...bits, say, recording, clearing, wording }), ...chatted(kit, { own, at, hold, loadGuides }) }
}
