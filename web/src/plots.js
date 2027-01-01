// The plot before the story: what happens in a story of this place, read in English a part a day, and then the story itself. Plots in the core has the rules.
import { h } from './dom.js'

/** Makes the list and the page of one plot, out of the pieces that all pages are made of (app.js). */
export default function pages(kit, { at, entry, list }) {
  const { tr, quiet, page, button, link, picture, timed, lost, go } = kit, play = () => kit.web().play, HOME = '/plots', part = (p, i) => h('section', { class: 'panel' }, h('h3', {}, tr('Part %d of %d', i + 1, p.parts.length)), h('p', {}, p.parts[i]))
  const how = p => ({ read: () => p.read ? tr('Today: part %d of %d', p.read + 1, p.parts.length) : tr('In %d parts', p.parts.length), wait: () => tr('The next part is for tomorrow'), sleep: () => tr('Tomorrow you can hear the story'), hear: () => tr('You know what happens. Now hear it.'), heard: () => tr('Finished') })[p.step]()

  function all() {
    const web = kit.web(), pics = new Map([...web.stories(), ...web.longer(), ...web.fables()].map(c => [c.id, c.pic]))
    page({ title: tr('Know the plot first'), back: '/stories' }, quiet('People here have known these stories since they were children. Read what happens, a little each day, and then hear the story itself.'),
      list(play().plots().map(p => entry(`${HOME}?id=${p.id}`, p.title, how(p), false, pics.get(p.id)))))
  }

  /** Today's part, and those read before once the learner has tried to remember them. */
  function one(id) {
    const [time, to] = timed(); let on = false, shown = false
    const { card, credit } = kit.web().story(id) ?? {}
    function show() {
      const p = play().plot(id), step = on && p.step === 'wait' ? 'read' : p.step, reading = step === 'read', now = reading ? p.read : step === 'wait' || step === 'sleep' ? p.read - 1 : null
      const before = step === 'heard' ? 0 : now ?? p.parts.length, parts = n => p.parts.slice(0, n).map((_, i) => part(p, i)), hear = (label, as) => link(tr(label), `/story/${id}`, as)
      const old = h('div', { class: 'part', tabindex: -1 }, shown ? parts(before) : [(reading || step === 'hear') && h('p', {}, tr('What has happened so far? Tell it to yourself, and then look.')), button(tr("Show what I've read"), () => { shown = true; old.replaceChildren(...parts(before)); old.focus({ preventScroll: true }) }, 'edge')])
      const bottom = { read: () => button(tr("I've read it"), () => to(() => { play().plotRead(id); on = shown = false; show() }), 'main'), wait: () => [button(tr('Read on now'), () => to(() => { on = true; shown = false; show() }), 'edge'), link(tr('Finish'), HOME, 'main')], sleep: () => [hear('Hear it now', 'edge'), link(tr('Finish'), HOME, 'main')] }[step] ?? (() => hear('Hear the story', 'main'))
      page({ title: p.title, back: HOME, progress: 100 * (p.read + (step === 'heard' ? 1 : 0)) / (p.parts.length + 1), bottom: bottom() },
        card && h('div', { class: 'front' + (credit?.old ? ' whole' : credit ? ' cover' : '') }, picture(card.pic)), step === 'hear' && h('h2', {}, tr('You know what happens. Now hear it.')),
        before > 0 && old, now != null && part(p, now), step === 'heard' && parts(p.parts.length),
        step === 'wait' && h('h2', {}, tr("That's all for today. What do you think happens next?")), step === 'sleep' && h('h2', {}, tr('Now you know the whole plot. Sleep on it, and hear the story tomorrow.')))
    }
    if (!play().plot(id)) return lost(); kit.leave(time); show()
  }
  return { plots: () => { if (kit.web().settings().only) return go('/stories', true); const id = at().get('id'); return id ? one(id) : all() } }
}
