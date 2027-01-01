// Telling the same story to one person after another: which stories may be told, how to begin, and who has heard each.
// The rules are the app's (PassOn in the core). Who has heard what has a place of its own in this browser, which no backup takes.
import { h } from './dom.js'

/** Makes these pages, out of the pieces that all pages are made of (app.js) and those of own.js. */
export default function pages(kit, { own, at, entry, list, hold }) {
  const { tr, quiet, page, button, chip, scripts, speak, go } = kit, HOME = '/passon', ALONE = () => quiet('Who has heard what stays on this device only, and out of every backup.')
  const to = key => `${HOME}?n=${encodeURIComponent(key)}`, say = line => h('div', { class: 'panel soft' }, scripts(line), speak(line)), one = t => entry(to(t.key), t.name, t.sub, t.enough)
  async function passon() {
    const mine = location.href; await Promise.all([hold(), ...['stories', 'bridge', 'tales', 'stretch', 'turns'].map(x => kit.load[x]())]); if (mine !== location.href) return
    const t = at().get('n') && own().passOne(at().get('n')); if (t) return t.private || t.undecided ? may(t) : tell(t)
    const a = own().passOn(), text = h('input', { type: 'text', dir: 'auto', maxlength: a.most, 'aria-label': tr("A story you'd like to tell"), placeholder: tr("A story you'd like to tell") })
    page({ title: tr('Tell it to many people'), back: '/practise/speaking' }, quiet('Tell a story to a friend, then to a neighbour, then to someone at work. By the fifth person it comes easily.'),
      a.due && [h('h2', {}, tr('Tell this to someone new')), list([one(a.due)])], h('h2', {}, tr('Your own stories')), list(a.mine.map(one)),
      h('form', { class: 'row adding', onsubmit: e => { e.preventDefault(); const id = text.value.trim() && own().taleNew('life', text.value, '', Date.now()); if (id) go(to('tale:' + id)) } }, text, h('button', { class: 'tonal' }, tr('Add'))),
      a.theirs.length > 0 && [h('h2', {}, tr('Stories people told you')), quiet("None of these is suggested until you've said that you may tell it."), list(a.theirs.map(one))], ALONE())
  }
  /** Asks whether somebody else's story may be told, and what to call it then. */
  function may(t) {
    if (t.private) return page({ title: t.name, back: HOME }, quiet("This one is private, so it's never suggested."), button(tr("It isn't private after all"), () => { own().passReopen(t.key); passon() }, 'edge'))
    const name = h('input', { type: 'text', dir: 'auto', maxlength: t.most, oninput: () => look() }), wrong = h('p', { class: 'hide', role: 'alert' }, tr('Their name is in that. Leave it out.'))
    const yes = button(tr('I may tell it, without names'), () => { if (own().passAllow(t.key, name.value)) passon() }, 'main')
    const look = () => { const named = own().passNames(t.key, name.value); wrong.classList.toggle('hide', !named); yes.disabled = named || !name.value.trim() }
    page({ title: t.name, back: HOME, bottom: [yes, button(tr('Keep it private'), () => { own().passClose(t.key); go(HOME) }, 'edge')] },
      h('h2', {}, tr('Would they mind if others heard this?')), quiet("It's their story. Ask them, and if you aren't sure, keep it private."), h('label', {}, tr("What you'll call it, with no names in it"), name), wrong); look()
  }
  function tell(t) {
    let back = 0
    const who = h('input', { type: 'text', dir: 'auto', maxlength: t.long, placeholder: tr("A name, or how you'll remember them"), oninput: () => look() }), done = button(tr("I've told them"), () => { if (own().passTold(t.key, who.value, back)) passon() }, 'main')
    const others = t.others.map(o => chip(o, false, () => { who.value = o; look() })), days = [tr('Today'), tr('Yesterday')].map((d, n) => chip(d, !n, () => { back = n; look() }))
    const look = () => { done.disabled = !who.value.trim(); others.forEach((c, i) => c.setAttribute('aria-pressed', String(who.value === t.others[i]))); days.forEach((c, n) => c.setAttribute('aria-pressed', String(n === back))) }
    page({ title: t.name, back: HOME, bottom: done }, t.enough && quiet("Five people have heard it, and it's really yours now. Tell it whenever you like."),
      t.theirs && h('p', { class: 'panel' }, tr("Leave out names and places, and don't tell it to anyone who could guess whose it is.")),
      h('h3', {}, tr('To begin with')), say(t.begin), h('h3', {}, tr('And afterwards')), say(t.after),
      h('label', {}, h('b', {}, tr('Who did you tell?')), who), others.length > 0 && [quiet("They haven't heard it yet:"), h('div', { class: 'row' }, others)], h('div', { class: 'row' }, days),
      (t.told.length > 0 || t.guided) && h('h2', {}, tr('Who has heard it')),
      t.told.map(x => h('div', { class: 'panel', 'data-heard': x.n }, h('div', { class: 'row' }, h('div', { class: 'grow' }, h('b', { dir: 'auto' }, x.who), h('p', { class: 'quiet' }, x.when)), button(tr('Remove'), () => { own().passUntold(t.key, x.n); passon() })))), t.guided && quiet('Your guide heard it first.'),
      list([t.tale ? entry(`/tales?n=${t.tale}`, tr('Practise it with your guide'), tr("Tell it, and hear how they'd tell it")) : entry('/recordings', tr('Hear it again first'), '')]),
      button(tr('Keep it private'), () => { own().passClose(t.key); go(HOME) }), ALONE()); look()
  }
  return { passon }
}
