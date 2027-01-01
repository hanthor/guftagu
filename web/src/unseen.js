// Heard first, seen later: a picture story told as it happens, with nothing to see. Then its pictures, to find each part in. Later all of it, told in the past. UnseenRun in the core has the rules.
import { h } from './dom.js'

/** Makes both pages, out of the pieces that all pages are made of (app.js). [retell] is where a guide records the story in the past (pictures.js), and [hold] gives what is recorded in this browser. */
export default function pages(kit, { own, at, retell, hold }) {
  const { tr, quiet, page, button, link, chip, scripts, timed, voice, picture, image, lost } = kit, play = () => kit.web().play, HOME = '/unseen'
  const say = lines => voice.say('unseen', lines, { whole: true }), english = () => ({ en: !kit.web().settings().only }), name = n => tr('Picture %d', n + 1)

  /** All the stories. One whose pictures haven't been found yet shows none of them. */
  function list() {
    page({ title: tr('Heard first, seen later'), back: '/practise/ear' }, quiet('Listen without seeing anything. Then find the picture each part belongs to.'),
      h('ul', { class: 'list' }, play().unseens().map(s => h('li', {}, h('a', { class: 'card pic', href: `${HOME}?id=${s.id}` }, s.cover ? h('img', { src: image(s.cover), alt: '', loading: 'lazy' }) : picture('ear'),
        h('span', { class: 'part tight' }, h('b', {}, s.title), s.begun && h('span', { class: 'quiet' }, tr('Now the whole story, told in the past')), s.done && h('span', { class: 'fit' }, tr('Finished'))))))))
  }

  function story(id) {
    const luck = () => Math.floor(Math.random() * 2 ** 31), set = `unseen_${Date.now()}_${Math.random().toString(16).slice(2, 8)}`, [time, to] = timed()
    let guide = false, whole = play().unseenBegun(id), run = play().unseen(id, luck(), guide, whole), begun = false, last = null, recorded = false; if (!run) return lost()
    const start = (from, company) => { voice.stop(); whole = from; guide = company; run = play().unseen(id, luck(), guide, whole); show() }
    const act = f => to(() => { begun = true; last = null; voice.stop(); f(); const s = run.step(); if (s.stage === 'seen' || s.stage === 'end') run.keep(); show() })
    const pictures = (s, tap) => h('div', { class: 'whiches' }, s.board.map((p, n) => { const good = p === s.hit || s.told.includes(p), bad = s.out.includes(p), img = h('img', { src: image(run.pages[p]), alt: tap ? '' : name(n), class: 'leaf' })
      return tap ? h('button', { type: 'button', class: 'which' + (p === s.hit || p === s.pointed || p === last ? ' right' : bad ? ' wrong not' : s.told.includes(p) ? ' not' : ''), 'aria-label': name(n), 'aria-disabled': String(bad || s.told.includes(p)), 'data-page': p, onclick: () => tap(p) }, img, (good || bad) && h('i', { 'aria-hidden': 'true' }, good ? '✓' : '✗')) : h('div', { class: 'which' }, img) }))
    /** Pictures that have been told already say their part again when tapped. */
    const again = (s, lines) => { const draw = () => pictures(s, guide ? null : p => { last = p; if (voice.can()) say([run[lines][p]]); const old = box.firstChild; box.replaceChildren(draw()); words.replaceChildren(...[lines === 'then' && scripts(run.now[p], english()), scripts(run[lines][p], english())].filter(Boolean)); if (old) box.querySelector(`[data-page="${p}"]`).focus({ preventScroll: true }) }), box = h('div', { class: 'look part' }), words = h('div', { class: 'part' }); box.append(draw()); return [box, words] }
    const back = rows => { recorded ||= [...rows.values()].some(r => r.about?.set === set); act(() => run.goOn()) }
    const record = async () => { const here = location.href, rows = await hold(); if (here === location.href) to(() => retell({ set, pages: [...run.pages], home: `${HOME}?id=${id}` }, rows, back)) }
    const HEADS = { look: () => 'For your guide only', now: () => guide ? 'For your guide only' : "Only listen. There's nothing to see yet.", seen: () => 'This is the story you heard', whole: () => 'Now the whole story, told in the past', end: () => 'The story is yours now' }

    function show() {
      const s = run.step(), { stage } = s, finding = stage === 'find' || stage === 'then', on = label => button(tr(label), () => act(() => run.goOn()), 'main'), listen = kit.web().settings().listenOnly, script = kit.web().settings().hindiFirst ? 'hi' : 'ur'
      // Without a voice there is nothing to hear, so the words have to be seen.
      const mute = !guide && !voice.can(), words = () => h('div', { class: 'part' }, s.say.map(l => scripts(l, english()))), found = () => h('p', {}, tr('You found %d of %d by ear', s.right, s.total))
      const bottom = { look: () => on('Begin the story'), now: () => on(s.n < run.pages.length - 1 ? 'Next part' : 'Now the pictures'), seen: () => [link(tr('Go on another day'), HOME, 'edge'), on('Hear the whole story')], whole: () => on('Now find each part'),
        end: () => [link(tr('Finish'), HOME, listen ? 'main' : 'edge'), !listen && link(tr('Now tell it yourself'), `/tell?q=${encodeURIComponent(own().past(run.pages[0]).round)}`, 'main')] }[stage] ?? (() => s.pointed != null && h('div', { class: 'either' }, button(tr('No'), () => act(() => run.say(false)), 'main'), button(tr('Yes'), () => act(() => run.say(true)), 'main')))
      const body = { look: () => pictures(s), now: () => guide ? h('div', { class: 'look' }, h('img', { src: image(run.pages[s.part]), alt: name(s.part), class: 'leaf' })) : s.n === 0 && quiet("You needn't understand every word. Try to see it in your mind."),
        seen: () => [found(), !guide && quiet('Tap a picture to hear its part.'), again(s, 'now')],
        whole: () => [!guide && quiet("You know what happens. Listen to how it's said now that it's over."), pictures(s), guide && [quiet('Record it if you like, to hear it again later. It stays in this browser.'), button(tr('Tell the whole story in the past'), record, 'edge', 'mic')]],
        end: () => [found(), !listen && quiet('Look at the pictures and tell what happened, in your own words.'), again(s, 'then'), recorded && link(tr('Hear the story, then tell it'), `/past?of=${set}`, 'edge')] }[stage] ?? (() => pictures(s, p => { if (s.pointed == null && !s.out.includes(p) && !s.told.includes(p)) act(() => run.tap(p)) }))
      page({ title: run.title, back: HOME, progress: 100 * s.progress, bottom: bottom() },
        !begun && [h('div', { class: 'row' }, chip(tr('Solo'), !guide, () => start(whole, false)), chip(tr('With a guide'), guide, () => start(whole, true))), whole && button(tr('Hear it from the beginning'), () => start(false, guide), 'plain')],
        h('h2', {}, tr(HEADS[stage]?.() ?? (s.pointed != null ? 'Is it this one?' : s.out.length ? 'Not that one. Listen again.' : 'Which picture is it?'))), (stage === 'now' || finding) && h('p', { class: 'quiet' }, tr('%d of %d', s.n + 1, run.pages.length)),
        guide && s.guide && h('div', { class: 'panel' }, h('p', { class: 't big', lang: script, dir: script === 'ur' ? 'rtl' : 'ltr' }, s.guide[script]), english().en && h('p', { class: 'quiet' }, s.guide.en), voice.can() && button(tr('Listen'), () => say([s.guide]), 'tonal', 'play')),
        s.say.length > 0 && (mute ? words() : button(tr('Listen'), () => say(s.say), 'tonal', 'play')), body(),
        s.say.length > 0 && !mute && button(tr('Show the words'), e => e.currentTarget.replaceWith(words()), 'plain'))
      if (!mute && s.say.length) say(s.say)
    }
    kit.leave(time); show()
  }
  return { unseen: () => { const id = at().get('id'); return id ? story(id) : list() } }
}
