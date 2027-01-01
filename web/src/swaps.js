// "Be me for a while": the helper plays the learner first, so the learner hears what they could say, and then they swap. Both rounds can be recorded and gone through.
// The rules are the app's (Swaps in the core, through WebOwn), and every recording stays in this browser (studio.js).
import { h } from './dom.js'

/** Makes these pages, out of the pieces that all pages are made of (app.js) and those for sitting side by side (helper.js). */
export default function pages(kit, { own, at, play, entry, list, say, hold, recording, clearing, wording }) {
  const { tr, quiet, page, button, chip, lost, timed } = kit, HOME = '/swaps', LISTEN = "Listen right through first. Then go back to where you were looking for a word, and ask your guide how it's said."
  async function swaps() {
    const n = at().get('n'), mine = location.href; await Promise.all([hold(), kit.load.roles(), n && kit.load.weeks()]); if (mine !== location.href) return
    if (n) return swap(n)
    page({ title: tr('Be me for a while'), back: '/practise/together' }, quiet('Your guide plays you, and you play the other person. So you hear first what you could say. Then you swap.'),
      list(own().swaps().map(s => entry(`${HOME}?n=${s.id}`, s.name, s.sub, s.done, s.pic))))
  }
  /** One situation with its two rounds. The one they are at comes first, and what is done can be gone back to. */
  async function swap(id) {
    const mine = location.href, rows = await hold(); if (mine !== location.href) return
    const s = own().swap(id); if (!s) return lost()
    const signal = kit.signal(), [time, to] = timed(), now = s.rounds[s.at]; kit.leave(time)
    const open = (r, step) => to(() => {
      const over = () => { own().swapOver(id, r.n, step); to(() => swap(id)) }
      if (step === 'RECORD') act(id, s, r); else if (step === 'CLEAR') clearing({ back: HOME, id: r.id, row: rows.get(r.story.id), how: r.n ? LISTEN : "Listen right through first. Then go piece by piece with your guide, and stop wherever something isn't clear.", ask: r.n ? own().better() : own().unclear(), over })
      else wording({ back: HOME, id: r.id, story: r.story.id, rows, over })
    })
    page({ title: s.name, back: HOME, bottom: now && button(now.nextLabel, () => open(now, now.next), 'main') }, s.pic && kit.tile(s.pic), h('p', {}, s.scene),
      [...s.rounds].sort((a, b) => (b === now) - (a === now)).map(r => h('section', { class: 'panel' + (r === now ? ' soft' : ''), 'data-round': r.n }, h('div', { class: 'row' }, h('h2', { class: 'grow' }, r.label), r.done && h('span', { class: 'fit' }, tr('Done'))),
        h('p', {}, tr('You: %s', r.you)), h('p', {}, tr('Your guide: %s', r.helper)), r === now && r.next === 'RECORD' && say(r.ask), r.story && play(rows.get(r.story.id).blob, signal, { seconds: r.story.seconds }),
        r.again.length > 0 && h('div', { class: 'row' }, r.again.map(a => button(a.label, () => open(r, a.id)))))), quiet('You can stop after any step and go on another day.'))
  }
  /** The cards, one after the other, and then the talk itself, recorded if they like. */
  function act(id, s, r) {
    const web = kit.web(), words = web.roleWords(), [time, to] = timed(); let state = r.start, script = web.settings().hindiFirst ? 'hi' : 'ur', again = ''; kit.leave(time)
    // What the helper reads is in their own script, with no English.
    const theirs = (line, tag = 'p', cls = '') => h(tag, { lang: script, dir: script === 'ur' ? 'rtl' : 'ltr', class: cls }, line[script]), theirButton = (line, act, cls) => { const b = button(line[script], act, cls); b.lang = script; return b }
    const learner = (c, secret) => h('section', { class: 'panel soft', 'data-card': 'learner' }, secret && quiet('This card is only for you.'), h('h2', {}, c.learner.who), c.learner.gist.map(g => h('p', {}, g)))
    const helper = (c, secret) => h('section', { class: 'panel soft', 'data-card': 'helper' }, secret && theirs(words.secret, 'p', 'quiet'), theirs(c.helper.whoLine, 'h2'), c.helper.card.map(x => theirs(x)))
    const draw = () => {
      const c = web.roleStep(id, state), next = () => { state = c.next; to(draw) }
      if (c.step === 'TALK') return talk(c)
      if (c.step === 'PASS') return page({ title: r.label, back: HOME, bottom: theirButton(words.ready, next, 'main') }, h('h2', {}, tr('Give the phone to your guide.')))
      if (c.step === 'HELPER') return page({ title: c.titleLine[script], back: HOME, bottom: theirButton(words.begin, next, 'main') }, theirs(c.sceneLine), theirs(r.ask, 'h3'), helper(c, true))
      page({ title: r.label, back: HOME, bottom: button(tr('Hide it and pass the phone'), next, 'main') }, h('p', {}, tr(r.n ? 'Now it\'s your turn. Use what you heard. Something is different this time.' : 'Listen for what your guide says in your place. You can use it next time.')), learner(c, true),
        h('h2', {}, tr('Your guide reads')), h('div', { class: 'row' }, [['hi', 'हिन्दी'], ['ur', 'اردو']].map(([l, t]) => chip(t, script === l, () => { script = l; draw() }, l))))
    }
    /** Either card can be looked at again, one at a time, without stopping the recording. */
    function talk(c) {
      const more = h('div', { class: 'part' }), flip = who => () => { again = again === who ? '' : who; show() }
      const show = () => more.replaceChildren(...[again === 'learner' && learner(c), again === 'helper' && helper(c), button(again === 'learner' ? tr('Hide') : tr("The learner's card"), flip('learner'), 'edge'), theirButton(again === 'helper' ? words.hide : words.again, flip('helper'), 'edge')].filter(Boolean)); show()
      recording({ title: tr('Now talk'), back: HOME, called: `${s.called} · ${r.n + 1}`, ask: s.whole, how: tr('Put the phone down between you. Use the words you have, and your hands.'), more, apart: 'swap', keep: kept => { own().swapKept(id, r.n, kept); to(() => swap(id)) } })
    }
    draw()
  }
  return { swaps }
}
