// A story the learner knows, told once more by their guide to a friend: how to ask for it, and both tellings side by side. ToFriend in the core has the rules.
import { h } from './dom.js'

/** Makes the page, out of the pieces that all pages are made of (app.js), those for recording and playing (own.js) and those for two at one screen (helper.js). */
export default function pages(kit, { own, at, play, entry, list, surely, hold, talkAbout, say, trouble, warn, recording, oneOf, FULL, pass }) {
  const { tr, k, quiet, page, button, link, go, timed } = kit, HOME = '/friend', TITLE = k('The same story, told to a friend'), FEW = 8
  const to = id => `${HOME}?n=${id}`, row = s => entry(to(s.id), s.title, s.sub, s.done)
  async function friend() {
    const q = at(), id = q.get('n'), mine = location.href, rows = await hold(); if (mine !== location.href) return
    // New words, pictures and lines to copy aren't stories.
    const fit = [...rows.values()].filter(r => r.blob && !r.about && r.apart !== 'swap').map(r => r.id)
    if (id) { const s = own().bothWays(id, fit); return !s || !rows.get(id).blob ? page({ title: tr(TITLE), back: HOME }, quiet("These recordings aren't in this browser any more.")) : q.get('step') ? record(s, rows) : s.told.length ? both(s, rows) : asking(s, rows) }
    const a = own().friends(fit), rest = h('div', { class: 'part' }), draw = all => rest.replaceChildren(list((all ? a.old : a.old.slice(0, FEW)).map(row)), ...!all && a.old.length > FEW ? [button(tr('Show all of them'), () => draw(true))] : []); draw(false)
    page({ title: tr(TITLE), back: '/practise/together' }, quiet('When your guide tells you a story, they go slowly and pick easy words. To a friend they tell it fast and leave things out. You know the story already, so you can keep up.'),
      a.both.length > 0 && [h('h2', {}, tr('Here both ways')), list(a.both.map(row))],
      a.old.length ? [h('h2', {}, tr('Pick an old story')), rest] : !a.both.length && [quiet('First you need a story from your guide. Once you know one well, come back here.'),
        list([entry('/tales', tr('Tell it to your guide'), tr('Your stories, your weekend, a long story in parts'), false, 'stories'), entry('/studio', tr('Record or bring in a story'), tr('Speak into the microphone, or choose a sound file'), false, 'voices')])])
  }
  const hear = (rows, s, label, cls = '') => h('section', { class: 'panel' + cls }, h('h3', {}, tr(label)), h('p', { class: 'quiet', dir: 'auto' }, s.sub), play(rows.get(s.id).blob, kit.signal(), { seconds: s.seconds }))
  /** It isn't here yet: it's recorded in this browser, asked for with a message, or found among what there is. */
  function asking(s, rows) {
    const [time] = timed(), found = h('div', { class: 'part' }), problem = trouble(); kit.leave(time)
    const mark = async id => { try { await (await kit.studio()).saveStory({ ...rows.get(id), friend: s.first.id }) } catch { return warn(problem, FULL) } scrollTo(0, 0); friend() }
    if (s.choices.length) found.append(button(tr("It's in this browser already"), () => found.replaceChildren(h('h3', {}, tr('Which one is it?')), list(s.choices.slice(0, FEW).map(c => h('li', {}, h('button', { type: 'button', class: 'card', onclick: () => mark(c.id) }, h('span', { class: 'part tight' }, h('b', { dir: 'auto' }, c.title), h('span', { class: 'quiet' }, c.sub)))))))))
    page({ title: s.first.title, back: HOME, bottom: link(tr('Record it here'), to(s.first.id) + '&step=record', 'main', 'mic') }, hear(rows, s.first, k('Told to you')), h('h3', {}, tr('Ask your guide')), say(s.ask),
      quiet("Lend them this screen for it. It's best if you aren't there, or they'll go slowly for you again."), quiet('If they send you a recording some other way, bring it in under “Recordings and stories” and then choose it here.'),
      button(tr('Send them the question'), () => pass(s.message), 'edge'), found, problem)
  }
  const record = (s, rows) => recording({ title: tr(TITLE), back: to(s.first.id), called: s.called, ask: s.ask, how: tr('Hear the first one again if you like. Then tell it from memory, without stopping.'), more: hear(rows, s.first, k('The first telling')), mark: { friend: s.first.id }, keep: () => go(to(s.first.id), true) })
  function both(s, rows) {
    const [time] = timed(), problem = trouble(); kit.leave(time)
    const part = async t => { try { await (await kit.studio()).saveStory({ ...rows.get(t.id), friend: '' }) } catch { return warn(problem, FULL) } scrollTo(0, 0); friend() }
    const gone = async (id, all) => { const studio = await kit.studio(); for (const x of [...all ? own().talksWith(id) : [], id]) { await studio.deleteStory(x); own().passForget(x) } friend() }
    page({ title: s.first.title, back: HOME, bottom: button(tr('I can follow it now'), () => { own().bothDone(s.first.id); go(HOME) }, 'main') },
      quiet('Listen right through to the second one, even where it gets too fast. Then play both with your guide, and ask. After that, listen again on your own for a few days.'),
      h('div', { class: 'twos' }, hear(rows, s.first, k('Told to you')), s.told.map(t => hear(rows, t, k('Told to a friend'), ' soft'))), h('h3', {}, tr('Ask your guide')), oneOf(s.asks), problem,
      s.told.map(t => h('div', { class: 'part' }, talkAbout(t.id), button(tr("These two aren't the same story"), () => part(t)),
        own().talksWith(t.id).length > 0 && surely(tr('Delete it and the talks about it'), tr('They will be removed from this browser.'), tr('Delete'), () => gone(t.id, true)),
        surely(tr('Delete the telling to a friend'), own().talksWith(t.id).length ? tr('Pieces of it can still be heard in the talks you recorded about it.') : tr('It will be removed from this browser.'), tr('Delete'), () => gone(t.id, false)))))
  }
  return { friend }
}
