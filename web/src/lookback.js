// The end of a session with a guide: what went well and what to do next, in whichever language the two like, and now and then a minute of the learner to hear again months later.
// The rules are the app's (LookBack in the core). The sound stays in this browser (tape.js).
import { h, icon } from './dom.js'
import * as tape from './tape.js'

export default function lookingBack(kit, { own, play, entry, list, talking, FAILED, NOTHING, FULL }) {
  const { tr, k, quiet, page, button, link, scripts, voice, hush } = kit, OVER = k('A minute of you, over the months')
  const hear = line => voice.can() && h('div', { class: 'row' }, button(tr('Listen'), () => voice.say('lookback', [line], { whole: true }), 'tonal', 'play'))

  async function lookback() {
    const mine = location.href
    try { await Promise.all([kit.load.sittings(), voice.ready()]) } catch { return mine === location.href && page({ title: tr('A short look back'), back: '/practise/together' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), lookback, 'main')) }
    if (mine !== location.href) return
    const s = own().lookBack(), signal = kit.signal(), since = Date.now(), hides = kit.web().play.guideByEar() && voice.can(), wanted = own().wanted(); let { well, next } = s, clock
    const keep = () => own().lookKept(well, next), left = h('p', { class: 'quiet', role: 'status' }), time = h('time', {})
    // Only the end of the five minutes is read out, not every second.
    const tick = () => { const t = s.most - Math.floor((Date.now() - since) / 1000); if (t > 0) return time.replaceChildren(tr('Five minutes at most. Left: %s', tape.clock(t))); clearInterval(clock); time.remove(); left.textContent = tr("That's five minutes. Finish here, or go back to the language.") }
    const note = (id, value, on) => h('label', {}, tr('A few words'), h('textarea', { rows: 2, dir: 'auto', maxlength: s.letters, name: id, oninput: e => { on(e.target.value); keep() } }, value))
    const end = button(tr('Finish'), () => { keep(); own().lookDone(); history.state?.inside ? history.back() : kit.go('/practise/together', true) }, 'main')
    const stop = kit.timed()[0]; kit.leave(() => { clearInterval(clock); stop() })
    page({ title: tr('A short look back'), back: '/practise/together', bottom: end },
      h('p', {}, tr('Use any language you both know.')), h('p', { class: 'quiet' }, time), left,
      h('section', { class: 'panel soft' }, h('h3', {}, tr('For the guide')), !hides && scripts(s.guide, { big: false }), hear(s.guide)),
      wanted && wish(wanted),
      s.asks.map(q => h('section', { class: 'panel', 'data-ask': q.id }, h('h3', {}, q.gist), scripts(q.line, { big: false, en: false }), hear(q.line),
        q.id === 'well' ? note('well', well, v => { well = v }) : q.id === 'next' ? [note('next', next, v => { next = v }), quiet("You'll see it when you next sit down together.")] : quiet('Your guide says it for you. One or two things are enough.'))),
      quiet('This stays with your progress in this browser and in your backups. Leave out names and anything private.'),
      s.minute && minute(signal, on => { end.disabled = on }))
    tick(); clock = setInterval(tick, 1000)
    if (hides) voice.say('lookback', [s.guide], { whole: true })
  }
  const wish = text => h('section', { class: 'panel soft' }, h('h3', {}, tr('Last time you wanted to do this next')), h('p', { dir: 'auto' }, text))

  /** Recording this session's minute, or hearing it once it's there. [busy] is told while it is being recorded. */
  function minute(signal, busy) {
    const box = h('div', { class: 'part' }), count = h('p', { class: 'clock', role: 'timer' }, '0:00'), problem = h('p', { class: 'hide', role: 'alert' }), first = own().minutes(); let rec = null, starting = false
    const wrong = t => { problem.textContent = tr(t); problem.classList.remove('hide') }
    async function start() {
      if (starting || rec) return; starting = true; hush(); tape.hush(); problem.classList.add('hide')
      try { rec = await tape.record({ signal, most: first.most, tick: s => { count.textContent = tape.clock(s) } }) } catch { starting = false; return wrong(FAILED) }
      starting = false; count.textContent = '0:00'; talking(true); busy(true); box.replaceChildren(count, button(tr('Stop recording'), () => rec?.stop(), 'main', 'stop'))
      const take = await rec.take; rec = null; if (signal.aborted) return; talking(false); busy(false)
      if (take) try { await tape.keep(own().minutes().file, take, kit.today()); own().minute(take.seconds) } catch { wrong(FULL) } else wrong(NOTHING)
      if (!signal.aborted) await draw()
    }
    async function draw() {
      const m = own().minutes(), blob = m.today && await tape.find(m.today); if (signal.aborted) return
      box.replaceChildren(...[blob && play(blob, signal, { seconds: m.today.seconds }), button(tr(m.today ? 'Record again' : 'Record your minute'), start, 'edge', 'mic'), m.all.length > 1 && list(entry('/minutes', tr(OVER), tr("The same question each time, to hear how far you've come")))].filter(Boolean))
    }
    draw()
    return h('section', { class: 'panel' }, h('h3', {}, tr('A minute of you')), quiet("Every few sessions, the same question. Months from now you'll hear how far you've come."), scripts(first.line, { big: false }), hear(first.line), problem, box, quiet('The recording stays in this browser until you delete it.'))
  }

  /** All the minutes: the first and the latest to compare, and those in between. */
  async function minutes() {
    const mine = location.href, { gist, all } = own().minutes(), ends = [all[0], all.length > 1 && all.at(-1)].filter(Boolean), sounds = await Promise.all(ends.map(tape.find)); if (mine !== location.href) return
    const signal = kit.signal(), [time] = kit.timed(); kit.leave(time)
    page({ title: tr(OVER), back: '/practise/together', bottom: null }, h('h2', { dir: 'auto' }, gist),
      !all.length && quiet('Nothing here yet. At the end of a session with your guide, you talk for a minute.'),
      ends.length > 0 && h('div', { class: 'part' }, ends.map((t, i) => h('section', { class: 'panel' }, h('h3', {}, tr(i ? 'The latest' : 'The first time')), h('p', { class: 'quiet' }, t.when), sounds[i] ? play(sounds[i], signal, { seconds: t.seconds }) : quiet("This recording isn't in this browser."), link(tr('Listen closely, or delete it'), `/told?n=${t.id}`, 'plain')))),
      all.length > 1 ? quiet('Listen for what comes more easily now. No score, just you.') : all.length > 0 && quiet("After a few more sessions there's another, and you can hear both."),
      all.length > 2 && [h('h2', {}, tr('In between')), list(all.slice(1, -1).reverse().map(t => entry(`/told?n=${t.id}`, t.when)))],
      quiet("They stay in this browser until you delete them, and a backup of your progress doesn't hold them."))
  }
  return { lookback, minutes }
}
