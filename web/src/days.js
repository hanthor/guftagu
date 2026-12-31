// Days, dates, the clock and the weather by ear, on a calendar and a clock, and how a session with someone else opens. Fetched once someone wants them.
// What comes next and what is said are the app's (When in the core). What it's like outside is for whoever is there to say: nothing is looked up.
import { h } from './dom.js'

export default function days(kit) {
  const { tr, quiet, page, button, link, chip, scripts, voice, drawn, tile, timed, lost } = kit, play = () => kit.web().play, BACK = '/when'
  const say = (id, lines) => voice.say(id, lines, { whole: true }), script = () => kit.web().settings().hindiFirst ? 'hi' : 'ur', english = () => ({ en: !kit.web().settings().only })
  const minuteNow = () => { const d = new Date(); return d.getHours() * 60 + d.getMinutes() }
  const tick = () => h('i', { 'aria-hidden': 'true' }, '✓')

  /** A calendar. Only what is in [open] can be tapped, and [marked] is the one being named. */
  function calendar({ rows, head, face = 'month' }, open = [], marked, tap) {
    return h('div', { class: 'calendar ' + face, role: 'group', 'aria-label': tr('Calendar') }, head && head.map(d => h('span', { class: 'head', 'aria-hidden': 'true' }, d)), rows.flat().map(c => {
      if (!c.label) return h('span', {})
      const on = open.includes(c.id) && !!c.id, right = !!c.id && c.id === marked, cls = [c.today && 'today', right && 'right', !on && 'off'].filter(Boolean).join(' '), inside = [h('b', {}, c.label), c.name && h('small', {}, c.name), right && tick()]
      return on ? h('button', { type: 'button', class: cls, 'aria-label': [c.name || c.label, c.today && tr('Today')].filter(Boolean).join(', '), 'data-id': c.id, onclick: () => tap(c.id) }, inside) : h('span', { class: cls, 'aria-current': c.today ? 'date' : null }, inside) }))
  }
  /** Drawings or clocks to tap. */
  const pictures = (items, marked, tap) => h('div', { class: 'whiches' }, items.map((i, n) => h('button', { type: 'button', class: 'which' + (i.id === marked ? ' right' : ''), 'aria-label': tr('Picture %d', n + 1), 'data-id': i.id, onclick: () => tap(i.id) }, i.clock ? drawn(i.clock) : tile(i.id), i.id === marked && tick())))

  /** Today, and every set in order. None is locked: the order is advice. */
  function list() {
    const card = (to, title, sub, pic, done) => h('li', {}, h('a', { class: 'card', href: to }, h('b', {}, title), h('span', { class: 'quiet' }, sub), done && h('span', { class: 'fit' }, tr('Finished'))))
    page({ title: tr('Days, the clock and the weather'), back: '/' }, quiet("Listen, and tap what you hear. There's nothing to read or say."),
      h('ul', { class: 'list' }, card(BACK + '/today', tr('Today'), tr("The date, the time and what it's like outside")), play().whens().map(w => card(`${BACK}/${w.id}`, w.title, w.sub, w.pic, w.done))))
  }
  function session(id) {
    const run = play().whenSession(id, Math.floor(Math.random() * 2 ** 31)); if (!run) return lost()
    const top = { title: run.title, back: BACK }, [time, to] = timed(); let guide = false
    const shown = (items, marked, tap) => run.rows ? calendar(run, items.map(i => i.id), marked, tap) : pictures(items, marked, tap)
    function end() {
      run.keep(); time(); let last = null; const box = h('div', { class: 'look' }), words = h('div', { class: 'part' })
      const draw = () => { box.replaceChildren(shown(run.items, last, id => { last = id; const i = run.items.find(i => i.id === id); if (voice.can()) say('when', [i.say]); draw(); box.querySelector(`[data-id="${id}"]`).focus() })); const i = run.items.find(i => i.id === last); words.replaceChildren(i ? scripts(i.say, english()) : '') }; draw()
      page({ ...top, progress: 100, bottom: link(tr('Finish'), BACK, 'main') }, h('h2', {}, tr('You found %d of %d by ear', run.known(), run.items.length)), quiet('Tap one to hear it again.'), box, words)
    }
    function show() {
      const s = run.step(); if (!s) return end()
      const mute = !guide && !voice.can(), l = script()
      page({ ...top, progress: 100 * run.progress() },
        h('div', { class: 'row' }, chip(tr('Solo'), !guide, () => { guide = false; show() }), chip(tr('With a helper'), guide, () => { guide = true; voice.stop(); show() })),
        h('h2', {}, tr(s.naming ? 'Listen, then tap this one' : 'Which one is it?')),
        guide && h('div', { class: 'panel' }, quiet('Say this aloud, then let them tap it.'), h('p', { class: 't big', lang: l, dir: l === 'ur' ? 'rtl' : 'ltr' }, s.say[l])),
        mute ? scripts(s.say, english()) : button(tr('Listen'), () => say('when', [s.say]), 'tonal', 'play'),
        shown(s.board, s.naming ? s.id : null, id => { if (!s.naming || id === s.id) to(() => { run.tap(id); show() }) }))
      if (!guide && !mute) say('when', [s.say])
    }
    kit.leave(time); show()
  }

  /** What there is to point at: this month, the time, and what it can be like outside. [choose] hears of the weather. */
  function pointing(t, outside, choose) {
    return [h('div', { class: 'look part' }, calendar(t), h('div', { class: 'now', role: 'img', 'aria-label': t.hour }, drawn(t.clock))), h('h3', {}, tr("What's it like outside?")),
      h('div', { class: 'skies' }, t.outside.map((w, n) => h('button', { type: 'button', class: 'which' + (w.id === outside ? ' right' : ''), 'aria-label': w.name || tr('Picture %d', n + 1), 'aria-pressed': String(w.id === outside), 'data-id': w.id, onclick: () => choose(w.id === outside ? '' : w.id) }, tile(w.id), w.id === outside && tick())))]
  }
  const back = (id, draw) => { draw(); document.querySelector(`.skies [data-id="${id}"]`)?.focus() }
  /** Today by itself: heard first, and seen in words only when asked for. */
  function today() {
    const minute = minuteNow(), [time] = timed(); let outside = '', words = !voice.can(); kit.leave(time)
    const now = () => play().whenToday(minute, outside, false)
    function draw() { const t = now()
      page({ title: tr('Today'), back: BACK }, voice.can() && button(tr('Listen'), () => say('today', now().facts), 'tonal', 'play'), words ? t.facts.map(l => scripts(l, english())) : button(tr('Show the words'), () => { words = true; draw() }, 'plain'),
        pointing(t, outside, id => { const from = id || outside; outside = id; back(from, draw); if (id && voice.can()) say('today', now().facts.slice(-1)) }), quiet("You say what it's like outside. The app never asks where you are."))
    }
    draw(); if (voice.can()) say('today', now().facts)
  }
  /** How a session with someone else opens. */
  function opening({ top, byEar, listenOnly, speakLine }, done) {
    const minute = minuteNow(), [time] = timed(); let outside = '', reveal = false, words = false; kit.leave(time)
    const now = () => play().whenToday(minute, outside, listenOnly), hidden = () => byEar && !reveal && voice.can()
    function draw() { const t = now()
      page({ ...top, bottom: button(tr('Next'), () => { time(); kit.leave(null); done() }, 'main') },
        h('section', { class: 'panel soft' }, h('h3', {}, tr('For the helper')), !hidden() && scripts(t.guide, english()), h('div', { class: 'row' }, button(tr('Hear it again'), () => speakLine(now().guide), 'tonal', 'play'),
          byEar && voice.can() && button(reveal ? tr('Hide the words') : tr('Show the words'), () => { reveal = !reveal; draw() }, 'plain'))),
        !hidden() && h('section', { class: 'panel' }, h('h3', {}, tr('For you')), scripts(t.learner, english()), words ? t.facts.map(l => scripts(l, english())) : button(tr('Show the words'), () => { words = true; draw() }, 'plain')),
        pointing(t, outside, id => { const from = id || outside; outside = id; back(from, draw); if (id && byEar) speakLine(now().facts.at(-1)) }))
    }
    draw(); if (byEar) speakLine(now().guide)
  }
  return { list, session, today, opening }
}
