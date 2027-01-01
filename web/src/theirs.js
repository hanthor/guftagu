// Stories from the guide's own life, drawn while they were told. The learner hears one with its drawing, asks about it and tells it back. GuideStories in the core has the rules.
// Drawing and recording one is the same page as for the learner's own (sketches.js), where both are kept.
import { h } from './dom.js'

/** Makes the page, out of the pieces that all pages are made of (app.js) and those for recording and playing (own.js). */
export default function pages(kit, { own, at, play, entry, list, surely, says }) {
  const { tr, quiet, page, button, link, scripts, speak, go, timed } = kit, TITLE = "Your guide's story, in drawings"
  async function theirs() {
    const mine = location.href, id = at().get('n'), mod = await kit.sketches().catch(() => null); let rows = []
    if (mod) try { rows = (await mod.listSketches()).filter(r => r.sketch?.byGuide) } catch { /* A browser that keeps nothing has none. */ }
    if (mine !== location.href) return
    if (!mod) return page({ title: tr(TITLE), back: '/recordings' }, quiet('Check the connection and try again.'), button(tr('Try again'), theirs, 'main'))
    if (id) return story(mod, rows.find(r => r.id === id))
    const done = r => own().guideStory(r.id).done; rows.sort((a, b) => done(a) - done(b))
    page({ title: tr(TITLE), back: '/recordings', bottom: link(tr('Draw and tell a new one'), '/sketches?for=guide', 'main') },
      quiet("When you've drawn something from your own life, it's your guide's turn. A drawing slows a story down, and you can ask about every part of it."),
      list(rows.map(r => entry(`/theirs?n=${r.id}`, r.title, r.speaker, done(r), 'stories'))))
  }
  function story(mod, row) {
    if (!row) return page({ title: tr(TITLE), back: '/theirs' }, quiet("These recordings aren't in this browser any more."))
    const signal = kit.signal(), [time] = timed(), s = own().guideStory(row.id), canvas = h('canvas', { class: 'sketch-canvas', width: '640', height: '480', role: 'img', 'aria-label': tr('Story sketch') }), sound = row.blob && play(row.blob, signal, { seconds: row.seconds || 0 })
    const draw = () => mod.renderSketchCanvas(canvas, row.sketch, sound?.on() ? sound.at() * 1000 : -1); draw(); sound?.watch(draw); kit.leave(time)
    const told = () => { own().guideStoryTold(row.id); go('/theirs') }
    page({ title: row.title, back: '/theirs', bottom: s.speak ? [link(s.mine ? tr('Tell it again') : tr('Now tell it yourself'), `/tell?q=${encodeURIComponent(s.round)}`, 'main', 'mic'), !s.done && button(tr("I've told it without recording"), told, 'plain')].filter(Boolean) : link(tr('Finish'), '/theirs', 'main') },
      row.speaker && h('p', { class: 'quiet', dir: 'auto' }, row.speaker), sound && (row.sketch.mode === 'live' ? quiet('Listen, and watch the drawing grow as it did when your guide told it.') : quiet('Listen, and find each part in the drawing.')),
      canvas, sound && h('div', { class: 'panel' }, sound), h('h3', {}, tr("If something isn't clear")), says(own().unclear()),
      s.speak && [h('h3', {}, tr('For your guide, while you tell it')), h('div', { class: 'panel soft' }, scripts(s.help), speak(s.help))],
      s.mine && list([entry(`/told?n=${s.mine.id}`, tr('Your own telling'), s.mine.when)]),
      surely(tr('Delete this recording'), tr('The drawing goes with it. What you told yourself stays.'), tr('Delete'), async () => { await mod.deleteSketch(row.id); go('/theirs', true) }))
  }
  return { theirs }
}
