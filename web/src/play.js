// Listening without stopping: what has been worked through, or new recordings one after another. And the short checks that say which level suits.
// The rules are the app's (WebPlay in the core). What someone tells back here is only ever in the page's memory.
import { h } from './dom.js'
import returning from './comeback.js'

/** Makes these pages, out of the pieces that all pages are made of (app.js) and those of the talking pages (own.js). */
export default function pages(kit) {
  const { tr, k, quiet, page, button, link, chip, picture, go, lost, timed, sound, voice, bar, recorder, here, name } = kit, play = () => kit.web().play
  const panel = (...x) => h('div', { class: 'panel' }, x), soft = (...x) => h('div', { class: 'panel soft' }, x), ID = 'shelf'
  const again = (title, back, f) => page({ title, back }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), f, 'main'))

  // ---- A player for one recording after another, some of them read by the browser's voice.
  function player(signal) {
    let reading = false, id = '', failed = () => {}
    const mine = p => reading ? voice.now.id === ID : p.id === id
    const out = {
      set failed(f) { failed = f }, get failed() { return failed },
      playing: () => { const p = reading ? voice.now : sound.now; return mine(p) && ['playing', 'loading'].includes(p.state) }, at: () => sound.now.at, line: () => voice.now.line, stop: () => reading ? voice.stop() : sound.stop(),
      play: (clip, from, to, onEnd) => { reading = false; id = clip; sound.play(clip, from, to, { whole: true, onEnd }) }, read: (lines, first, onEnd) => { reading = true; voice.say(ID, lines, { first, whole: true, onEnd }) },
    }
    // The next one starts in the same breath as the last one ends, so what has stopped is looked at a moment later.
    const look = (p, heard) => { if (heard === reading && mine(p)) { if (p.state === 'failed') queueMicrotask(() => failed()); else if (p.state === 'still') queueMicrotask(() => out.check?.()); out.moved?.() } }
    sound.watch(p => look(p, false), signal); voice.watch(p => look(p, true), signal); return out
  }
  const called = c => name(c.id) ?? c.title
  /** What is playing now, with the buttons for it. [fresh] says that these are new recordings and not a mix. [idle] is there before it starts and after it ends, and [rest] below. */
  function listening(title, back, fresh, idle, rest) {
    const signal = kit.signal(), now = h('div', { class: 'look part' }), foot = h('div', { class: 'play' }), below = h('div', { class: 'part' }), far = h('progress', { max: 1, value: 0, 'aria-hidden': 'true' }), out = player(signal); let run = null, was = ''
    function draw() {
      const s = run?.now(), on = s && !s.over && s.item; if (on) far.value = s.far
      const key = on ? `${s.at} ${s.on}` : s ? 'over' : 'idle'; if (key === was) return; const kept = foot.contains(document.activeElement); was = key
      now.replaceChildren(...on ? [panelNow(s)] : idle(!!s?.over).flat().filter(Boolean))
      foot.replaceChildren(...on ? [button(s.on ? tr('Pause') : tr('Carry on'), () => s.on ? run.pause() : run.play(), 'main', s.on ? 'stop' : 'play'), h('div', { class: 'row' }, button(tr('Go back'), () => run.back(), 'edge'), button(tr('Skip'), () => run.next(), 'edge'))] : [button(s?.over && !fresh ? tr('Play them again') : tr('Start listening'), () => begin(0), 'main', 'play')])
      if (kept) foot.querySelector('button')?.focus()
      below.replaceChildren(...rest(on ? s : null).flat(2).filter(Boolean)); if (on && s.on && s.ahead) sound.ready(s.ahead).catch(() => {}); outside(on ? s : null)
    }
    const panelNow = s => soft(!fresh && quiet('%d of %d', s.at + 1, s.of), h('h2', { role: 'status' }, called(s.item)), h('p', { class: 'quiet' }, [s.item.who, s.item.sub].filter(Boolean).join(' · ')), far)
    /** Plays from the [n]th, and is called again when another mix has been drawn. */
    function begin(n) { run?.stop(); run = play().run(out, fresh); out.check = () => run.check(); out.moved = draw; run.watch(draw); run.start(n) }
    // The buttons on a phone's lock screen or on headphones.
    const media = navigator.mediaSession, keys = { play: () => run?.play(), pause: () => run?.pause(), nexttrack: () => run?.next(), previoustrack: () => run?.back() }
    function outside(s) { if (!media || !globalThis.MediaMetadata) return; media.metadata = s ? new MediaMetadata({ title: called(s.item), artist: 'Guftagu' }) : null; for (const [what, f] of Object.entries(keys)) try { media.setActionHandler(what, s ? f : null) } catch { /* This browser hasn't got that button. */ } }
    signal.addEventListener('abort', () => { run?.stop(); outside(null) }); kit.leave(() => run?.stop())
    page({ title, back, bottom: foot }, now, below); draw()
    return { begin, reset() { run?.stop(); run = null; was = ''; draw() } }
  }

  async function shelf() {
    const title = tr('Your listening shelf'), at = location.href; if (!kit.web().settings().welcomed) return go('/')
    page({ title, back: '/library' }, quiet('One moment…')); await Promise.allSettled(play().wants(voice.can()).map(x => kit.load[x]())); if (at !== location.href) return
    let minutes = play().lengths()[0], turn = 0, mix; const draw = () => { mix = play().shelf(minutes, turn, voice.can(), here()) }; draw()
    if (!mix.items.length) return page({ title, back: '/library' }, quiet('Nothing is here yet. What you finish listening to will come here.'))
    const all = listening(title, '/library', false, over => [over && h('h2', {}, tr("That's the whole mix.")), h('p', {}, tr('These are yours already, so just listen. Walk, cook or rest, and let the words come round again.'))], s => [quiet('Keep this page open while you listen.'),
      !s && mix.choose && [h('h3', {}, tr('How long?')), h('div', { class: 'row' }, play().lengths().map(m => chip(tr('%d min', m), m === minutes, () => { minutes = m; draw(); all.reset() })))],
      h('div', { class: 'row' }, h('h3', { class: 'grow' }, tr('In this mix')), !s && mix.more && button(tr('Another mix'), () => { turn++; draw(); all.reset() })), mix.short && quiet('Your shelf is still short. It grows with everything you finish listening to.'),
      h('ul', { class: 'list' }, mix.items.map((c, i) => h('li', {}, h('button', { type: 'button', class: 'pick', 'aria-current': s?.at === i ? 'true' : null, onclick: () => all.begin(i) }, called(c), h('span', {}, [c.sub, c.time, c.heard].join(' · '))))))])
  }
  function listen() {
    const title = tr('Keep listening'); if (!kit.web().settings().welcomed) return go('/')
    let f = play().flow(here()); if (!f.count) return page({ title, back: '/library' }, quiet('Nothing at your level is here yet. Get more recordings from the Library.'))
    listening(title, '/library', true, over => [over && h('h2', {}, tr("That's everything at your level for now.")), h('p', {}, tr('Nothing to answer. Press start and let people talk; stop whenever you like.'))], s => { const t = s ? f : f = play().flow(here())
      return [t.today && quiet("That's today's listening. Carry on as long as you like."), t.so && h('p', { class: 'quiet' }, t.so), quiet('%d recordings are waiting, %d min in all.', t.count, t.minutes), quiet('Keep this page open while you listen.')] })
  }

  // ---- Everything met so far, by ear: alone, with a helper, or as a game for two. RefreshRun in the core has the rules, and keeps each answer.
  async function review(players) {
    const two = players > 1, top = { title: tr(two ? 'Who finds it first?' : 'The big review'), back: two ? '/practise/together' : '/practise/ear' }, at = location.href
    try { await Promise.all([kit.load.pictures(), voice.ready()]) } catch { return at === location.href && again(top.title, top.back, () => review(players)) } if (at !== location.href) return
    const [time, to] = timed(); let run, helper = false, enough = false, over = false, told = ''
    const start = () => { run = play().refresh(players, Math.floor(Math.random() * 2 ** 31)); enough = over = false; told = ''; show() }, say = line => voice.say('refresh', [line], { whole: true })
    const act = f => () => to(() => { f(); show() }), score = p => `${tr('Player %d', p + 1)}: ${run.scores()[p]}`
    const tile = (pic, n, name, right, tap) => h('button', { type: 'button', class: 'which' + (right ? ' right' : ''), 'aria-label': name, onclick: tap }, kit.tile(pic), right && h('i', { 'aria-hidden': 'true' }, '✓'))
    function end() {
      if (!over) { over = true; voice.stop(); run.finish(); time() }
      const missed = run.missed(), known = run.known(), winner = run.winner(), left = run.left()
      page({ ...top, progress: 100, bottom: two ? [button(tr('Another game'), () => to(start), 'main'), link(tr('Finish'), top.back, 'plain')] : [run.step() && button(tr('Go on with the review'), act(() => { enough = over = false; told = '' }), 'edge'), link(tr('Finish'), top.back, 'main')] },
        two ? [h('h2', {}, winner == null ? tr("It's a draw!") : tr('Player %d wins!', winner + 1)), [0, 1].map(p => h('p', {}, score(p)))] : [h('h2', {}, tr('You found %d of %d by ear', known, known + missed.length)), left > 0 && quiet('Still to come: %d. They will be the first ones next time.', left)],
        missed.length > 0 && [h('h3', {}, tr('Hear these once more')), kit.words(missed)])
    }
    function show() {
      if (!run) return page(top, h('p', {}, tr('This is about pictures you already know. Learn a few first.')), link(tr('First words, one at a time'), '/point', 'main'))
      const s = run.step(); if (!s || enough) return end()
      const mute = !helper && !voice.can(), script = kit.web().settings().hindiFirst ? 'hi' : 'ur', shown = s.telling || s.finder != null, name = n => tr('Picture %d', n + 1)
      page({ ...top, progress: 100 * run.progress(), bottom: two ? shown ? button(tr('Next'), act(() => run.goOn()), 'main') : button(tr('Nobody knows'), act(() => run.giveUp()), 'edge')
        : [button(tr('Enough for now'), act(() => { enough = true }), 'plain'), !s.telling && button(tr("I don't know"), act(() => run.giveUp()), 'edge')] },
        two ? !told && quiet('Put the phone between you. The first to tap the right picture wins it, and %d pictures win the game.', run.win) : h('div', { class: 'row' }, chip(tr('Solo'), !helper, () => { helper = false; told = ''; show() }), chip(tr('With a guide'), helper, () => { helper = true; voice.stop(); show() })),
        h('h2', {}, s.finder != null ? tr('Player %d found it', s.finder + 1) : tr(!s.telling ? 'Which one is it?' : two ? 'This is the one' : 'Listen, then tap this picture')),
        helper ? panel(quiet('Say this aloud, then let them tap the picture.'), h('p', { class: 't big', lang: script, dir: script === 'ur' ? 'rtl' : 'ltr' }, s.say[script])) : mute ? kit.scripts(s.say, { en: !kit.web().settings().only }) : button(tr('Listen'), () => say(s.say), 'tonal', 'play'),
        two ? h('div', { class: 'look sides' }, [0, 1].map(p => h('section', { 'aria-label': tr('Player %d', p + 1), class: s.waiting.includes(p) && !shown ? 'waits' : null }, h('h3', {}, score(p)), h('div', {}, s.board.map((pic, n) => tile(pic, n, name(n), shown && pic === s.pic, () => { run.tap(p, pic); show() })))))) 
          : h('div', { class: 'whiches' }, s.board.map((pic, n) => tile(pic, n, name(n), s.telling && pic === s.pic, () => { if (!s.telling || pic === s.pic) act(() => run.tap(0, pic))() }))))
      // Said again only when it's something new: after a wrong tap in a game, the other player is still listening.
      const now = `${s.pic} ${s.say.hi}`; if (!helper && !mute && now !== told) say(s.say); told = now
    }
    kit.leave(time); start()
  }

  // ---- The short checks.
  /** Asks what is asked on leaving [level], and gives [done] how it went. [skip] is a way out, shown at the bottom. */
  async function ask(level, { title, back, few = false, far = 0, skip = null }, done) {
    const at = location.href, top = p => ({ title, back, progress: 100 * (far + (1 - far) * p) }), foot = b => [b, skip].flat().filter(Boolean)
    try { await Promise.all([...play().checks(level).map(x => kit.load[x]()), voice.ready()]) } catch { return at === location.href && again(title, back, () => ask(level, { title, back, few, far, skip }, done)) } if (at !== location.href) return
    const c = play().check(level, few, voice.can(), here()); if (!c) return done(play().checked(0, 0, 0, 0, -1))
    if (c.rounds) return point(c.rounds, top, foot, done)
    if (!kit.web().ready(c.id)) { page({ title, back }, quiet('One moment…')); try { await kit.fetched(c.id) } catch { return at === location.href && again(title, back, () => ask(level, { title, back, few, far, skip }, done)) } if (at !== location.href) return }
    follow(c, kit.web().open(c.id), top, foot, done)
  }
  function point(all, top, foot, done) {
    const [time, to] = timed(); let right = 0; kit.leave(time)
    const show = n => {
      if (n === all.length) return done(play().checked(right, n, 0, 1, -1))
      const r = all[n], next = button(tr('Next'), () => to(() => show(n + 1)), 'main'), slot = h('div', { class: 'play' }, foot(null)), verdict = h('p', { role: 'status', class: 'quiet' })
      const tiles = r.pictures.map((p, i) => h('button', { type: 'button', class: 'which', 'aria-label': tr('Picture %d', i + 1), onclick: e => {
        if (slot.contains(next)) return; const good = i === r.right; if (good) right++; tiles[r.right].classList.add('right'); if (!good) e.currentTarget.classList.add('wrong')
        for (const [j, t] of tiles.entries()) { t.setAttribute('aria-disabled', 'true'); if (j === r.right || j === i) t.append(h('i', { 'aria-hidden': 'true' }, j === r.right ? '✓' : '✗')) } verdict.textContent = good ? tr('Correct') : tr('Not this one'); slot.prepend(next)
      } }, kit.tile(p)))
      page({ ...top(n / all.length), bottom: slot }, h('h2', {}, tr('Hear it, then tap the picture.')), r.word ? h('div', { class: 'row' }, button(tr('Hear it again'), () => voice.say('check', [r.word], { whole: true }), 'tonal', 'play')) : bar(r.clip, r.from, r.to, { label: k('Hear it again') }), h('div', { class: 'whiches' }, tiles), verdict)
      if (r.word) voice.say('check', [r.word], { whole: true }); else sound.play(r.clip, r.from, r.to)
    }
    show(0)
  }
  /** Follow a recording by ear: whole, then over it a line at a time if that is allowed, whole again, and the questions. Then tell it back, if that is asked. */
  function follow(c, r, top, foot, done) {
    const [time, to] = timed(), opened = new Set(), answers = [], lines = r.lines; kit.leave(time)
    const whole = (once, then) => { const next = button(then === over ? tr('Go over it') : tr('Answer the questions'), () => to(then), 'main'); next.disabled = sound.playable
      page({ ...top(once ? 0 : 2 / 6), bottom: foot(next) }, h('h2', {}, c.sub), c.two && h('p', {}, tr('Two people are talking to each other, not to you.')), h('p', {}, once ? c.clarifies ? tr('Listen right through, without the words. After that you can go over it.') : tr('Listen right through, without the words. The questions come straight after.') : tr('Once more, from start to end. Then come the questions.')), bar(c.id, 0, c.seconds, { whole: true, onEnd: () => { next.disabled = false } })) }
    const text = l => [l.role && h('b', {}, l.role), kit.scripts(l.line, { en: !kit.web().settings().only })]
    const over = () => page({ ...top(1 / 6), bottom: foot(button(tr('Hear it all again'), () => to(() => whole(false, questions)), 'main')) }, h('h2', {}, tr('One line at a time. Look at the words only where you lost the thread.')), lines.map((l, i) => { const show = button(tr('Show me the words'), () => { opened.add(i); show.replaceWith(h('div', {}, text(l))) }); return panel(bar(c.id, l.start, l.end), h('div', { class: 'row' }, show)) }))
    const right = () => r.questions.filter((q, i) => answers[i] === q.right).length, result = told => play().checked(right(), r.questions.length, opened.size, lines.length, told)
    function questions() {
      const next = button(tr('Next'), () => to(() => c.tells && result(-1).followed ? tell() : done(result(-1))), 'main'); next.disabled = true
      page({ ...top(3 / 6), bottom: foot(next) }, r.questions.map((q, i) => { const lang = q.script ? { lang: { ur: 'ur', hi: 'hi', ro: 'hi-Latn' }[q.script], dir: q.script === 'ur' ? 'rtl' : 'ltr' } : {}
        const picks = q.options.map(o => h('button', { type: 'button', class: 'choice', 'aria-pressed': 'false', ...lang, onclick: () => { answers[i] = o; picks.forEach((b, n) => b.setAttribute('aria-pressed', String(q.options[n] === o))); next.disabled = r.questions.some((_, n) => answers[n] == null) } }, o)); return panel(q.line ? kit.scripts(q.line) : h('h3', {}, tr('Which of these did you hear?')), picks) }))
    }
    function tell() {
      const told = new Set(), box = h('div', { class: 'part' }), next = button(tr("I've told it"), () => { box.append(h('h2', {}, tr('Tick each part you told. If someone is with you, let them do it.')), ...lines.map((l, i) => h('label', { class: 'tick' }, h('input', { type: 'checkbox', 'aria-label': tr('Part %d of %d', i + 1, lines.length), onchange: e => e.target.checked ? told.add(i) : told.delete(i) }), h('span', {}, text(l))))); next.replaceWith(button(tr('Next'), () => to(() => done(result(told.size))), 'main')); box.scrollIntoView({ block: 'start' }) }, 'main')
      page({ ...top(4 / 6), bottom: foot(next) }, h('h2', {}, tr('Now tell it back, out loud, in your own words.')), h('p', {}, c.sub), quiet("Record it if you'd like to hear yourself. The recording is deleted when you leave."), recorder(kit.signal()), box)
    }
    whole(true, c.clarifies ? over : questions)
  }
  const known = n => soft(h('h2', {}, tr('Level %d: %s', n, play().level(n).title)), h('p', {}, play().level(n).summary))
  function check() {
    const level = play().offer().level, title = tr('Level check'); if (level > 5) return lost()
    ask(level, { title, back: '/you' }, r => page({ title, back: '/you', progress: 100, bottom: button(r.passed ? tr('Move up') : tr('Back to today'), () => { if (r.passed) play().moveUp(level + 1); else play().snooze(level + 1); go('/') }, 'main') },
      h('h2', { role: 'status' }, tr('%d of %d right', r.right, r.asked)), r.passed ? [h('p', {}, tr("You're ready for Level %d: %s", level + 1, play().level(level + 1).title)), h('p', { class: 'quiet' }, play().level(level + 1).summary)] : h('p', {}, r.why)))
  }
  function placement() {
    const s = play().placing(), title = tr('Check by ear'), skip = link(tr('Skip — start here'), '/')
    const next = () => s.level ? ask(s.level - 1, { title, back: '/you', few: true, far: s.far, skip }, r => { s.record(r.passed); next() })
      : page({ title, back: '/you', progress: 100, bottom: [button(tr('Start at Level %d', s.placed), () => { s.apply(); go('/') }, 'main'), skip] }, h('h2', { role: 'status' }, tr("Here's a good starting place for you.")), known(s.placed), quiet("We won't mark any lessons or recordings as done."))
    next()
  }
  /** The activities of one level in order, with what is done. Every level is open at any time, and the check at the end is an offer. */
  const step = s => h('li', {}, h('a', { class: 'card pic' + (s.next ? ' next' : ''), href: s.to }, picture(s.pic), h('span', {}, s.next && h('span', { class: 'quiet' }, tr('Next')), h('b', {}, s.title), h('span', { class: 'quiet' }, s.sub), s.notes && h('span', { class: 'quiet' }, s.notes)), s.done && h('span', { class: 'tick-done', role: 'img', 'aria-label': tr('Done') }, '✓')))
  async function path() {
    if (!kit.web().settings().welcomed) return go('/')
    const at = location.href, n = Math.min(6, Math.max(1, Math.trunc(+new URLSearchParams(location.search).get('level')) || play().offer().level)), title = tr('Level %d: %s', n, play().level(n).title), back = '/you'
    if (play().pathFiles(n).length) { page({ title, back }, quiet('One moment…')); await Promise.allSettled(play().pathFiles(n).map(x => kit.load[x]())); if (at !== location.href) return }
    const p = play().path(n)
    page({ title, back }, h('p', { class: 'quiet' }, p.canDo),
      p.finished && soft(h('h2', {}, tr("You've done what's here to do alone.")), p.offer && [h('p', {}, tr('Move on when you like, or stay. Everything here stays open.')), h('div', { class: 'row' }, link(tr('Take the short check'), '/check', 'tonal'), button(tr('Stay here a bit longer'), () => { play().snooze(n + 1); path() }))]),
      quiet("A tick means you've done enough of something to go on. There's more of each, and any order is fine."),
      h('ol', { class: 'list path' }, p.steps.map(step)), p.alone && h('a', { class: 'card', href: '/alone' }, h('b', {}, tr('Learning on your own')), h('span', { class: 'quiet' }, tr('What takes the place of a guide at your level'))),
      h('a', { class: 'card', href: '/rate' }, h('b', {}, tr('Vote on the activities')), h('span', { class: 'quiet' }, tr('Which should we keep, improve or drop? A tap each is enough.'))),
      h('h2', {}, tr('Other levels')), h('div', { class: 'row' }, [1, 2, 3, 4, 5, 6].filter(x => x !== n).map(x => link(tr('Level %d', x), `/path?level=${x}`, 'edge'))))
  }

  /** "Am I still growing?": what they follow, from the hardest down, and whether they hear plenty. Then what would help, or that nothing more is needed. */
  async function growing() {
    if (!kit.web().settings().welcomed) return go('/')
    const top = { title: tr('Am I still growing?'), back: '/practise/speaking' }, q = play().growing(), last = q.follows.length
    const ask = (at, follows) => {
      const next = (to, follows) => { ask(to, follows); document.querySelector('main h2')?.focus() }, hears = yes => { play().grow(follows, yes); said() }
      page({ ...top, bottom: [button(tr(at < last ? 'Not yet' : 'No'), () => at < last ? next(at + 1, '') : hears(false), 'edge'), button(tr('Yes'), () => at < last ? next(last, q.follows[at].id) : hears(true), 'main')] },
        at === 0 && quiet("Think of the last few weeks. There's no score, and your level stays as it is."), h('h2', { tabindex: -1 }, at < last ? q.follows[at].ask : q.hears))
    }
    async function said() {
      const g = play().grown(), mine = location.href; if (g.from) { page(top, quiet('One moment…')); await Promise.allSettled(play().pathFiles(g.from).map(x => kit.load[x]())); if (mine !== location.href) return }
      const w = play().growHelp(), steps = all => h('ul', { class: 'list path' }, all.map(step))
      page({ ...top, bottom: link(tr('Finish'), '/', 'main') },
        g.growing && [h('h2', {}, tr("Yes, you're still growing.")), h('p', {}, tr("You follow most of what you hear, and you hear plenty. That's all it takes: go on living in the language."))],
        g.from > 0 && [h('h2', {}, tr('What would help you follow more')), h('p', {}, tr("These come from “%s”. Take what you like, even if you've done it before, and give it a few hours each week.", g.name)), steps(w.help), link(tr('See everything there'), `/path?level=${g.from}`, 'plain')],
        !g.hears && [h('h2', {}, tr('Where you could hear more')), h('p', {}, tr(g.from ? 'What you practise stays when you hear it all week, from people around you.' : 'You follow what you hear. Now it takes more of it, from people around you.')), steps(w.more)],
        g.minutes && h('a', { class: 'card', href: '/minutes' }, h('b', {}, tr('A minute of you, over the months')), h('span', { class: 'quiet' }, tr("The same question each time, to hear how far you've come"))),
        quiet('Ask yourself again in three months.'), button(tr('Answer again'), () => ask(0, ''), 'plain'))
    }
    q.asks ? ask(0, '') : said()
  }
  return { growing, shelf, listen, check, placement, refresh: () => review(1), race: () => review(2), path, ...returning(kit, { ask, known }) }
}
