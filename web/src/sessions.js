// The forty planned sessions for a learner and a guide: one laid out on a page, what is done in it together, and what the pair puts in later ones itself. Fetched once someone wants them.
// What goes into a session, what comes back and what is next are the app's (Sessions in the core).
import { h } from './dom.js'

const SEAT = 'guftagu-session', LIST = '/sessions/all'
export default function sessions(kit) {
  const { tr, quiet, page, button, link, scripts, voice, image, go } = kit, play = () => kit.web().play
  const at = n => `/session/${n}`, speakLine = line => voice.say('together', [line], { whole: true }), hides = () => play().guideByEar() && voice.can()
  const done = () => h('span', { class: 'fit', role: 'img', 'aria-label': tr('Done') }, '✓')
  /** Back to the page of the session, without leaving this one behind it. */
  const out = n => history.state?.inside ? history.back() : go(at(n), true)
  /** What the guide is told, to read or to hear. */
  const told = (line, big) => h('section', { class: 'panel soft' }, h('h3', {}, tr('For the guide')), (!hides() || !big) && scripts(line, { big: false }), voice.can() && h('div', { class: 'row' }, button(tr('Listen'), () => speakLine(line), 'tonal', 'play')))

  /** One session: what there is to do in an hour, in order, and what is done. */
  function session(number) {
    if (number) play().sessionReturned(number); sessionStorage.removeItem(SEAT)
    const s = play().session(number); if (!s) return kit.lost()
    const n = s.n, did = s.parts.filter(p => p.done).length, next = !s.over && s.parts.find(p => !p.done), title = tr('Session %d of %d', n, s.of), looked = kit.web().mine.looked(), wanted = kit.web().mine.wanted(), again = () => { session(n); scrollTo(0, 0); kit.focus() }
    const ear = h('label', { class: 'tick' }, h('input', { type: 'checkbox', checked: play().guideByEar(), onchange: e => play().guideReads(e.target.checked) }), h('span', {}, h('b', {}, tr('By ear (no reading)')), h('br'), h('span', { class: 'quiet' }, tr('Speak every prompt for the guide aloud and hide the text.'))))
    page({ title, back: '/practise/together', progress: s.over ? 100 : 100 * did / s.parts.length, bottom: s.over
      ? [button(tr('Hold this session again'), () => { play().sessionAgain(n); again() }, 'edge'), s.after > 0 && s.after !== n && link(tr('Open session %d', s.after), at(s.after), looked ? 'main' : 'edge'), !looked && link(tr('Look back together'), '/lookback', 'main')]
      : [did > 0 && button(tr('Leave the rest and end it here'), () => { play().sessionEnd(n); again() }, 'edge'), next && link(tr(did ? 'Continue' : 'Begin'), `${at(n)}?do=${next.id}`, 'main')] },
      s.over ? [h('h2', {}, tr('Well done, both of you.')), quiet(did < s.parts.length ? "What you left out isn't missed. The next session goes by what you did." : 'The next session brings some of this back, in other words.')]
        : quiet('About an hour, with the phone between you. Stop wherever you like, and go on another day.'),
      !s.over && !did && [wanted && h('section', { class: 'panel soft' }, h('h3', {}, tr('Last time you wanted to do this next')), h('p', { dir: 'auto' }, wanted)), told(s.start), h('section', { class: 'panel' }, ear)],
      s.free && !s.over && link(tr('Choose what goes in'), at(n) + '?choose=1', 'edge'),
      h('ol', { class: 'list cards' }, s.parts.map(p => h('li', {}, h('a', { class: 'card pic' + (p === next ? ' next' : ''), href: `${at(n)}?do=${p.id}`, 'aria-current': p === next ? 'step' : null }, image(p.pic), h('span', {}, h('small', {}, p.slot), h('b', {}, p.title), p.sub && h('span', { class: 'quiet' }, p.sub)), p.done && done())))),
      link(tr('All forty sessions'), LIST, 'plain'))
  }
  /** One thing in a session: gone through here, or opened from here after a word to the guide. */
  async function part(n, id) {
    const s = play().session(n), p = s?.parts.find(p => p.id === id); if (!p) return go(at(n), true)
    const top = { title: p.title, back: at(n) }, byEar = play().guideByEar(), finish = () => out(n)
    if (!p.here) return page({ ...top, bottom: [!p.done && button(tr("We've done this"), () => { play().sessionDid(n, id); finish() }, 'edge'), button(tr('Open it'), () => { play().sessionOpen(n, id); sessionStorage.setItem(SEAT, JSON.stringify({ n, at: '/' + p.web.split(/[/?]/)[1] })); go(p.web) }, 'main')] },
      h('div', { class: 'look' }, image(p.pic, 'leaf wide')), p.sub && quiet(p.sub), told(p.tip, true))
    play().sessionOpen(n, id)
    if (p.kind === 'hello' && !s.greets) { const listenOnly = kit.web().settings().listenOnly, ended = () => { play().sessionDid(n, id); finish() }, talk = () => kit.smallTalk(top, byEar, listenOnly, speakLine, ended)
      if (!play().whenOpens()) return talk()
      const here = location.href, days = await kit.days().catch(() => null); if (here !== location.href) return
      return days ? days.opening({ top, byEar, listenOnly, speakLine }, talk) : talk() }
    const run = play().sessionRun(n, id)
    kit.guided({ top, byEar, speakLine, plan: run.plan, finish(knew, notYet) { run.keep(knew, notYet)
      page({ ...top, progress: 100, bottom: button(tr('Back to the session'), finish, 'main') }, h('h2', {}, tr('Well done, both of you.')),
        notYet.length > 0 && h('section', { class: 'panel' }, h('h3', {}, tr('To practise again')), notYet.map(l => scripts(l))), knew.length > 0 && h('section', { class: 'panel' }, h('h3', {}, tr('You knew these')), knew.map(l => scripts(l))))
      scrollTo(0, 0); kit.focus() } })
  }
  /** What goes into a later session, as the pair likes it. The order stands still while they choose. */
  function choose(n) {
    const groups = play().sessionChoices(n), boxes = groups.map(() => h('div', { class: 'whiches' })), open = groups.map(() => false)
    const draw = () => { const now = play().sessionChosen(n)
      groups.forEach((g, x) => { const l = open[x] ? g.parts : g.parts.slice(0, 8)
        boxes[x].replaceChildren(...l.map(p => h('button', { type: 'button', class: 'which named' + (now.includes(p.id) ? ' right' : ''), 'aria-pressed': String(now.includes(p.id)), 'data-id': p.id, onclick: () => { play().sessionToggle(n, p.id); draw(); boxes[x].querySelector(`[data-id="${p.id}"]`)?.focus() } }, image(p.pic, 'leaf wide'), h('span', {}, p.title), now.includes(p.id) && h('i', { 'aria-hidden': 'true' }, '✓')))) }) }
    draw()
    page({ title: tr('Choose what goes in'), back: at(n), bottom: button(tr('Back to the session'), () => out(n), 'main') }, quiet("Hellos and something from last time always stay. What you haven't done yet comes first."),
      groups.map((g, x) => [h('h2', {}, g.title), g.most > 1 && quiet('Up to %d', g.most), boxes[x], g.parts.length > 8 && button(tr('Show more'), e => { open[x] = true; draw(); e.currentTarget.remove() }, 'plain')]))
  }
  /** The forty in order. Each can be opened at any time. */
  const list = () => page({ title: tr('All forty sessions'), back: '/sessions' }, quiet('They build on each other, but any order works. One you missed can stay missed, and one you liked can be held again.'),
    h('ol', { class: 'list cards' }, play().sessions().map(s => h('li', {}, h('a', { class: 'card pic' + (s.next ? ' next' : ''), href: at(s.n) }, h('span', {}, h('small', {}, tr('Session %d', s.n) + (s.next ? ' · ' + tr('Next') : '')), h('b', {}, s.new), h('span', { class: 'quiet' }, s.strip)), s.done && done())))))

  const q = new URLSearchParams(location.search), [, kind, arg] = location.pathname.split('/')
  if (kind === 'sessions') return arg ? list() : session(0)
  const n = +arg; if (!(n >= 1 && n <= 40)) return kit.lost()
  return q.has('do') ? part(n, q.get('do')) : q.has('choose') && n >= 36 ? choose(n) : session(n)
}
