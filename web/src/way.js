// The maps to find the way on by ear (Phase 1), fetched when someone opens them. The rules are the app's (Maps.kt in the core).
import { h } from './dom.js'

export default function pages(kit) {
  const { tr, quiet, page, button, link, chip, scripts, voice, drawn, timed } = kit
  function list() {
    page({ title: tr('Find the way'), back: '/practise/ear' }, quiet("Listen, and take the car where the voice says. There's nothing to read or say."),
      h('ul', { class: 'list' }, kit.web().maps().map(m => h('li', {}, h('a', { class: 'card', href: `/way/${m.id}` }, h('b', {}, m.title), h('span', { class: 'quiet' }, m.sub), m.done && h('span', { class: 'fit' }, tr('Finished')))))))
  }
  /** False if there is no such map. */
  function session(id) {
    const web = kit.web(), run = web.waySession(id, Math.floor(Math.random() * 2 ** 31)); if (!run) return false
    const top = { title: run.title, back: '/way' }, [time, to] = timed(); let guided = false, begun = false
    const speak = line => voice.say('way', [line], { whole: true })
    const answer = a => to(() => { voice.stop(); run.take(a); begun = true; show() })
    /** The map, with a ring to tap for each of the stops [open]. */
    const map = (open, marked, tap) => h('div', { class: 'board' }, drawn(run.svg(guided)), open.map(id => {
      const n = run.halts.findIndex(p => p.id === id), p = run.halts[n], b = h('button', { type: 'button', class: 'spot halt' + (id === marked ? ' marked' : ''), 'aria-label': tr('Place %d', n + 1), onclick: () => tap(id) })
      b.style.left = p.x / 1.2 + '%'; b.style.top = p.y / .8 + '%'; return b
    }))
    function show() {
      const s = run.step()
      if (!s) {
        run.keep(); time(); guided = false; let words = false; const box = h('div', { class: 'part' })
        const draw = () => box.replaceChildren(h('div', { class: 'row' }, button(tr('Play all'), () => voice.say('way', run.lines, { whole: true }), 'tonal', 'play'), chip(tr('Show the words'), words, () => { words = !words; draw() })),
          ...(words || !voice.can() ? run.lines.map(l => scripts(l, { en: !web.settings().only })) : []))
        draw()
        return page({ ...top, progress: 100, bottom: link(tr('Find the way'), '/way', 'main') }, map([]), h('h2', {}, tr('You found %d of %d by ear', run.known(), run.count)), quiet('This is everything the voice said. Hear it again whenever you like.'), box)
      }
      const mute = !guided && !voice.can(), script = web.settings().hindiFirst ? 'hi' : 'ur', who = h('div', { class: 'row' }, chip(tr('Solo'), !guided, () => { guided = false; show() }), chip(tr('With a guide'), guided, () => { guided = true; voice.stop(); show() }))
      if (guided) return page({ ...top, progress: 100 * run.progress() }, who,
        !begun && h('div', { class: 'panel' }, h('h3', {}, tr('Have ready')), h('p', {}, run.needs), quiet('Only you look at the screen: it shows where the car goes.')),
        h('div', { class: 'panel' }, s.showing ? quiet('Drive there yourself, and say this.') : quiet('Say this. They drive the car.'), h('p', { class: 't big', lang: script, dir: script === 'ur' ? 'rtl' : 'ltr' }, s.say[script]), !s.showing && s.goals.length > 1 && quiet('Further along the same road is right too.')),
        map([s.goals[0]], s.goals[0], () => {}), s.showing ? button(tr('Next'), () => answer('+'), 'main') : h('div', { class: 'row' }, button(tr('They got it right'), () => answer('+'), 'main'), button(tr('Not yet'), () => answer('-'))))
      page({ ...top, progress: 100 * run.progress() }, who, h('h2', {}, s.showing ? tr('Listen, then tap the car') : tr('Listen, and tap where the car goes')),
        !mute && button(tr('Listen'), () => speak(s.say), 'tonal', 'play'),
        map(s.showing ? [s.goals[0]] : run.halts.map(p => p.id).filter(p => p !== s.from), s.showing ? s.goals[0] : null, answer),
        // Words in several scripts would push the map off a small screen, so they come after it.
        mute && scripts(s.say, { en: !web.settings().only }),
        quiet("The yellow lights are the front of the car. Right and left are the driver's."))
      if (!mute) speak(s.say)
    }
    kit.leave(time); show(); return true
  }
  return { list, session }
}
