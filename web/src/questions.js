// Who, where, when, why: question words by ear, and then the game in which the learner asks. QuestionRun and AskGame in the core have the rules.
import { h } from './dom.js'

/** Makes both pages, out of the pieces that all pages are made of (app.js). */
export default function pages(kit) {
  const { tr, quiet, page, button, link, chip, scripts, timed, voice } = kit, play = () => kit.web().play, back = '/practise/ear', luck = () => Math.floor(Math.random() * 2 ** 31)
  const say = lines => voice.say('questions', lines, { whole: true }), english = () => ({ en: !kit.web().settings().only })
  const answer = t => h('span', { class: 'answer' }, kit.tile(t.pic), t.small && h('span', { class: 'small' }, kit.tile(t.small)))
  const company = (guide, choose) => h('div', { class: 'row' }, chip(tr('Solo'), !guide, () => choose(false)), chip(tr('With a guide'), guide, () => choose(true)))
  const again = lines => lines.map(l => h('div', { class: 'panel' }, scripts(l, english()), voice.can() && button(tr('Listen'), () => say([l]), 'tonal', 'play')))
  async function open(title, start) {
    const at = location.href
    try { await Promise.all([kit.load.questions(), voice.ready()]) } catch { return at === location.href && page({ title, back }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => open(title, start), 'main')) }
    if (at === location.href) start()
  }

  function questions() {
    const top = { title: tr('Who, where, when, why?'), back }, [time, to] = timed(); let run, guide = false
    const start = () => { run = play().questions(luck()); show() }
    function show() {
      const s = run.step()
      if (!s) {
        voice.stop(); run.keep(); time(); const hard = run.hard()
        return page({ ...top, progress: 100, bottom: [button(tr('Another round'), () => to(start), 'edge'), link(tr('Now you ask'), '/youask', 'main')] },
          h('h2', {}, tr('You understood %d of %d', run.right(), run.total)), hard.length > 0 && [h('h3', {}, tr('Hear these once more')), again(hard)])
      }
      const mute = !guide && !voice.can(), script = kit.web().settings().hindiFirst ? 'hi' : 'ur', words = () => h('div', { class: 'part' }, s.say.map(l => scripts(l, english())))
      page({ ...top, progress: 100 * run.progress(), bottom: s.showing && button(tr('Next'), () => to(() => { run.goOn(); show() }), 'main') },
        company(guide, g => { guide = g; voice.stop(); show() }),
        h('h2', {}, tr(s.telling ? 'Not quite. This is the answer:' : s.showing ? 'A question, and its answer' : 'Which picture is the answer?')),
        guide ? h('div', { class: 'panel' }, quiet(s.showing ? 'Say this aloud, and point at the pictures as you go.' : 'Say this aloud, then let them tap the picture.'), s.say.map(l => h('p', { class: 't big', lang: script, dir: script === 'ur' ? 'rtl' : 'ltr' }, l[script])))
          : mute ? words() : button(tr('Listen'), () => say(s.say), 'tonal', 'play'),
        h('div', { class: 'whiches' }, s.tiles.map((t, n) => { const lit = s.showing && t.ask === s.ask
          return h('button', { type: 'button', class: 'which' + (lit ? ' right' : s.showing ? ' not' : ''), 'aria-label': tr('Picture %d', n + 1), 'data-ask': t.ask, onclick: () => { if (!s.showing || lit) to(() => { run.tap(t.ask); show() }) } }, answer(t), lit && h('i', { 'aria-hidden': 'true' }, '✓')) })),
        s.showing && !guide && !mute && button(tr('Show the words'), e => e.currentTarget.replaceWith(words())))
      if (!guide && !mute) say(s.say)
    }
    kit.leave(time); start()
  }

  function youask() {
    const top = { title: tr('Now you ask'), back }, [time, to] = timed(); let game, guide = false, words = false, begun = false
    const start = () => { game = play().askGame(luck(), guide); begun = false; show() }, act = f => () => to(() => { begun = true; f(); show() })
    const ask = a => to(() => { begun = true; const r = game.ask(a); show(); if (voice.can()) say([r.question, r.answer].filter(Boolean)) })
    function show() {
      const s = game.step()
      if (!s) {
        voice.stop(); game.keep(); time()
        return page({ ...top, progress: 100, bottom: [button(tr('Another game'), () => to(start), 'edge'), link(tr('Finish'), back, 'main')] },
          h('h2', {}, tr('You found all %d by asking.', game.rounds)), !guide && h('p', { class: 'quiet' }, tr('Questions it took: %s', game.counts().join(' · '))), h('h3', {}, tr('Hear the questions again')), again(game.all))
      }
      const found = s.found != null, pointed = s.pointed != null
      page({ ...top, progress: 100 * game.progress(), bottom: found ? button(tr('Next'), act(() => game.goOn()), 'main') : pointed && h('div', { class: 'either' }, button(tr('No'), act(() => game.say(false)), 'main'), button(tr('Yes'), act(() => game.say(true)), 'main')) },
        company(guide, g => { guide = g; voice.stop(); start() }),
        h('h2', {}, tr(found ? "That's the one!" : pointed ? 'Is it this one?' : guide ? 'Ask your guide' : 'Which journey is it? Ask.')),
        (pointed || !begun) && h('p', { class: 'quiet' }, pointed ? tr("Your guide says whether it's the one.") : guide ? tr("Your guide picks a journey and tells nobody. Ask in your own voice, and tap the picture once you're sure. Tap a question to hear how it's said.")
          : kit.web().settings().listenOnly ? tr("Tap a question to hear it asked and answered. Once you're sure, tap the picture.") : tr("Say the question aloud, then tap it to hear the answer. Once you're sure, tap the picture.")),
        h('div', { class: 'whiches' }, s.cards.map((tiles, n) => { const it = s.found === n, out = s.out.includes(n)
          return h('button', { type: 'button', class: 'which' + (it || s.pointed === n ? ' right' : out ? ' wrong not' : found ? ' not' : ''), 'aria-label': tr('Journey %d', n + 1), 'aria-disabled': String(!s.open || out), onclick: () => { if (s.open && !out) act(() => game.point(n))() } },
            h('span', { class: 'journey leaf wide' }, tiles.map(answer)), (it || out) && h('i', { 'aria-hidden': 'true' }, it ? '✓' : '✗')) })),
        h('div', { class: 'asks' }, s.asks.map(a => h('button', { type: 'button', class: 'choice' + (a.done && !guide ? ' picked' : ''), 'data-ask': a.ask, onclick: () => ask(a.ask) }, scripts(a.word, english())))),
        !guide && s.asked.length > 0 && (words || !voice.can() ? s.asked.map(a => h('div', { class: 'panel' }, scripts(a.question, english()), scripts(a.answer, { ...english(), big: true }))) : button(tr('Show the words'), () => { words = true; show() })))
    }
    kit.leave(time); start()
  }
  return { questions: () => open(tr('Who, where, when, why?'), questions), youask: () => open(tr('Now you ask'), youask) }
}
