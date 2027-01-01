// Votes on the activities: keep, improve or drop. What counts as one and which to ask about is the app's own code (Ratings in the core); this shows it and sends it.
import { h } from './dom.js'
import { FEEDBACK_ENDPOINT as AT, RATINGS_KEY, phoneId, markSent } from './feedback.js'

/** Makes these pages, out of the pieces that all pages are made of (app.js). */
export default function pages(kit) {
  const { tr, k, quiet, page, button, link, chip, picture, store } = kit
  // What the browser has is read each time, in case another tab voted or everything was deleted.
  const votes = () => kit.web().ratings(store.get(RATINGS_KEY), json => store.set(RATINGS_KEY, json))
  let soon
  /** Sends what is new, one lot after another. Whatever doesn't get through waits in the browser for the next time. */
  async function send() {
    clearTimeout(soon)
    for (let n = 0; n < 5; n++) {
      const batch = votes().batch(); if (!batch || !navigator.onLine) return
      try {
        const r = await fetch(`${AT}/activities`, { method: 'POST', keepalive: true, headers: { 'content-type': 'application/json' }, body: JSON.stringify({ phone: phoneId(), activities: JSON.parse(batch) }) })
        // A refusal of what was sent won't change by sending it again.
        if (!r.ok && ![400, 413, 422].includes(r.status)) return
        if (r.ok) markSent()
      } catch { return }
      votes().sent(batch)
    }
  }
  const later = () => { clearTimeout(soon); soon = setTimeout(send, 3000) }
  addEventListener('pagehide', send)

  /** Keep, improve or drop, and then the reasons for those who want to give one, unless it is [bare]. [after] is told of each vote. */
  function ballot(id, after, bare) {
    const box = h('div', { class: 'ballot' })
    const act = f => { f(votes()); draw(); later(); after?.(votes().mine(id)) }
    const draw = () => {
      const v = votes(), mine = v.mine(id), at = [...box.querySelectorAll('button')].indexOf(document.activeElement)
      box.replaceChildren(h('div', { class: 'row', role: 'group', 'aria-label': tr('Should we keep this activity?') }, v.buttons().map(b => chip(b.label, mine?.vote === b.id, () => act(x => x.vote(id, b.id))))),
        ...!bare && mine && mine.vote !== 'keep' ? [quiet("What's wrong with it? (optional)"), h('div', { class: 'row', role: 'group', 'aria-label': tr("What's wrong with it? (optional)") }, v.flaws().map(w => chip(w.label, mine.why.includes(w.id), () => act(x => x.why(id, w.id)))))] : [])
      if (at >= 0) box.querySelectorAll('button')[at]?.focus()
    }
    draw(); return box
  }
  /** The activity that this page belongs to, for the feedback box, or nothing. The box has reasons of its own. */
  function here() { const a = votes().at(location.pathname); return a && h('div', {}, h('h3', {}, tr('Should we keep this activity?')), ballot(a.id, null, true)) }
  /** On the first page, now and then: one activity done a few times. */
  function ask() {
    const a = votes().ask(); if (!a) return
    const thanks = h('div'), no = button(tr('Not now'), () => { votes().pass(a.id); box.remove() }, 'plain'), box = h('section', { class: 'panel', id: 'ask-rating' }, h('h3', {}, tr('Should we keep this activity?')), h('p', {}, h('b', {}, a.title)),
      ballot(a.id, mine => thanks.replaceChildren(mine ? quiet('Thank you. This helps us decide.') : no)), thanks)
    thanks.append(no); return box
  }
  const row = (a, ...x) => h('section', { class: 'panel', 'data-id': a.id }, h('div', { class: 'row rated' }, picture(a.pic), h('div', { class: 'grow' }, h('b', {}, a.title), h('p', { class: 'quiet' }, a.sub))), x)

  /** Every activity of one level, with a vote for each. */
  function rate(level) {
    const n = level ?? Math.min(6, Math.max(1, Math.trunc(+new URLSearchParams(location.search).get('level')) || kit.web().settings().phase || 1))
    page({ title: tr('Vote on the activities'), back: '/you' }, quiet('Which should we keep, improve or drop? A tap each is enough.'),
      h('div', { class: 'row' }, [1, 2, 3, 4, 5, 6].map(x => chip(tr('Level %d', x), x === n, () => { rate(x); scrollTo(0, 0) }))),
      votes().all().filter(a => a.level === n).map(a => row(a, ballot(a.id))), quiet('Your vote is sent without your name or account. Tap it again to take it back.'), link(tr("See everyone's votes"), '/rated', 'edge'))
  }

  /** What everyone said, with what most people want changed at the top. */
  async function rated() {
    const title = tr("Everyone's votes"), back = '/rate', at = location.href; page({ title, back }, quiet('One moment…'))
    await send(); let got
    try { const r = await fetch(`${AT}/activities`, { cache: 'no-cache' }); if (!r.ok) throw 0; got = await r.json() } catch { if (at === location.href) page({ title, back }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), rated, 'main')); return }
    if (at !== location.href) return
    const flaws = new Map(votes().flaws().map(w => [w.id, w.label])), all = votes().all().map(a => ({ ...a, ...got.activities[a.id] })), on = all.filter(a => a.keep + a.improve + a.drop > 0), HOW = { drop: k('Suggested: drop it'), improve: k('Suggested: improve it'), keep: k('Suggested: keep it') }
    const rank = a => ['drop', 'improve', undefined, 'keep'].indexOf(a.advice ?? undefined), bad = a => (a.drop * 2 + a.improve) / (a.keep + a.improve + a.drop)
    on.sort((a, b) => rank(a) - rank(b) || bad(b) - bad(a) || b.drop + b.improve - a.drop - a.improve)
    page({ title, back }, on.length ? quiet('Those that most people want changed come first. A suggestion appears once %d people have voted.', got.enough) : quiet('Nobody has voted yet.'),
      on.map(a => row(a, h('div', { class: 'tally', 'aria-hidden': 'true' }, ['keep', 'improve', 'drop'].map(v => { if (!a[v]) return; const bar = h('span', { class: v }); bar.style.flexGrow = a[v]; return bar })), h('p', {}, tr('Keep: %d · Improve: %d · Drop: %d', a.keep, a.improve, a.drop)),
        h('p', { class: 'quiet' }, [tr('Level %d', a.level), tr(HOW[a.advice] ?? k('Too few votes to say'))].join(' · ')), Object.keys(a.why).length > 0 && h('p', { class: 'quiet' }, Object.entries(a.why).sort((x, y) => y[1] - x[1]).map(([w, n]) => `${flaws.get(w) ?? w} (${n})`).join(' · ')))),
      on.length < all.length && quiet('Without a vote so far: %d', all.length - on.length), link(tr('Vote on the activities'), '/rate', 'main'))
  }
  return { rate, rated, here, ask, send }
}
