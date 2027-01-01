// For somebody who comes back after a long break: what they can still follow, the level to start from, and six sessions to get going again.
// The checks are those of play.js. What is asked, where it leads and what a session holds are the app's (Comeback in the core).
import { h } from './dom.js'

/** Makes the page, out of the pieces that all pages are made of (app.js) and the checks. [known] shows a level. */
export default function pages(kit, { ask, known }) {
  const { tr, quiet, page, button, link, picture, go } = kit, play = () => kit.web().play, back = '/you', AT = '/comeback'
  const STAGES = { REMEMBER: () => tr('Remember'), TAKE_IN: () => tr('Take in'), USE: () => tr('Use it') }
  const top = () => ({ title: tr('Coming back after a break'), back }), fresh = f => (...x) => { f(...x); scrollTo(0, 0); kit.focus() }

  async function comeback() {
    const at = location.href
    try { await Promise.all([kit.load.comeback(), kit.load.pointing(), kit.load.routines()]) } catch { return at === location.href && page(top(), h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), comeback, 'main')) }
    if (at !== location.href) return
    const now = play().comebackNow(); if (!now.begun || now.due) still(); else going()
  }
  /** What they say they can still follow. The checks go on from there, and nothing changes until they choose to start. */
  const still = () => {
    let says = 0
    const check = button(tr('Check by ear'), () => checks(says), 'main'), without = button(tr('Go on without the check'), () => found(says, false), 'plain'); check.disabled = without.disabled = true
    const picks = play().follows().map(f => h('button', { type: 'button', class: 'pick', 'aria-pressed': 'false', onclick: e => { says = f.level; check.disabled = without.disabled = false; for (const b of picks) b.setAttribute('aria-pressed', String(b === e.currentTarget)) } }, h('b', {}, f.says)))
    page({ ...top(), bottom: [without, check] }, h('h2', {}, tr('Welcome back. What can you still follow?')), quiet("Choose what fits today, not what fitted before. A few things to listen to then show whether it's so."), h('div', { class: 'part' }, picks))
  }
  function checks(says) {
    const s = play().comebackChecks(says), stop = button(tr('Stop the check'), fresh(still), 'plain')
    const next = () => s.level ? ask(s.level - 1, { ...top(), few: true, far: s.far, skip: stop }, r => { s.record(r.passed); next() }) : found(s.placed, true)
    next()
  }
  /** Where they'd start, whether the checks say so or they do, and what to beware of. */
  const found = fresh((level, heard) => {
    const was = kit.web().settings().phase, start = n => fresh(() => { play().comebackStart(n); going() })
    page({ ...top(), progress: 100, bottom: [was !== level && button(tr('Start at Level %d, where I was', was), start(was), 'plain'), button(tr('Start at Level %d', level), start(level), 'main')] },
      heard && h('h2', { role: 'status' }, tr("Here's a good starting place for you.")), known(level),
      level < was && h('p', {}, tr("It's below where you were. What you knew comes back faster than it came, and nothing you did is lost.")),
      h('section', { class: 'panel' }, h('h3', {}, tr('Sounding fluent can hide a small vocabulary')), h('p', {}, tr("With few words, you use each of them often, and talking soon feels easy. The words you're missing don't show, not even to you.")), h('p', {}, tr("So listen more than you talk, and find out about every word you don't know."))))
  })
  /** The session they're at: something to remember, to take in and to use. */
  function going() {
    const c = play().comeback(), title = tr('Getting going again'), did = c.parts.filter(p => p.done).length, next = c.parts.find(p => !p.done), again = button(tr('Check again what I can follow'), fresh(still), 'plain')
    if (c.over) return page({ title, back, progress: 100, bottom: [again, link(tr('Back to today'), '/', 'main')] }, h('h2', { role: 'status' }, tr("That's all six. You're going again.")),
      h('p', {}, tr('From now on Today carries on from here. Little and often keeps it: a few minutes on most days do more than a long evening now and then.')), h('a', { class: 'card', href: '/path' }, h('b', {}, tr('Where you are')), h('span', { class: 'quiet' }, tr('Level %d of 6', kit.web().settings().phase))))
    page({ title, back, progress: 100 * (c.at - 1 + did / 3) / c.of, bottom: [did > 0 && button(tr('Leave the rest and end it here'), fresh(() => { play().comebackEnd(); going() }), 'edge'), next && button(tr(did ? 'Continue' : 'Begin'), () => { play().comebackOpen(next.id); go(next.to) }, 'main')] },
      c.at > 1 && !did && h('h2', { role: 'status' }, tr("Session %d is done. Here's the next one, for now or for another day.", c.at - 1)), quiet('This is session %d of %d. Do it in one go, or a little at a time.', c.at, c.of),
      h('ol', { class: 'list cards' }, c.parts.map(p => h('li', {}, h('a', { class: 'card pic' + (p === next ? ' next' : ''), href: p.to, 'aria-current': p === next ? 'step' : null, onclick: () => play().comebackOpen(p.id) }, picture(p.pic), h('span', {}, h('small', {}, STAGES[p.stage]()), h('b', {}, p.title), h('span', { class: 'quiet' }, p.sub)), p.done && h('span', { class: 'fit', role: 'img', 'aria-label': tr('Done') }, '✓'))))),
      // Some of these end without a mark of their own.
      next && button(tr("I've done this") + ': ' + next.title, fresh(() => { play().comebackDid(next.id); going() }), 'edge'), again)
  }
  return { comeback }
}
