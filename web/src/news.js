// One story in the news, followed for several days: what each day is for, where the news is in Hindi and in Urdu, and the words that come back.
// News in the core has the rules. The news itself is on other people's sites.
import { h } from './dom.js'

/** Makes this page, out of the pieces that all pages are made of (app.js). */
export default function pages(kit, { at, entry, list, typed, surely, own, PRIVATE }) {
  const { tr, quiet, page, button, chip, scripts, speak, lost, go, hush } = kit
  const back = '/news', small = text => h('p', { class: 'quiet' }, text)
  const sources = (all, went = () => {}) => list(all.map(s => h('li', {}, h('a', { class: 'card', href: s.url, target: '_blank', rel: 'noopener noreferrer', 'data-source': s.id, onclick: () => { hush(); went(s.id) } }, h('b', {}, s.name), h('span', { class: 'quiet' }, s.how), h('span', { class: 'quiet' }, s.about)))))
  const elsewhere = day => quiet("These open outside Guftagu, and they aren't ours. We last looked on %s.", day)

  async function news() {
    const here = location.href, title = tr('Follow a news story'); let failed = false
    try { await kit.load.news() } catch { failed = true }
    if (here !== location.href) return
    if (failed) return page({ title, back: '/practise/speaking' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), news, 'main'))
    const id = at().get('n'); if (id) return one(id)
    const a = own().news(); let topic = '', name = ''
    const begin = button(tr('Follow this story'), () => { const id = own().newsNew(name, topic, Date.now()); if (id) go(`/news?n=${id}`) }, 'main'); begin.disabled = true
    const chips = a.topics.map(t => chip(t.label, false, () => { topic = topic === t.id ? '' : t.id; chips.forEach((c, i) => c.setAttribute('aria-pressed', String(a.topics[i].id === topic))) }))
    page({ title, back: '/practise/speaking' }, h('p', {}, tr('Choose one story and stay with it for several days. The same words come back every day, and soon you know them.')),
      a.stories.length > 0 && [h('h2', {}, tr('Stories you follow')), list(a.stories.map(s => entry(`/news?n=${s.id}`, s.name, s.sub)))],
      h('h2', {}, tr('What kind of story?')), quiet("Begin with something you'd follow anyway. What you know already helps you understand the rest."), h('div', { class: 'row' }, chips),
      typed(tr('What the story is about, in a few words'), '', v => { name = v; begin.disabled = !v.trim() }, { maxlength: a.most, rows: 1 }), begin,
      h('h2', {}, tr('Where the news is')), sources(a.sources), elsewhere(a.checked), PRIVATE())
  }
  function one(id) {
    if (!own().newsOne(id)) return lost()
    let source = '', note = '', every = false
    const draw = () => {
      const s = own().newsOne(id), done = button(s.rests ? tr('Add this to today') : tr('I followed it today'), () => { hush(); own().newsFollow(id, source, note); source = note = ''; draw(); scrollTo(0, 0) }, 'main'), look = () => { done.disabled = s.rests && !note.trim() }; look()
      const places = h('div', { class: 'part' }), shown = () => places.replaceChildren(...[sources(every ? s.sources : s.sources.slice(0, 4), id => { source = id }), !every && button(tr('Show more'), () => { every = true; shown(); places.querySelectorAll('a')[4]?.focus() }, 'edge')].filter(Boolean)); shown()
      page({ title: tr('Follow a news story'), back }, h('h2', { dir: 'auto' }, s.name), s.long > 0 && !s.over && h('div', { class: 'panel soft' }, h('b', {}, tr("You've followed it for %d days. Go on for as long as it interests you.", s.long))),
        s.over ? quiet("You've finished with this story.") : [s.rests ? h('div', { class: 'panel soft' }, h('b', {}, tr("That's enough for today. Come back tomorrow, when there's something new.")))
          : [h('h2', {}, s.day), s.tasks.map((t, i) => h('section', { class: 'panel' }, h('b', {}, `${i + 1}. ${t.todo}`), quiet('You could say'), scripts(t.say), speak(t.say)))],
          h('h2', {}, tr('Find it here')), places, elsewhere(s.checked), typed(tr('What was new, and words that came back'), note, v => { note = v; look() }, { maxlength: s.most, rows: 2 }), done,
          h('h2', {}, tr('With your guide')), quiet('Talk it over, and your guide tells it in easy words. You keep the recording and clear it up.'), button(tr('Talk about this story together'), () => { hush(); go(`/tales?n=${own().newsTalk(id, Date.now())}`) }, 'edge')],
        s.words.length > 0 && [h('h2', {}, tr('Words you may hear')), s.words.map(w => h('section', { class: 'panel' }, w.side && small(w.side), scripts(w.line), speak(w.line)))],
        s.days.length > 0 && [h('h2', {}, tr('Your days with it')), s.days.map(d => h('section', { class: 'panel' }, small(d.when), d.note && h('pre', { dir: 'auto' }, d.note)))],
        button(s.over ? tr("It's in the news again") : tr("I've finished with this story"), () => { hush(); own().newsOver(id, !s.over); draw() }, 'edge'),
        surely(tr('Remove'), tr('Remove this?'), tr('Remove'), () => { hush(); own().unfollow(id); go('/news', true) }))
    }
    draw()
  }
  return { news }
}
