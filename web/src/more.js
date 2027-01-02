// Phrases by what they are for, a word looked up, proverbs, things made by hand, lines picked from the recordings, and shows to hear somewhere else and talk about here.
// The rules are the app's (WebMore in the core). What the learner records here is only ever in the page's memory.
import { h } from './dom.js'

/** Makes these pages, out of the pieces that all pages are made of (app.js) and those of the talking pages (own.js). */
export default function pages(kit, { at, entry, list }) {
  const { tr, k, quiet, page, button, link, chip, scripts, speak, lost, go, timed, hush, sound, voice, bar, recorder, sheet, ask, dict } = kit, more = () => kit.web().more
  const small = text => h('p', { class: 'quiet' }, text), soft = (...x) => h('div', { class: 'panel soft' }, x), panel = (...x) => h('div', { class: 'panel' }, x)
  const said = (line, big = true) => [scripts(line, { big }), speak(line)], tell = line => voice.can() && voice.say('more', [line], { whole: true })
  /** Says a line first and shows it when asked, unless nothing can say it. */
  const heard = line => { const box = h('div', { class: 'part tight' }), show = () => box.replaceChildren(scripts(line)); if (voice.can()) box.append(h('div', { class: 'row' }, button(tr('Show the text'), show))); else show(); return panel(box, speak(line)) }

  // ---- Phrases.
  async function phrases() {
    const d = at().get('d'), mine = location.href; await kit.load.phrases(); if (mine !== location.href) return
    if (!d) return page({ title: tr('Phrases'), back: '/library' }, quiet('Sets of phrases, each for one kind of moment. They come back in Recall.'), list(more().decks().map(x => entry(`/phrases?d=${x.id}`, x.title, `${x.sub} · ${x.met}`, x.done))))
    const x = more().deck(d); if (!x) return lost(); const [time] = timed(); kit.leave(time)
    page({ title: x.title, back: '/phrases' }, h('ul', { class: 'list' }, x.phrases.map(p => h('li', {}, h('div', { class: 'panel grow' }, scripts(p.line), p.note && small(p.note), speak(p.line))))))
  }

  // ---- A word, in any script or in English.
  function look() {
    const box = h('ul', { class: 'list' }), state = h('p', { class: 'quiet', role: 'status' }), input = h('input', { type: 'search', dir: 'auto', autocomplete: 'off', value: at().get('q') || '', 'aria-label': tr('Look up a word'), placeholder: tr('In any script, or in English') }); let turn = 0
    async function find() {
      const q = input.value.trim(), mine = ++turn; history.replaceState(history.state, '', '/look' + (q ? '?' + new URLSearchParams({ q }) : ''))
      if (!q) { box.replaceChildren(); state.textContent = tr('Type a word you heard, however you would spell it.'); return }
      if (!box.children.length) state.textContent = tr('One moment…')
      let got; try { got = await ask({ look: q, dict }) } catch { if (mine === turn) state.textContent = tr('Check the connection and try again.'); return }
      if (mine !== turn || !input.isConnected) return
      state.textContent = !got.words.length ? tr('Nothing found. Try another spelling, or only the start of the word.') : got.close ? tr('Nothing is spelled quite like that. These come close.') : ''
      box.replaceChildren(...got.words.map(w => h('li', {}, h('button', { type: 'button', class: 'pick', onclick: () => sheet(w.line, w.line, null) }, scripts(w.line, { en: false }), !kit.web().settings().only && w.gloss && h('span', {}, w.gloss), h('span', { class: 'quiet' }, tr(w.kind))))))
    }
    let wait = 0; input.addEventListener('input', () => { clearTimeout(wait); wait = setTimeout(find, 150) })
    page({ title: tr('Look up a word'), back: '/library' }, input, state, box); find(); if (!input.value) input.focus()
  }

  // ---- A proverb and a moment it fits.
  async function sayings() {
    const mine = location.href; await kit.load.real(); if (mine !== location.href) return
    const [time, to] = timed(); kit.leave(time)
    const show = (skip, shown) => { const x = more().saying(skip)
      page({ title: tr('A proverb for the moment'), back: '/practise/speaking', bottom: shown ? button(tr('Another moment'), () => { more().saidIt(x.id); to(() => show(skip + 1)) }, 'main') : button(tr('What do people say?'), () => { to(() => show(skip, true)); tell(x.line) }, 'main') },
        h('div', { class: 'look' }, panel(...said(x.moment))), !shown ? h('p', {}, tr("Do you know a proverb that fits? Say it, or say what you'd say.")) : [soft(...said(x.line)), h('p', {}, x.meaning), h('h3', {}, tr('When did this happen to you? Tell it in two or three sentences, and end with the proverb.')), recorder(kit.signal())],
        quiet("Six of the proverbs come from Gregory M. Bruce's list at the University of Texas (CC BY 4.0). The rest are traditional sayings and couplets by poets long out of copyright. The moments and explanations are ours.")) }
    show(0)
  }

  // ---- Something done by hand, in three rounds.
  async function routines() {
    const q = at(), mine = location.href; await kit.load.makes(); if (mine !== location.href) return
    if (!q.get('n')) return page({ title: tr('Routines'), back: '/practise/speaking' }, quiet('Do it as you hear it, then say it, then teach it.'), list(more().makes().map(m => entry(`/routines?n=${m.id}`, m.label, m.sub, m.done, m.pic))))
    const m = more().make(q.get('n')); if (!m) return lost()
    const part = m.parts.find(p => p.id === q.get('part')), home = `/routines?n=${q.get('n')}`; if (part) return round(m, part, home)
    page({ title: m.label, back: '/routines' }, h('div', { class: 'look part' }, panel(...said(m.title)), h('h3', {}, tr("You'll need")), panel(...said(m.needs, false))), m.listenOnly && quiet("Listening-only is on: start with Do it as you're told."), list(m.parts.map(p => entry(`${home}&part=${p.id}`, p.title, p.sub, p.done))), quiet('The three get harder. You can do one a day.'))
  }
  function round(m, part, home) {
    const [time, to] = timed(), all = part.steps.length, top = { title: part.title, back: home }; kit.leave(time)
    const next = n => { if (n === all) more().finish(part.key); to(() => step(n)) }
    function step(n) {
      if (n === all) { if (part.last) tell(part.last); return page({ ...top, progress: 100, bottom: link(tr('Done'), home, 'main') }, h('h2', {}, part.over), part.last ? panel(...said(part.last)) : [quiet('Here is all of it once more.'), part.steps.map(x => panel(...said(x.hear || x.say, false)))]) }
      const x = part.steps[n], on = button(part.id === 'do' ? tr("I've done it. What's next?") : tr('Next'), () => next(n + 1), 'main'), answer = h('div', { class: 'part', role: 'status' })
      const show = button(tr('Show me one way to say it'), () => { show.replaceWith(on); answer.replaceChildren(h('h3', {}, tr('One way to say it')), soft(...said(x.say))); tell(x.say) }, 'main')
      page({ ...top, progress: 100 * n / all, bottom: part.id === 'do' ? on : show }, h('h3', {}, tr('%d of %d', n + 1, all)), h('div', { class: 'look part' }, x.hear ? [part.id === 'do' && h('h2', {}, tr('Listen, and do it.')), heard(x.hear)] : panel(scripts(x.cue, { big: true }))),
        part.id === 'say' ? h('h2', {}, tr("Do this, and say that you're doing it.")) : part.id === 'teach' && h('h2', {}, tr("Put him right. He's younger than you, so call him tum.")), answer, x.say && recorder(kit.signal()))
      if (x.hear) tell(x.hear)
    }
    step(0)
  }

  // ---- Lines picked from the recordings.
  const KINDS = {
    calls: { kind: 'keep', title: k('Keep the talk going'), intro: k('What people really say on the phone to answer a greeting, get someone to go on, or put them off kindly. Hear them, then use your own.') },
    acts: { kind: 'act', title: k('Sorry, please, would you mind'), intro: k("The same thing is said one way to a boss and another way to a friend. Hear real people do it, and notice who they're talking to. Then say it yourself to two different people.") },
    forms: { kind: 'form', title: k('Ten real lines'), intro: k('Up to ten people use the same form, each in their own way. Hear them all, notice what they share, then tell something that needs it.') },
  }
  const real = name => async () => {
    const { kind, title, intro } = KINDS[name], id = at().get('n'), mine = location.href; await kit.load.real(); if (mine !== location.href) return
    if (id) { const s = more().set(kind, id); return s ? (kind === 'form' ? form : lines)(s, tr(title), `/${name}`, `${kind}:${id}`) : lost() }
    const all = more().sets(kind), reached = all.filter(s => s.reached), row = s => entry(`/${name}?n=${s.id}`, s.title, s.sub, s.done)
    page({ title: tr(title), back: '/practise/speaking' }, h('p', {}, tr(intro)), kind === 'form' && !reached.length && [quiet("The forms you try for and miss will come first here. To find them, talk for a minute, listen back, and write one thing you'd say better."), link(tr('Tell me about your day'), '/tell')],
      reached.length > 0 && [h('h2', {}, tr("You've been reaching for these")), list(reached.map(row)), h('h2', {}, tr('The other forms'))], list(all.filter(s => !s.reached).map(row)))
  }
  const own = line => scripts(line, { en: !kit.web().settings().only })
  /** The text of a line, with its form marked. */
  const marked = l => scripts(l.said.line, { en: !kit.web().settings().only, mark: l.mark })
  const again = (l, label = tr('Hear it again')) => h('div', { class: 'row' }, button(label, () => sound.play(l.clip, l.said.from, l.said.to), '', 'play'))
  /** Ways to do one thing: hear each and say it, then do it in one's own words. */
  function lines(s, title, home, key) {
    const [time, to] = timed(), all = s.lines, act = home === '/acts', top = { title, back: home }; kit.leave(time)
    function show(n) {
      const l = all[n], from = l.before?.from ?? l.said.from, words = h('div', { class: 'part', role: 'status' }), next = button(tr('Next'), () => to(() => n + 1 < all.length ? show(n + 1) : end()), 'main'), skip = button(tr('Skip ahead'), () => done())
      const done = () => { if (!skip.isConnected) return; skip.replaceWith(next); words.replaceChildren(...[l.before && panel(own(l.before.line)), soft(marked(l), l.before && again(l, tr('Just the phrase'))), h('h3', {}, tr('Say it the way they did')), recorder(kit.signal())].filter(Boolean)) }
      page({ ...top, progress: 100 * n / (all.length + 1), bottom: skip }, h('h2', {}, s.title), small(`${tr('%d of %d', n + 1, all.length)} · ${l.place}`), l.who && h('h3', {}, l.who), l.before && quiet("You'll hear what was said just before, and then the phrase."), bar(l.clip, from, l.said.to, { onEnd: done }), words)
      if (!sound.playable) done()
    }
    const end = () => page({ ...top, progress: 100, bottom: button(tr('Done'), () => { more().finish(key); go(home) }, 'main') }, h('h2', {}, s.title), h('p', {}, s.notice), h('h3', {}, act ? tr("Now it's your turn. Say it to one of them, then to the other.") : tr('Now somebody says this to you. What do you say?')), h('div', { class: 'look' }, soft(...said(s.task))),
      quiet('Use one of the phrases, or your own way of putting it. Then hear yourself back.'), recorder(kit.signal()), h('h3', {}, tr('What they said')), all.map(l => panel(l.who && small(l.who), marked(l), again(l))))
    show(0)
  }
  /** Up to ten people, one form: hear them all, find what they share, and tell something that needs it. */
  function form(s, title, home, key) {
    const [time, to] = timed(), all = s.lines, top = { title, back: home }; let had = 0; kit.leave(time)
    const row = (l, mark) => panel(small(l.place), mark ? marked(l) : own(l.said.line), again(l))
    function hear() {
      const seen = h('div', { class: 'part' }), state = h('h3', { role: 'status' }), hint = h('p', { class: 'quiet' }), foot = h('div', { class: 'play' }); let on = false
      const draw = () => { const over = had >= all.length
        state.textContent = over ? tr('What did they all do? Say it to yourself, then look.') : tr('Line %d of %d', had + 1, all.length); hint.textContent = over ? '' : tr("Each line appears once you've heard it.")
        seen.replaceChildren(...all.slice(0, had).reverse().map(l => row(l)))
        foot.replaceChildren(...over ? [button(tr('Show me what they share'), () => to(share), 'main')] : [button(tr('Skip ahead'), () => { sound.stop(); on = false; had++; draw() }), on ? button(tr('Stop'), () => { on = false; sound.stop(); draw() }, 'main', 'stop') : button(had ? tr('Go on') : tr('Play them all'), run, 'main', 'play')]) }
      function run() { if (had >= all.length) { on = false; return draw() } on = true; draw(); const l = all[had]; sound.play(l.clip, l.said.from, l.said.to, { onEnd: () => { if (!on) return; had++; run() } }) }
      sound.watch(p => { if (on && (p.state === 'failed' || p.state === 'still' && p.stopped)) { on = false; draw() } }, kit.signal())
      draw(); page({ ...top, progress: 5, bottom: foot }, h('h2', {}, tr('Every line has one thing in common. Listen for it.')), state, hint, seen)
    }
    const share = () => page({ ...top, progress: 100, bottom: button(tr('Tell it yourself'), () => { more().finish(key); go(`/tell?q=${encodeURIComponent(s.round)}`) }, 'main', 'mic') }, h('h2', {}, s.title), soft(h('p', {}, s.notice)),
      s.contrasts.length > 0 && [h('h3', {}, tr('Hear the contrast')), quiet('Listen first, then pick what the sentence meant.'), s.contrasts.map(contrast)], h('h3', {}, tr('Your turn')), panel(scripts(s.task)), all.map(l => row(l, true)))
    hear()
  }
  function contrast(x) {
    const after = h('div', { role: 'status' }), picks = x.options.map(o => h('button', { type: 'button', class: 'choice', onclick: e => {
      if (after.children.length) return; for (const [i, b] of picks.entries()) { b.setAttribute('aria-disabled', 'true'); const good = x.options[i] === x.right; if (b === e.currentTarget) kit.web().snag(x.key, good); if (good || b === e.currentTarget) { b.classList.add(good ? 'right' : 'wrong'); b.append(h('i', { 'aria-hidden': 'true' }, good ? ' ✓' : ' ✗')) } } after.append(scripts(x.spoken))
    } }, o)); return panel(speak(x.spoken), h('b', {}, x.prompt), picks, after)
  }

  // ---- Shows to hear somewhere else.
  async function shows() {
    const id = at().get('n'), mine = location.href; await kit.load.shows(); if (mine !== location.href) return
    if (!id) return page({ title: tr('Shows and podcasts'), back: '/library' }, quiet('Listen there, come back, and talk about it here.'), list([entry('/news', tr('Follow a news story'), tr('The same story for several days, until its words are yours'))]), list(more().shows().map(s => entry(`/shows?n=${s.id}`, s.title, s.sub, s.done))))
    const s = more().show(id); if (!s) return lost(); const [time, to] = timed(), last = s.questions.length + 1; kit.leave(time)
    const step = n => n === 0 ? page({ title: s.title, back: '/shows', bottom: [h('a', { class: 'button main', href: s.url, target: '_blank', rel: 'noopener noreferrer' }, tr('Open it')), button(tr("I've listened. Ask me about it"), () => to(() => step(1)), 'edge')] }, h('h3', {}, s.sub), s.notes && small(s.notes),
        h('p', {}, s.single ? tr("Watch about ten minutes, from the start or wherever you left off. Notice who is speaking, what they tell you about themselves, and one word you didn't know.") : tr("Pick any episode and listen for about ten minutes. Notice who is speaking, what they want to say, and one word you didn't know.")), quiet("It opens outside Guftagu, in another tab. It isn't ours, and nobody here has checked every episode."))
      : page({ title: s.title, back: '/shows', progress: 100 * n / (last + 1), bottom: n === last ? button(tr('Finish'), () => { more().finish(`show:${id}`); go('/shows') }, 'main') : button(tr('Next'), () => to(() => step(n + 1)), 'main') },
        n === last ? h('h2', {}, tr('Tell the whole thing again in one minute')) : [quiet('Question %d of %d', n, s.questions.length), panel(...said(s.questions[n - 1])), quiet('Answer aloud, in two or three sentences.')], recorder(kit.signal()))
    step(0)
  }
  // ---- Films and serials outside the site, one scene at a time with a helper.
  const asked = l => panel(...said(l)), outside = f => h('a', { class: 'button edge', href: f.url, target: '_blank', rel: 'noopener noreferrer' }, f.place)
  const studio = () => h('a', { class: 'button edge', href: '/studio' }, tr('Record in Studio'))
  async function cinema() {
    const q = at(), id = q.get('n'), mine = location.href; let failed = false; try { await kit.load.films() } catch { failed = true }
    if (mine !== location.href) return
    if (failed) return page({ title: tr('Watch a film together'), back: '/practise/together' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), cinema, 'main'))
    const steps = more().filmSteps()
    if (!id) return page({ title: tr('Watch a film together'), back: '/practise/together' }, quiet('Sit down with your guide, someone who speaks the language, and choose a film or a serial. Take one scene of a few minutes at a time, and go through it four times.'),
      panel(...steps.flatMap((s, i) => [h('h3', {}, `${i + 1}. ${s.title}`), small(s.sub)])), quiet("One or two scenes are plenty for a sitting. Stop the film whenever there's something to say."),
      more().films().flatMap(g => [h('h2', {}, g.heading), list(g.films.map(f => entry(`/cinema?n=${f.id}`, f.title, `${f.sub} ${f.facts}`, f.done)))]),
      quiet('We wrote these questions from published accounts of each story, not while watching. If a scene is different, trust the film.'))
    const f = more().film(id); if (!f) return lost()
    const here = `/cinema?n=${f.id}`, n = q.has('s') ? Number(q.get('s')) : null, last = f.scenes.length
    if (n === null) return page({ title: f.title, back: '/cinema', bottom: h('a', { class: 'button main', href: `${here}&s=${f.next}` }, tr('Next: %s', f.next < last ? f.scenes[f.next].gist : tr("When you've seen it all"))) },
      small(f.facts), small(f.by), panel(...said(f.about)), f.care && panel(h('h3', {}, tr('Before you choose it')), h('p', {}, f.care)),
      h('h2', {}, tr('Where to watch')), outside(f), quiet("It opens outside Guftagu, and it isn't ours. We last checked on %s. What you can watch depends on your country.", f.checked),
      h('h2', {}, tr('Scene by scene')), quiet('Find each scene together. The names of later scenes stay hidden, so as not to give the story away.'),
      list([...f.scenes.map((s, i) => entry(`${here}&s=${i}`, tr('Scene %d', i + 1), s.named ? s.gist : '', s.done)), entry(`${here}&s=${last}`, tr("When you've seen it all"), tr('Tell the whole story, and talk about it'), f.done)]))
    const over = key => { more().finish(key); go(here) }
    if (n === last) return page({ title: tr("When you've seen it all"), back: here, bottom: button(tr('Finish'), () => over(f.key), 'main') }, small(f.title),
      h('h3', {}, tr("Tell your guide the whole story, from beginning to end, as if they hadn't seen it.")), h('h2', {}, tr('Then talk about it')), f.whole.map(asked), studio())
    const s = f.scenes[n]; if (!s) return lost()
    page({ title: tr('Scene %d', n + 1), back: here, bottom: button(tr('Finished with this scene'), () => over(s.key), 'main') }, small(f.title), panel(...said(s.title)),
      steps.flatMap((step, i) => [h('h2', {}, `${i + 1}. ${step.title}`), small(step.sub), s.steps[i].ask && [quiet('About this scene'), asked(s.steps[i].ask)], quiet('You could say'), s.steps[i].say.map(asked)].flat()), studio())
  }

  // ---- Things for adults to read alone. One tap looks a word up, and the English of a paragraph waits until it's asked for.
  const READS = k('Something to read')
  async function reads() {
    const id = at().get('n'), mine = location.href; let failed = false; try { await kit.load.reads() } catch { failed = true }
    if (mine !== location.href) return
    if (failed) return page({ title: tr(READS), back: '/library' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), reads, 'main'))
    const row = (r, sub = r.facts) => entry(`/reads?n=${r.id}`, r.title, sub, r.done)
    if (!id) { const next = more().nextRead(); return page({ title: tr(READS), back: '/library', bottom: next && link(tr('Next: %s', next.title), `/reads?n=${next.id}`, 'main') },
      h('p', {}, tr('Letters, notices, jokes, stories and news for grown-ups. Read whatever you like, in any order, and as much as you like.')), quiet('When nearly every word is easy, reading teaches you the rest. If you have to look up every line, take something easier.'),
      more().reads().flatMap(s => [h('h2', {}, s.label), small(s.sub), list(s.reads.map(r => row(r)))]), quiet('We wrote these ourselves, and the people in them are made up, apart from those known from history. No native speaker has checked them yet: if something reads oddly, send us feedback from its page.')) }
    const r = more().read(id); if (!r) return lost()
    const [time, to] = timed(), top = { title: r.title, back: '/reads' }, english = new Set(), said = `read-${id}`; kit.leave(time)
    const paragraph = (l, i) => { const box = h('div', { class: 'panel' }), draw = () => { const on = english.has(i), turn = () => { on ? english.delete(i) : english.add(i); draw(); box.querySelector('.turn').focus() }
      box.replaceChildren(kit.asking(l, on), h('div', { class: 'row' }, ...[speak(l, said + i), !kit.web().settings().only && h('button', { type: 'button', class: 'chip turn', 'aria-expanded': String(on), onclick: turn }, tr(on ? 'Hide the English' : 'Show the English'))].filter(Boolean))) }; draw(); return box }
    function read() {
      const text = h('div', { class: 'part reading' }), on = kit.signal(), draw = () => text.replaceChildren(kit.asking(r.line, false), ...r.lines.map(paragraph))
      page({ ...top, bottom: button(tr("I've read it"), () => { more().finish(r.key); to(over) }, 'main') }, small(r.facts), kit.pickers(draw), quiet('Tap any word to see what it means, and to keep it.'), voice.can() && kit.teller(said, r.lines, { label: k('Read along') }), text, r.from && small(r.from))
      draw(); voice.watch(p => { const now = p.id === said && p.state === 'playing' ? p.line : -1; [...text.children].slice(1).forEach((b, i) => b.classList.toggle('soft', i === now)) }, on)
    }
    function over() {
      const o = more().readOver(id)
      page({ ...top, progress: 100, bottom: link(tr('Done'), '/reads', 'main') }, h('h2', {}, tr('Words you kept from it')),
        o.kept.length ? [list(o.kept.map(w => h('li', {}, h('button', { type: 'button', class: 'pick', onclick: () => sheet(w.word, w.line, '') }, scripts(w.word, { en: false }), w.meaning && !kit.web().settings().only && h('span', { class: 'quiet' }, w.meaning))))), quiet('They come back in Recall, each with the line you read it in.')] : quiet("None this time. That's fine: reading on does more than stopping for every word."),
        h('h2', {}, tr('How was it?')), list(o.choices.map(c => row(c, `${c.label} · ${c.facts}`))), button(tr('Read it again'), () => to(read), 'edge'))
    }
    read()
  }

  // ---- One thing said to a child, a friend, an elder and an official, and recordings by where they were made.
  const WAYS = k('One thing, four ways')
  async function ways() {
    const q = at(), mine = location.href; let failed = false; try { await kit.load.ways() } catch { failed = true }
    if (mine !== location.href) return
    if (failed) return page({ title: tr(WAYS), back: '/practise/speaking' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), ways, 'main'))
    if (q.has('s')) return setting(q.get('s')); if (q.has('n')) return moment(q.get('n'))
    const next = more().nextMoment(), all = more().settings()
    page({ title: tr(WAYS), back: '/practise/speaking', bottom: next && link(tr('Next: %s', next.title), `/ways?n=${next.id}`, 'main') },
      h('p', {}, tr("You wouldn't talk to a child the way you talk to a bank manager. Hear one thing said to four people, work out who is listening, then say it to each of them yourself.")),
      list(more().moments().map(m => entry(`/ways?n=${m.id}`, m.title, '', m.done))),
      h('h2', {}, tr('Recordings by setting')), quiet('Real people, grouped by where they are talking. Hear one from each, and compare.'), list(all.map(s => entry(`/ways?s=${s.id}`, s.label, s.count, false, s.pic))),
      quiet('A recording is marked only when it shows by itself where it is. The rest carry no mark.'), list([entry('/acts', tr('Sorry, please, would you mind'), tr('Real lines from these calls, to bosses, friends and strangers'), false, 'calls')]))
  }
  function setting(id) {
    const s = more().setting(id); if (!s) return lost(); let many = 12
    const box = h('div', { class: 'part' }), draw = () => box.replaceChildren(...[kit.recordings(s.clips.slice(0, many)), s.clips.length > many && button(tr('Show more'), () => { const first = many; many += 12; draw(); box.querySelectorAll('li a')[first]?.focus() }, 'edge')].filter(Boolean))
    draw(); page({ title: tr('Recordings by setting'), back: '/ways' }, h('div', { class: 'row' }, more().settings().map(o => h('a', { class: 'chip', href: `/ways?s=${o.id}`, 'aria-current': o.id === id && 'page' }, o.label))),
      h('h2', {}, s.label), small(s.count), h('h3', {}, tr('What to listen for')), soft(...said(s.notice, false)), box)
  }
  /** Who each of four lines is for, all four beside each other, and then the learner's own turn. */
  function moment(id) {
    const m = more().moment(id, Math.floor(Math.random() * 2 ** 31)); if (!m) return lost()
    const [time, to] = timed(), order = [...m.people].sort((a, b) => a.at - b.at), all = order.length, top = { title: tr(WAYS), back: '/ways' }, what = () => soft(scripts(m.title)); kit.leave(time)
    const who = p => h('div', { class: 'who' }, kit.picture(p.pic), h('b', {}, p.label)), told = (p, big = false) => panel(who(p), ...said(p.line, big)), over = () => { more().finish(m.key); go('/ways') }
    function hear(n) {
      const p = order[n], next = button(tr('Next'), () => to(() => n + 1 < all ? hear(n + 1) : compare()), 'main'), foot = h('div', { class: 'play' }), line = h('div', { role: 'status' }, heard(p.line)); let over = false
      const picks = m.people.map(o => h('button', { type: 'button', class: 'choice', onclick: e => {
        if (over) return; over = true
        for (const [i, b] of picks.entries()) { b.setAttribute('aria-disabled', 'true'); const good = m.people[i] === p; if (good || b === e.currentTarget) { b.classList.add(good ? 'right' : 'wrong'); b.append(h('i', { 'aria-hidden': 'true' }, good ? ' ✓' : ' ✗')) } }
        line.replaceChildren(told(p, true)); foot.append(next)
      } }, o.label))
      page({ ...top, progress: 100 * n / (all + 1), bottom: foot }, what(), small(tr('%d of %d', n + 1, all)), h('h2', {}, tr('Who are they talking to?')), line, h('div', { class: 'part' }, picks)); tell(p.line)
    }
    const compare = () => page({ ...top, progress: 100 * all / (all + 1), bottom: m.listenOnly ? button(tr('Done'), over, 'main') : button(tr('Now you say it'), () => to(() => say(0)), 'main') }, what(), h('h2', {}, tr('What changed?')), h('div', { class: 'four' }, m.people.map(p => told(p))), soft(scripts(m.notice)))
    function say(n) {
      const p = m.people[n], answer = h('div', { role: 'status' }), show = button(tr('Show me one way to say it'), () => { answer.replaceChildren(panel(...said(p.line, false))); show.remove(); tell(p.line) })
      page({ ...top, progress: 100, bottom: button(tr('Done'), over, 'main') }, what(), h('h2', {}, tr('Say it to each of them')), h('div', { class: 'row' }, m.people.map((o, i) => chip(o.label, i === n, () => to(() => say(i))))), who(p), recorder(kit.signal()), show, answer, quiet('Any way of saying it is fine, as long as it suits the person.'))
    }
    hear(0)
  }
  return { reads, ways, cinema, phrases, look, sayings, routines, calls: real('calls'), acts: real('acts'), forms: real('forms'), shows }
}
