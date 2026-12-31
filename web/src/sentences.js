// The learner's own recording, sentence by sentence, with someone who can say how people here would put it. Their version is kept beside the learner's.
// The rules are the app's (WebOwn in the core), and both voices stay in this browser (tape.js).
import { h, icon } from './dom.js'
import * as tape from './tape.js'

/** Makes these pages, out of the pieces that all pages are made of (app.js) and those for recording and playing (own.js). */
export default function pages(kit, bits) {
  const { own, at, play, entry, list, written, texts, talking, FAILED, NOTHING, FULL } = bits
  const { tr, quiet, page, button, link, chip, scripts, speak, lost, timed, hush } = kit, TITLE = () => tr('Sentence by sentence'), PAGE = '/sentences'

  async function sentences() {
    const n = +at().get('n'), mine = location.href; await Promise.all([texts(), kit.load.real()]).catch(() => {}); if (mine !== location.href) return
    if (n) return through(n)
    const all = own().tellings(), here = await Promise.all(all.map(t => tape.find(t))); if (mine !== location.href) return
    const some = all.filter((t, i) => here[i])
    page({ title: TITLE(), back: '/practise/together' }, h('p', {}, tr('Listen to a recording of yourself with someone who speaks the language. Stop after each sentence, and let them say it their own way.')),
      some.length ? [h('h2', {}, tr('Which recording?')), list(some.map(t => entry(`${PAGE}?n=${t.id}`, t.gist, t.when, own().sentences(t.id).over)))] : [quiet('First record yourself telling something.'), link(tr('Tell me about your day'), '/tell', 'tonal', 'mic')])
  }
  /** One recording. The page stays while its parts change, so that the recording goes on from where it is. */
  async function through(id) {
    const mine = location.href, first = own().sentences(id); if (!first) return lost()
    const [blob, voices] = await Promise.all([tape.find(first.it), Promise.all(first.said.map(async x => [x.n, x.sound && await tape.find(x.sound)]))]); if (mine !== location.href) return
    const title = TITLE(), back = `/told?n=${id}`; if (!blob) return page({ title, back }, quiet("This recording isn't in this browser."))
    const signal = kit.signal(), [time] = timed(), sounds = new Map(voices), foot = h('div', { class: 'play' }), stage = h('div', { class: 'look part' }), below = h('div', { class: 'part' }), long = first.it.seconds; kit.leave(time)
    // Where they are: listening, asking about the sentence between [from] and [to], or putting down another way to say it.
    let step = 'HEAR', from = 0, to = 0, changing = null, key = ''
    const now = () => own().sentences(id), player = play(blob, signal, { seconds: long, onEnd: () => { if (step === 'HEAR') stopAt(long) } }), so = h('p', { class: 'clock', role: 'timer' }, '0:00'), end = button(tr('The sentence ends here'), () => stopAt(player.at()), 'main', 'stop')
    const part = (a, b, label) => { const e = button(label, () => player.on() ? player.stop() : player.play(a, b), 'edge', 'play'); return e }
    const stopAt = x => { step = 'ASK'; to = Math.min(Math.max(x, from), long); player.stop(); draw() }
    const hear = start => { step = 'HEAR'; player.play(start) }, goOn = () => { from = now().start; hear(from) }
    player.watch(() => { so.textContent = tape.clock(player.at()); end.disabled = player.at() <= from + first.short; if (step === 'HEAR' && key !== `${player.on()} ${player.failed()}`) draw() })
    const say = line => h('div', { class: 'panel soft' }, scripts(line), speak(line))
    function draw() {
      key = `${player.on()} ${player.failed()}`; const s = now(), about = h('p', {}, h('b', { dir: 'auto' }, s.it.gist)), put = (box, ...all) => box.replaceChildren(...all.flat(9).filter(Boolean))
      if (step === 'OTHER') return version(s, put)
      const playing = step === 'HEAR' && player.on(); if (!playing) talking(false)
      if (step === 'ASK') {
        put(stage, about, say(s.ask), h('div', { class: 'row' }, part(from, to, tr('Hear it again')), to < long && button(tr('The sentence goes on'), () => hear(Math.max(from, to - s.lead)))))
        put(foot, button(tr('Yes, just like that'), () => { own().sentencesHeard(id, to); if (now().over) { player.stop(); step = 'HEAR'; draw() } else goOn() }, 'main'), button(tr("They'd say it another way"), () => { player.stop(); changing = null; step = 'OTHER'; draw() }, 'edge'))
        return put(below)
      }
      if (playing) { put(stage, about, say(s.how), so); put(foot, end); return put(below) }
      put(stage, about, s.over ? [h('h2', {}, tr("That's the whole recording.")), !s.said.length ? quiet('People here would say it the way you did.') : s.ready ? quiet("Hear each pair once more. What's the difference? Then tell it again.") : quiet("Hear each pair once more. What's the difference?"), button(tr('Go through it again'), () => { own().sentencesAfresh(id); draw() })]
        : [say(s.how), quiet("Listen together. If you're alone, stop where you'd say it another way now.")], player.failed() && h('p', { class: 'quiet', role: 'alert' }, tr("This recording didn't play.")))
      put(foot, !s.over ? button(s.far ? tr('Go on listening') : tr('Listen from the start'), goOn, 'main', 'play') : s.ready ? link(tr('Tell it again'), `/tell?again=${id}`, 'main', 'mic') : link(tr('Finish'), back, 'main'))
      put(below, s.often.length > 0 && [h('h2', {}, tr('This keeps coming up')), list(s.often.map(o => entry(`/forms?n=${o.id}`, o.gist, tr('%d times so far. Hear how people use it.', o.times))))], s.said.length > 0 && h('h2', {}, tr('Said another way')), s.said.map(x => pair(s, x)),
        quiet('What your helper records stays in this browser, and goes when you delete your own recording. What you write is in your backups too, so leave out names and anything private.'))
    }
    /** How a speaker says it, to hear and to read. */
    const theirs = x => [sounds.get(x.n) && h('div', { class: 'play', role: 'group', 'aria-label': tr('Hear how they say it') }, quiet('Hear how they say it'), play(sounds.get(x.n), signal, { seconds: x.sound?.seconds })), x.theirs && written(x.theirs)]
    /** What the learner said beside how a speaker says it. */
    function pair(s, x) {
      const next = chip(tr('Say it like this next time'), x.next, () => { own().sentenceNext(id, x.n, !x.next); draw() }); next.disabled = !x.next && s.room <= 0
      return h('div', { class: 'panel', 'data-sentence': x.n }, h('div', { class: 'row' }, h('span', { class: 'quiet grow' }, x.clock), button(tr('Remove'), async () => { own().unsentence(id, x.n); sounds.delete(x.n); draw(); await tape.drop(x.file).catch(() => {}) })),
        part(x.from, x.to, tr('Hear what I said')), x.mine && written(x.mine), theirs(x), x.why && h('p', { class: 'quiet', dir: 'auto' }, x.why),
        h('div', { class: 'row' }, next, button(x.mine && x.theirs ? tr('Change') : tr('Write it down'), () => { player.stop(); tape.hush(); changing = x; step = 'OTHER'; draw() })))
    }
    /** Puts a speaker's version beside a sentence: spoken, written or both. */
    function version(s, put) {
      const x = changing ?? { n: s.n, from, to, file: s.file, day: s.day, mine: '', theirs: '', why: '' }, text = { mine: x.mine, theirs: x.theirs, why: x.why }, problem = h('p', { class: 'hide', role: 'alert' }), voice = h('div', { class: 'part' }), count = h('p', { class: 'clock', role: 'timer' }, '0:00'); let take = null, rec = null, busy = false
      const wrong = t => { problem.textContent = tr(t); problem.classList.remove('hide') }, leave = asked => { tape.hush(); step = asked ? 'ASK' : 'HEAR'; changing = null; draw() }
      const keep = button(tr('Keep it'), save, 'main'), had = () => sounds.get(x.n), look = () => { keep.disabled = !take && !had() && !text.theirs.trim() }
      const field = (name, label) => h('label', {}, label, h('textarea', { rows: 2, dir: 'auto', maxlength: s.letters, oninput: e => { text[name] = e.target.value; look() } }, text[name]))
      async function record() {
        if (busy) return; busy = true; hush(); tape.hush(); problem.classList.add('hide')
        try { rec = await tape.record({ signal, tick: t => { count.textContent = tape.clock(t) } }) } catch { busy = false; return wrong(FAILED) }
        busy = false; take = null; count.textContent = '0:00'; talking(true); show()
        const got = await rec.take; rec = null; if (signal.aborted) return; talking(false); take = got; show(); if (!got) wrong(NOTHING)
      }
      async function save() {
        // Nothing is lost if the recording can't be kept: it stays here, and they can try again.
        if (take) { try { await tape.keep(x.file, take, x.day) } catch { return wrong(FULL) } sounds.set(x.n, take.blob) }
        if (signal.aborted) return
        own().sentence(id, x.n, x.from, x.to, text.mine, text.theirs, text.why, take ? Math.max(take.seconds, s.short) : had() ? x.sound.seconds : 0); leave(false)
      }
      function show() {
        const sound = take?.blob ?? had(); look()
        put(voice, rec ? [h('p', { role: 'status' }, tr('Recording…')), count] : [h('div', { class: 'row' }, part(x.from, x.to, tr('Hear what I said')), button(sound ? tr('Record it again') : tr('Record your helper'), record, 'edge', 'mic')), sound && h('div', { class: 'panel' }, h('h3', {}, tr('Hear how they say it')), play(sound, signal, { seconds: take?.seconds ?? x.sound?.seconds }))])
        put(foot, rec ? button(tr('Stop recording'), () => rec.stop(), 'main', 'stop') : [keep, button(tr('Cancel'), () => leave(!changing))])
      }
      put(stage, h('h2', {}, tr('How would they say it?')), say(s.say), voice, problem); show()
      put(below, h('h3', {}, tr('Write it down too, if you like')), quiet('With both written down, the app can find the forms you often miss.'), field('mine', tr('What I said')), field('theirs', tr('How they say it')), field('why', tr("What's the difference?")))
    }
    page({ title, back, bottom: foot }, stage, below); draw()
  }
  return { sentences }
}
