// Joining a group that does something the learner likes: how to find one, and how to take part, first listening, then with small jobs, then talking.
// Groups in the core has the rules. What the learner notes is kept in this browser alone, apart from their progress.
import { h } from './dom.js'

/** Makes this page, out of the pieces that all pages are made of (app.js). */
export default function pages(kit, { at, entry, list, typed, surely, ALONE }) {
  const { tr, quiet, page, button, link, chip, scripts, speak, lost, go, hush } = kit
  const ago = n => n > 0 ? tr('%d days ago', n) : tr('Today')
  // Drawn again in place after a choice, with the keyboard still where it was.
  const redo = (act, draw) => () => { const all = () => [...document.querySelectorAll('main button')], n = all().indexOf(document.activeElement); hush(); act(); draw(); all()[n]?.focus({ preventScroll: true }) }
  const idea = (i, ...more) => h('section', { class: 'panel' }, h('b', {}, i.todo), quiet('You could say'), scripts(i.say), speak(i.say), more)

  async function groups() {
    const here = location.href, title = tr('Join a group'), back = '/practise/speaking'; let failed = false
    try { await kit.load.groups() } catch { failed = true }
    if (here !== location.href) return
    if (failed) return page({ title, back }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), groups, 'main'))
    const q = at(), web = kit.web(); if (q.get('n')) return one(+q.get('n')); if (q.get('kind')) return find(q.get('kind'))
    const mine = web.myGroups()
    page({ title, back }, h('p', {}, tr("When people do something together, they talk to each other and not to you. That's what you want to hear now, and there's always something to lend a hand with.")),
      mine.length > 0 && [h('h2', {}, tr('Your groups')), list(mine.map(g => h('li', {}, h('a', { class: 'card', href: `/groups?n=${g.id}` }, h('b', { dir: 'auto' }, g.name), h('span', { class: 'quiet' }, tr(g.step)), g.visits.length > 0 && h('span', { class: 'quiet' }, ago(g.visits[0].ago))))))],
      h('h2', {}, tr('What do you like doing?')), list(web.groupKinds().map(k => entry(`/groups?kind=${k.id}`, tr(k.label), tr(k.about), false, k.pic))), ALONE())
  }
  /** How to find a group of one kind near the learner, and a place to keep the one they found. */
  function find(kind) {
    const web = kit.web(), k = web.groupKind(kind); if (!k) return lost()
    let asking = false, name = ''
    const keep = button(tr('Keep this group'), () => { const id = web.groupJoin(kind, name); if (id) { hush(); go(`/groups?n=${id}`) } }, 'main'), look = () => { keep.disabled = !name.trim() }
    function draw() {
      const ways = web.groupFind(kind), top = { title: tr(k.label), back: '/groups' }; look()
      if (!ways.length || asking) return page(top, h('h2', {}, tr('Where do you live?')), h('div', { class: 'part' }, web.livings().map(l => chip(tr(l.label), l.on, redo(() => { web.live(l.id); asking = false }, draw)))), quiet('It only decides which ideas you see.'))
      page(top, h('h2', {}, tr('How to find a group')), ways.map(i => idea(i)), button(tr('I live somewhere else'), redo(() => { asking = true }, draw), 'plain'), quiet("Meet somewhere public at first, and tell a friend where you'll be."),
        h('h2', {}, tr('Have you found one?')), typed(tr('What you call it, and when it meets'), name, v => { name = v; look() }, { maxlength: 80, rows: 1 }), keep, ALONE())
    }
    draw()
  }
  /** One of the learner's groups: how they take part for now, what to try next time, and how each time went. */
  function one(id) {
    const web = kit.web(); if (!web.myGroup(id)) return lost()
    // Put in order once for each step, so that one just tried stays where it is and none is passed over.
    let order, turn, note = ''
    const begin = () => { order = web.groupIdeas(id); turn = 0 }, move = to => redo(() => { web.groupMove(id, to); begin() }, draw)
    function draw() {
      const g = web.myGroup(id)
      page({ title: tr(g.label), back: '/groups' }, h('h2', { dir: 'auto' }, g.name),
        h('div', { class: 'part', role: 'group', 'aria-label': tr(g.label) }, web.groupSteps().map(s => chip(tr(s.label), s.id === g.at, move(s.id)))),
        g.next && h('section', { class: 'panel soft' }, h('b', {}, tr(g.next.ask)), button(tr("Yes, I'm ready"), move(g.next.id), 'tonal')),
        h('p', {}, tr(g.about)), h('h2', {}, tr('To try next time')),
        web.meetingFew(order, turn).map(i => idea(i, g.done.includes(i.id) ? quiet("You've tried this") : button(tr('I tried this'), redo(() => web.groupTried(id, i.id), draw), 'edge'))),
        order.length > 3 && button(tr('Other ideas'), redo(() => { turn++ }, draw), 'edge'),
        h('h2', {}, tr('How was it this time?')), typed(tr("What you heard, what you did, what you didn't follow"), note, v => { note = v }, { maxlength: 500, rows: 2 }),
        button(tr('I was there'), redo(() => { web.groupWent(id, note); note = '' }, draw), 'main'), link(tr('I met someone this way'), '/met/0', 'edge'),
        g.visits.map((v, n) => h('section', { class: 'panel' }, h('p', { class: 'quiet' }, ago(v.ago)), h('p', { class: 'quiet' }, tr(v.step)), v.note && h('p', { dir: 'auto' }, v.note), surely(tr('Remove'), tr('Remove this?'), tr('Remove'), redo(() => web.groupUnvisit(id, n), draw)))),
        ALONE(), surely(tr("I don't go there any more"), tr('Remove this?'), tr('Remove'), () => { hush(); web.groupLeave(id); go('/groups') }))
    }
    begin(); draw()
  }
  return { groups }
}
