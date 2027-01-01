// What comes after the small talk from the third level on: a few things for a learner and a guide to do together, with the best of them first. They can also go on with the session, or chat a bit longer.
// What is offered, and in what order, is the app's (AfterChat in the core).
import { h } from './dom.js'

export default function pages(kit, { own, at, hold, loadGuides }) {
  const { tr, quiet, page, button, link, scripts, voice, picture, go } = kit
  async function afterchat() {
    const mine = location.href
    try { await Promise.all([kit.load.sittings(), hold(), loadGuides(), voice.ready()]) } catch { return mine === location.href && page({ title: tr('Practise with someone'), back: '/together' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), afterchat, 'main')) }
    if (mine !== location.href) return
    // "busy" and "quiet" are how the session was set up, and "been" is there once they are back from something they did.
    const q = at(), been = q.has('been'), busy = q.has('busy'), hides = kit.web().play.guideByEar() && voice.can(), to = on => `/together?on=${on}${busy ? '&busy=1' : ''}${q.has('quiet') ? '&quiet=1' : ''}`, wanted = own().wanted(); let turn = 0
    const say = line => voice.say('together', [line], { whole: true })
    /** Coming back here, they have been somewhere. */
    const leaves = () => { own().chatOver(); q.set('been', '1'); history.replaceState(history.state, '', '/afterchat?' + q) }
    const choice = (to, name, sub, pic, lead, mine, on) => h('li', {}, h('a', { class: 'card pic' + (lead ? ' next' : ''), href: to, onclick: on }, picture(pic), h('span', { class: 'part tight' }, mine && h('small', {}, tr('From your lists')), h('b', { dir: 'auto' }, name), sub && h('span', { class: 'quiet' }, sub))))
    function draw() {
      const a = own().afterChat(turn), first = !been && (busy && !turn ? null : a.all[0]), round = choice(to('round'), tr(busy ? 'Talk about a busy picture' : 'Point, do and name'), '', busy ? 'city' : 'apple', !been && !first, false, leaves), looked = own().looked()
      page({ title: tr('Practise with someone'), back: '/together', bottom: been ? [link(tr('Finish'), '/practise/together', looked ? 'main' : 'edge'), !looked && link(tr('Look back together'), '/lookback', 'main')]
        : [button(tr('Chat a bit longer'), () => go(to('chat'), true), 'edge'), button(tr('Open it'), () => { leaves(); go(first ? first.to : to('round')) }, 'main')] },
        h('h2', {}, tr(been ? 'What else shall we do?' : 'What shall we do now?')),
        !been && [h('section', { class: 'panel soft' }, h('h3', {}, tr('For the guide')), !hides && scripts(a.guide, { big: false }), voice.can() && h('div', { class: 'row' }, button(tr('Listen'), () => say(a.guide), 'tonal', 'play'))),
          quiet('In a chat you mostly say what you can say already. Something to do together brings new words.'),
          wanted && h('section', { class: 'panel soft' }, h('h3', {}, tr('Last time you wanted to do this next')), h('p', { dir: 'auto' }, wanted))],
        h('ul', { class: 'list' }, !been && !first && round, a.all.map(o => choice(o.to, o.name, o.sub, o.pic, o === first, o.own, leaves)), (been || first) && round),
        a.more && button(tr('Other ideas'), () => { turn++; draw() }, 'plain'))
    }
    draw(); if (hides && !been) say(own().afterChat(0).guide)
  }
  return { afterchat }
}
