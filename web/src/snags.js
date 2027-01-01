// The sounds, sentences and forms missed most in other games, mixed, until they settle. SnagRun in the core has the rules, and keeps each first answer.
import { h } from './dom.js'

/** Makes the page, out of the pieces that all pages are made of (app.js). */
export default function pages(kit) {
  const { tr, quiet, page, button, link, scripts, timed, voice } = kit, play = () => kit.web().play, back = '/practise/ear', english = () => ({ en: !kit.web().settings().only })
  const say = lines => voice.say('snags', lines, { whole: true }), listen = l => voice.can() && button(tr('Listen'), () => say([l]), 'tonal', 'play')

  async function snags() {
    const top = { title: tr('What you missed comes back'), back }, at = location.href
    try { await Promise.all([...play().snagFiles().map(f => kit.load[f]()), voice.ready()]) } catch { return at === location.href && page(top, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), snags, 'main')) } if (at !== location.href) return
    const [time, to] = timed(); let run, first
    const none = () => page(top, h('p', {}, tr('Nothing has to come back yet. What you miss in these games will wait for you here.')), link(tr('Train your ear'), '/phonemes', 'main'), link(tr('Listen and point'), '/si', 'edge'))
    const start = () => { run = play().snags(Math.floor(Math.random() * 2 ** 31)); first = true; if (run) show(); else none() }
    function end() {
      voice.stop(); run.finish(); time(); const missed = run.missed(), left = run.left()
      page({ ...top, progress: 100, bottom: [play().snagsDue() > 0 && button(tr('Another round'), () => to(start), 'edge'), link(tr('Finish'), back, 'main')] },
        h('h2', {}, tr('You found %d of %d by ear', run.right(), run.size)), left ? quiet('Not settled yet: %d. They come back by themselves over the next days.', left) : h('p', {}, tr('All of them are settled.')),
        missed.length > 0 && [h('h3', {}, tr('Hear these once more')), missed.map(m => h('div', { class: 'panel' }, (m.sound ? [m.sound.a, m.sound.b] : [m.line]).map(l => [scripts(l, english()), listen(l)])))])
    }
    function show() {
      const s = run.step(), picked = run.picked(); if (!s) return end()
      const choose = n => { run.pick(n); show() }, next = button(tr('Next'), () => to(() => { voice.stop(); first = false; run.goOn(); show() }), 'main'); next.disabled = picked == null
      page({ ...top, progress: 100 * run.progress(), bottom: next }, first && picked == null && quiet('A few at a time, mixed together. Three good days, and each one is settled.'),
        s.sound ? kit.soundAsk(s.pack, s.sound, picked, choose) : s.scene ? kit.sceneAsk(s.scene, picked, false, choose) : meaning(s, picked, choose))
      if (picked == null && voice.can()) s.sound ? kit.saySound(s.sound) : s.scene ? kit.sayScene(s.scene) : say([s.line])
    }
    kit.leave(time); start()
  }
  /** What a sentence meant, by its form: one of two. */
  const meaning = (s, picked, choose) => [h('h2', {}, s.meaning.prompt), listen(s.line),
    h('div', { class: 'list' }, s.meaning.options.map((o, n) => h('button', { type: 'button', class: 'choice' + (picked == null ? '' : n === s.answer ? ' right' : n === picked ? ' wrong' : ''), 'aria-disabled': picked != null ? 'true' : null, onclick: () => { if (picked == null) choose(n) } }, o))),
    picked != null && h('div', { class: 'part', role: 'status' }, h('p', {}, h('b', {}, tr(picked === s.answer ? 'Correct' : 'Not quite'))), scripts(s.line, english()))]

  return { snags }
}
