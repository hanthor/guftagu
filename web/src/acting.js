// Act it out: charades for a learner and a guide with one screen. ActGame in the core has the rules. Nothing here is recorded.
import { h } from './dom.js'

/** Makes this page, out of the pieces that all pages are made of (app.js). */
export default function pages(kit, { entry, list }) {
  const { tr, quiet, page, button, link, chip, scripts, timed, voice } = kit, back = '/practise/together'
  async function acting() {
    const at = location.href, title = tr('Act it out')
    try { await Promise.all([kit.load.pointing(), kit.load.routines(), kit.load.acting(), voice.ready()]) } catch { return at === location.href && page({ title, back }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), acting, 'main')) }
    if (at !== location.href) return
    const play = kit.web().play, words = play.actingWords(), set = kit.web().settings(), [time, to] = timed(); let game, script = set.hindiFirst ? 'hi' : 'ur', woman = false
    // What only the guide sees is in their own script, with no English.
    const theirs = (line, tag = 'p', cls = '') => h(tag, { lang: script, dir: script === 'ur' ? 'rtl' : 'ltr', class: cls }, line[script])
    const theirButton = (line, act) => { const b = button(line[script], act, 'main'); b.lang = script; return b }
    const said = line => [scripts(line, { en: !set.only, big: true }), voice.can() && button(tr('Listen'), () => voice.say('acting', [line], { whole: true }), 'tonal', 'play')]
    const move = f => () => to(() => { voice.stop(); f(); show() })
    const start = () => { game = play.acting(Math.floor(Math.random() * 2 ** 31), woman); show() }

    const begin = () => page({ title, back, bottom: button(tr('Start'), () => to(start), 'main') }, kit.tile('feel_surprised'),
      h('p', {}, tr("One of you gets a secret card and acts it out without a word. The other says what's happening. Then it's the other one's turn.")), quiet("You play together: two points for each card that's guessed, and one if you needed a thing to help."),
      h('h2', {}, tr('Your guide reads')), h('div', { class: 'row' }, chip('हिन्दी', script === 'hi', () => { script = 'hi'; begin() }, 'hi'), chip('اردو', script === 'ur', () => { script = 'ur'; begin() }, 'ur')),
      h('h2', {}, tr('Your guide is')), h('div', { class: 'row' }, chip(tr('A man'), !woman, () => { woman = false; begin() }), chip(tr('A woman'), woman, () => { woman = true; begin() })),
      h('h2', {}, tr('Hear the words first')), quiet('Words you know are for you to say. New ones are for you to act, so you hear your guide say them first.'), list(play.actingPacks().map(p => entry(`/point/${p.id}`, p.title, p.sub, p.done, p.pic))))

    function show() {
      const s = game.step(), top = { title, back, progress: 100 * game.progress() }
      if (!s) {
        game.keep(); time(); const missed = game.missed()
        return page({ ...top, progress: 100, bottom: [link(tr('Finish'), back, 'main'), button(tr('Another game'), () => to(start), 'plain')] },
          h('h2', {}, tr('Together: %d of %d points', game.points(), game.most)), missed.length > 0 && [h('h3', {}, tr('Hear these once more')), missed.map(m => h('div', { class: 'panel' }, kit.tile(m.pic), said(m.you)))])
      }
      const mine = s.learner, on = move(() => game.goOn()), settle = n => move(() => game.settle(n))
      if (s.step === 'PASS') return page({ ...top, bottom: mine ? button(tr('Show my card'), on, 'main') : theirButton(words.show, on) },
        h('h2', {}, tr(mine ? 'Your turn to act' : 'Your guide acts. Give them the phone.')), quiet(mine ? 'Your guide looks away while you see the card.' : 'Look away while they see the card.'))
      // Nothing is said aloud here, or the other one would hear it.
      if (s.step === 'CARD') return mine ? page({ ...top, bottom: button(tr('Hide it and act'), on, 'main') }, quiet('This card is only for you.'), kit.tile(s.pic), h('h2', {}, s.gist), quiet('Act it out without speaking. You can use something nearby too, for fewer points.'))
        : page({ ...top, title: words.show[script], bottom: theirButton(words.hide, on) }, theirs(words.look, 'p', 'quiet'), kit.tile(s.pic), theirs(s.me, 'h2'), theirs(words.how))
      if (s.step === 'ACT') return page({ ...top, bottom: [button(tr('Guessed'), settle(2), 'main'), h('div', { class: 'either' }, button(tr('Guessed, with a thing to help'), settle(1), 'edge'), button(tr('Not guessed'), settle(0), 'edge'))] },
        h('h2', {}, tr(mine ? "Act it out. Your guide says what's happening." : "Watch, and say what's happening.")), said(words.asked), quiet(mine ? "If it's something else, shake your head and go on." : "Any words will do. Your guide says it back to you the way it's usually said."), button(tr('Look at the card again'), move(() => game.again()), 'plain'))
      page({ ...top, bottom: button(tr('Next'), on, 'main') }, kit.tile(s.pic), h('h3', {}, tr(mine ? 'Your guide says:' : 'You can say:')), said(s.you), h('h3', {}, tr(mine ? 'And you answer:' : 'And your guide answers:')), said(s.me))
    }
    kit.leave(() => { voice.stop(); time() }); begin()
  }
  return { acting }
}
