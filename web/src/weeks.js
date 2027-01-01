// A few weeks on one situation from the learner's life. Each step opens the page that is made for it, and is done when it's done there.
// The rules are the app's (Weeks in the core).
import { h } from './dom.js'

/** Makes this page, out of the pieces that all pages are made of (app.js) and those of own.js. */
export default function pages(kit, { own, at, entry, list, surely, hold }) {
  const { tr, quiet, page, button, lost, go } = kit, HOME = '/weeks', title = () => tr('A few weeks on one part of life')
  async function weeks() {
    const mine = location.href
    try { await Promise.all([hold(), kit.load.weeks(), kit.load.interviews()]) } catch { return mine === location.href && page({ title: title(), back: '/practise/speaking' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), weeks, 'main')) }
    if (mine !== location.href) return
    if (at().get('n')) return one(at().get('n'))
    const all = own().weeks(), open = id => id && go(`${HOME}?n=${id}`)
    const text = h('input', { type: 'text', dir: 'auto', maxlength: all.most, oninput: () => look() }), start = button(tr('Start with this'), () => open(own().weeksOwn(text.value, Date.now())), 'main'), look = () => { start.disabled = !text.value.trim() }; look()
    page({ title: title(), back: '/practise/speaking' }, quiet('Choose one thing you need to do in real life, and stay with it: first on your own, then with your guide, then the real thing.'),
      all.plans.length > 0 && [h('h2', {}, tr("What you're working on")), list(all.plans.map(p => entry(`${HOME}?n=${p.id}`, p.name, p.sub)))],
      h('h2', {}, tr('Choose a situation')), list(all.offers.map(o => h('li', {}, h('button', { type: 'button', class: 'card pic', 'data-pick': o.id, onclick: () => open(own().weeksBegin(o.id, Date.now())) }, kit.picture(o.pic), h('span', { class: 'part tight' }, h('b', {}, o.name), h('span', { class: 'quiet' }, o.sub)))))),
      h('label', {}, tr('Or something else you need to do'), text), start, quiet('What you write here stays with your progress in this browser and in your backups. Leave out names and anything private.'))
  }
  function one(id) {
    const p = own().weeksPlan(id); if (!p) return lost()
    const open = step => { const to = own().weeksOpen(id, step, Date.now()); if (to) go(to) }
    page({ title: title(), back: HOME, bottom: p.next && button(p.next.label, () => open(p.next.id), 'main') }, h('h2', { dir: 'auto' }, p.name),
      quiet(p.next ? 'Take a step or two at a time, over a few weeks. The order is only a suggestion.' : "You've been all the way through it. Do any of it again, or choose the next situation."),
      list(p.steps.map(s => h('li', {}, h('button', { type: 'button', class: 'card', 'data-step': s.id, onclick: () => open(s.id) }, h('span', { class: 'part tight' }, h('b', {}, s.label), h('span', { class: 'quiet' }, s.sub), s.done && h('span', { class: 'fit' }, tr('Finished')))),
        s.id === 'SAY' && p.said > 0 && kit.link(tr('Go through what you said, with your guide'), `/sentences?n=${p.said}`, 'edge')))),
      h('label', {}, tr('What still gives you trouble'), h('textarea', { rows: 2, dir: 'auto', maxlength: p.most, oninput: e => own().weeksNote(id, e.target.value) }, p.note)),
      surely(tr('Remove this plan'), tr('Its note goes. Your lists and recordings stay.'), tr('Remove'), () => { own().weeksDrop(id); go(HOME, true) }))
  }
  return { weeks }
}
