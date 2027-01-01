// Buying and selling: alone, by ear and then aloud, and for two people with a card each and the money on the screen between them.
// The rules are the app's (Market in the core, through WebMarket). Nothing here is recorded.
import { h } from './dom.js'

/** Makes this page, out of the pieces that all pages are made of (app.js). */
export default function pages(kit, { at, entry, list }) {
  const { tr, quiet, page, button, link, chip, scripts, picture, timed, voice, lost, go } = kit, HOME = '/market', rules = () => kit.web().market
  async function market() {
    const n = at().get('n'), mine = location.href; let failed = false; try { await Promise.all([kit.load.pointing(), kit.load.market(), voice.ready()]) } catch { failed = true }
    if (mine !== location.href) return
    if (failed) return page({ title: tr('At the market'), back: '/practise/ear' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), market, 'main'))
    if (n === 'two') return two()
    if (n) return visit(n)
    const l = rules().list(), to = id => `${HOME}?n=${id}`, next = l.kinds.find(k => k.id === l.next)
    page({ title: tr('At the market'), back: '/practise/ear', bottom: link(next.label, to(next.id), 'main') }, kit.tile('bazaar'), h('p', {}, tr('Hear both sides first. Then take each side in your own voice.')),
      list(l.kinds.map(k => entry(to(k.id), k.label, k.sub, k.done, k.pic))), h('h2', {}, tr('With somebody beside you')),
      list([entry(to('two'), tr('Buy and sell together'), tr('A secret card each, and money on the table. Then you swap.'), l.two, 'friends')]))
  }
  /** A drawing. If it can't be fetched, what it is called stays in its place. */
  const image = (pic, name = '', looks = '') => { const i = picture(pic); i.onerror = null; i.loading = 'eager'; i.alt = name; i.className = looks; return i }, leaf = pic => image(pic, '', 'leaf wide')
  /** Notes and coins. With [tap] they can be put down and taken back. */
  const pieces = (title, all, on, tap) => [h('h3', {}, title), h('div', { class: 'money' }, all.map((m, i) => { const img = image(m.pic, `${m.n}`); return tap ? h('button', { type: 'button', 'aria-pressed': `${!!on?.(i)}`, onclick: () => tap(i) }, img) : h('span', {}, img) }))]
  const till = (down, move) => [pieces(tr('Your till'), rules().till(), null, i => move(`m${rules().till()[i].n}`)), down.length > 0 && pieces(tr('On the counter: %d', down.reduce((a, b) => a + b, 0)), down.map(n => ({ n, pic: rules().picture(n) })), () => true, i => move(`m-${down[i]}`))]
  const purse = (title, all, down, laid, move) => [pieces(title, all, i => down.includes(i), i => move(`m${i}`)), down.length > 0 && h('h3', {}, tr('On the counter: %d', laid))]
  const prices = (all, missed, tap) => h('div', { class: 'row prices' }, all.map(p => { const b = button(`${p}`, () => tap(p), 'edge'); b.disabled = missed.includes(p); return b }))
  const wares = (all, tap) => h('div', { class: 'whiches' }, all.map((g, i) => h('button', { type: 'button', class: 'which', disabled: g.off, 'aria-label': tr('Picture %d', i + 1), onclick: () => tap(i) }, leaf(g.pic), g.under && h('b', {}, g.under))))
  const hand = (down, move) => { const b = button(tr('Hand it over'), () => move('k'), 'main'); b.disabled = !down.length; return b }

  /** One visit alone. */
  function visit(id) {
    const [time, to] = timed(), top = { back: HOME }; let run, shown = false, was = ''
    const start = () => { run = rules().visit(id, Math.floor(Math.random() * 2 ** 31)); if (!run) return lost(); was = ''; draw() }
    const hear = s => { if (s.said.length) voice.say('market', s.said, { whole: true }) }, words = s => s.said.map(l => scripts(l, { en: !kit.web().settings().only }))
    const move = m => to(() => { run.move(m); draw() })
    function draw() {
      const s = run.step()
      if (!s) {
        voice.stop(); run.keep(); time()
        return page({ ...top, title: run.label, progress: 100, bottom: [link(tr('Finish'), HOME, 'main'), button(tr('Another stall'), () => to(start), 'plain')] },
          h('h2', {}, tr('You understood %d of %d', run.right(), run.total())), quiet('This is what was said. Tap a line to hear it again.'), run.lines().map(l => h('div', { class: 'panel' }, scripts(l, { en: !kit.web().settings().only }), voice.can() && button(tr('Listen'), () => voice.say('market', [l], { whole: true }), 'tonal', 'play'))))
      }
      // A new moment, or one that has to be heard again.
      const key = [run.progress(), run.total()].join(), fresh = key !== was.split('|')[0], again = `${key}|${s.missed.length}` !== was; was = `${key}|${s.missed.length}`; if (fresh) { shown = false; voice.stop() }
      const speaks = s.ask === 'SAY', mute = !voice.can(), hears = s.said.length > 0 && (!speaks || shown), slip = s.missed.length > 0, equation = `${s.price + s.due} − ${s.price} = ${s.due}`
      const bottom = speaks && !shown ? button(tr("I've said it"), () => { shown = true; draw(); hear(s) }, 'main') : speaks || s.ask === 'HEAR' || s.telling ? button(tr('Next'), () => move('+'), 'main')
        : s.ask === 'COUNT' ? h('div', { class: 'either' }, button(tr('No'), () => move('a0'), 'main'), button(tr('Yes'), () => move('a1'), 'main')) : s.ask === 'PAY' || s.ask === 'GIVE' ? hand(s.down, move) : null
      page({ ...top, title: run.label, progress: 100 * run.progress(), bottom }, s.ask !== 'THING' && leaf(s.pic), h('h2', {}, s.label), s.cue && h('p', {}, s.cue), speaks && !shown && quiet('Say it aloud in your own way. Then hear how it can be said.'), slip && quiet('Not that one. Listen once more.'),
        hears && !mute && button(tr('Listen'), () => hear(s), 'tonal', 'play'),
        s.ask === 'THING' && wares(s.things.map((pic, i) => ({ pic, off: s.missed.includes(i) })), i => move(`a${i}`)), s.prices.length > 0 && prices(s.prices, s.missed, p => move(`a${p}`)),
        s.ask === 'PAY' && [h('h3', {}, tr('Price: %d', s.price)), purse(tr('Your purse'), s.money, s.down, s.laid, move)],
        s.ask === 'COUNT' && [h('h3', {}, tr('You gave %d. The price was %d.', s.price + s.due, s.price)), pieces(tr('Your change'), s.money), s.telling && h('div', { class: 'panel soft' }, h('h2', {}, equation), h('p', {}, s.fair ? tr('So it was right.') : tr('You got only %d.', s.sum)))],
        s.ask === 'GIVE' && [pieces(tr('They give you %d. The price is %d.', s.sum, s.price), s.money), till(s.down, move)], s.ask === 'HEAR' && h('h3', {}, equation),
        s.wrong && h('p', { class: 'quiet', role: 'status' }, s.wrong === 'LITTLE' ? tr("That's too little. Count again.") : s.ask === 'PAY' ? tr("One of these isn't needed. Take it back.") : tr("That's too much. Count again.")),
        // The words wait until they're needed.
        hears && (mute || speaks || s.ask === 'HEAR' || shown ? words(s) : (slip || s.telling) && button(tr('Show the words'), () => { shown = true; draw() })))
      if (again && !speaks && !mute) hear(s)
    }
    kit.leave(() => { voice.stop(); time() }); start()
  }

  /** A stall with two people at it. */
  function two() {
    const [time, to] = timed(), web = kit.web(), roles = web.roleWords(), seed = Math.floor(Math.random() * 2 ** 31); let state = '', t = rules().table(seed, 0), at = 0, script = web.settings().hindiFirst ? 'hi' : 'ur', again = ''
    // What the guide reads is in their own script, with no English.
    const theirs = (line, tag = 'p', cls = '') => h(tag, { lang: script, dir: script === 'ur' ? 'rtl' : 'ltr', class: cls }, line[script]), theirButton = (line, act, cls) => { const b = button(line[script], act, cls); b.lang = script; return b }
    const card = (buys, guide) => { const c = t.card(buys), say = (l, g, tag) => guide ? theirs(l, tag) : h(tag, {}, g)
      return h('section', { class: 'panel soft', 'data-card': guide ? 'helper' : 'learner' }, say(c.who, c.gist, 'h2'), say(c.need, c.needGist, 'p'), !buys && say(c.rule, c.ruleGist, 'p'),
        c.rows.map(r => h('div', { class: 'row ware' }, image(r.pic), h('div', { class: 'grow' }, say(r.name, r.gist, 'p')), !buys && h('div', { class: 'sums' }, h('b', {}, r.ask), h('span', {}, r.least)))), buys && say(c.rule, c.ruleGist, 'p')) }
    const open = next => () => to(() => { state = next; again = ''; const n = rules().turn(state); if (n.time !== at) { at = n.time; t = rules().table(seed, at) } draw() })
    const move = m => to(() => { t.move(m); draw() })
    function draw() {
      const s = rules().turn(state), mineBuys = s.learnerBuys, flip = who => () => { again = again === who ? '' : who; draw() }, finish = button(tr('Finish'), () => { if (s.last) rules().together(); go(HOME) }, s.last ? 'main' : 'plain')
      const top = { title: s.step === 'HELPER' ? t.nameLine[script] : t.name, back: HOME }
      if (s.step === 'CHOOSE') return page(top, kit.tile(t.pic), h('p', {}, tr('One of you has a stall, and the other has come to buy. Bargain in your own words. The money is on the phone.')),
        h('h2', {}, tr('Your guide reads')), h('div', { class: 'row' }, [['hi', 'हिन्दी'], ['ur', 'اردو']].map(([l, x]) => chip(x, script === l, () => { script = l; draw() }, l))), h('h2', {}, tr('Who does the learner play first?')), s.parts.map(p => button(p.who, open(p.go), 'edge')), quiet('You swap parts afterwards.'))
      if (s.step === 'LEARNER') return page({ ...top, bottom: button(tr('Hide it and pass the phone'), open(s.next), 'main') }, s.time > 0 && quiet('Now the other part, at another stall.'), quiet('This card is only for you.'), card(mineBuys))
      if (s.step === 'PASS') return page({ ...top, bottom: theirButton(roles.ready, open(s.next), 'main') }, h('h2', {}, tr('Give the phone to your guide.')))
      if (s.step === 'HELPER') return page({ ...top, bottom: theirButton(roles.begin, open(s.next), 'main') }, theirs(roles.secret, 'p', 'quiet'), card(!mineBuys, true))
      if (s.step === 'AFTER') { const e = t.end()
        return page({ ...top, bottom: s.last ? finish : [button(tr('Swap parts'), open(s.next), 'main'), finish] }, h('h2', {}, tr('How did it go?')), e.sold.map(d => h('div', { class: 'panel' }, h('div', { class: 'row ware' }, image(d.pic), h('div', { class: 'grow' }, h('b', {}, tr('Sold for %d', d.price)), h('p', { class: 'quiet' }, tr('First price %d, lowest %d', d.ask, d.least)))))),
          e.enough && h('p', {}, tr('The two things came to %d. The customer wanted to pay %d at most.', e.sum, e.limit)), quiet('Talk about what was hard to say.')) }
      // Either of them may be at the phone, so it speaks to both.
      const n = t.now(), not = button(tr('Not this one after all'), () => move('x'), 'plain'), bottom = n.at === 'PICK' ? n.offers.some(o => o.sold) && button(tr("We've finished shopping"), open(s.next), 'main') : n.at === 'PRICE' ? not : n.at === 'PAY' ? [hand(n.down, move), not] : hand(n.down, move)
      page({ ...top, bottom: bottom || null }, h('div', { class: 'panel soft', role: 'status' }, h('b', {}, n.gist), n.gist !== n.tell[script] && theirs(n.tell)),
        n.at === 'PICK' ? wares(n.offers.map(o => ({ pic: o.pic, off: !!o.sold, under: o.sold && `${o.sold}` })), i => move(`t${i}`)) : leaf(n.pic),
        n.at === 'PRICE' && [prices(n.prices, n.beyond, p => move(`p${p}`)), n.beyond.length > 0 && [h('p', {}, n.short.gist), n.short.gist !== n.short.line[script] && theirs(n.short.line)]], n.at === 'PAY' && [h('h3', {}, tr('Price: %d', n.price)), purse(tr("The customer's purse"), n.purse, n.down, n.laid, move)],
        n.at === 'CHANGE' && [pieces(tr('They give you %d. The price is %d.', n.given, n.price), n.paid), till(n.down, move)],
        n.at === 'PICK' && [again === 'learner' && card(mineBuys), again === 'helper' && card(!mineBuys, true), button(again === 'learner' ? tr('Hide') : tr("The learner's card"), flip('learner'), 'edge'), theirButton(again === 'helper' ? roles.hide : roles.again, flip('helper'), 'edge')])
    }
    kit.leave(time); draw()
  }
  return { market }
}
