// The screens. What to offer, what suits the learner and what words mean is decided by the app's own code, compiled from ../core.
import { h, icon } from './dom.js'
import * as sound from './player.js'
import * as voice from './voice.js'
import * as off from './offline.js'
import { watch } from './tube.js'
import { FEEDBACK_TAGS, targetForPath, submitFeedback, flushFeedback, hasSentFeedback, queuedFeedbackCount, deleteFeedback } from './feedback.js'

const SAVED = 'guftagu-progress', SMALL = 'guftagu-smalltalk', PEOPLE = 'guftagu-people', WEEK = 'guftagu-week', RELEASES = 'https://github.com/hanthor/guftagu/releases/latest', PRIVACY = 'https://github.com/hanthor/guftagu/blob/main/docs/privacy.md#the-web-version'
const root = document.getElementById('app'), reading = u => fetch(u).then(r => { if (!r.ok) throw new Error(r.status); return r.text() })
const store = { get(k) { try { return localStorage.getItem(k) } catch { return null } }, set(k, v) { try { localStorage.setItem(k, v); return true } catch { return false } } }
let web = null, words = false, view = new AbortController(), coming = new AbortController(), finder = null, install = null
const here = () => location.pathname
// Pairing may reach addresses that no other page may (_headers), so it is loaded as a page of its own, and so is whatever comes after it.
const paired = to => /^\/pair\/?(\?|$)/.test(to), PAIRED = paired(here())
const apple = /iP(hone|ad|od)/.test(navigator.userAgent) || navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1
const installed = () => matchMedia('(display-mode: standalone)').matches || navigator.standalone === true
const today = () => { const d = new Date(); return Math.floor((d - d.getTimezoneOffset() * 6e4) / 864e5) }

// ---- Words on screen. Every text is a key of urdu.txt; tr() marks those shown and k() those shown later.
const k = en => en
// The two questions come before the shared code and its Urdu and Hindi have loaded, so theirs are built in.
const first = { app: 'en', level: 0, hi: false, ur: false }
function tr(en, ...args) {
  const a = app(); if (web && (words || a === 'en')) return web.say(en, args)
  const form = a === 'en' ? en : EARLY[en]?.[a === 'hi' ? 1 : 0] ?? en
  return form.replace(/%[sd]/g, () => args.shift())
}
const NAME = { en: 'Guftagu', hi: 'गुफ़्तगू', ur: 'گفتگو' }, app = () => web ? web.settings().app : first.app
const quiet = (en, ...a) => h('p', { class: 'quiet' }, tr(en, ...a))
const FIT = { EASY: k('Easy for you'), RIGHT: k('Your level'), STRETCH: k('A stretch'), HARD: k('Hard for now') }
const WHY = { PLACE: k('Someone from %s, the place you chose.'), INTEREST: k("It's about something you like: %s."), UNIT: k("It goes with the unit you're on."), LEVEL: k('Its length and its words suit your level.'), STRETCH: k("It's a little harder than usual, on purpose."),
  AGAIN: k("It was too hard last time, and you've had a rest from it."), REST: k("You've heard the ones that suit your level, so here is an earlier one again."), NEAREST: k('Nothing new suits your level exactly. This comes closest.') }
const why = d => tr(WHY[d.why], d.why === 'PLACE' ? d.place : d.interest)
const mb = bytes => tr('%s MB', bytes < 1e6 ? (Math.max(bytes, 1e5) / 1e6).toFixed(1) : Math.round(bytes / 1e6)).replaceAll(' ', '\u00a0')
const count = n => n === 1 ? tr('1 recording') : tr('%d recordings', n)
let saying
function said(text) { const e = document.getElementById('said'); e.textContent = text; e.classList.remove('hide'); clearTimeout(saying); saying = setTimeout(() => e.classList.add('hide'), 5000) }

// ---- Pieces of a page.
const button = (label, on, cls = '', pic) => h('button', { type: 'button', class: cls, onclick: on }, pic && icon(pic), label)
const link = (label, to, cls = '', pic) => h('a', { class: 'button ' + cls, href: to }, pic && icon(pic), label)
const out = (label, to) => h('a', { href: to, target: '_blank', rel: 'noopener noreferrer' }, label)
const chip = (label, on, act, lang) => h('button', { type: 'button', class: 'chip', 'aria-pressed': String(on), onclick: act, lang }, label)
const FEEDBACK_LABELS = {
  wrong_word: k('Wrong word or script'), audio: k('Audio or playback issue'), unnatural: k('Unnatural Hindi or Urdu'),
  too_hard: k('Too hard'), too_easy: k('Too easy'), broken: k("Something's broken"), like: k('Really helpful'), idea: k('Suggestion'),
}
/** Opens a lightweight voluntary feedback dialog for a public target. */
function feedbackModal(target, onSent) {
  if (!target) return
  document.getElementById('feedback')?.remove()
  const picked = new Set(), note = h('textarea', { maxlength: '1000', rows: '3', dir: 'auto' })
  const send = h('button', { type: 'button', class: 'tonal', disabled: true }, tr('Send'))
  const refresh = () => { send.disabled = picked.size === 0 && !note.value.trim() }
  note.addEventListener('input', refresh)
  const chips = h('div', { class: 'row' })
  const drawChips = () => chips.replaceChildren(...FEEDBACK_TAGS.map(([wire]) => chip(tr(FEEDBACK_LABELS[wire]), picked.has(wire), () => {
    if (picked.has(wire)) picked.delete(wire); else if (picked.size < 4) picked.add(wire)
    drawChips(); refresh()
  })))
  drawChips()
  const close = () => d.close()
  const d = h('dialog', { id: 'feedback', 'aria-label': tr('Send feedback'), onclose: () => d.remove(), onclick: e => { if (e.target === d) close() } },
    h('div', {}, h('h2', {}, tr('Send feedback')), chips, h('label', {}, tr('Anything else? (optional)'), note), quiet('Sent without your name or account. Leave out anything personal.')),
    h('div', { class: 'foot' }, send, button(tr('Cancel'), close)))
  send.addEventListener('click', async () => {
    send.disabled = true
    const s = web.settings()
    const res = await submitFeedback({ kind: target.kind, target: target.target, tags: [...picked], note: note.value, phase: s.phase, spectrum: s.spectrum, app: app(), surface: 'web' })
    close()
    const msg = !res.ok
      ? tr('Could not send right now. Saved to try again later.')
      : res.queued
        ? tr('Saved — will send when online.')
        : tr('Thanks — your feedback was sent.')
    const notes = document.querySelector('dialog[open] .notes')
    if (notes) notes.replaceChildren(h('p', { class: 'quiet' }, msg))
    else said(msg)
    onSent?.(res)
  })
  document.body.append(d); d.showModal(); d.scrollTop = 0
}
// ---- The four tabs. Every list has its home in one of them, which its Back button leads to.
const TABS = [['/', k('Today'), 'today'], ['/library', k('Library'), 'library'], ['/practise', k('Practise'), 'mic'], ['/you', k('You'), 'person']]
const HOMES = [['/library/videos', /^\/(watching|silent|videos)/], ['/library', /^\/(all|theme|stories|books|strips|phrases|look|shows|shelf|listen)/],
  ['/recordings', /^\/(sketches|studio|told|pair|discuss|discussed)$/], ['/practise/speaking', /^\/(speaking|say|interviews|sprints|tell|topics|life|asking|meeting|met|week|askmore|sentences|sayings|routines|calls|acts|forms)(\/|$)/], ['/practise/ear', /^\/(phonemes|si|point|pointed|refresh|yesno|do|put)$/], ['/practise/together', /^\/(together|alone|smalltalk|partner|roles|bingo|race|tales|swaps|events|known|lists|pictures|newwords|past|recap)$/], ['/practise', /^\/(talks|words|recall|reading)/]]
const homeOf = p => HOMES.find(([, at]) => at.test(p))?.[0] ?? '/'
/** The tab a page belongs to, or null where the tabs would be in the way of what's being done. */
const tabOf = p => TABS.some(([to]) => to === p) ? p : p.startsWith('/library/') ? '/library' : p.startsWith('/practise/') ? '/practise' : null
function tabs() {
  const at = web?.settings().welcomed && tabOf(here().replace(/\/$/, '') || '/')
  return at ? h('nav', { class: 'tabs', 'aria-label': tr('Sections') }, h('div', {}, TABS.map(([to, label, pic]) => h('a', { href: to, 'aria-current': to === at ? 'page' : null }, icon(pic), tr(label))))) : ''
}
/** What goes on one side of a tablet or a laptop, with the rest of the page beside it. On a phone it stays where it stands among the rest. */
const LOOK = ['.look', '.leaf', '.whiches', '.deeds', '.board', '.bingo', '.front', '.sketch-canvas'].map(c => ':scope > main > ' + c).join()
/** Pages of cards, which stand side by side where there's room. */
const BROAD = /^\/(library|practise|theme)(\/|$)|^\/interview\/|^\/(all|recordings|pair|told|topics|life|asking|askmore|sentences|tales|swaps|events|known|lists|watching|silent|books|strips|stories|talks|interviews|roles|point|pointed|do|put|phonemes|si|phrases|look|shows|routines|calls|acts|forms)$/
/** Puts a page on screen. [bottom] stays in reach of the thumb. */
function page({ title, back = '/', progress = null, tools, bottom, heading }, ...body) {
  view.abort(); view = coming; coming = new AbortController(); document.getElementById('word')?.remove()
  if (back === '/') back = homeOf(here())
  const a = app(), ur = a === 'ur'; Object.assign(document.documentElement, { lang: a, dir: ur ? 'rtl' : 'ltr' })
  document.title = title === 'Guftagu' ? title : `${title} · ${NAME[a]}`
  const fbTarget = heading !== false && web ? targetForPath(location.pathname, location.search) : null
  const fbBtn = fbTarget && h('button', { type: 'button', class: 'icon', 'aria-label': tr('Send feedback'), onclick: () => feedbackModal(fbTarget) }, icon('feedback'))
  const barTools = (fbBtn || tools) ? h('div', { class: 'tools' }, fbBtn, tools) : null
  const top = heading === false ? h('header', {}) : h('header', { class: 'top' }, h('div', { class: back ? '' : 'home' }, back && h('a', { class: 'button icon', href: back, 'aria-label': tr('Back'), onclick: e => { if (history.state?.inside) { e.preventDefault(); e.stopPropagation(); history.back() } } }, icon('back')),
    back ? h('h1', { tabindex: -1 }, title) : heading ?? h('h1', { tabindex: -1 }, title), barTools), progress != null && h('progress', { max: 100, value: progress, 'aria-label': tr('Progress') }))
  root.replaceChildren(top, h('main', { class: 'page' }, body), bottom ? h('div', { class: 'bottom' }, h('div', {}, bottom)) : '', tabs())
  root.className = root.querySelector(LOOK) ? 'split' : BROAD.test(here().replace(/(.)\/$/, '$1')) || root.querySelector('.scenes') ? 'broad' : ''
}
/** Tells people who listen to the page where they are now. */
const focus = () => root.querySelector('h1')?.focus({ preventScroll: true })
const LANG = { ur: 'ur', hi: 'hi', ro: 'hi-Latn' }
/** A line in the scripts the learner has on. [mark] picks out a word in each; [split] sets every word apart, to be asked about or marked as it's said. */
function scripts(line, { big, en = true, mark, split } = {}) {
  const s = web.settings(), box = h('div', { class: big ? 't big' : 't' })
  const on = (s.hindiFirst ? ['hi', 'ur', 'ro'] : ['ur', 'hi', 'ro']).filter(x => s[x] && line[x]); if (!on.length) on.push(line.hi ? 'hi' : 'ur')
  for (const x of on) {
    const text = line[x], at = mark?.[x]
    const part = (from, to) => split ? [...text.slice(from, to).matchAll(/\S+|\s+/g)].map(m => /\S/.test(m[0]) ? h('span', { class: 'w', 'data-s': x, 'data-at': from + m.index }, m[0]) : m[0]) : text.slice(from, to)
    box.append(h('p', { lang: LANG[x], dir: x === 'ur' ? 'rtl' : 'ltr' }, at ? [part(0, at[0]), h('mark', {}, part(at[0], at[1])), part(at[1])] : part(0)))
  }
  if (en && !s.only && line.en) box.append(h('p', { class: 'en', lang: 'en', dir: 'ltr' }, line.en))
  return box
}
/** Marks the word being said in [box], which holds a line that is [split], given [words] with their times. Returns what to call with the time now, or with nothing once it's over. */
function follow(box, words) {
  let was
  return at => {
    const now = words.find(w => at >= w.from && at < w.to); if (now === was) return; was = now
    for (const e of box.querySelectorAll('.w')) { const part = now?.[e.dataset.s], i = +e.dataset.at; e.classList.toggle('said', !!part && i >= part[0] && i < part[1]) }
  }
}
/** Has a recording's text here, with its word times. */
async function fetched(id) { if (!web.ready(id)) web.text(id, await reading(`/t/${id}.txt`)) }
/** The button that plays, one that plays slower, and how far it has got. */
function bar(id, from, to, { label = k('Play'), whole = false, onEnd, signal = coming.signal } = {}) {
  const text = h('span', {}), pic = h('span', { class: 'row' }), problem = h('p', { class: 'quiet hide', role: 'alert' }), far = h('progress', { max: 1, value: 0, 'aria-hidden': 'true' })
  const mine = () => sound.now.id === id && sound.now.from === from && sound.now.to === to, go = slow => sound.play(id, from, to, { slow, whole, onEnd })
  const main = h('button', { type: 'button', class: 'tonal', onclick: () => mine() && ['playing', 'loading'].includes(sound.now.state) ? sound.stop() : go(false) }, pic, text)
  let was
  sound.watch(p => {
    const state = mine() ? p.state : 'still'; far.value = mine() ? (p.at - from) / (to - from) : 0
    if (state === was) return; was = state
    pic.replaceChildren(icon(state === 'playing' ? 'stop' : 'play')); text.textContent = state === 'playing' ? tr('Stop') : state === 'loading' ? tr('One moment…') : tr(label)
    problem.classList.toggle('hide', state !== 'failed'); if (state === 'failed') problem.textContent = !sound.playable ? tr(CANT) : navigator.onLine ? tr("This recording didn't play. Check the connection and try again.") : tr("You're offline, and this one isn't kept in this browser.")
  }, signal)
  const secs = Math.round(to - from)
  return h('div', { class: 'play' }, far, h('div', { class: 'row' }, main, button(tr('Slower'), () => go(true)), h('time', {}, `${Math.floor(secs / 60)}:${String(secs % 60).padStart(2, '0')}`)), problem)
}
const CANT = k("This browser can't play the recordings. On an iPhone or iPad, update to iOS 18.4 or later. Anywhere else, use a current version of Chrome, Firefox or Edge.")
const cant = () => !sound.playable && h('div', { class: 'panel soft', role: 'alert' }, h('p', {}, tr(CANT)))
/** One recording in a list. */
function row(r, found) {
  const gone = !navigator.onLine && !off.kept.has(r.id)
  return h('li', {}, h('a', { class: 'card', href: gone ? null : `/r/${r.id}`, 'aria-disabled': gone }, h('b', {}, r.name), h('span', { class: 'quiet' }, [r.time, r.who, r.place].join(' · ')),
    h('span', { class: 'fit' }, [tr(FIT[r.fit]), r.done && tr('Heard'), off.kept.has(r.id) && tr('Kept offline'), gone && tr('Needs the internet')].filter(Boolean).join(' · ')), found && scripts(found, { en: false })))
}
const list = rows => h('ul', { class: 'list' }, rows.map(r => row(r)))

// ---- The two questions.
function welcome(step = 0) {
  const turn = at => { if (web) web.reads(first.hi, first.ur, first.app !== 'en'); tongues().catch(() => {}); welcome(at) }, say = a => { Object.assign(first, { app: a, hi: a === 'hi', ur: a === 'ur' }); turn(0) }
  const mark = h('p', { class: 'mark', 'aria-hidden': 'true' }, h('span', { lang: 'hi' }, 'गुफ़्तगू'), h('span', { lang: 'ur', dir: 'rtl' }, 'گفتگو'))
  if (step === 0) page({ title: 'Guftagu', heading: false }, h('div', { class: 'row tongues', role: 'group', 'aria-label': 'Language · भाषा · زبان' }, chip('English', first.app === 'en', () => say('en'), 'en'), chip('हिन्दी', first.app === 'hi', () => say('hi'), 'hi'), chip('اردو', first.app === 'ur', () => say('ur'), 'ur')),
    mark, h('p', {}, tr('Hear real people talk in everyday Hindi and Urdu, and understand a little more each day. Free, with no account.')), cant(), h('h1', { tabindex: -1 }, tr('How well do you speak now?')),
    LEVELS.map(([name, sub], i) => h('button', { type: 'button', class: 'pick', onclick: () => { first.level = i + 1; welcome(1); scrollTo(0, 0); focus() } }, tr(name), h('span', {}, tr(sub)))))
  else {
    const only = first.app !== 'en', none = !first.hi && !first.ur
    const flip = x => { first[x] = !first[x]; if (only) { if (!first.hi && !first.ur) first[x] = true; first.app = first.hi ? 'hi' : 'ur' } turn(1) }
    const reads = (x, text, name) => h('label', { class: 'tick card' }, h('input', { type: 'checkbox', checked: first[x], onchange: () => flip(x) }), h('span', {}, h('b', { lang: x, dir: x === 'ur' ? 'rtl' : 'ltr', class: 'try' }, text), h('br'), h('span', { class: 'quiet' }, name)))
    page({ title: 'Guftagu', heading: false, bottom: button(tr('Start listening'), start, 'main', 'play') },
      h('div', { class: 'row' }, h('button', { type: 'button', class: 'icon', 'aria-label': tr('Back'), onclick: () => { welcome(0); focus() } }, icon('back')), h('h1', { tabindex: -1, class: 'grow' }, tr('Can you read these?'))),
      reads('hi', 'आप कैसे हैं?', tr('Hindi letters')), reads('ur', 'آپ کیسے ہیں؟', tr('Urdu letters')),
      !only && none && h('p', {}, 'Neither? Then you’ll see the words in English letters: ', h('b', { lang: 'hi-Latn' }, 'aap kaise hain?')),
      !none && h('label', { class: 'tick' }, h('input', { type: 'checkbox', checked: only, onchange: e => { first.app = e.target.checked ? first.hi ? 'hi' : 'ur' : 'en'; turn(1) } }), h('span', {}, h('b', {}, tr('No English')), h('br'), h('span', { class: 'quiet' }, tr('No English and no roman letters anywhere')))))
  }
  async function start(e) {
    e.currentTarget.disabled = true
    try { await loaded } catch { return broken() }
    web.level(first.level); web.reads(first.hi, first.ur, first.app !== 'en'); web.welcomed(); await tongues()
    go(`/r/${web.next().today.id}`, true)
  }
}
let fetching = null
/** Has the Urdu and Hindi for the app's texts ready (even when English is the UI language, e.g. for word lookups). */
async function allWords() { if (!web || words) return; await (fetching ??= Promise.all([reading(A.urdu), reading(A.hindi)]).then(([u, h]) => { web.tongues(u, h); words = true }).finally(() => { fetching = null })) }
/** Has the Urdu and Hindi for the app's texts ready, if they're needed now. */
async function tongues() { if (!web || words || app() === 'en') return; await allWords() }
function broken() { page({ title: 'Guftagu', heading: false }, h('h1', {}, tr("Guftagu couldn't load.")), h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => location.reload(), 'main')) }

// ---- Today: bring back what's fading, take something in, and use it.
const card = (to, title, sub, pic) => h('a', { class: 'card' + (pic ? ' pic' : ''), href: to }, pic && picture(pic), pic ? h('span', {}, h('b', {}, tr(title)), h('span', { class: 'quiet' }, tr(sub))) : [h('b', {}, tr(title)), h('span', { class: 'quiet' }, tr(sub))])
/** What to use today's words in, a different one each day. */
function use() {
  const due = web.mine.due(); if (due) return h('a', { class: 'card pic', href: `/tell?again=${due.id}` }, picture('speaking'), h('span', {}, h('b', {}, tr('Say it again')), h('span', { class: 'quiet' }, due.gist)))
  const ways = [['/tell', k('Tell me about your day'), k('Talk for a minute or two, listen back, and get help from any AI assistant if you like.'), 'speaking'], ['/talks', k('Conversations'), k('You take one side'), 'talks'], ['/speaking', k('One question, several voices'), k('Hear people answer, then record yourself'), 'voices'], ['/phonemes', k('Train your ear'), k('Tell tricky Hindi and Urdu sounds apart by ear'), 'calls'], ['/together', k('Practise with someone'), k('Share one screen with a helper'), 'friends']]
  const open = web.settings().alone ? ways.filter(w => w[0] !== '/together') : ways
  return card(...open[today() % open.length])
}
function home() {
  const n = web.next(), t = n.today, streak = web.streak(), heard = web.heard(), rows = n.ahead.filter(r => r.id !== t.id), online = navigator.onLine
  const mark = h('h1', { class: 'mark', tabindex: -1, 'aria-label': NAME[app()] }, h('span', { lang: 'hi' }, 'गुफ़्तगू'), h('span', { lang: 'ur', dir: 'rtl' }, 'گفتگو'))
  const pick = t.done ? rows[0] : t, kept = web.keptWords().length, due = web.dueWords().length, review = recallCard()
  const remember = h('div', { class: 'part' }), mineHome = here()
  const bring = card => remember.replaceChildren(...[card || kept > 0 ? h('h2', {}, tr('Remember')) : null, card, wordsCard(kept, due)].filter(Boolean))
  bring(review)
  if (!review && online && !web.hasPhrases() && (heard > 0 || kept > 0 || web.hasMemory())) {
    Promise.allSettled([loadPhrases(), loadTalks()]).then(() => {
      if (mineHome === here() && remember.isConnected) { const card = recallCard(); if (card) bring(card) }
    })
  }
  const more = rows.filter(r => r !== pick)
  page({ title: 'Guftagu', back: null, heading: mark }, cant(),
    heard > 0 && h('p', { class: 'quiet' }, [tr('%d heard', heard), streak === 1 ? tr('1 day in a row') : streak > 1 && tr('%d days in a row', streak)].filter(Boolean).join(' · ')),
    !online ? [offlineHome(), remember] : [
      levelOffer(), remember,
      pick && [h('h2', {}, tr('Take in')), h('section', { class: 'panel soft' }, h('h3', {}, t.done ? tr("You've done today's. One more?") : tr("Today's recording")), h('p', {}, h('b', {}, pick.name)), h('p', { class: 'quiet' }, [pick.time, pick.who, pick.place].join(' · ')), pick === t && h('p', { class: 'quiet' }, why(n)), link(tr('Listen'), `/r/${pick.id}`, 'main', 'play'))],
      h('h2', {}, tr('Use it')), use(), meetingCard(), web.settings().alone && aloneCard(), recordingsCard(),
      offers(), more.length > 0 && [h('h2', {}, tr('Next for you')), list(more)]],
    quiet('Want more? Take something in from the Library, or try it in Practise.'),
    h('section', { class: 'panel' }, h('h3', {}, tr('There is more in the Android app')), quiet('Reminders, and stories sent straight from a helper\'s phone. You can take your progress along with a backup.'), out(tr('Get the Android app'), RELEASES)),
    credits())
}

// ---- Library: everything there is to take in.
const room = (to, title, pic, sub) => h('li', {}, h('a', { class: 'card tile', href: to }, picture(pic), h('b', {}, tr(title)), sub && h('span', { class: 'quiet' }, sub)))
const rooms = list => h('ul', { class: 'tiles two' }, list)
function library() {
  const online = navigator.onLine, total = web.all('').rows.length
  page({ title: tr('Library'), back: null }, h('div', { class: 'row' }, link(tr('Search by word or title'), '/all', 'edge'), link(tr('Look up a word'), '/look', 'edge')),
    web.play.flows() && card('/listen', k('Keep listening'), k('Recordings at your level, one after another, until you stop')), web.play.shelved(voice.can()) && card('/shelf', k('Your listening shelf'), k("What you've already worked through, one after another")), rooms([
    room('/all', k('Real voices'), 'voices', count(total)),
    room('/library/videos', k('Videos'), 'world', !online && tr('Needs the internet')),
    room('/books', k('Picture books'), 'rain', tr('The pictures tell you what the words mean')),
    room('/strips', k('Everyday scenes'), 'bazaar', tr('Four pictures to put in order')),
    room('/stories', k('Stories'), 'stories', tr('To hear and to read')),
    room('/phrases', k('Phrases'), 'talks', tr('Each set for one kind of moment')), room('/shows', k('Shows and podcasts'), 'world', !online && tr('Needs the internet')),
    room('/recordings', k('Recordings and stories'), 'friends', tr('Yours, and only here'))]))
}
function videoRooms() {
  page({ title: tr('Videos'), back: '/library' }, watchCard(),
    card('/silent', k('Wordless shorts to narrate'), k('Wordless CC-BY shorts to narrate live or retell smoothly')),
    card('/videos', k('Clips from YouTube'), k('Keep sentences from any video, and practise them')))
}

// ---- Practise: everything there is to do.
function practise() {
  const kept = web.keptWords().length, review = h('div', { class: 'part' }, recallCard()), mine = here()
  if (!web.hasPhrases() && navigator.onLine) Promise.allSettled([loadPhrases(), loadTalks()]).then(() => { if (mine === here() && review.isConnected) { const c = recallCard(); if (c) review.replaceChildren(c) } })
  page({ title: tr('Practise'), back: null }, review, rooms([
    room('/words', k('My words'), 'words', kept ? tr('Kept: %d', kept) : tr('The ones you keep')),
    room('/talks', k('Conversations'), 'talks', tr('You take one side')),
    room('/practise/speaking', k('Speaking'), 'speaking', tr('Tell it in your own words')),
    room('/reading', k('Learn to read'), 'poetry', tr('A few letters at a time')),
    room('/practise/ear', k('By ear'), 'calls', tr('Listen closely, then choose')),
    room('/practise/together', k('Together'), 'friends', tr('With somebody beside you'))]))
}
const PARTS = {
  speaking: [k('Speaking'), [['/say', k('Say what you know by ear'), k('Up to three tries at a word, beside a speaker')], ['/tell', k('Tell me about your day'), k('Talk for a minute or two, listen back, and get help from any AI assistant if you like.')], ['/topics', k('Things to talk about'), k('A question, and your own answer')],
    ['/asking', k('Ask someone about their life'), k('Questions for a call to a friend or a relative')], ['/life', k('Three stories from your life'), k('Tell each one now, and again every three months')], ['/speaking', k('One question, several voices'), k('Hear people answer, then record yourself')],
    ['/calls', k('Keep the talk going'), k("Short phrases from real phone calls, for when you'd otherwise fall silent")], ['/acts', k('Sorry, please, would you mind'), k("Hear how people ask, agree, say no, apologise and promise, and how it changes with who they're talking to")],
    ['/forms', k('Ten real lines'), k('Hear one form in lines people really said, then tell something with it')], ['/sayings', k('A proverb for the moment'), k('Six moments, and what people say in them')], ['/routines', k('Routines'), k('Do it as you hear it, then say it, then teach it.')],
    ['/sketches', k('Sketch a life story'), k('Draw scenes, boxes, or a quick map while recording a personal story')],
    ['/interviews', k('Interviews & walk-of-life tours'), k('Guided routines, memories, tours, and field listening')],
    ['/meeting', k('Meet new people'), k('A few ideas at a time, for where you live')],
    ['/week', k('Your week in the language'), k('Home, work, friends: small changes you choose')],
    ['/studio', k('Private recording studio'), k('Record or import local stories with word clips, kept only in this browser')],
    ['/sprints', k('Focus sprints & lifestyle'), k('Rate real-life domains and track two-stage sprints')]]],
  ear: [k('By ear'), [['/point', k('First words, one at a time'), k('Two pictures to begin with. Another joins when you know them by ear.')], ['/refresh', k('The big review'), k("Everything you've met so far, by ear")], ['/yesno', k('Yes or no?'), k('Hear a sentence about a picture you know. Is it true?')], ['/do', k('Hear it and do it'), k('Stand, sit, open, close: a voice says it, and you do it.')], ['/put', k('Put it there'), k('A room, a market and a town: hear where things go, and put them there.')], ['/phonemes', k('Train your ear'), k('Tell tricky Hindi and Urdu sounds apart by ear')],
    ['/si', k('Listen and point'), k('Hear a sentence and tap the matching picture before seeing the words')]]],
  together: [k('Together'), [['/together', k('Practise with someone'), k('Share one screen with a helper')], ['/pictures', k('Make up a story from pictures'), k('A story in pictures, and the words are yours')], ['/pictures?kind=strip', k('Everyday situations'), k('Four pictures each: what would people say?')], ['/tales', k('Tell it to your helper'), k('Your stories, your weekend, a long story in parts')], ['/sentences', k('Sentence by sentence'), k("Hear yourself with a helper, and how they'd say it")],
    ['/lists', k('Lists to draw on'), k('Events, days, places, things and situations for the two of you')], ['/events', k('How a day goes'), k('Buying bread, catching a bus: told step by step by someone who does it')],
    ['/known', k('Places and things we both know'), k('Your street, the market, a lock and key: talked through by someone who knows them')],
    ['/partner', k('Half the facts each'), k('Each person sees half the facts on their own screen')],
    ['/roles', k('Role-plays for two'), k('Two people, two secret cards, and your own words')], ['/swaps', k('Be me for a while'), k('Hear what you could say, then say it yourself')],
    ['/bingo', k('Number bingo'), k('Two or more people, a card each, and numbers to listen for')], ['/race', k('Who finds it first?'), k('Two players, the same pictures, and one voice')], ['/alone', k('Learning on your own'), k('What takes the place of a helper at your level')]]],
}
function part(id) {
  const [title, ways] = PARTS[id] || []
  if (!title) return lost()
  const mine = id === 'ear' && web.hasPictures() && ['/pointed', k('Your picture words'), k('Listen, and point at each picture as you hear it.')]
  page({ title: tr(title), back: '/practise' }, (mine ? [ways[0], mine, ...ways.slice(1)] : ways).map(w => card(...w)))
}
/** The one place for what people say to each other: recording, bringing in, and finding again. All of it stays in this browser. */
async function recordings() {
  const mine = here(), box = h('div', { class: 'part' })
  page({ title: tr('Recordings and stories'), back: '/' }, quiet('Saved on this browser only. Never uploaded.'),
    card('/studio', k('Record or bring in a story'), k('Speak into the microphone, or choose a sound file')),
    card('/sketches', k('Sketch a life story'), k('Draw scenes, boxes, or a quick map while recording a personal story')),
    card('/asking', k('Ask someone about their life'), k('Questions for a call to a friend or a relative')), web.mine.tellings().length > 0 && card('/told', k('Recordings of you'), k('What you told, to hear again')),
    box,
    h('section', { class: 'panel' }, h('h3', {}, tr('From phone to phone')), quiet('Someone who speaks the language can send stories straight to your Android phone, from the app on theirs or from a computer.'), link(tr("Send stories to a learner's phone"), '/pair', 'edge'), out(tr('Get the Android app'), RELEASES)))
  try {
    const [studio, sketches] = await Promise.all([import(A.studio), import(A.sketches)]), [stories, drawn] = await Promise.all([studio.listStories(), sketches.listSketches()])
    if (mine !== here()) return
    web.mine.holds(stories.map(({ id, title, speaker, seconds, createdAt, apart, talk }) => ({ id, title, speaker, seconds, createdAt, apart: !!apart, talk }))); if (web.mine.asks().length) box.before(card('/askmore', k('What to ask more about'), k('Your plan for the weeks ahead, from what people told you'), 'friends'))
    const saved = [...stories.filter(s => !s.about).map(s => [s.talk ? `/discussed?n=${s.id}` : '/studio', s]), ...drawn.map(s => ['/sketches', s])].sort((a, b) => b[1].createdAt - a[1].createdAt)
    if (saved.length) box.replaceChildren(h('h2', {}, tr('Saved on this device only')), h('ul', { class: 'list' }, saved.map(([to, s]) => h('li', {}, h('a', { class: 'card', href: to }, h('b', { dir: 'auto' }, s.title), s.speaker && h('span', { class: 'quiet', dir: 'auto' }, s.speaker))))))
  } catch { /* A browser that keeps nothing has nothing to list. */ }
}
/** What Today offers once practice says someone may be ready for the next level. */
function levelOffer() {
  const o = web.play.offer(); if (!o.ready) return null; const n = web.play.level(o.next)
  return h('section', { class: 'panel soft' }, h('h3', {}, tr("You're ready for Level %d: %s", n.number, n.title)), h('p', { class: 'quiet' }, n.summary), h('div', { class: 'row' }, link(tr('Take the short check'), '/check', 'tonal'), button(tr('Stay here a bit longer'), () => { web.play.snooze(o.next); home() })))
}
const aloneCard = () => card('/alone', k('Learning on your own'), k('What takes the place of a helper at your level'))
const recordingsCard = () => card('/recordings', k('Recordings and stories'), k('Record someone you know, or bring in what you have'), 'voices')
const recallCard = () => { const n = web.recallDue(); return n > 0 && h('a', { class: 'card', href: '/recall' }, h('b', {}, tr('Recall')), h('span', { class: 'quiet' }, tr('Cards ready: %d', n))) }
const wordsCard = (kept, due) => kept > 0 && h('a', { class: 'card', href: '/words' }, h('b', {}, tr('My words')), h('span', { class: 'quiet' }, due ? tr('Ready in Recall') : tr('Kept: %d', kept)))
function offlineHome() {
  const rows = [...off.kept].filter(i => web.has(i)).map(i => web.row(i)).sort((a, b) => a.done - b.done || a.seconds - b.seconds)
  return [h('div', { class: 'panel soft' }, h('p', {}, rows.length ? tr("You're offline. These are the recordings you kept.") : tr("You're offline, and no recordings are kept here yet. When you're back online, open a theme and keep a few."))), list(rows)]
}
/** How to put the page on the Home Screen, once someone has heard a recording. */
function offers() {
  if (installed() || !web.heard() || store.get('guftagu-asked')) return null
  if (!install && !apple) return null
  const box = h('section', { class: 'panel' }, h('h3', {}, tr('Keep Guftagu on your Home Screen')), install ? quiet('It opens like an app, and works offline with the recordings you keep.') : quiet('Tap Share in Safari, then Add to Home Screen. Safari may clear your progress if you stay away for a week; from the Home Screen it stays.'),
    h('div', { class: 'row' }, install && button(tr('Add it'), async () => { const p = install; install = null; await p.prompt(); box.remove() }, 'tonal'), button(tr('Not now'), () => { store.set('guftagu-asked', '1'); box.remove() })))
  return box
}
const credits = () => h('details', { class: 'quiet' }, h('summary', {}, tr('About the recordings')), h('div', { lang: 'en', dir: 'ltr' }, h('p', {}, 'Recordings and transcripts: ', out('IndicVoices', 'https://huggingface.co/datasets/ai4bharat/IndicVoices'), ' by AI4Bharat, ', out('CC BY 4.0', 'https://creativecommons.org/licenses/by/4.0/'),
  '. Changes: shortened, cleaned of noise and compressed; transcripts lightly corrected in places; Devanagari or Urdu script, roman, titles and some English added, mostly by machine.'), h('p', {}, 'Fonts: Mukta and Noto Nastaliq Urdu, SIL Open Font License.'),
  h('p', {}, 'Dictionary: adapted from ', out('Wiktionary', 'https://en.wiktionary.org'), ' by its contributors, ', out('CC BY-SA 4.0', 'https://creativecommons.org/licenses/by-sa/4.0/'), '. Changes: Hindi and Urdu entries joined, meanings shortened.'),
  h('p', {}, 'Longer stories: ', out('StoryWeaver', 'https://storyweaver.org.in'), ' by Pratham Books, ', out('CC BY 4.0', 'https://creativecommons.org/licenses/by/4.0/'), '. Each story names who made it and what was changed.'), h('p', {}, 'Picture books: ', out('Global Storybooks', 'https://globalstorybooks.net'), ' and the African Storybook, each under the Creative Commons licence it names. Urdu by Samrina Sana, read aloud by Sadia Shad.'),
  h('p', {}, out('Source code and privacy', 'https://github.com/hanthor/guftagu'))))

// ---- Themes, lists and the search.
/** Keeps [rows] for use offline, or lets them go. Searching and hearing other people say a word need the text of all recordings, so it comes along the first time. */
function keeper(rows, one = false) {
  if (!off.can || !rows.length) return null
  const box = h('div', { class: 'play' }), ids = rows.map(r => r.id)
  const show = (far, problem) => {
    const left = rows.filter(r => !off.kept.has(r.id)), size = left.reduce((n, r) => n + r.bytes, off.words ? 0 : WORDS)
    box.replaceChildren(...far != null ? [h('progress', { max: 1, value: far, 'aria-label': tr('Downloading…') }), quiet('Downloading…')] : left.length === 0 ? [h('div', { class: 'row' }, h('span', { class: 'grow' }, one ? tr('Kept offline') : tr('All of these are kept offline')), button(tr('Remove'), async () => { await off.drop(ids); show() }))]
      : [button(`${one ? tr('Keep for offline') : left.length === 1 ? tr('Keep 1 for offline') : tr('Keep these %d for offline', left.length)} · ${mb(size)}`, async () => {
        show(0)
        try { await off.keep(ids, i => web.row(i).own, x => show(x), [A.all, A.dict]); show(); said(tr('Kept. They play without the internet.')) }
        catch (e) { show(null, e.name === 'QuotaExceededError' ? k("There isn't enough room in this browser.") : k('The download stopped partway. Try again to get the rest.')) }
      }, 'edge', 'down')], ...problem ? [h('p', { role: 'alert' }, tr(problem))] : [])
  }
  show(); return box
}
const LENGTHS = [[k('Under 20 s'), 20], [k('20–45 s'), 45], [k('45–90 s'), 90], [k('Over 90 s'), Infinity]], band = r => LENGTHS.findIndex(([, to]) => r.seconds < to)
/** Every recording on theme [id], or on any, the shortest first, in groups by length. A search and chips narrow it. */
function all(id = '') {
  const q = new URLSearchParams(location.search), a = web.all(id); if (!a) return lost()
  const rows = new Map(a.rows.map(r => [r.id, r])), box = h('div', { class: 'play' }), own = h('div', { class: 'play' })
  let fresh = false, length = -1, turn = 0, wait
  const input = h('input', { type: 'search', value: q.get('q') || '', 'aria-label': tr('Search by word or title'), placeholder: tr('Search by word or title'), autocomplete: 'off', autocapitalize: 'off', spellcheck: 'false', enterkeyhint: 'search', onfocus: finding, oninput: () => { clearTimeout(wait); wait = setTimeout(look, 80) } })
  const some = h('div', { class: 'row' })
  function draw(found) {
    const show = found.filter(([r]) => (!fresh || !r.done) && (length < 0 || band(r) === length)), whole = !input.value.trim()
    const parts = whole ? LENGTHS.map(([l], i) => [l, show.filter(([r]) => band(r) === i)]).filter(([, l]) => l.length) : [[null, show]]
    box.replaceChildren(show.length ? h('p', { role: 'status', class: 'quiet' }, count(show.length)) : quiet(whole ? 'Nothing here with these choices.' : 'Nothing found. Try another spelling, or fewer letters.'),
      ...parts.flatMap(([name, l]) => [name && h('h2', {}, tr(name), h('span', { class: 'quiet' }, ' · ' + count(l.length))), h('ul', { class: 'list long' }, l.map(([r, line]) => row(r, line))), name && id && keeper(l.map(x => x[0]))].filter(Boolean)))
  }
  async function look() {
    const mine = ++turn, want = input.value.trim(); history.replaceState(history.state, '', here() + (want ? '?' + new URLSearchParams({ q: want }) : ''))
    some.replaceChildren(chip(tr('Not heard yet'), fresh, () => { fresh = !fresh; look() }), ...LENGTHS.map(([l], i) => a.rows.some(r => band(r) === i) && chip(tr(l), length === i, () => { length = length === i ? -1 : i; look() })).filter(Boolean))
    if (!want) { own.replaceChildren(); return draw(a.rows.map(r => [r])) }
    const slow = setTimeout(() => mine === turn && box.replaceChildren(quiet('One moment…')), 200)   // what was found stays until then, so the page doesn't blink at each letter
    if (!id) Promise.allSettled([loadTalks(), loadStories(), loadBridge(), tales()])
    try { const [got, told] = await Promise.all([ask({ find: [id, want] }), id ? [] : ask({ told: want })]); if (mine === turn) await Promise.allSettled([loadTalks(), loadStories(), loadBridge(), tales()]); if (mine === turn) own.replaceChildren(...told.slice(0, 4).flatMap(f => { const c = web.shown(f.kind, f.id); return c ? [h('a', { class: 'card pic', href: `/${c.kind}/${c.id}` }, picture(c.pic), h('span', {}, h('b', {}, c.title), h('span', { class: 'quiet' }, c.kind === 'talk' ? tr('Conversation') : tr('Story')), f.line && scripts(f.line, { en: false })))] : [] })); if (mine === turn) draw(got.filter(f => rows.has(f.id)).map(f => [rows.get(f.id), f.line])) } catch { if (mine === turn) box.replaceChildren(quiet('Searching needs the internet the first time.')) } finally { clearTimeout(slow) }
  }
  const themes = h('details', { class: 'panel' }, h('summary', {}, tr('Choose a theme')), h('div', { class: 'list' }, web.themes().map(x => h('a', { class: 'card', href: `/theme/${x.id}` }, h('b', {}, x.title), h('span', { class: 'quiet' }, count(x.count) + (x.heard ? ' · ' + tr('%d heard', x.heard) : ''))))))
  page({ title: id ? a.title : tr('Real voices'), back: id ? '/all' : '/library' }, input, !id && themes, some, own, box); look()
}
/** Asks the finder, which reads the text of every recording beside the page. */
function ask(q) { finding(); return finder(q) }
/** Starts the finder. It takes a few seconds the first time, so tapping the search box does it already. */
function finding() {
  if (finder) return
  const w = new Worker(A.finder, { type: 'module' }), open = new Map(); let n = 0
  const put = m => new Promise((ok, no) => { open.set(++n, [ok, no]); w.postMessage({ ...m, n }) })
  const fail = () => { finder = null; w.terminate(); open.forEach(([, no]) => no(new Error('finder'))) }
  w.onmessage = ({ data: d }) => { const [ok, no] = open.get(d.n); open.delete(d.n); if (d.failed) { no(new Error(d.failed)); fail() } else ok(d.got) }; w.onerror = fail
  finder = put; put({ files: Object.fromEntries(['content', 'index', 'titles', 'all', 'dialogues', 'stories', 'bridge', 'tales'].map(x => [x, new URL(A[x], location).href])), saved: web.export() }).catch(() => {})
}

// ---- One recording: listen, answer, say how it was, read along.
async function recording(id) {
  if (!web.has(id)) return lost()
  if (!web.ready(id)) { const mine = here(); try { await fetched(id) } catch { return page({ title: web.row(id).name }, h('p', {}, navigator.onLine ? tr('Check the connection and try again.') : tr("You're offline, and this one isn't kept in this browser.")), button(tr('Try again'), () => recording(id), 'main')) } if (mine !== here()) return }
  const c = web.open(id), r = c.row, secs = r.seconds, answers = []; let heard = false, looked = false, plays = 0, since = Date.now()
  if (sound.playable) sound.ready(id).catch(() => {})
  const time = () => { web.time(Math.min(400, Math.round((Date.now() - since) / 1000))); since = Date.now() }
  const tools = share(r.name, `/r/${id}`), to = f => { sound.stop(); time(); f(); scrollTo(0, 0); focus() }

  const clipFile = web.settings().scenePics && web.clipScene(id), beside = () => clipFile && h('div', { class: 'front scene-card beside' }, sceneImg(clipFile), quiet('Illustrative photo — not the speaker'))
  function listen() {
    const next = button(c.questions.length ? tr('Answer the questions') : tr('How was it?'), () => to(c.questions.length ? () => question(0) : felt), 'main'), skip = button(tr('Skip ahead'), () => done()), player = bar(id, 0, secs, { whole: true, onEnd: () => { plays++; done() } })
    // One thing to do at a time: play it, and then go on.
    const done = () => { heard = true; player.classList.remove('lead'); skip.replaceWith(next) }, wait = !heard && sound.playable; if (wait) player.classList.add('lead')
    page({ title: r.name, progress: 5, tools, bottom: wait ? skip : next }, cant(), clipFile && h('div', { class: 'front scene-card' }, sceneImg(clipFile), quiet('Illustrative photo — not the speaker')), h('p', {}, h('b', {}, r.place), ' · ', r.who), c.why ? h('p', { class: 'quiet' }, tr('Why this one?'), ' ', why(c)) : null, c.hardBefore && quiet('This one was hard last time. See how much more you catch now.'),
      c.ask && h('div', { class: 'panel' }, quiet('The question they were asked'), scripts(c.ask)), player,
      h('p', {}, tr('Listen right through before you look at anything. Who is speaking, about what, and how do they feel about it?')), quiet('A real recording, not a script, so expect restarts and slips.'), words(),
      r.done && button(tr('Go to the text'), () => to(read), 'edge'), keeper([r], true))
  }
  /** The words on the first listen, for someone who is lost. Their answers then say nothing about their listening. */
  function words() {
    const box = h('div', { class: 'part' }); let on = false, anchorsOn = false
    const draw = () => {
      const anchors = anchorsOn ? web.clipAnchors(id) : []
      const t = on && lined(c.lines, { from: id, english: false, words: n => web.words(id, n), hear: (i, at) => sound.play(id, at ?? c.lines[i].start, c.lines[i].end) })
      box.replaceChildren(
        h('div', { class: 'row' },
          button(on ? tr('Hide the words') : tr('Show me the words'), () => { on = !on; looked = true; draw(); box.querySelector('button')?.focus() }, 'plain'),
          button(anchorsOn ? tr('Hide key words') : tr('Key words first'), () => { anchorsOn = !anchorsOn; draw() }, 'plain')),
        ...(anchorsOn ? [anchors.length ? h('div', { class: 'panel soft' }, quiet('Key words to listen for'), h('div', { class: 'row' }, anchors.map(a => h('span', { class: 'chip' }, scripts(a, { en: false }))))) : quiet('No key words stood out here.')] : []),
        ...(t ? [t.chips, t.lines] : []))
    }
    draw(); return box
  }
  const question = i => asked(c.questions, i, answers, { title: r.name, progress: 15 + 45 * i / c.questions.length, tools, beside, onward: to, last: k('How was it?'), wrong: k('Not quite. The right one has a tick. Listen again for it.'), end: felt },
    () => bar(id, 0, secs, { whole: true, label: k('Play again'), onEnd: () => plays++ }))
  function felt() {
    const save = f => { web.finish(id, f, looked ? 0 : c.questions.filter((q, i) => answers[i] === q.right).length, looked ? 0 : c.questions.length, plays); to(read) }
    page({ title: r.name, progress: 65, tools }, h('h2', {}, tr('How was it?')), [['EASY', k('Too easy')], ['RIGHT', k('Just right')], ['HARD', k('Too hard')]].map(([f, l]) => button(tr(l), () => save(f), 'edge')), quiet('The next ones get easier or harder to match.'), button(tr('Skip this'), () => save(null)))
  }
  function read() {
    const s = web.settings(), t = lined(c.lines, { from: id, english: !s.only, words: n => web.words(id, n), hear: (i, at) => sound.play(id, at ?? c.lines[i].start, c.lines[i].end) })
    const onward = button(tr('Next recording'), () => { sound.stop(); time(); if (!web.settings().welcomed) return go('/'); const n = web.next(), more = n.today.done ? n.ahead[0] : n.today; const kept = navigator.onLine ? null : [...off.kept].find(i => i !== id && web.has(i) && !web.row(i).done); go(navigator.onLine ? more && more.id !== id ? `/r/${more.id}` : '/' : kept ? `/r/${kept}` : '/') }, 'main', 'next')
    page({ title: r.name, progress: 100, tools, bottom: onward }, beside(), t.chips, bar(id, 0, secs, { whole: true, label: k('Read along'), onEnd: () => plays++ }),
      quiet('Tap any word to hear from there. Once a line is open, tap a word (or press and hold any word) to see its meaning.'),
      t.lines,
      !r.own && quiet(c.fromHindi ? s.only ? 'The Urdu script here was made by machine and can be wrong in places.' : 'The Urdu script and roman here were made by machine and can be wrong in places.' : s.only ? 'The Devanagari here was made by machine and can be wrong in places.' : 'The Devanagari and roman here were made by machine and can be wrong in places.'),
      vocabulary(c.vocab), keeper([r], true))
    sound.watch(p => {
      const i = p.id === id && p.state === 'playing' ? c.lines.findLastIndex?.(l => p.at >= l.start - 0.05) ?? -1 : -1
      // People talk over each other on the phone, so a line that began earlier may still be going on.
      t.said(new Map(c.lines.flatMap((l, n) => n === i || n < i && p.at < l.end ? [[n, p.at]] : [])), i, p.whole)
    }, view.signal)
  }
  leave = time; listen()
}
/** The page for question [i] of [all]. [answers] takes the first pick, and [below] makes what can be heard again. */
function asked(all, i, answers, { title, back, progress, tools, beside, onward, last, wrong, end }, below) {
  const q = all[i], done = i === all.length - 1, next = button(done ? tr(last) : tr('Next'), () => onward(done ? end : () => asked(all, i + 1, answers, { title, back, progress: progress + 45 / all.length, tools, beside, onward, last, wrong, end }, below)), 'main'), verdict = h('p', { role: 'status' }); next.disabled = true
  const lang = q.script ? { lang: LANG[q.script], dir: q.script === 'ur' ? 'rtl' : 'ltr' } : {}
  const choices = q.options.map(o => h('button', { type: 'button', class: 'choice', ...lang, onclick: e => {
    if (answers[i] != null) return; answers[i] = o; next.disabled = false
    for (const b of choices) { const right = b.value === q.right; if (right || b === e.currentTarget) { b.classList.add(right ? 'right' : 'wrong'); b.append(h('i', { 'aria-hidden': 'true' }, right ? '✓' : '✗')) } b.setAttribute('aria-disabled', 'true') }
    verdict.textContent = o === q.right ? tr("Yes, that's it.") : tr(wrong)
  } }, o)); choices.forEach((b, n) => { b.value = q.options[n] })
  page({ title, back, progress, tools, bottom: next }, beside?.(), all.length > 1 && quiet('Question %d of %d', i + 1, all.length), q.line ? h('h2', { class: 'panel' }, scripts(q.line)) : h('h2', {}, tr('Which of these did you hear?')), h('div', { class: 'list' }, choices), verdict, below?.())
}
const sceneImg = file => h('img', { src: file.startsWith('https://') ? file : SCENES + file, alt: '', loading: 'lazy', onerror: e => (e.target.closest('.scene-card') || e.target).remove() })
/** Lines to read along with. [hear] plays one, or is null where nothing can; [words] gives the words of one with when each is said; [from] is the recording they're from. */
function lined(all, { from = '', english, words, hear, scenes = [] }) {
  const lit = new Map(), times = []   // the lines being said, each with what marks its words, and the times of those said so far
  let open = -1, last = -1, flash = false, flashTimer = null; const hasEnglish = all.some(l => l.line.en), lines = h('div', { class: 'lines' })
  const boxes = () => [...lines.querySelectorAll(':scope > .say')]
  const singleIndic = () => { const s = web.settings(); return s.ur !== s.hi }
  /** Opens line [i]: its words can then be tapped one by one. */
  function choose(i) { open = i; boxes().forEach((b, n) => { b.classList.toggle('open', n === i); b.querySelectorAll('.w').forEach(w => { if (n === i) { w.setAttribute('role', 'button'); w.tabIndex = 0 } else { w.removeAttribute('role'); w.removeAttribute('tabindex') } }) }) }
  function wordStart(w, i) {
    if (!words) return undefined
    const row = times[i] ??= words(i)
    if (!row?.length) return undefined
    const s = w.dataset.s, pos = +w.dataset.at
    const hit = row.find(x => { const r = x[s]; return r && pos >= r[0] && pos < r[1] })
    return hit ? Math.max(all[i].start ?? 0, hit.from - 0.1) : undefined
  }
  function tap(i, w) { hear?.(i, w ? wordStart(w, i) : undefined); choose(i) }
  function flashWord(w, i) {
    const l = all[i].line, s = web.settings(), got = web.word(l, w.dataset.s, +w.dataset.at)
    const other = s.hi ? got?.ur : got?.hi
    if (!other) return
    const box = boxes()[i]; if (!box) return
    box.querySelector('.flash-pill')?.remove()
    const pill = h('span', { class: 'chip flash-pill', role: 'status', lang: s.hi ? 'ur' : 'hi', dir: s.hi ? 'rtl' : 'ltr' }, other)
    box.querySelector('.grow')?.append(pill)
    clearTimeout(flashTimer); flashTimer = setTimeout(() => pill.remove(), 1800)
  }
  function word(w, i) {
    if (flash && singleIndic()) { flashWord(w, i); return }
    hush(); const l = all[i].line, got = web.word(l, w.dataset.s, +w.dataset.at); if (got) sheet(got, l, from)
  }
  function draw() {
    lit.clear(); lines.replaceChildren(...all.flatMap((l, i) => {
      const beat = scenes.find(b => b.from === i)
      const say = h('div', { class: 'say' + (l.mine ? ' mine' : '') + (hear ? '' : ' mute'), 'data-i': i }, hear && h('button', { type: 'button', class: 'icon', 'aria-label': tr('Play line %d', i + 1), onclick: e => { e.stopPropagation(); tap(i) } }, icon('play')),
        h('div', { class: 'grow' }, l.role && h('p', { class: 'role' }, l.role), scripts(l.line, { split: true, en: english })))
      return beat ? [h('div', { class: 'front scene-inline' }, sceneImg(beat.file)), say] : [say]
    })); if (open >= 0) choose(open); boxes()[last]?.setAttribute('aria-current', 'true')
    const oldChip = chips.querySelector('.flash-chip'); oldChip?.remove()
    if (singleIndic()) chips.append(chip(tr('Flash other script'), flash, () => { flash = !flash; draw() }))
    chips.lastChild?.classList?.toggle('flash-chip', singleIndic())
  }
  // A short tap on a word plays from that word (or asks about it once the line is open). Holding any word asks about it straight away.
  let hold, held = false, start
  const at = e => { const w = e.target.closest?.('.w'), b = e.target.closest?.('.say'); return [w, b && +b.dataset.i] }
  const on = (n, f) => lines.addEventListener(n, f)
  on('click', e => { if (held) { held = false; return } const [w, i] = at(e); if (i == null || Number.isNaN(i)) return; if (w && i === open) word(w, i); else tap(i, w) })
  on('keydown', e => { const [w, i] = at(e); if (w && (e.key === 'Enter' || e.key === ' ')) { e.preventDefault(); word(w, i) } })
  on('pointerdown', e => { held = false; start = [e.clientX, e.clientY]; const [w, i] = at(e); clearTimeout(hold); if (w && e.button === 0) hold = setTimeout(() => { held = true; navigator.vibrate?.(15); word(w, i) }, 450) })
  on('pointermove', e => { if (start && Math.hypot(e.clientX - start[0], e.clientY - start[1]) > 10) clearTimeout(hold) })
  for (const n of ['pointerup', 'pointercancel']) on(n, () => clearTimeout(hold))
  on('contextmenu', e => { const [w, i] = at(e); if (w) { e.preventDefault(); if (e.pointerType === 'mouse' || e.button === 2 && !held && !matchMedia('(pointer: coarse)').matches) word(w, i) } })
  const chips = pickers(draw, hasEnglish && [() => english, () => { english = !english }]); draw()
  /** Marks the lines being said, [on] having the time in each. [i] is the one that began last, and [along] keeps it on screen. */
  function said(on, i, along) {
    const sayBoxes = boxes()
    all.forEach((l, n) => {
      const now = on.has(n)
      if (now && !lit.has(n)) { const b = sayBoxes[n]; b.classList.add('now'); lit.set(n, follow(b, times[n] ??= words(n))) }
      if (!now && lit.has(n)) { lit.get(n)(); lit.delete(n); sayBoxes[n].classList.remove('now') }
      lit.get(n)?.(on.get(n))
    })
    if (i === last) return; last = i
    sayBoxes.forEach((b, n) => { if (n === i) b.setAttribute('aria-current', 'true'); else b.removeAttribute('aria-current') })
    if (i >= 0 && along) { const b = sayBoxes[i], q = b.getBoundingClientRect(); if (q.top < 100 || q.bottom > innerHeight - 110) b.scrollIntoView({ block: q.height > innerHeight / 2 ? 'start' : 'center', behavior: matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth' }) }
  }
  return { chips, lines, said }
}
/** Which scripts to show, and with [english], a pair to ask and to switch, whether English too. [again] draws what they're for. */
function pickers(again, english) {
  const chips = h('div', { class: 'row', role: 'group', 'aria-label': tr('Show the words in') })
  const draw = () => { const s = web.settings(), set = x => () => { web.show(x, !web.settings()[x]); draw(); again() }
    chips.replaceChildren(chip('देवनागरी', s.hi, set('hi'), 'hi'), chip('نستعلیق', s.ur, set('ur'), 'ur'), ...s.only ? [] : [chip(tr('Roman'), s.ro, set('ro')), ...english ? [chip('English', english[0](), () => { english[1](); draw(); again() }, 'en')] : []]) }
  draw(); return chips
}
const hush = () => { sound.stop(); voice.stop() }

// ---- Speaking: several people answer one question, and then the learner does.
async function speaking() {
  const mine = here(); try { await loadRounds() } catch { return mine === here() && page({ title: tr('One question, several voices'), back: '/' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => speaking(), 'main')) } if (mine !== here()) return
  const id = new URLSearchParams(location.search).get('q'); if (id) return round(id)
  const all = web.rounds()
  page({ title: tr('One question, several voices') }, quiet('Several people answer the same question. The words come round again, so each one is easier than the last. Then you answer it yourself.'), all.length === 0 && quiet("There aren't enough answers at your level yet."),
    h('ul', { class: 'list' }, all.map(r => h('li', {}, h('a', { class: 'card', href: `/speaking?q=${r.id}` }, scripts(r.line), h('span', { class: 'quiet' }, tr('%d voices', r.clips.length)), r.done && h('span', { class: 'fit' }, tr('Finished')))))))
}
async function round(id) {
  const mine = location.href, top = { title: tr('One question, several voices'), back: '/speaking' }
  try { await loadRounds() } catch { return mine === location.href && page(top, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => round(id), 'main')) }
  if (mine !== location.href) return
  const r = web.rounds().find(r => r.id === id); if (!r) return lost()
  const n = r.clips.length
  try { await Promise.all(r.clips.map(fetched)) } catch { return mine === location.href && page(top, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => round(id), 'main')) }
  if (mine !== location.href) return
  const [time, to] = timed(), who = clip => { const c = web.row(clip); return h('p', { class: 'quiet' }, `${c.who} · ${c.place}`) }
  const whole = clip => bar(clip, 0, web.row(clip).seconds, { whole: true })
  function voiced(i) {
    const clip = r.clips[i], words = h('div', { class: 'part' }), show = button(tr('Show me the words'), () => {
      const t = lined(web.open(clip).lines, { from: clip, english: !web.settings().only, words: x => web.words(clip, x), hear: (x, at) => { const l = web.open(clip).lines[x]; sound.play(clip, at ?? l.start, l.end) } })
      words.replaceChildren(t.chips, t.lines); show.remove()
    }, 'edge')
    page({ ...top, progress: 100 * (i + 1) / (n + 1), bottom: button(i < n - 1 ? tr('Next voice') : tr("That's everyone"), () => to(i < n - 1 ? () => voiced(i + 1) : answer), 'main') }, cant(), h('h2', {}, tr('Voice %d of %d', i + 1, n)), who(clip), scripts(r.line), whole(clip), show, words)
  }
  function feedbackDrawer() {
    const lenses = web.feedbackLenses()
    let lens = (lenses.find(l => l.active) || lenses[0])?.wire || ''
    const draft = h('textarea', { rows: 4, dir: 'auto', 'aria-label': tr('Write what you said') })
    const outBox = h('textarea', { rows: 6, readOnly: true, class: 'hide', dir: 'auto', 'aria-label': tr('Feedback prompt') })
    const lensRow = h('div', { class: 'row', role: 'group', 'aria-label': tr('Focus lens') })
    const drawLenses = () => lensRow.replaceChildren(...lenses.map(l => chip(l.label, lens === l.wire, () => { lens = l.wire; drawLenses() })))
    drawLenses()
    const copyBtn = button(tr('Copy feedback prompt'), async () => {
      const prompt = web.makeReport(draft.value.trim(), id, lens)
      outBox.value = prompt; outBox.classList.remove('hide')
      try { await navigator.clipboard.writeText(prompt); said(tr('Copied.')) } catch { }
    }, 'tonal')
    return h('details', { class: 'panel' },
      h('summary', {}, tr('Get feedback from an AI assistant')),
      quiet('Nothing is sent anywhere by this page. Copy the prompt into any AI assistant you trust, or use the local MCP bridge.'),
      h('label', {}, tr('Write what you said'), draft),
      quiet('Focus lens'),
      lensRow,
      copyBtn,
      outBox,
      !web.settings().only && h('p', { class: 'quiet' }, out('hindustani-sla-mcp', 'https://github.com/hanthor/guftagu/blob/main/agent/README.md')))
  }
  function answer() {
    web.finished('round', id)
    const voices = r.clips.map((clip, i) => h('div', { class: 'panel' }, h('b', {}, tr('Voice %d of %d', i + 1, n)), who(clip), whole(clip)))
    page({ ...top, progress: 100 }, h('h2', {}, tr('What would you say?')), h('div', { class: 'panel' }, scripts(r.line)), recorder(coming.signal), quiet('Your recording stays in this page. It is never sent or saved, and it goes when you leave.'), feedbackDrawer(), h('h2', {}, tr('Hear one again')), voices)
  }
  leave = time
  page({ ...top, progress: 0, bottom: button(tr('Listen to the first'), () => to(() => voiced(0)), 'main', 'play') }, h('div', { class: 'panel' }, scripts(r.line)),
    h('p', {}, tr("%d people answer this. Listen for what each of them says, and don't worry about every word.", n)), quiet('They were asked it in more formal words. The answers are real, so expect restarts and slips.'))
}
/** Records the learner and plays it back. The take is only ever in this page's memory, and is let go with [signal]. */
function recorder(signal) {
  const box = h('div', { class: 'play' }); let rec = null, url = null
  const stop = () => { if (rec?.state === 'recording') rec.stop() }
  function draw(problem) {
    box.replaceChildren(...[url && h('audio', { controls: true, src: url, 'aria-label': tr('Play my recording'), onplay: () => sound.stop() }), button(url ? tr('Record') : tr('Record my answer'), start, url ? 'edge' : 'main'), problem && h('p', { role: 'alert' }, tr(problem))].filter(Boolean))
  }
  async function start(e) {
    e.currentTarget.disabled = true; hush()
    let stream; const off = () => stream?.getTracks().forEach(x => x.stop())
    try {
      stream = await navigator.mediaDevices.getUserMedia({ audio: true })
      if (signal.aborted) return off()
      const parts = [], mine = rec = new MediaRecorder(stream), most = setTimeout(stop, 180_000)
      mine.ondataavailable = e => parts.push(e.data)
      mine.onstop = () => { clearTimeout(most); off(); if (signal.aborted) return; const take = new Blob(parts, { type: mine.mimeType }); if (url) URL.revokeObjectURL(url); url = take.size ? URL.createObjectURL(take) : null; draw(url ? null : k('Nothing was recorded this time.')) }
      mine.start(); box.replaceChildren(h('p', { role: 'status' }, tr("Recording. Tap Stop when you've finished.")), button(tr('Stop'), stop, 'main', 'stop'))
    } catch { off(); draw(k("The microphone didn't start. Allow it in the browser's settings and try again.")) }
  }
  // Playing someone's answer ends the take, and pauses it if it's playing.
  sound.watch(p => { if (p.state === 'loading' || p.state === 'playing') { stop(); box.querySelector('audio')?.pause() } }, signal)
  signal.addEventListener('abort', () => { stop(); if (url) URL.revokeObjectURL(url) })
  draw(); return box
}

/** The learner's own talking and other people's stories (own.js), fetched once someone opens a page of them. */
let ownPages = null
async function mine(name) {
  const at = location.href
  try { ownPages ??= (await import(A.own)).default({ tr, k, quiet, page, button, link, chip, scripts, speak, picture, lost, go, timed, said, hush, sound, voice, today, web: () => web, signal: () => coming.signal, leave: f => { leave = f }, studio: () => import(A.studio), image: p => { const [at, name] = p.split('/'); return at === 'books' ? BOOKS + name : at === 'strips' ? STRIPS + name : at === 'wordless' ? WORDLESS + name : PICS['cover-' + name.replace('.jpg', '')] }, bar, recorder, sheet, ask, dict: new URL(A.dict, location).href, fetched, here: () => navigator.onLine ? null : [...off.kept], name: id => web.has(id) ? web.row(id).name : null, tile: p => h('img', { src: PICS[p] || BOOKS + p.replace('books/', ''), alt: '', class: PICS[p] ? 'leaf wide' : 'leaf' }), words: pointWords, load: { pictures: loadPictures, week: loadWeek, sittings: loadSittings, frames: loadFrames, pointing: loadPointing, routines: loadRoutines, boards: loadBoards, alone: loadAlone, strips: loadStrips, si: loadSi, talks: loadTalks, real: loadReal, makes: loadMakes, phrases: loadPhrases, shows: loadShows, books: shelf, interviews: loadInterviews, roles: loadRoles, stories: loadStories, bridge: loadBridge, tales } }); await Promise.all([voice.ready(), ['pictures', 'newwords', 'past'].includes(name) ? loadSittings() : name === 'forms' && loadFrames()]) } catch { return at === location.href && page({ title: 'Guftagu' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => mine(name), 'main')) }
  if (at === location.href) return ownPages[name]()
}

// ---- Stories and conversations, read by the browser's voice, as the phone's does in the Android app.
/** Has the longer stories here. They're only fetched once someone wants one. */
let taking = null, weekLoading = null, realLoading = null, makesLoading = null, shelving = null, stripping = null, earTraining = null, siLoading = null, pointLoading = null, routinesLoading = null, boardsLoading = null, storiesLoading = null, bridgeLoading = null, silentLoading = null, lifePromptsLoading = null, interviewsLoading = null, rolesLoading = null, roundsLoading = null, showsLoading = null, phrasesLoading = null, talksLoading = null, lessonsLoading = null
/** What core/src/texts holds: for helper sessions, and for the forms. */
const holding = {}, holds = name => web.holdsIt(name + '.txt') ? null : holding[name] ??= reading(A[name]).then(t => web.hold(name + '.txt', t)).finally(() => { holding[name] = null }), loadSittings = () => holds('sittings'), loadFrames = () => holds('frames'), loadAlone = () => holds('alone')
/** Opens a page for a learner and a helper once its texts are here. */
async function sitting(title, back, open) { const mine = here(); try { await loadSittings() } catch { return mine === here() && pointAgain(title, back, () => sitting(title, back, open)) } if (mine === here()) return open() }
const loadPhrases = () => web.hasPhrases() ? null : phrasesLoading ??= reading(A.phrases).then(t => web.loadPhrases(t)).finally(() => { phrasesLoading = null })
const loadTalks = () => web.hasTalks() ? null : talksLoading ??= reading(A.dialogues).then(t => web.loadTalks(t)).finally(() => { talksLoading = null })
const loadLessons = () => web.hasLessons() ? null : lessonsLoading ??= reading(A.lessons).then(t => { const [d, s] = t.split('\f'); web.loadLessons(d, s || '') }).finally(() => { lessonsLoading = null })
const loadStories = () => web.hasStories() ? null : storiesLoading ??= reading(A.stories).then(t => web.loadStories(t)).finally(() => { storiesLoading = null })
const loadBridge = () => web.hasBridge() ? null : bridgeLoading ??= reading(A.bridge).then(t => web.loadBridge(t)).finally(() => { bridgeLoading = null })
const loadSilentVideos = () => web.hasSilentVideos() ? null : silentLoading ??= reading(A.silent_videos).then(t => web.loadSilentVideos(t)).finally(() => { silentLoading = null })
const loadLifePrompts = () => web.hasLifePrompts() ? null : lifePromptsLoading ??= reading(A.life_prompts).then(t => web.loadLifePrompts(t)).finally(() => { lifePromptsLoading = null })
const loadInterviews = () => web.hasInterviews() ? null : interviewsLoading ??= reading(A.interviews).then(t => web.loadInterviews(t)).finally(() => { interviewsLoading = null })
const loadWeek = () => web.hasWeek() ? null : weekLoading ??= reading(A.week).then(t => web.loadWeek(t)).finally(() => { weekLoading = null })
const loadRoles = () => web.hasRolePlays() ? null : rolesLoading ??= reading(A.role_plays).then(t => web.loadRolePlays(t)).finally(() => { rolesLoading = null })
const loadRounds = () => web.hasRounds() ? null : roundsLoading ??= reading(A.rounds).then(t => web.loadRounds(t)).finally(() => { roundsLoading = null })
const loadShows = () => web.hasShows() ? null : showsLoading ??= reading(A.shows).then(t => web.loadShows(t)).finally(() => { showsLoading = null })
const loadReal = () => web.more.hasReal() ? null : realLoading ??= reading(A.real).then(t => web.more.loadReal(t)).finally(() => { realLoading = null })
const loadMakes = () => web.more.hasMakes() ? null : makesLoading ??= reading(A.make).then(t => web.more.loadMakes(t)).finally(() => { makesLoading = null })
const tales = () => web.hasTales() ? null : taking ??= reading(A.tales).then(t => web.tales(t)).finally(() => { taking = null })
/** And the picture books. */
const shelf = () => web.hasBooks() ? null : shelving ??= reading(A.books).then(t => web.shelf(t)).finally(() => { shelving = null })
/** And the everyday situation strips and phonemic acuity packs. */
const loadStrips = () => web.hasStrips() ? null : stripping ??= reading(A.strips).then(t => web.loadStrips(t)).finally(() => { stripping = null })
const loadPhonemes = () => web.hasPhonemes() ? null : earTraining ??= reading(A.phonemes).then(t => web.loadPhonemes(t)).finally(() => { earTraining = null })
const loadPointing = () => web.hasPointing() ? null : pointLoading ??= reading(A.pointing).then(t => web.loadPointing(...t.split('\f'))).finally(() => { pointLoading = null })
const loadRoutines = () => web.hasRoutines() ? null : routinesLoading ??= reading(A.commands).then(t => web.loadRoutines(t)).finally(() => { routinesLoading = null })
const loadBoards = () => web.hasBoards() ? null : boardsLoading ??= reading(A.places).then(t => web.loadBoards(...t.split('\f'))).finally(() => { boardsLoading = null })
const loadSi = () => web.hasSi() ? null : siLoading ??= reading(A.si).then(t => web.loadSi(t)).finally(() => { siLoading = null })
const picture = (pic, kind) => (PICS[pic] || pic.endsWith('.jpg')) && h('img', { src: PICS[pic] || (kind === 'strip' ? STRIPS : BOOKS) + pic, alt: '', loading: 'lazy', onerror: e => e.target.remove() })
const tile = c => h('li', {}, h('a', { class: 'card tile' + (/^cover-|jpg$/.test(c.pic) ? ' cover' : ''), href: `/${c.kind}/${c.id}` }, picture(c.pic, c.kind), h('b', {}, c.title), c.ur && h('span', { lang: 'ur', dir: 'rtl' }, c.ur), h('span', { class: 'quiet' }, [c.sub, c.more].filter(Boolean).join(' · ')), c.done && h('span', { class: 'fit' }, tr('Finished'))))
const tiles = l => h('ul', { class: 'tiles' }, l.map(tile))
async function stories() {
  const part = () => h('div', { class: 'part' }, quiet('One moment…')), shortBox = part(), bridgeBox = part(), box = part(), old = part(), missing = () => h('p', {}, tr('Check the connection and try again.'))
  const draw = () => { shortBox.replaceChildren(web.hasStories() ? tiles(web.stories()) : missing()); bridgeBox.replaceChildren(web.hasBridge() ? tiles(web.bridge()) : missing()); box.replaceChildren(web.hasTales() ? tiles(web.longer()) : missing()); old.replaceChildren(web.hasTales() ? tiles(web.fables()) : missing()) }
  page({ title: tr('Stories') }, h('h2', {}, tr('Short stories')), shortBox, h('h2', {}, tr('Familiar stories (Phase 3A)')), quiet('Well-known tales retold in everyday Hindi and Urdu, so you already know the plot before listening.'), bridgeBox, h('h2', {}, tr('Longer stories, the easiest first')), quiet('Written for children, and good reading for learners. They come from Pratham Books.'), box, h('h2', {}, tr('Old tales, the easiest first')), quiet('From the Panchatantra and later tellings of it, known from India to Persia and beyond. We tell them in our own words.'), old)
  await Promise.allSettled([loadStories(), loadBridge(), tales()]); draw()
}
/** A page of tiles that are fetched first. */
async function shelved(title, about, load, cards) {
  const mine = here(), box = h('div', { class: 'part' }, quiet('One moment…'))
  page({ title }, quiet(about), box)
  try { await load() } catch { return mine === here() && box.replaceChildren(h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => shelved(title, about, load, cards), 'main')) }
  if (mine === here()) box.replaceChildren(tiles(cards()))
}
const books = () => shelved(tr('Picture books'), k('Read by a person. You can follow them before you know much, because the pictures tell you what the words mean.'), shelf, () => web.books())
const strips = () => shelved(tr('Everyday scenes'), k('Four-panel stories you listen to, put in order, and then read.'), loadStrips, () => web.strips())
async function talks() {
  const mine = here(), box = h('div', { class: 'part' }, quiet('One moment…'))
  page({ title: tr('Conversations') }, quiet('Someone speaks to you. Think of a reply, say it aloud, and see how it compares.'), me(() => {}), box)
  try { await loadTalks() } catch { return mine === here() && box.replaceChildren(h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => talks(), 'main')) }
  if (mine !== here()) return
  box.replaceChildren(tiles(web.talks()))
}
/** How the learner speaks of themselves. Hindi and Urdu verbs show whether a man or a woman is speaking. */
function me(again) {
  const box = h('div', { class: 'row', role: 'group', 'aria-label': tr('How you speak of yourself') })
  const draw = () => box.replaceChildren(h('span', { class: 'quiet' }, tr('You say')), ...[[false, k('karta hoon')], [true, k('karti hoon')]].map(([w, t]) => chip(tr(t), web.settings().woman === w, () => { web.woman(w); draw(); again() }, app() === 'en' ? 'hi-Latn' : null)))
  draw(); return box
}
/** The button that reads [lines] aloud, one that reads slower, and which sentence it is at. */
function teller(id, lines, { label = k('Play'), onEnd } = {}) {
  const text = h('span', {}), pic = h('span', { class: 'row' }), note = h('p', { class: 'quiet', role: 'status' }), mine = () => voice.now.id === id && voice.now.whole, go = slow => voice.say(id, lines, { slow, whole: true, onEnd }), far = h('div', { role: 'status' }, sends())
  const main = h('button', { type: 'button', class: 'tonal', onclick: () => mine() && ['playing', 'loading'].includes(voice.now.state) ? voice.stop() : go(false) }, pic, text); let was
  voice.watch(p => {
    const state = mine() ? p.state : 'still', is = state + p.line; if (is === was) return; was = is
    pic.replaceChildren(icon(state === 'playing' ? 'stop' : 'play')); text.textContent = state === 'playing' ? tr('Stop') : state === 'loading' ? tr('One moment…') : tr(label)
    note.textContent = state === 'failed' ? tr("The voice didn't play. You can read it instead.") : state === 'playing' && lines.length > 1 ? tr('Sentence %d of %d', p.line + 1, lines.length) : ''; note.classList.toggle('hide', !note.textContent); if (state === 'failed' && !far.firstChild) { const n = sends(); if (n) far.append(n) }
  }, coming.signal)
  return h('div', { class: 'play' }, h('div', { class: 'row' }, main, button(tr('Slower'), () => go(true))), note, far)
}
const ONLINE = k("This browser's voice works online: what it reads goes to the browser's maker. It never gets anything you say or do here.")
const mute = () => !voice.can() && quiet("This browser has no Hindi or Urdu voice, so there's only the text. Phones usually have one.")
const sends = () => voice.online() && quiet(ONLINE)
// When the device's own voice gives up and only one that works online is left, that is said before it is used. Where all of a text is read, it stands under the button, and a reading lesson has its own place for it.
voice.watch(p => {
  const far = p.state === 'failed' && !p.whole && p.id !== 'lesson' && sends(); if (!far) return
  // A dialog covers the passing note, so with a word's page open it is said at the foot of that.
  const notes = document.querySelector('dialog[open] .notes'); if (!notes) said(far.textContent); else if (!notes.firstChild) notes.append(far)
}, new AbortController().signal)
/** Marks the words of [t] as the voice says them. */
const along = (id, t) => voice.watch(p => { const on = p.id === id && p.state === 'playing'; t.said(new Map(on ? [[p.line, p.at]] : []), on ? p.line : -1, p.whole) }, view.signal)
const share = (title, url) => h('button', { type: 'button', class: 'icon', 'aria-label': tr('Share'), onclick: async () => { url = new URL(url, location).href; try { if (navigator.share) await navigator.share({ title, url }); else { await navigator.clipboard.writeText(url); said(tr('Link copied.')) } } catch { } } }, icon('share'))
/** Counts the time spent, and turns to the next page of something. */
function timed() { let since = Date.now(); const time = () => { web.time(Math.min(400, Math.round((Date.now() - since) / 1000))); since = Date.now() }; return [time, f => { hush(); time(); f(); scrollTo(0, 0); focus() }] }
const vocabulary = v => v.length > 0 && [h('h2', {}, tr('Words to keep')), v.map(v => h('div', { class: 'panel' }, scripts(v.line), web.settings().only && v.simple && [scripts(v.simple), speak(v.simple)]))]

/** A cover is square, and the drawing of an old tale is shown whole. */
const look = credit => credit?.old ? ' whole' : credit ? ' cover' : ''
async function story(id) {
  const mine = here(); let c = web.story(id)
  if (!c && !web.hasStories()) { try { await loadStories() } catch { return mine === here() && page({ title: tr('Stories'), back: '/stories' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => story(id), 'main')) } c = web.story(id) }
  if (!c && !web.hasBridge()) { try { await loadBridge() } catch { return mine === here() && page({ title: tr('Stories'), back: '/stories' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => story(id), 'main')) } c = web.story(id) }
  if (!c && !web.hasTales()) { try { await tales() } catch { return mine === here() && page({ title: tr('Stories'), back: '/stories' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => story(id), 'main')) } c = web.story(id) }
  await voice.ready(); if (mine !== here()) return
  if (!c) return lost()
  const { title } = c.card, answers = [], tools = share(title, mine), back = '/stories', whole = c.lines.map(l => l.line), [time, to] = timed(), top = { title, back, tools }
  const beats = web.settings().scenePics ? web.sceneArt('story', id) : []
  /** The story's picture, or its scenes, which change as the voice goes on. */
  function staged(cls = '') {
    if (!beats.length) return h('div', { class: 'front' + look(c.credit) + cls }, picture(c.card.pic))
    let idx = 0
    const img = sceneImg(beats[0].file), many = beats.length > 1, cap = many && quiet('Scene %d of %d', 1, beats.length), dots = many && h('div', { class: 'row' })
    const setBeat = n => {
      idx = n; img.src = SCENES + beats[idx].file; if (!many) return
      cap.textContent = tr('Scene %d of %d', idx + 1, beats.length)
      dots.replaceChildren(...beats.map((_, i) => chip(String(i + 1), i === idx, () => setBeat(i))))
    }
    setBeat(0)
    voice.watch(p => {
      if (p.id !== id || p.state !== 'playing') return
      const hit = Math.max(0, beats.filter(b => b.from <= p.line).length - 1); if (hit !== idx) setBeat(hit)
    }, coming.signal)
    return h('div', { class: 'front scene-stage' + cls }, img, dots, cap)
  }
  function listen() {
    page({ ...top, progress: 5, bottom: button(tr('Now read it'), () => to(read), 'main') }, staged(), c.card.ur && h('p', { class: 'name', lang: 'ur', dir: 'rtl' }, c.card.ur), quiet(c.card.sub),
      !web.settings().only && c.preview && h('details', { class: 'panel' }, h('summary', {}, tr('Before you listen')), h('p', {}, c.preview)),
      h('p', {}, tr("Listen first, without the text. Catch the gist; don't stop for every word.")), teller(id, whole, { label: k('Play the story') }), credit(c.credit))
  }
  function read() {
    const can = voice.can(), t = lined(c.lines, { english: false, words: n => web.spots(whole[n], voice.script()), hear: can ? i => voice.say(id, [whole[i]], { first: i }) : null, scenes: beats })
    page({ ...top, progress: 35, bottom: button(tr('Check my understanding'), () => to(() => question(0)), 'main') }, staged(!can && c.credit ? '' : ' beside'), mute(), t.chips, can && teller(id, whole, { label: k('Read along') }),
      can ? quiet('Tap a line to hear it again. Then tap one of its words, or press and hold any word, to hear other people say it.') : quiet('Tap a line, and then one of its words, to see what it means and hear people say it.'), t.lines, vocabulary(c.vocab), credit(c.credit))
    along(id, t)
  }
  const question = i => asked(c.questions, i, answers, { ...top, beside: () => staged(' beside'), progress: 55, onward: to, last: k('Finish'), wrong: k('Not quite. The right one has a tick.'), end })
  function end() {
    web.finished('story', id); const inBridge = web.bridge().some(x => x.id === id); const all = c.credit?.old ? web.fables() : c.credit ? web.longer() : inBridge ? web.bridge() : web.stories(), at = all.findIndex(x => x.id === id), more = [...all.slice(at + 1), ...all.slice(0, at)].filter(x => !x.done).slice(0, 2)
    page({ ...top, progress: 100, bottom: link(tr('All the stories'), '/stories', 'main') }, h('h2', {}, tr('%d of %d right', c.questions.filter((q, i) => answers[i] === q.right).length, c.questions.length)), button(tr('Read it again'), () => to(read), 'edge'), more.length > 0 && [h('h2', {}, tr('Another one?')), tiles(more)])
  }
  leave = time; if (voice.can()) listen(); else read()
}
/** A picture book: its pictures and its voice, then "Which picture?" by ear, and only then its words. */
async function book(id) {
  const mine = here(); try { await shelf() } catch { return mine === here() && page({ title: tr('Picture books'), back: '/books' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => book(id), 'main')) } if (mine !== here()) return
  const b = web.picture(id, Math.floor(Math.random() * 2 ** 31)); if (!b) return lost()
  const { title } = b.card, top = { title, back: '/books', tools: share(title, here()) }, all = b.pages.length + b.rounds.length, picked = [], [time, to] = timed(); let words = false
  const hear = (i, at) => sound.play(b.clip, at ?? b.pages[i].start, b.pages[i].end), again = i => bar(b.clip, b.pages[i].start, b.pages[i].end, { label: k('Hear it again') })
  const look = (i, alt = '') => h('img', { src: BOOKS + b.pages[i].pic, alt, class: 'leaf' }), said = i => h('div', { class: 'panel' }, scripts(b.pages[i].line))
  function leaf(i) {
    const box = h('div', { class: 'part' }), draw = () => box.replaceChildren(...[words && said(i), button(words ? tr('Hide the words') : tr('Show the words'), () => { words = !words; draw() }, 'plain')].filter(Boolean)); draw()
    page({ ...top, progress: 100 * i / all, bottom: [i > 0 && button(tr('Back'), () => to(() => leaf(i - 1)), 'edge'), button(i < b.pages.length - 1 ? tr('Next page') : tr('Now find the pictures'), () => to(() => i < b.pages.length - 1 ? leaf(i + 1) : which(0)), 'main')] },
      i === 0 && h('p', {}, tr("Look at the picture and listen. You needn't know the words yet.")), look(i, tr('Picture')), again(i), box); hear(i)
  }
  function which(n) {
    const r = b.rounds[n], next = button(n < b.rounds.length - 1 ? tr('Next') : tr('Now see the words'), () => to(() => n < b.rounds.length - 1 ? which(n + 1) : whole()), 'main'), after = h('div', { role: 'status' }); next.disabled = true
    const choices = r.among.map((i, x) => h('button', { type: 'button', class: 'which', 'aria-label': tr('Picture %d', x + 1), onclick: e => {
      if (picked[n] != null) return; picked[n] = x; next.disabled = false; const ok = x === r.right
      for (const [y, c] of choices.entries()) { c.setAttribute('aria-disabled', 'true'); if (y === r.right || c === e.currentTarget) { c.classList.add(y === r.right ? 'right' : 'wrong'); c.append(h('i', { 'aria-hidden': 'true' }, y === r.right ? '✓' : '✗')) } }
      after.replaceChildren(h('p', {}, ok ? tr("Yes, that's it.") : tr('Not quite. The right one has a tick.')), said(r.page)); if (!ok) hear(r.page)
    } }, look(i)))
    page({ ...top, progress: 100 * (b.pages.length + n) / all, bottom: next }, h('h2', {}, tr('Which picture is this about?')), again(r.page), h('div', { class: 'whiches' }, choices), after); hear(r.page)
  }
  function whole() {
    const right = b.rounds.filter((r, n) => picked[n] === r.right).map(r => r.page), wrong = b.rounds.map(r => r.page).filter(i => !right.includes(i))
    const t = lined(b.pages, { english: !web.settings().only, words: i => web.words(b.clip, i), hear })
    page({ ...top, progress: 100, bottom: button(tr('Finish'), () => { web.pictured(id, right, wrong); go('/books') }, 'main') }, h('h2', {}, tr('You found %d of %d by ear', right.length, b.rounds.length)), quiet('Here is the whole book. Tap a line to hear it, and hold a word for its meaning.'),
      bar(b.clip, 0, b.seconds, { label: k('Hear the whole book'), whole: true }), t.chips, t.lines, watchCard(), bookCredit(b.credit))
    sound.watch(p => { const i = p.id === b.clip && p.state === 'playing' ? b.pages.findIndex(l => p.at >= l.start && p.at < l.end) : -1; t.said(new Map(i < 0 ? [] : [[i, p.at]]), i, p.whole) }, view.signal)
  }
  leave = time; leaf(0)
}
function bookCredit(c) {
  if (web.settings().only) return quiet('Credits and licences appear here in English when No English is off.')
  return h('p', { class: 'quiet', lang: 'en', dir: 'ltr' }, `Written by ${c.writer}. Pictures by ${c.artist}. From `, out('the African Storybook', c.url), ' and ', out('Storybooks Pakistan', 'https://global-asp.github.io/storybooks-pakistan'), ', under ', out(c.licence, `https://creativecommons.org/licenses/by/${c.licence.split(' ').pop()}/`),
    '. Urdu by Samrina Sana, read aloud by Sadia Shad. Changed for this app: Devanagari and roman added, the text and the English fitted to what is read, the recording joined into one and compressed, and the pictures made smaller.')
}
// ---- Everyday situations 4-panel picture strips (#198).
async function strip(id) {
  const mine = here(); try { await loadStrips() } catch { return mine === here() && page({ title: tr('Everyday scenes'), back: '/strips' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => strip(id), 'main')) } if (mine !== here()) return
  const s = web.strip(id, Math.floor(Math.random() * 2 ** 31)); if (!s) return lost()
  const { title } = s.card, top = { title, back: '/strips', tools: share(title, here()) }, count = s.panels.length, all = count * 2, picked = [], [time, to] = timed(); let words = false, kept = false
  // With listening only, there is nothing to say.
  const spoken = web.settings().listenOnly ? [] : s.panels.map((p, i) => ({ ...p, i })).filter(p => p.says.length)
  const speakLine = line => voice.say('strip', [line], { whole: true })
  const look = (i, alt = '') => h('img', { src: STRIPS + s.panels[i].pic, alt, class: 'leaf' }), said = line => h('div', { class: 'panel' }, scripts(line))
  function listen(i) {
    const p = s.panels[i], box = h('div', { class: 'part' }), draw = () => box.replaceChildren(...[words && said(p.line), button(words ? tr('Hide the words') : tr('Show the words'), () => { words = !words; draw() }, 'plain')].filter(Boolean)); draw()
    page({ ...top, progress: 100 * i / all, bottom: [i > 0 && button(tr('Back'), () => to(() => listen(i - 1)), 'edge'), button(i < count - 1 ? tr('Next') : tr('Now find the pictures'), () => to(() => i < count - 1 ? listen(i + 1) : quiz(0)), 'main')] },
      i === 0 && h('p', {}, tr("Look at the picture and listen. You needn't know the words yet.")), look(i, tr('Picture %d', i + 1)), button(tr('Hear it again'), () => speakLine(p.line), 'tonal'), box,
      i === 0 && s.done && spoken.length > 0 && h('div', { class: 'panel' }, quiet("You've done this one. Go straight to:"), button(tr('What would they say?'), () => to(() => say(0)), 'edge'), button(tr('Tell it as a story'), () => to(tell), 'edge')))
    speakLine(p.line)
  }
  function quiz(n) {
    const target = s.order[n], p = s.panels[target], next = button(n < count - 1 ? tr('Next') : tr('Now see the words'), () => to(() => n < count - 1 ? quiz(n + 1) : whole()), 'main'), after = h('div', { role: 'status' }); next.disabled = true
    const choices = s.panels.map((ch, x) => h('button', { type: 'button', class: 'which', 'aria-label': tr('Picture %d', x + 1), onclick: e => {
      if (picked[n] != null) return; picked[n] = x; next.disabled = false; const ok = x === target
      for (const [y, c] of choices.entries()) { c.setAttribute('aria-disabled', 'true'); if (y === target || c === e.currentTarget) { c.classList.add(y === target ? 'right' : 'wrong'); c.append(h('i', { 'aria-hidden': 'true' }, y === target ? '✓' : '✗')) } }
      after.replaceChildren(h('p', {}, ok ? tr("Yes, that's it.") : tr('Not quite. The right one has a tick.')), said(p.cue)); if (!ok) speakLine(p.cue)
    } }, look(x)))
    page({ ...top, progress: 100 * (count + n) / all, bottom: next }, h('h2', {}, tr('Which picture is this about?')), button(tr('Hear it again'), () => speakLine(p.cue), 'tonal'), h('div', { class: 'whiches' }, choices), after)
    speakLine(p.cue)
  }
  function whole() {
    const right = s.order.filter((target, n) => picked[n] === target), wrong = s.order.filter(i => !right.includes(i))
    const keep = () => { if (!kept) { kept = true; web.stripped(id, right, wrong) } }, done = cls => button(tr('Finish'), () => { keep(); go('/strips') }, cls)
    page({ ...top, progress: 100 * all / (all + spoken.length), bottom: spoken.length ? [done('edge'), button(tr('What would they say?'), () => { keep(); to(() => say(0)) }, 'main')] : done('main') },
      h('h2', {}, tr('You found %d of %d by ear', right.length, count)),
      h('div', { class: 'scenes' }, s.panels.map((p, i) => h('div', { class: 'panel' }, look(i, tr('Picture %d', i + 1)), scripts(p.line), button(tr('Hear it again'), () => speakLine(p.line), 'plain')))))
  }
  /** What each person says, a picture at a time: the learner first, then one way to say it. */
  function say(n) {
    const p = spoken[n], after = h('div', { class: 'part', role: 'status' })
    const next = button(n < spoken.length - 1 ? tr('Next') : tr('Tell it as a story'), () => to(() => n < spoken.length - 1 ? say(n + 1) : tell()), 'main')
    const show = button(tr('Show me one way to say it'), () => {
      show.replaceWith(next); after.replaceChildren(h('h3', {}, tr('One way to say it')), ...p.says.map(said), button(tr('Hear it again'), () => voice.say('strip', p.says, { whole: true }), 'tonal')); voice.say('strip', p.says, { whole: true })
    }, 'main')
    page({ ...top, progress: 100 * (all + n) / (all + spoken.length), bottom: show }, h('h2', {}, tr('What would they say?')), look(p.i, tr('Picture %d', p.i + 1)), quiet('Look at the picture and say it aloud. Then compare.'), after)
  }
  /** All four pictures, for the learner to tell, and then to hear told. */
  function tell() {
    const after = h('div', { class: 'part', role: 'status' }), lines = s.panels.map(p => p.line)
    const show = button(tr('Hear it told'), () => {
      show.replaceWith(button(tr('Finish'), () => go('/strips'), 'main')); after.replaceChildren(...lines.map(said), button(tr('Hear it again'), () => voice.say('strip', lines, { whole: true }), 'tonal')); voice.say('strip', lines, { whole: true })
    }, 'main')
    page({ ...top, progress: 100, bottom: show }, h('h2', {}, tr('Tell it as a story')), quiet('Look at the four pictures and tell what happened, in your own words.'),
      h('div', { class: 'whiches' }, s.panels.map((_, i) => h('div', { class: 'which' }, look(i, tr('Picture %d', i + 1))))), after)
  }
  leave = time; listen(0)
}

// ---- Small talk to open a meeting, and the notes from it. They stay in this browser, and in no backup.
/** A place to draw. Gives the canvas and what to call to undo, clear, and read it as text. */
function drawingBoard(mod) {
  const canvas = h('canvas', { class: 'sketch-canvas', width: '640', height: '480' }); let strokes = [], draft = null
  const paint = () => mod.renderSketchCanvas(canvas, { mode: 'live', strokes }, -1, { draftStroke: draft })
  const at = e => { const r = canvas.getBoundingClientRect(), part = (v, n) => Math.max(0, Math.min(1, v / Math.max(1, n))); return [part(e.clientX - r.left, r.width), part(e.clientY - r.top, r.height)] }
  const end = () => { if (draft) strokes = [...strokes, draft]; draft = null; paint() }
  canvas.addEventListener('pointerdown', e => { canvas.setPointerCapture?.(e.pointerId); draft = { color: 0, frame: 0, atMs: 0, points: [at(e)] }; paint() })
  canvas.addEventListener('pointermove', e => { if (draft) { draft.points.push(at(e)); paint() } })
  canvas.addEventListener('pointerup', end); canvas.addEventListener('pointercancel', end); paint()
  return { canvas, undo() { strokes = strokes.slice(0, -1); paint() }, clear() { strokes = []; paint() }, text: () => strokes.length ? JSON.stringify({ mode: 'live', strokes }) : '' }
}
/** What was noted: the words, and the drawing once its code is there. */
function noted(l) {
  const box = h('div', { class: 'play' }, l.note && h('p', { dir: 'auto' }, l.note))
  if (l.sketch) import(A.sketches).then(m => { const c = h('canvas', { class: 'sketch-canvas', width: '640', height: '480' }); m.renderSketchCanvas(c, JSON.parse(l.sketch), -1); box.append(c) }).catch(() => {})
  return box
}
/** Opens a meeting: a new question for both, whose answer is noted, then an older one if one is due. */
function smallTalk(top, byEar, listenOnly, speakLine, done) {
  const { ask: first, older } = web.smallTalk(listenOnly)
  function show(q, again) {
    let reveal = false, board = null
    const [time] = timed()
    const hidden = () => byEar && !reveal && voice.can()
    const note = h('textarea', { rows: '2', maxlength: '200', dir: 'auto', 'aria-label': tr('What did you learn about them?'), placeholder: tr('A few words') })
    const keep = () => { const text = note.value.trim(), sketch = board?.text() || ''; if (!again && (text || sketch)) { web.smallUsed(q.id); web.smallKeep(q.id, text, sketch) } }
    // What was noted stays, though they left without going on.
    leave = () => { keep(); time() }
    const next = () => { keep(); time(); if (again) web.smallRecalled(q.id); else web.smallUsed(q.id); leave = null; if (!again && older) show(older, true); else done() }
    const other = () => { time(); web.smallUsed(q.id); leave = null; show(web.smallTalk(listenOnly).ask, false) }
    const helper = h('div', { class: 'play' }), learner = h('div', { class: 'play' }), mine = h('div', { class: 'play' })
    const cues = () => {
      helper.replaceChildren(...[!hidden() && scripts(q.helper), h('div', { class: 'row' }, button(tr('Hear it again'), () => speakLine(q.helper), 'tonal', 'play'),
        byEar && voice.can() && button(reveal ? tr('Hide the words') : tr('Show the words'), () => { reveal = !reveal; cues() }, 'plain'))].filter(Boolean))
      learner.replaceChildren(...(hidden() ? [] : [h('section', { class: 'panel' }, h('h3', {}, tr('For you')), scripts(q.learner))]))
    }
    cues()
    if (again) mine.append(button(tr('Show my note'), () => { const l = web.smallAll().find(x => x.id === q.id); mine.replaceChildren(l ? noted(l) : '') }, 'edge'))
    const draw = async () => { const mod = await import(A.sketches).catch(() => null); if (mod && !board && note.isConnected) { board = drawingBoard(mod); put() } }
    // The drawing is a part of the page itself, so that a wide screen has it beside the rest.
    const put = () => page({ ...top, bottom: again ? button(tr('Next'), next, 'main') : [button(tr('Another question'), other, 'edge'), button(tr('Next'), next, 'main')] },
      h('section', { class: 'panel soft' }, h('h3', {}, tr('For the helper')), helper), learner,
      again ? mine : h('section', { class: 'panel' }, h('h3', {}, tr('What did you learn about them?')), note, !board && button(tr('Draw it'), draw, 'edge'), quiet("You'll be asked about it another day. It stays on this device only, and out of every backup.")),
      board && board.canvas, board && h('div', { class: 'row' }, button(tr('Undo'), board.undo, 'edge'), button(tr('Clear'), board.clear, 'edge')))
    put()
    if (byEar) speakLine(q.helper)
  }
  show(first, false)
}
function smallNotes() {
  const all = web.smallAll()
  page({ title: tr("What you've learned about people"), back: '/together' }, quiet('These notes stay on this device only, and out of every backup.'),
    !all.length && quiet('No notes yet. Each meeting with a helper opens with a question.'),
    all.map(l => { let sure = false
      return h('section', { class: 'panel' }, l.line && scripts(l.line), noted(l), h('button', { type: 'button', class: 'plain', onclick: e => { if (sure) { web.smallForget(l.id); smallNotes() } else { sure = true; e.currentTarget.textContent = tr('Tap again to remove it') } } }, tr('Remove'))) }))
}

// ---- Meeting people: a few ideas that suit where the learner lives, and whom they've met, kept in this browser alone.
let ideas = null, ideasAt = 0
function meeting(asking = false) {
  const livings = web.livings(), living = livings.find(l => l.on), met = web.met(), wanted = met.find(m => m.next)
  // Put in order once for each place, so that one just tried stays where it is and none is passed over.
  if (living && ideas?.for !== living.id) { ideas = { for: living.id, all: web.meetingIdeas() }; ideasAt = 0 }
  const idea = i => h('section', { class: 'panel' }, web.settings().only ? scripts(i.todo) : h('p', {}, h('b', {}, i.todo.en)), quiet('You could say'), scripts(i.say),
    h('div', { class: 'row' }, voice.can() && button(tr('Listen'), () => voice.say('meeting', [i.say], { whole: true }), 'tonal', 'play'),
      i.tried ? link(tr('I met someone this way'), '/met/0', 'edge') : button(tr('I tried this'), () => { web.meetingTried(i.id); i.tried = true; meeting() }, 'edge')), i.tried && quiet("You've tried this"))
  page({ title: tr('Meet new people'), back: '/practise/speaking' },
    living && !asking ? [
      wanted && h('section', { class: 'panel soft' }, h('h3', {}, tr('You wanted to ask next')), h('p', { class: 'quiet', dir: 'auto' }, wanted.who), h('p', { dir: 'auto' }, wanted.next)),
      web.meetingFew(ideas.all, ideasAt).map(idea),
      button(tr('Other ideas'), () => { voice.stop(); ideasAt++; meeting() }, 'edge'), button(tr('I live somewhere else'), () => { voice.stop(); meeting(true) }, 'plain'),
      quiet("Meet somewhere public at first, and tell a friend where you'll be.")]
      : [h('h2', {}, tr('Where do you live?')), h('div', { class: 'part' }, livings.map(l => button(tr(l.label), () => { web.live(l.id); meeting() }, 'edge'))), quiet('It only decides which ideas you see.')],
    h('h2', {}, tr("People you've met")),
    met.map(m => h('section', { class: 'panel' }, h('p', { class: 'quiet' }, m.ago > 0 ? tr('%d days ago', m.ago) : tr('Today')), h('h3', { dir: 'auto' }, m.who), m.note && h('p', { dir: 'auto' }, m.note),
      m.next && [quiet('To ask next'), h('p', { dir: 'auto' }, m.next)], link(tr('Change it'), '/met/' + m.id, 'edge'))),
    link(tr('Add someone'), '/met/0', 'edge'), quiet('These notes stay on this device only, and out of every backup.'),
    card('/week', k('Your week in the language'), k('Home, work, friends: small changes you choose')), card('/asking', k('Ask someone about their life'), k('Questions for a call to a friend or a relative')))
}
/** Today's suggestion to find somebody to talk to: one idea about once a week, from the third level on. An idea just tried stays until the page is left. */
function meetingCard() {
  if (!web.meetingDue()) return null
  const livings = web.livings(), box = h('section', { class: 'panel soft' }), title = h('h3', {}, tr('Find people to talk to'))
  const no = id => button(tr('Not now'), () => { voice.stop(); web.meetingLater(id); box.remove() }, 'plain')
  if (!livings.some(l => l.on)) box.append(title, quiet("From here on, people teach you most. Say where you live, and there's an idea for you each week."), h('h4', {}, tr('Where do you live?')),
    h('div', { class: 'part' }, livings.map(l => button(tr(l.label), () => { web.live(l.id); box.replaceWith(meetingCard()) }, 'edge'))), quiet('It only decides which ideas you see.'), no(''))
  else { const i = web.meetingIdeas()[0], row = h('div', { class: 'row' }, button(tr('I tried this'), () => { web.meetingTried(i.id); row.replaceChildren(quiet("You've tried this"), link(tr('I met someone this way'), '/met/0', 'tonal')) }, 'tonal'), no(i.id))
    box.append(title, web.settings().only ? scripts(i.todo) : h('p', {}, h('b', {}, i.todo.en)), quiet('You could say'), scripts(i.say), ...voice.can() ? [h('div', { class: 'row' }, button(tr('Listen'), () => voice.say('meeting', [i.say], { whole: true }), 'edge', 'play'))] : [], row, link(tr('Other ideas'), '/meeting', 'plain')) }
  return box
}
/** Who somebody is, and what to ask them next time. [id] is somebody noted before, or 0. */
function metOne(id) {
  const old = web.met().find(m => m.id === id); if (id && !old) return lost()
  const field = (label, hint, rows, most, value) => { const box = h(rows > 1 ? 'textarea' : 'input', { rows: rows > 1 ? rows : null, maxlength: most, dir: 'auto', placeholder: tr(hint) }); box.value = value || ''; return [box, h('label', { class: 'part' }, h('b', {}, tr(label)), box)] }
  const [who, a] = field(k('Who did you meet?'), k("A name, or how you'll remember them"), 1, 80, old?.who), [note, b] = field(k('What did you learn about them?'), k('A few words'), 2, 500, old?.note),
    [next, c] = field(k('What will you ask next time?'), k("Something they mentioned and you'd like to hear more of"), 2, 500, old?.next)
  const save = button(tr('Save it'), () => { if (who.value.trim()) { web.metKeep(id, who.value, note.value, next.value); go('/meeting') } }, 'main')
  const ready = () => { save.disabled = !who.value.trim() }
  who.addEventListener('input', ready); ready()
  let sure = false
  page({ title: tr('Someone you met'), back: '/meeting', bottom: save }, a, b, c, quiet('These notes stay on this device only, and out of every backup.'),
    old && h('button', { type: 'button', class: 'plain', onclick: e => { if (sure) { web.metForget(id); go('/meeting') } else { sure = true; e.currentTarget.textContent = tr('Tap again to remove it') } } }, tr('Remove')))
}

// ---- Nurturer Together mode with By ear (no reading) TTS (#199).
async function together() {
  // The pictures found by ear say which words can be asked for. Without a connection the session goes on without them.
  const mine = here(); await Promise.all([voice.ready(), Promise.resolve(loadPointing()).catch(() => {})]); if (mine !== here()) return
  let byEar = false, none = false, busy = false, listenOnly = web.settings().listenOnly
  const top = { title: tr('Practise with someone'), back: '/' }
  const speakLine = line => voice.say('together', [line], { whole: true })
  const drawPic = (pic, alt = '') => pic && PICS[pic] && h('img', { src: PICS[pic], alt, class: 'leaf wide' })
  /** One of the helper's answers to a try, in their letters first. */
  const rung = (r, i, on) => { const lead = web.settings().hindiFirst ? 'hi' : 'ur'
    return h('button', { type: 'button', class: i ? 'tonal' : 'edge', onclick: on }, h('span', { lang: LANG[lead], dir: lead === 'ur' ? 'rtl' : 'ltr' }, r[lead]), !web.settings().only && h('small', { lang: 'en', dir: 'ltr' }, r.en)) }
  const wholePic = s => s.pages[0]?.startsWith('busy/') && h('img', { src: BUSY + s.pages[0].slice(5), alt: tr('A busy picture'), class: 'leaf full' })
  function setup() {
    const zero = h('input', { type: 'checkbox', checked: none, onchange: e => { none = e.target.checked; if (none) busy = crowd.checked = false } })
    // Talking about a picture asks for a few words to begin with.
    const crowd = h('input', { type: 'checkbox', checked: busy, onchange: e => { busy = e.target.checked; if (busy) none = zero.checked = false } })
    page(top,
      h('p', {}, tr('Share one screen with a helper who speaks the language.')),
      mute() || sends(),
      h('section', { class: 'panel' },
        h('label', { class: 'tick' }, h('input', { type: 'checkbox', checked: byEar, onchange: e => { byEar = e.target.checked } }), h('span', {}, h('b', {}, tr('By ear (no reading)')), h('br'), h('span', { class: 'quiet' }, tr('Speak every helper prompt aloud and hide the text.')))),
        h('label', { class: 'tick' }, zero, h('span', {}, h('b', {}, tr('Starting from zero')))),
        h('label', { class: 'tick' }, crowd, h('span', {}, h('b', {}, tr('Talk about a busy picture')), h('br'), h('span', { class: 'quiet' }, tr('One crowded picture, from “where is…” to “why…”')))),
        h('label', { class: 'tick' }, h('input', { type: 'checkbox', checked: listenOnly, onchange: e => { listenOnly = e.target.checked } }), h('span', {}, h('b', {}, tr('Listening-only start'))))),
      web.smallAll().length > 0 && link(tr("What you've learned about people"), '/smalltalk', 'edge'),
      !web.settings().alone && button(tr('I have nobody to practise with'), () => { web.alone(true); go('/alone') }, 'plain'),
      // Someone who starts from zero has no small talk yet.
      button(tr('Start'), () => none ? run() : smallTalk(top, byEar, listenOnly, speakLine, run), 'main', 'play'))
  }
  function run() {
    const plan = web.together(none, listenOnly, busy)
    const queue = [...plan.steps], knew = [], notYet = [], seen = new Set(), total = queue.length
    const [time, to] = timed()
    let reveal = false
    function advance(known) {
      const s = queue.shift()
      if (!s) return finish()
      if (s.meets) web.meet(s.meets) // Kept however far they get.
      if (s.checked) {
        const same = w => w.ur === s.word.ur, again = s.tries ? notYet.some(same) : seen.has(s.word.ur)
        seen.add(s.word.ur)
        if (!known && !again && !s.tries) queue.push(s.again ? { ...s, helper: s.again } : s) // In other words the second time.
        if (known && !again && !knew.some(same)) knew.push(s.word)
        else if (!known && !again) { notYet.push(s.word); if (knew.some(same)) knew.splice(knew.findIndex(same), 1) }
      }
      reveal = false
      if (queue.length) to(show)
      else finish()
    }
    function show() {
      const s = queue[0], done = total - queue.length, tries = s.tries, helper = tries?.helper() || s.helper, learner = tries?.learner() || s.learner, hideText = byEar && !reveal && voice.can()
      const helperBox = h('section', { class: 'panel soft' },
        h('h3', {}, tr('For the helper')),
        !hideText && scripts(helper),
        h('div', { class: 'row' },
          button(tr('Hear it again'), () => speakLine(helper), 'tonal', 'play'),
          byEar && voice.can() && button(reveal ? tr('Hide the words') : tr('Show the words'), () => { reveal = !reveal; show() }, 'plain')))
      const grid = s.among.length > 0 && h('div', { class: 'whiches' }, s.among.map(id => h('div', { class: 'which' }, drawPic(id))))
      const learnerBox = !hideText && h('section', { class: 'panel' }, h('h3', {}, tr('For you')), scripts(learner))
      // How a try at a word sounded, and after the last one only the way on.
      const bottom = tries && !tries.over() ? h('div', { class: 'rungs', role: 'group', 'aria-label': tr('How did it sound?') }, tries.rungs.map((r, i) => rung(r, i, () => { tries.tap(i); show() })))
        : tries ? button(tr('Next'), () => advance(tries.came()), 'main')
        : s.checked
        ? [button(tr('Not yet'), () => advance(false), 'edge'), button(tr('Knew it'), () => advance(true), 'main')]
        : button(tr('Next'), () => advance(true), 'main')
      page({ ...top, progress: total ? 100 * Math.max(0, done) / total : 0, bottom },
        helperBox,
        grid || (s.pic ? drawPic(s.pic) : wholePic(s)),
        learnerBox)
      if (byEar) speakLine(helper)
    }
    function finish() {
      web.togetherDone(knew, notYet, plan.tale || '')
      time()
      page({ ...top, progress: 100, bottom: [link(tr('Record session recap'), '/recap', 'edge', 'mic'), link(tr('Go to the start'), '/', 'main')] },
        h('h2', {}, tr('Session done')),
        h('p', {}, tr('Knew it: %d', knew.length)),
        notYet.length > 0 && h('p', {}, tr('Not yet: %d', notYet.length)),
        web.hasPictures() && link(tr('Your picture words'), '/pointed', 'edge'))
    }
    leave = time; show()
  }
  setup()
}

// ---- Daily phonemic acuity suite (Phase 1B).
async function phonemesList() {
  const mine = here(); try { await loadPhonemes() } catch { return mine === here() && page({ title: tr('Train your ear'), back: '/' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => phonemesList(), 'main')) } if (mine !== here()) return
  const packs = web.phonemes()
  page({ title: tr('Train your ear'), back: '/' },
    quiet('Listen closely before seeing any spelling. Pick each contrast pack to train your ear.'),
    h('ul', { class: 'list' }, packs.map(p => h('li', {}, h('a', { class: 'card', href: `/phonemes/${p.id}` },
      h('b', {}, p.title), h('span', { class: 'quiet' }, p.cue), p.done && h('span', { class: 'fit' }, tr('Finished')))))))
}
async function phonemeSession(id) {
  const mine = here(); try { await loadPhonemes() } catch { return mine === here() && page({ title: tr('Train your ear'), back: '/phonemes' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => phonemeSession(id), 'main')) } if (mine !== here()) return
  const pack = web.phonemePack(id, Math.floor(Math.random() * 2 ** 31)); if (!pack) return lost()
  const { title, steps } = pack, top = { title, back: '/phonemes' }, [time, to] = timed()
  const picks = [], right = [], wrong = []
  const speakOne = line => voice.say('phoneme', [line], { whole: true })
  const speakBoth = (a, b) => voice.say('phoneme', [a, b], { whole: true })
  function show(at) {
    if (at >= steps.length) {
      web.phonemeDone(id, right, wrong)
      time()
      return page({ ...top, progress: 100, bottom: link(tr('Train your ear'), '/phonemes', 'main') },
        h('h2', {}, tr('Ear training complete')),
        h('p', {}, tr('You heard %d of %d right', right.length, steps.length)),
        quiet(pack.cue))
    }
    const st = steps[at], picked = picks[at]
    const prompt = st.kind === 'SAME_DIFF' ? 'Are these two the same sound or different?' : st.kind === 'SORT' ? 'Which sound did you hear?' : 'Which word did you hear?'
    const next = button(at < steps.length - 1 ? tr('Next') : tr('Finish'), () => to(() => show(at + 1)), 'main')
    next.disabled = picked == null
    const controls = st.kind === 'SAME_DIFF'
      ? h('div', { class: 'row' },
          button(tr('Play both'), () => speakBoth(st.first, st.second), 'tonal', 'play'),
          button(tr('Play first'), () => speakOne(st.first), 'edge'),
          button(tr('Play second'), () => speakOne(st.second), 'edge'))
      : button(tr('Listen'), () => speakOne(st.first), 'tonal', 'play')
    const options = st.kind === 'SAME_DIFF' ? [h('span', {}, tr('Same')), h('span', {}, tr('Different'))]
      : st.kind === 'SORT' ? [scripts(pack.sideA, { en: false }), scripts(pack.sideB, { en: false })]
      : [scripts(st.a, { en: !web.settings().only }), scripts(st.b, { en: !web.settings().only })]
    const choices = options.map((content, idx) => h('button', {
      type: 'button',
      class: 'choice' + (picked == null ? '' : idx === st.answer ? ' right' : idx === picked ? ' wrong' : ''),
      'aria-disabled': picked != null ? 'true' : null,
      onclick: () => {
        if (picks[at] != null) return
        picks[at] = idx
        if (idx === st.answer) right.push(st.first); else wrong.push(st.first)
        show(at)
      },
    }, content))
    const reveal = picked != null && h('div', { class: 'part', role: 'status' },
      h('p', {}, h('b', {}, picked === st.answer ? tr('Correct') : tr('Not quite'))),
      quiet(pack.cue),
      h('div', { class: 'row' },
        button('', () => speakOne(st.a), 'edge'),
        button('', () => speakOne(st.b), 'edge')))
    if (reveal) {
      const [ba, bb] = reveal.querySelectorAll('button')
      ba.replaceChildren(scripts(st.a, { en: !web.settings().only }))
      bb.replaceChildren(scripts(st.b, { en: !web.settings().only }))
    }
    page({ ...top, progress: 100 * at / steps.length, bottom: next },
      h('h2', {}, tr(prompt)),
      quiet(tr('%d of %d', at + 1, steps.length)),
      controls,
      h('div', { class: 'list' }, choices),
      reveal)
    if (picked == null) { if (st.kind === 'SAME_DIFF') speakBoth(st.first, st.second); else speakOne(st.first) }
  }
  leave = time; show(0)
}

// ---- First words, one at a time (Phase 1A). The app's own rules decide what comes next.
const pointAgain = (title, back, go) => page({ title, back }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), go, 'main'))
async function pointList() {
  const mine = here(), title = tr('First words, one at a time'); try { await loadPictures() } catch { return mine === here() && pointAgain(title, '/', pointList) } if (mine !== here()) return
  const met = web.pointed().length
  page({ title, back: '/' },
    quiet("Listen, and tap the picture. There's nothing to read or say."),
    h('ul', { class: 'list' }, web.pointPacks().map(p => h('li', {}, h('a', { class: 'card', href: `/point/${p.id}` },
      h('b', {}, p.title), h('span', { class: 'quiet' }, p.sub), p.done && h('span', { class: 'fit' }, tr('Finished')))))),
    met > 0 && h('a', { class: 'card', href: '/pointed' }, h('b', {}, tr('Your picture words')), h('span', { class: 'quiet' }, tr('Pictures: %d', met))))
}
const pointTile = (pic, n, cls, tap, numbered) => h('button', { type: 'button', class: 'which' + cls, 'aria-label': tr('Picture %d', n), onclick: tap }, h('img', { src: PICS[pic], alt: '', class: 'leaf wide', loading: numbered ? 'lazy' : null }), numbered && h('span', { class: 'number', 'aria-hidden': 'true' }, n), cls && h('i', { 'aria-hidden': 'true' }, '✓'))
/** Pictures that say their names when tapped, with the words only when asked for. */
function pointWords(items) {
  const box = h('div', { class: 'part' }); let shown = false
  const draw = () => box.replaceChildren(
    h('div', { class: 'row' }, button(tr('Play all'), () => voice.say('pointed', items.map(i => i.say), { whole: true }), 'tonal', 'play'), chip(tr('Show the words'), shown, () => { shown = !shown; draw() })),
    h('div', { class: 'whiches' }, items.map((i, n) => h('div', {}, pointTile(i.pic, n + 1, '', () => voice.say('pointed', [i.say], { whole: true })), shown && scripts(i.line, { en: !web.settings().only })))))
  draw(); return box
}
/** What the learner's picture words take: the packs and routines, and the boards for someone who finished one before each picture was kept by itself. */
const loadPictures = () => Promise.all([loadPointing(), loadRoutines(), web.pointedBoards() && loadBoards()])
/** Every picture met so far, numbered in the order it was met. No word is shown until it is asked for. */
async function pointed() {
  const mine = here(), title = tr('Your picture words'); try { await Promise.all([loadPictures(), voice.ready()]) } catch { return mine === here() && pointAgain(title, '/point', pointed) } if (mine !== here()) return
  const items = web.pointed(), mute = !voice.can(), foot = h('div', { class: 'part' }); let shown = false, last = -1, now = -1
  if (!items.length) return page({ title, back: '/point' }, quiet('Every picture you meet will be here, in the order you met it.'), link(tr('First words, one at a time'), '/point', 'main'))
  // Its own name for each way of listening, so that one picture said by itself isn't taken for going through them.
  const play = n => voice.say('pictures', items.slice(n).map(i => i.say), { first: n, whole: true })
  const boxes = items.map((i, n) => h('div', {}, pointTile(i.pic, n + 1, '', () => { last = n; if (mute) return draw(); foots(false); voice.say('pointed', [i.say], { whole: true }) }, true)))
  const words = items.map(() => null)
  function draw() {
    items.forEach((i, n) => { const on = shown || mute && n === last
      if (on && !words[n]) boxes[n].append(words[n] = scripts(i.line, { en: !web.settings().only })); else if (!on && words[n]) { words[n].remove(); words[n] = null } })
  }
  let drawn = null
  // Drawn only when it changes, since the voice tells of every word.
  const foots = going => { const is = going || last; if (is === drawn) return; drawn = is; foot.replaceChildren(...going ? [button(tr('Stop'), () => voice.stop(), 'main', 'stop')]
    : [button(tr('Play all'), () => play(0), 'main', 'play'), last > 0 && button(tr('Go on from picture %d', last + 1), () => play(last), 'plain')].filter(Boolean)) }
  const show = h('div', { class: 'row' }), chips = () => show.replaceChildren(chip(tr('Show the words'), shown, () => { shown = !shown; chips(); draw() })); chips()
  page({ title, back: '/point', bottom: mute ? null : foot }, sends(), quiet(mute ? "Tap a picture to see what it's called." : 'Listen, and point at each picture as you hear it.'), show, h('div', { class: 'whiches' }, boxes))
  voice.watch(p => {
    const going = p.id === 'pictures' && (p.state === 'loading' || p.state === 'playing'), at = going && p.state === 'playing' ? p.line : -1
    if (at !== now) {
      boxes[now]?.firstChild.classList.remove('right'); now = at
      if (now >= 0) { last = now; const b = boxes[now].firstChild, q = b.getBoundingClientRect(); b.classList.add('right'); if (q.top < 100 || q.bottom > innerHeight - 170) b.scrollIntoView({ block: 'center', behavior: matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth' }) }
    }
    foots(going)
  }, view.signal)
}
async function pointSession(id) {
  const mine = here(); try { await loadPointing() } catch { return mine === here() && pointAgain(tr('First words, one at a time'), '/point', () => pointSession(id)) } if (mine !== here()) return
  const run = web.pointSession(id, Math.floor(Math.random() * 2 ** 31)); if (!run) return lost()
  const top = { title: run.title, back: '/point' }, [time, to] = timed()
  let helper = false
  const speak = line => voice.say('point', [line], { whole: true })
  function show(aloud = true) {
    const s = run.step()
    if (!s) {
      run.keep(); time()
      return page({ ...top, progress: 100, bottom: link(tr('First words, one at a time'), '/point', 'main') },
        h('h2', {}, tr('You found %d of %d by ear', run.known(), run.items.length)), quiet('Tap a picture to hear it again.'), pointWords(run.items))
    }
    const mute = !helper && !voice.can(), script = web.settings().hindiFirst ? 'hi' : 'ur'
    page({ ...top, progress: 100 * run.progress() },
      h('div', { class: 'row' }, chip(tr('Solo'), !helper, () => { helper = false; show() }), chip(tr('With a helper'), helper, () => { helper = true; voice.stop(); show() })),
      h('h2', {}, tr(s.naming ? 'Listen, then tap this picture' : 'Which one is it?')),
      helper && h('div', { class: 'panel' }, quiet('Say this aloud, then let them tap the picture.'), h('p', { class: 't big', lang: script, dir: script === 'ur' ? 'rtl' : 'ltr' }, s.say[script])),
      mute ? scripts(s.say, { en: !web.settings().only }) : button(tr('Listen'), () => speak(s.say), 'tonal', 'play'),
      h('div', { class: 'whiches' }, s.board.map((pic, n) => pointTile(pic, n + 1, s.naming && pic === s.pic ? ' right' : '', () => { if (s.naming && pic !== s.pic) return; to(() => { run.tap(pic); show() }) }))))
    if (!helper && !mute) speak(s.say)
  }
  leave = time; show()
}

// ---- True or false, about pictures the learner has met. YesNoRun in the core has the rules.
async function yesNo() {
  const mine = here(), top = { title: tr('Yes or no?'), back: '/practise/ear' }; try { await loadPointing() } catch { return mine === here() && pointAgain(top.title, top.back, yesNo) } if (mine !== here()) return
  let run, helper = false; const [time, to] = timed(), speak = line => voice.say('yesno', [line], { whole: true })
  const start = () => { run = web.yesNo(Math.floor(Math.random() * 2 ** 31)); show() }
  function show() {
    if (!run) return page(top, h('p', {}, tr('This is about pictures you already know. Learn a few first.')), link(tr('First words, one at a time'), '/point', 'main'))
    const s = run.step()
    if (!s) {
      voice.stop(); run.keep(); time()
      return page({ ...top, progress: 100, bottom: [button(tr('Another round'), start, 'edge'), link(tr('Finish'), top.back, 'main')] },
        h('h2', {}, tr('You understood %d of %d', run.right(), run.total)), quiet('Tap a picture to hear it again.'), pointWords(run.items))
    }
    const mute = !helper && !voice.can(), script = web.settings().hindiFirst ? 'hi' : 'ur', words = () => scripts(s.say, { en: !web.settings().only }), answer = yes => to(() => { run.answer(yes); show() })
    page({ ...top, progress: 100 * run.progress(), bottom: s.telling ? button(tr('Next'), () => to(() => { run.goOn(); show() }), 'main') : h('div', { class: 'either' }, button(tr('No'), () => answer(false), 'main'), button(tr('Yes'), () => answer(true), 'main')) },
      h('div', { class: 'row' }, chip(tr('Solo'), !helper, () => { helper = false; show() }), chip(tr('With a helper'), helper, () => { helper = true; voice.stop(); show() })),
      h('img', { src: PICS[s.pic], alt: tr('Picture %d', 1), class: 'leaf wide' }),
      h('h2', {}, tr(s.telling ? 'Not quite. This is how it is:' : 'Is that true?')),
      helper ? h('div', { class: 'panel' }, quiet(s.telling ? 'Tell them how it is.' : 'Say this aloud. They answer, and you tap what they said.'), h('p', { class: 't big', lang: script, dir: script === 'ur' ? 'rtl' : 'ltr' }, s.say[script]))
        : mute ? words() : button(tr('Listen'), () => speak(s.say), 'tonal', 'play'),
      s.telling && !helper && !mute && button(tr('Show the words'), e => e.currentTarget.replaceWith(words())))
    if (!helper && !mute) speak(s.say)
  }
  leave = time; start()
}
// ---- Number bingo for two to four on one screen, or for any number of people who write their own cards. Bingo in the core has the rules.
async function bingo() {
  const mine = here(), top = { title: tr('Number bingo'), back: '/' }; try { await loadPointing() } catch { return mine === here() && pointAgain(top.title, '/', bingo) } if (mine !== here()) return
  const [time, to] = timed(), english = { en: !web.settings().only }
  let upto = 20, players = 2, person = false, game = null, shown = false, all = false
  const numbers = l => h('p', { class: 't big' }, l.join(' · ')), say = line => voice.say('bingo', [line], { whole: true })
  const pick = (label, on, set) => chip(label, on, () => { set(); setup() })
  const start = () => { game = web.bingo(upto, players, Math.floor(Math.random() * 2 ** 31)); all = false; call() }
  function setup() {
    page({ ...top, bottom: button(tr('Start'), () => to(start), 'main') },
      quiet('A number is called. Whoever has it marks it, and the first to fill a card wins.'),
      h('h2', {}, tr('Numbers up to')), h('div', { class: 'row' }, [10, 20, 100].map(n => pick(`${n}`, upto === n, () => { upto = n }))),
      h('h2', {}, tr('Cards')), h('div', { class: 'row' }, [2, 3, 4].map(n => pick(tr('%d on this screen', n), players === n, () => { players = n })), pick(tr('On paper'), !players, () => { players = 0 })),
      players ? quiet('Put the phone where everyone can reach it. Each of you has a card.') : [quiet('For as many people as you like. Everyone writes a card of their own.'),
        h('h2', {}, tr('Who calls the numbers?')), h('div', { class: 'row' }, pick(tr('The phone'), !person, () => { person = false }), pick(tr('One of us'), person, () => { person = true }))])
  }
  /** A new number, or the end. */
  function call() { shown = false; draw(); if (game.called() != null && !(person && !players) && voice.can()) say(game.line()) }
  function draw() {
    const winner = game.winner(), n = game.called(), past = game.past()
    if (winner != null || n == null) {
      voice.stop(); game.keep(); time()
      return page({ ...top, bottom: [button(tr('Another game'), () => to(start), 'main'), link(tr('Finish'), '/practise/together', 'plain')] },
        h('h2', {}, winner != null ? tr('Player %d has a full card!', winner + 1) : tr('Every number has been called')), quiet('Tap a number to hear it again.'),
        h('div', { class: 'row' }, game.pool.map(x => button(`${x}`, () => say(web.numberLine(x)), 'edge'))))
    }
    const line = game.line(), caller = person && !players
    page({ ...top, bottom: button(tr('Next number'), () => to(() => { voice.stop(); game.next(); call() }), 'main') },
      caller ? [quiet('Only the caller looks at the screen. Read the number out.'), h('div', { class: 'panel soft' }, h('p', { class: 'figure' }, n), scripts(line, english))]
        : [h('h2', {}, tr('Listen. Who has it?')), voice.can() ? button(tr('Listen'), () => say(line), 'tonal', 'play') : scripts(line, english)],
      players ? [past.length > 0 && h('p', { class: 'quiet' }, tr('The last one was %d', past[0])), h('div', { class: 'bingo' }, game.cards.map((card, i) => { const marks = game.marks(i)
        return h('section', { 'aria-label': tr('Player %d', i + 1) }, h('h3', {}, tr('Player %d', i + 1)), h('div', { class: card.length === 4 ? 'two' : 'three' }, card.map(x => h('button', { type: 'button', 'aria-pressed': `${marks.includes(x)}`, onclick: () => { if (game.tap(i, x)) draw() } }, x)))) }))]
        : [!past.length && h('div', { class: 'panel' }, h('h2', {}, tr('Everyone writes down %d of these numbers', game.size)), numbers(game.pool)),
          !caller && (shown ? h('p', { class: 'figure' }, n) : button(tr('Show the number'), () => { shown = true; draw() }, 'edge')), quiet('The first with every number marked wins.'),
          past.length > 0 && [h('div', { class: 'row' }, chip(tr('What has been called'), all, () => { all = !all; draw() })), all && numbers(past)]])
  }
  leave = () => { voice.stop(); time() }; setup()
}

// ---- Saying what is known by ear, up to three tries at a word. The takes are only ever in this page's memory.
async function sayAlone() {
  const mine = here(), title = tr('Say what you know by ear'), top = { title, back: '/practise/speaking' }
  try { await Promise.all([loadPointing(), loadSittings(), voice.ready()]) } catch { return mine === here() && pointAgain(title, '/practise/speaking', sayAlone) } if (mine !== here()) return
  const items = web.sayAlone(Math.floor(Math.random() * 2 ** 31)), MOST = web.sayMost(), [time, to] = timed()
  if (!items.length) return page({ ...top, bottom: link(tr('First words, one at a time'), '/point', 'main') }, h('h2', {}, tr('Words you know by ear come here from the next day on.')), quiet('Learn a few by ear first. Speaking is easier once you know how a word sounds.'))
  let at = 0, tries = 0, rec = null, url = null, audio = null, shown = false, problem = null, gone = false
  const still = () => { audio?.pause(); audio = null; hush() }
  const drop = () => { if (url) URL.revokeObjectURL(url); url = null }
  const end = () => { if (rec?.state === 'recording') rec.stop() }
  const speaker = () => { still(); if (voice.can()) voice.say('say', [items[at].line], { whole: true }) }
  /** Their own voice, and then the speaker's if [both]. */
  function hear(both) { still(); const a = audio = new Audio(url); if (both) a.onended = () => { if (audio === a) speaker() }; a.play().catch(() => { if (audio === a && both) speaker() }) }
  leave = () => { gone = true; end(); still(); drop(); time() }
  async function record() {
    still(); problem = null; let stream; const off = () => stream?.getTracks().forEach(x => x.stop())
    document.querySelectorAll('.bottom button').forEach(b => { b.disabled = true })
    try {
      stream = await navigator.mediaDevices.getUserMedia({ audio: true }); if (gone) return off()
      const parts = [], r = rec = new MediaRecorder(stream), most = setTimeout(end, 15_000)
      r.ondataavailable = e => { if (e.data.size) parts.push(e.data) }
      r.onstop = () => { clearTimeout(most); off(); rec = null; if (gone) return
        if (parts.length) { drop(); url = URL.createObjectURL(new Blob(parts, { type: r.mimeType })); tries++ } else problem = k('Nothing was recorded this time.')
        show(); if (parts.length) hear(true) }
      r.start(); show()
    } catch { off(); rec = null; if (gone) return; problem = k("The microphone didn't start. Allow it in the browser's settings and try again."); show() }
  }
  const next = () => to(() => { still(); drop(); tries = 0; shown = false; problem = null; at++; show() })
  function show() {
    const i = items[at]
    if (!i) { web.sayDone(); return page({ ...top, progress: 100, bottom: link(tr('Finish'), '/practise/speaking', 'main') }, h('h2', {}, tr("That's enough speaking for now")), quiet('Tap a picture to hear it again.'), pointWords(items)) }
    const can = voice.can(), words = () => scripts(i.line, { en: !web.settings().only })
    page({ ...top, progress: 100 * at / items.length, bottom: rec ? button(tr('Stop'), end, 'main', 'stop')
      : tries ? [tries < MOST && button(tr('Say it again'), record, 'edge'), button(tr('Next'), next, 'main')].filter(Boolean)
      : [button(tr('Skip this one'), next, 'edge'), button(tr('Record'), record, 'main')] },
      h('img', { src: PICS[i.pic], alt: '', class: 'leaf wide' }), h('h2', {}, tr('What is this? Say it aloud.')),
      h('p', { class: 'quiet' }, tries === MOST ? tr('That was the third try. On to the next one.') : tr('Try %d of %d', tries + 1, MOST)),
      problem && h('p', { role: 'alert' }, tr(problem)), mute() || sends(),
      rec ? h('p', { role: 'status' }, tr("Recording. Tap Stop when you've finished."))
        : tries ? h('section', { class: 'panel soft' }, h('h3', {}, tr('You, and then a speaker')), h('div', { class: 'row' }, can && button(tr('Hear both'), () => hear(true), 'tonal', 'play'), button(tr('Only you'), () => hear(false), 'edge'), can && button(tr('Only the speaker'), speaker, 'edge')),
          shown || !can ? words() : button(tr('Show the words'), () => { shown = true; show() }, 'plain'))
        : can && button(tr("I've forgotten it. Let me hear it."), speaker, 'plain', 'play'),
      quiet('Your tries are deleted when you leave this page.'))
  }
  show()
}

// ---- Commands done alone (Phase 1A), hands free: the voice says it, there's time to do it, and then the picture shows what it was.
async function doList() {
  const mine = here(), title = tr('Hear it and do it'); try { await loadRoutines() } catch { return mine === here() && pointAgain(title, '/', doList) } if (mine !== here()) return
  page({ title, back: '/' }, quiet("On your own, and on your feet. There's nothing to read or say."),
    h('ul', { class: 'list' }, web.routines().map(r => h('li', {}, h('a', { class: 'card', href: `/do/${r.id}` }, h('b', {}, r.title), h('span', { class: 'quiet' }, r.sub), r.done && h('span', { class: 'fit' }, tr('Finished')))))))
}
/** The pictures of a command, in the order in which things are done, with a cross over what is not to be done. */
const deeds = c => h('div', { class: 'deeds' }, c.deeds.map((d, n) => h('div', { class: 'which' + (d.not ? ' wrong not' : ''), role: 'img', 'aria-label': tr(d.not ? 'Picture %d: not this' : 'Picture %d', n + 1) }, h('img', { src: PICS[d.pic], alt: '', class: 'leaf' }), d.not && h('i', { 'aria-hidden': 'true' }, '✕'))))
async function doRoutine(id) {
  const mine = here(); try { await loadRoutines() } catch { return mine === here() && pointAgain(tr('Hear it and do it'), '/do', () => doRoutine(id)) } if (mine !== here()) return
  const run = web.routine(id, Math.floor(Math.random() * 2 ** 31)); if (!run) return lost()
  const LOOK = 3500, top = { title: run.title, back: '/do' }, [time, to] = timed(), english = { en: !web.settings().only }
  let timer, going = true, longer = false, seen = false, awake = null
  const stay = on => { if (on) navigator.wakeLock?.request('screen').then(l => { awake ? l.release() : awake = l }, () => {}); else { awake?.release(); awake = null } }
  const still = () => { clearTimeout(timer); voice.stop() }
  const next = did => { still(); to(() => { run.answer(did); seen = false; show() }) }
  /** [aloud] says the command. */
  function show(aloud = true) {
    clearTimeout(timer)
    const s = run.step()
    if (!s) {
      run.keep(); time(); stay(false); let words = false; const box = h('div', { class: 'part' })
      const draw = () => box.replaceChildren(h('div', { class: 'row' }, chip(tr('Show the words'), words, () => { words = !words; draw() })), ...run.commands.map(c => h('div', { class: 'part' }, h('button', { type: 'button', class: 'plain', 'aria-label': tr('Listen'), onclick: () => voice.say('do', [c.line], { whole: true }) }, deeds(c)), (words || !voice.can()) && scripts(c.line, english))))
      draw(); return page({ ...top, progress: 100, bottom: link(tr('Hear it and do it'), '/do', 'main') }, h('h2', {}, tr('You did %d of %d by ear', run.known(), run.commands.length)), quiet('Tap a picture to hear it again.'), box)
    }
    const c = s.command, shown = s.showing || seen, words = h('div', {}), read = () => words.replaceChildren(scripts(c.line, english))
    page({ ...top, progress: 100 * run.progress(), bottom: button(tr(going ? 'Pause' : 'Carry on'), () => { going = !going; still(); show(going) }, 'main') },
      h('h2', {}, tr(s.showing ? 'Listen, watch, and do the same' : shown ? 'This is what it was' : 'Listen, and do it.')),
      shown ? deeds(c) : h('div', { class: 'deeds' }, h('div', { class: 'blank' })), words,
      h('div', { class: 'row' }, voice.can() && button(tr('Listen'), () => { still(); seen = false; going = true; show() }, 'tonal', 'play'),
        !shown && button(tr('Show the picture'), () => { still(); seen = true; show(false) }),
        shown && !s.showing && button(tr('Not yet'), () => next(false)), button(tr('Next'), () => next(true))),
      h('div', { class: 'row' }, chip(tr('More time to move'), longer, () => { longer = !longer; still(); show() })))
    if (!voice.can()) read()
    if (!going) return
    const after = () => { timer = setTimeout(() => next(true), LOOK) }
    if (seen) return after()
    let heard = false
    const wait = () => { if (heard) return; heard = true; timer = setTimeout(() => { if (s.showing) return next(true); seen = true; show(false) }, c.seconds * (longer ? 2000 : 1000)) }
    if (!aloud || !voice.can()) return wait()
    voice.say('do', [c.line], { whole: true, onEnd: wait })
    voice.watch(n => { if (n.id === 'do' && n.state === 'failed') { read(); wait() } }, view.signal)
  }
  leave = () => { still(); stay(false); time() }
  page({ ...top, bottom: button(tr('Start'), () => { stay(true); to(show) }, 'main') },
    h('div', { class: 'deeds' }, h('div', { class: 'which' }, h('img', { src: PICS[run.pic], alt: '', class: 'leaf' }))), h('h2', {}, tr('Listen, and do it.')),
    quiet('Put the phone where you can hear it and see it. A new command comes with its picture. After that, do it when you hear it, and the picture follows.'),
    mute(), sends(),
    run.ready.length > 0 && h('div', { class: 'panel' }, h('h3', {}, tr('Have ready')), run.ready.map(r => h('p', {}, r))),
    run.back && quiet('What you did last time comes back first.'))
}

// ---- Boards (Phase 1A): a room, a market and a town, where things are put by ear.
async function putList() {
  const mine = here(), title = tr('Put it there'); try { await loadBoards() } catch { return mine === here() && pointAgain(title, '/', putList) } if (mine !== here()) return
  page({ title, back: '/' }, quiet("Listen, and put things where the voice says. There's nothing to read or say."),
    h('ul', { class: 'list' }, web.boards().map(b => h('li', {}, h('a', { class: 'card', href: `/put/${b.id}` }, h('b', {}, b.title), h('span', { class: 'quiet' }, b.sub), b.done && h('span', { class: 'fit' }, tr('Finished')))))))
}
/** A drawing made just now. It goes into the page itself, since pictures may only come from files. */
const drawn = svg => { const s = document.importNode(new DOMParser().parseFromString(svg, 'image/svg+xml').documentElement, true); s.setAttribute('aria-hidden', 'true'); return s }
async function putSession(id) {
  const mine = here(); try { await Promise.all([loadBoards(), loadPointing()]) } catch { return mine === here() && pointAgain(tr('Put it there'), '/put', () => putSession(id)) } if (mine !== here()) return
  const run = web.boardSession(id, Math.floor(Math.random() * 2 ** 31)); if (!run) return lost()
  const top = { title: run.title, back: '/put' }, [time, to] = timed(); let helper = false, held = null, begun = false
  const speak = line => voice.say('put', [line], { whole: true })
  const answer = a => to(() => { voice.stop(); run.take(a); held = null; begun = true; show() })
  /** The board, with a ring to tap for each of the places [open]. */
  const board = (open, taken, marked, tap) => h('div', { class: 'board' }, drawn(run.svg(helper)), open.map(id => {
    const n = run.places.findIndex(p => p.id === id), p = run.places[n], b = h('button', { type: 'button', class: 'spot' + (id === marked ? ' marked' : '') + (id in taken ? ' taken' : ''), 'aria-label': tr('Place %d', n + 1), onclick: () => tap(id) })
    b.style.left = p.x / 1.2 + '%'; b.style.top = p.y / .8 + '%'; return b
  }))
  function show(aloud = true) {
    const s = run.step()
    if (!s) {
      run.keep(); time(); helper = false; let words = false; const now = run.now(), at = Object.fromEntries(now.map(n => [n.place, true])), box = h('div', { class: 'part' })
      const draw = () => box.replaceChildren(h('div', { class: 'row' }, button(tr('Play all'), () => voice.say('put', now.map(n => n.line), { whole: true }), 'tonal', 'play'), chip(tr('Show the words'), words, () => { words = !words; draw() })),
        ...(words || !voice.can() ? now.map(n => scripts(n.line, { en: !web.settings().only })) : []))
      draw()
      return page({ ...top, progress: 100, bottom: link(tr('Put it there'), '/put', 'main') }, h('h2', {}, tr('You found %d of %d by ear', run.known(), run.count)), quiet('Everything is in its place.'), quiet('Tap a picture to hear it again.'),
        board(now.map(n => n.place), at, null, id => speak(now.find(n => n.place === id).line)), box)
    }
    const mute = !helper && !voice.can(), script = web.settings().hindiFirst ? 'hi' : 'ur', who = h('div', { class: 'row' }, chip(tr('Solo'), !helper, () => { helper = false; show() }), chip(tr('With a helper'), helper, () => { helper = true; voice.stop(); show() }))
    if (helper) return page({ ...top, progress: 100 * run.progress() }, who,
      !begun && h('div', { class: 'panel' }, h('h3', {}, tr('Have ready')), h('p', {}, run.needs), quiet('Use real things. Only you look at the screen: it shows how it should be.')),
      h('div', { class: 'panel' }, s.part === 'LOOK' ? quiet('Put it there yourself, and say this.') : s.part === 'WHERE' ? quiet('Say this. They point to the place.') : quiet('Say this. They put it there.'), h('p', { class: 't big', lang: script, dir: script === 'ur' ? 'rtl' : 'ltr' }, s.say[script])),
      board([s.place], { [s.place]: true }, s.place, () => {}), s.part === 'LOOK' ? button(tr('Next'), () => answer('+'), 'main') : h('div', { class: 'row' }, button(tr('They got it right'), () => answer('+'), 'main'), button(tr('Not yet'), () => answer('-'))))
    page({ ...top, progress: 100 * run.progress() }, who,
      h('h2', {}, tr(s.part === 'LOOK' ? 'Listen, then tap where it is' : s.part === 'WHERE' ? 'Listen, and tap the right place' : 'Tap the thing, then its place')),
      mute ? scripts(s.say, { en: !web.settings().only }) : button(tr('Listen'), () => speak(s.say), 'tonal', 'play'),
      board(s.places, s.at, s.part === 'LOOK' ? s.place : null, id => {
        if (s.part === 'LOOK') return id === s.place && answer(id)
        if (s.part === 'WHERE') return answer(id)
        // Something that stands there already is picked up.
        if (id in s.at) { held = s.at[id]; show(false) } else if (held) answer(held + '>' + id)
      }),
      s.part === 'PUT' && h('div', { class: 'tray' }, s.things.map((t, n) => h('button', { type: 'button', class: 'which' + (t === held ? ' right' : ''), 'aria-label': tr('Picture %d', n + 1), 'aria-pressed': String(t === held), 'data-thing': t, onclick: () => { held = t; show(false) } }, drawn(run.things.find(x => x.id === t).svg)))))
    if (aloud && !mute) speak(s.say)
  }
  leave = time; show()
}

// ---- Structured input sets (Phase 1B-2A: Listen and point).
async function siList() {
  const mine = here(); try { await loadSi() } catch { return mine === here() && page({ title: tr('Listen and point'), back: '/' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => siList(), 'main')) } if (mine !== here()) return
  const sets = web.siSets()
  page({ title: tr('Listen and point'), back: '/' },
    quiet('Listen and tap the matching picture.'),
    h('ul', { class: 'list' }, sets.map(s => h('li', {}, h('a', { class: 'card', href: `/si/${s.id}` },
      h('b', {}, s.title), h('span', { class: 'quiet' }, s.sub), s.done && h('span', { class: 'fit' }, tr('Finished')))))))
}
async function siSession(id) {
  const mine = here(); try { await loadSi() } catch { return mine === here() && page({ title: tr('Listen and point'), back: '/si' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => siSession(id), 'main')) } if (mine !== here()) return
  const pack = web.siSession(id, Math.floor(Math.random() * 2 ** 31)); if (!pack) return lost()
  const { title, sub, rounds } = pack, top = { title, back: '/si' }, [time, to] = timed()
  const picks = [], right = [], wrong = []
  let helperMode = false
  const speakOne = line => voice.say('si', [line], { whole: true })
  const helperScript = () => web.settings().hindiFirst ? 'hi' : 'ur'
  function show(at) {
    if (at >= rounds.length) {
      web.siDone(id, right, wrong)
      time()
      return page({ ...top, progress: 100, bottom: link(tr('Listen and point'), '/si', 'main') },
        h('h2', {}, tr('You found %d of %d by ear', right.length, rounds.length)),
        quiet(sub))
    }
    const r = rounds[at], picked = picks[at]
    const next = button(at < rounds.length - 1 ? tr('Next') : tr('Finish'), () => to(() => show(at + 1)), 'main')
    next.disabled = picked == null
    const modes = h('div', { class: 'row' },
      chip(tr('Solo'), !helperMode, () => { helperMode = false; show(at) }),
      chip(tr('With a helper'), helperMode, () => { helperMode = true; voice.stop(); show(at) }))
    const controls = helperMode
      ? h('div', { class: 'panel' },
          quiet('Say this aloud, then let them tap the picture.'),
          h('p', { class: 't big', lang: helperScript(), dir: helperScript() === 'ur' ? 'rtl' : 'ltr' }, r.line[helperScript()]),
          button(tr('Listen'), () => speakOne(r.line), 'tonal', 'play'))
      : button(tr('Listen'), () => speakOne(r.line), 'tonal', 'play')
    const choices = r.choices.map((tileId, idx) => {
      const done = picked != null, ok = idx === r.answer
      const cls = 'which' + (!done ? '' : ok ? ' right' : idx === picked ? ' wrong' : '')
      return h('button', {
        type: 'button',
        class: cls,
        'aria-label': tr('Picture %d', idx + 1),
        'aria-disabled': done ? 'true' : null,
        onclick: () => {
          if (picks[at] != null) return
          picks[at] = idx
          if (ok) right.push(r.line); else wrong.push(r.line)
          if (!ok) speakOne(r.line)
          show(at)
        },
      }, h('img', { src: PICS[tileId], alt: '', class: 'leaf wide' }), done && (ok || idx === picked) && h('i', { 'aria-hidden': 'true' }, ok ? '✓' : '✗'))
    })
    const reveal = picked != null && h('div', { class: 'part', role: 'status' },
      h('p', {}, h('b', {}, picked === r.answer ? tr('Correct') : tr('Not quite'))),
      scripts(r.line, { en: !web.settings().only }),
      button(tr('Hear it again'), () => speakOne(r.line), 'edge', 'play'))
    page({ ...top, progress: 100 * at / rounds.length, bottom: next },
      modes,
      h('h2', {}, tr('Tap the picture that matches what you hear')),
      quiet(tr('%d of %d', at + 1, rounds.length)),
      controls,
      h('div', { class: 'whiches' }, choices),
      reveal)
    if (picked == null && !helperMode) speakOne(r.line)
  }
  leave = time; show(0)
}

// ---- Stateless two-screen Barrier information-gap games (/partner#g=...&s=...&r=...&l=...&e=...&n=...).
function partner() {
  const decoded = web.barrierDecode(location.hash)
  let game = decoded?.game || 'grid16'
  let seed = decoded?.seed ?? (Math.floor(Math.random() * 999000) + 1000)
  let role = decoded?.role || 'learner'
  let script = decoded?.script || (web.settings().hindiFirst ? 'hi' : 'ur')
  let byEar = !!decoded?.byEar
  let round = decoded?.round ?? 0
  let symmetric = role === 'peerA' || role === 'peerB'
  let picks = new Map(), revealed = false, revealCue = !byEar
  const partnerOf = () => symmetric ? (role === 'peerA' ? 'peerB' : 'peerA') : 'helper'
  const syncHash = () => history.replaceState(history.state, '', '/partner' + web.barrierEncode(game, seed, role, script, byEar, round))
  const speakNow = line => voice.say('partner', [line], { whole: true })
  const helperWord = (hi, ur) => script === 'ur' ? ur : hi
  const helperTitle = () => helperWord('आधी जानकारी', 'نصف معلومات')
  const hearLabel = () => helperWord('▶ सुनिए', '▶ سنیے')
  const badgeText = b => `${b.badge.n} · ${b.badge.word.hi} / ${b.badge.word.ur}`
  const imgOf = pic => pic && PICS[pic] && h('img', { src: PICS[pic], alt: '', class: 'leaf' })

  voice.ready()
  function render() {
    const b = web.barrierBoard(game, seed, round, role)
    const known = b.slots.filter(sl => sl.knows), asked = b.slots.filter(sl => sl.asks)
    const isLinkHelper = decoded?.role === 'helper'
    const isHelper = role === 'helper'
    const nextRound = () => { round++; picks = new Map(); revealed = false; revealCue = !byEar; if (decoded) syncHash(); render(); scrollTo(0, 0) }
    const badge = h('section', { class: 'panel soft barrier-badge' },
      h('div', { class: 'row' },
        imgOf(b.badge.pic),
        h('div', { class: 'grow' },
          h('b', { dir: 'auto' }, badgeText(b)),
          !isLinkHelper && quiet('Check that both screens show this same picture before starting.'))))

    if (isLinkHelper) {
      const nextBtn = h('button', { type: 'button', class: 'main', onclick: nextRound }, helperWord('अगला कार्ड', 'اگلا کارڈ'))
      const showBtn = byEar && h('button', { type: 'button', class: 'plain', onclick: () => { revealCue = !revealCue; render() } }, revealCue ? helperWord('छिपाएँ', 'چھپائیں') : helperWord('दिखाएँ', 'دکھائیں'))
      const cuePanel = h('section', { class: 'panel' },
        (!byEar || revealCue) && h('p', { class: 't big', lang: script, dir: script === 'ur' ? 'rtl' : 'ltr' }, b.helperCue[script]),
        h('div', { class: 'row' }, h('button', { type: 'button', class: 'tonal', onclick: () => speakNow(b.helperCue) }, hearLabel()), showBtn))
      const slotPanels = known.map(sl => h('section', { class: 'panel' },
        h('div', { class: 'row' },
          imgOf(sl.pic),
          h('div', { class: 'grow' }, (!byEar || revealCue) && h('p', { class: 't big', lang: script, dir: script === 'ur' ? 'rtl' : 'ltr' }, sl.detail[script])),
          h('button', { type: 'button', class: 'tonal', onclick: () => speakNow(sl.detail) }, hearLabel()))))
      page({ title: helperTitle(), heading: false, bottom: nextBtn },
        h('h1', { tabindex: -1, lang: script, dir: script === 'ur' ? 'rtl' : 'ltr' }, helperTitle()),
        badge, cuePanel, slotPanels)
      document.documentElement.lang = script
      document.documentElement.dir = script === 'ur' ? 'rtl' : 'ltr'
      document.title = helperTitle()
      return
    }

    const games = web.barrierGames()
    const setup = h('details', { class: 'panel', open: !decoded },
      h('summary', {}, tr('Choose a game')),
      h('div', { class: 'row' }, games.map(g => chip(g.title, game === g.wire, () => { game = g.wire; round = 0; picks = new Map(); revealed = false; render() }))),
      h('div', { class: 'row' },
        chip(tr('One helper'), !symmetric, () => { symmetric = false; role = 'learner'; picks = new Map(); revealed = false; render() }),
        chip(tr('Two-way (50/50)'), symmetric, () => { symmetric = true; role = 'peerA'; picks = new Map(); revealed = false; render() })),
      h('div', { class: 'row' },
        chip(symmetric ? tr('Side A') : tr("Learner's half"), role === 'learner' || role === 'peerA', () => { role = symmetric ? 'peerA' : 'learner'; picks = new Map(); revealed = false; render() }),
        chip(symmetric ? tr('Side B') : tr("Helper's half"), role === 'helper' || role === 'peerB', () => { role = symmetric ? 'peerB' : 'helper'; picks = new Map(); revealed = false; render() })),
      h('div', { class: 'row' },
        chip('हिन्दी', script === 'hi', () => { script = 'hi'; render() }, 'hi'),
        chip('اردو', script === 'ur', () => { script = 'ur'; render() }, 'ur'),
        chip(tr('By ear (no reading)'), byEar, () => { byEar = !byEar; revealCue = !byEar; render() })),
      h('div', { class: 'row' },
        button(tr('Copy partner link'), async () => {
          const url = location.origin + '/partner' + web.barrierEncode(game, seed, partnerOf(), script, byEar, round)
          try { await navigator.clipboard.writeText(url); said(tr('Copied.')) } catch { said(url) }
        }, 'edge'),
        button(tr('New round'), () => { seed = Math.floor(Math.random() * 999000) + 1000; round = 0; picks = new Map(); revealed = false; render() })))

    const knownSection = known.length > 0 && h('section', { class: 'panel soft' },
      h('h2', {}, tr('Your half to share')),
      h('p', { class: 't', lang: script, dir: script === 'ur' ? 'rtl' : 'ltr' }, b.helperCue[script]),
      button(hearLabel(), () => speakNow(b.helperCue), 'tonal'),
      known.map(sl => h('div', { class: 'panel' },
        h('div', { class: 'row' },
          imgOf(sl.pic),
          h('div', { class: 'grow' },
            h('p', { class: 't', lang: script, dir: script === 'ur' ? 'rtl' : 'ltr' }, sl.detail[script]),
            !web.settings().only && h('p', { class: 'quiet' }, sl.detail.en)),
          button(hearLabel(), () => speakNow(sl.detail), 'tonal')))))

    const rightCount = asked.filter(sl => picks.get(sl.index) === sl.answer).length
    const gridSection = game === 'grid16' && asked.length > 0 && h('section', { class: 'part look' },
      h('h2', {}, tr('Ask your partner')),
      quiet('Tap the pictures in the order your partner describes.'),
      h('div', { class: 'whiches' }, b.tiles.map(pic => {
        const chosenSlot = asked.find(sl => picks.get(sl.index) === pic)
        const rightSlot = asked.find(sl => sl.answer === pic)
        const cls = 'which' + (revealed && rightSlot && picks.get(rightSlot.index) === pic ? ' right' : revealed && chosenSlot ? ' wrong' : chosenSlot ? ' picked' : '')
        return h('button', {
          type: 'button',
          class: cls,
          disabled: revealed,
          onclick: () => {
            if (revealed) return
            if (chosenSlot) { picks.delete(chosenSlot.index) }
            else { const next = asked.find(sl => !picks.has(sl.index)); if (next) picks.set(next.index, pic) }
            render()
          },
        }, imgOf(pic), chosenSlot && h('i', { 'aria-hidden': 'true' }, String(chosenSlot.index + 1)), revealed && !chosenSlot && rightSlot && h('i', { 'aria-hidden': 'true' }, String(rightSlot.index + 1)))
      })))

    const slotsSection = game !== 'grid16' && asked.length > 0 && h('section', { class: 'part' },
      h('h2', {}, tr('Ask your partner')),
      asked.map(sl => h('div', { class: 'panel' },
        h('div', { class: 'row' }, imgOf(sl.pic), scripts(sl.label, { en: !web.settings().only })),
        h('div', { class: 'row' }, sl.choices.map(ch => chip(
          (revealed && ch.code === sl.answer ? '✓ ' : '') + ch.line[script],
          picks.get(sl.index) === ch.code,
          () => { if (!revealed) { picks.set(sl.index, ch.code); render() } },
          script))),
        revealed && h('p', { class: 'quiet', lang: script, dir: script === 'ur' ? 'rtl' : 'ltr' }, sl.detail[script]))))

    const bottom = !revealed
      ? button(tr('Check together'), () => { web.barrierDone(game); revealed = true; render() }, 'main')
      : [button(tr('Next card'), nextRound, 'main'), link(tr('Go to the start'), '/', 'edge')]
    if (!revealed && asked.length > 0 && picks.size === 0) bottom.disabled = true

    page({ title: tr('Half the facts each'), back: '/', bottom },
      badge, setup, knownSection, gridSection, slotsSection,
      revealed && asked.length > 0 && h('section', { class: 'panel soft' }, h('h2', {}, tr('You matched %d of %d', rightCount, asked.length))))
  }
  render()
}

// ---- Wordless CC-BY animated shorts (Phase 3A live narration & retelling).
async function silentList() {
  const mine = here(); try { await loadSilentVideos() } catch { return mine === here() && page({ title: tr('Wordless shorts to narrate'), back: '/library/videos' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => silentList(), 'main')) } if (mine !== here()) return
  const all = web.silentVideos()
  const only = web.settings().only
  page({ title: tr('Wordless shorts to narrate'), back: '/library/videos' },
    quiet('Watch a short with no dialogue, pause at each moment, and describe what is happening — live with a helper or recorded for yourself.'),
    h('ul', { class: 'list' }, all.map(v => h('li', {}, h('a', { class: 'card', href: `/silent/${v.id}` },
      h('b', {}, v.title), h('span', { class: 'quiet' }, h('bdi', { dir: 'ltr' }, only ? v.length : `${v.length} · ${v.credit}`)), v.done && h('span', { class: 'fit' }, tr('Finished')))))))
}
async function silentVideo(id) {
  const mine = here(); try { await loadSilentVideos() } catch { return mine === here() && page({ title: tr('Wordless shorts to narrate'), back: '/silent' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => silentVideo(id), 'main')) } if (mine !== here()) return
  const v = web.silentVideo(id); if (!v) return lost()
  const signal = coming.signal, box = h('div', { class: 'tube hide' }), offer = h('section', { class: 'panel' })
  const outside = () => h('a', { href: web.outside(v.video, 0), target: '_blank', rel: 'noopener noreferrer', onclick: () => p?.rest() }, tr('Open it on YouTube instead'))
  let p = null, shown = 0, visit = null
  signal.addEventListener('abort', () => visit?.abort())
  function start() {
    visit?.abort(); visit = new AbortController(); shown = 0; box.classList.remove('hide')
    offer.replaceChildren(quiet('One moment…'), outside())
    p = watch(box, v.video, 0, app() === 'en' ? '' : app(), tell, visit.signal); box.scrollIntoView({ block: 'nearest' })
  }
  function tell(x) {
    if (x.problem && !shown) {
      shown = x.problem; visit.abort(); p = null; box.classList.add('hide')
      return offer.replaceChildren(h('p', { role: 'alert' }, h('b', {}, web.problem(x.problem))), x.problem !== 100 && button(tr('Try again'), start, 'edge') || '', outside())
    }
    if (x.ready && offer.childElementCount > 1) offer.replaceChildren(outside())
  }
  offer.append(button(tr('Watch it here. YouTube will see your visit'), start, 'main', 'play'), quiet('Nothing comes from YouTube until you tap. Then its own player opens here, and YouTube and Google learn your internet address and what you watch. They may show ads.'), outside(),
    quiet("Guftagu uses YouTube API Services. By playing a video you agree to YouTube's terms."), h('div', { class: 'row' }, out(tr("YouTube's terms"), web.terms), out(tr("Google's privacy policy"), web.google)))
  const cues = v.cues.map(c => h('section', { class: 'panel' },
    h('div', { class: 'row' }, h('b', { dir: 'ltr', class: 'grow' }, c.clock), button(tr('Listen'), () => voice.say('silent', [c.line], { whole: true }), 'tonal', 'play')),
    scripts(c.line, { en: !web.settings().only })))
  const starters = v.connectors.length > 0 && h('section', { class: 'panel soft' },
    h('h3', {}, tr('Handy starters')),
    v.connectors.map(line => h('div', { class: 'row' }, h('div', { class: 'grow' }, scripts(line, { en: !web.settings().only })), button(tr('Listen'), () => voice.say('silent', [line], { whole: true }), 'edge', 'play'))))
  page({ title: v.title, back: '/silent', bottom: button(tr("I've narrated it"), () => { web.silentDone(v.id); go('/silent') }, 'main') },
    h('p', { class: 'quiet' }, h('bdi', { dir: 'ltr' }, web.settings().only ? v.length : `${v.length} · ${v.credit}`)),
    offer,
    h('h2', {}, tr('Pause moments')),
    quiet('Pause here to narrate what you saw, then keep watching.'),
    cues,
    starters,
    h('h2', {}, tr('Record your narration')),
    recorder(signal),
    quiet('Your recording stays in this page. It is never sent or saved, and it goes when you leave.'))
  root.querySelector('.top').after(box)
}

// ---- Videos for beginners, by others, on YouTube.
const clipCard = w => h('li', {}, h('a', { class: 'card', href: `/videos?v=${w.video}` }, h('b', {}, w.title), h('span', { class: 'quiet' }, h('bdi', { dir: 'ltr' }, `${w.length} · ${w.by}`)), w.done && h('span', { class: 'fit' }, tr('Finished'))))
function watchCard() { const all = web.watching(), n = all.filter(w => w.done).length; return h('a', { class: 'card', href: '/watching' }, h('b', {}, tr('Videos for beginners')), h('span', { class: 'quiet' }, n ? tr('Watched: %d of %d', n, all.length) : tr('Slow talk about what you can see, almost without English'))) }
function watching() {
  const all = web.watching()
  page({ title: tr('Videos for beginners') }, quiet("People on YouTube made these for learners. They talk slowly about what they show or draw. Don't look words up: watch the pictures, and let the rest go by."), h('h2', {}, tr('Next for you')), h('ul', { class: 'list' }, clipCard(web.toWatch())),
    PHASES.slice(0, 3).map(([num, title]) => {
      const list = all.filter(w => w.phase === +num).sort((a, b) => (b.matches ? 1 : 0) - (a.matches ? 1 : 0))
      return list.length > 0 && [h('h2', {}, tr('Level %d: %s', +num, tr(title))), h('ul', { class: 'list' }, list.map(clipCard))]
    }).filter(Boolean))
}
/** The credit that a story's licence asks for, with a link to the original. */
function credit(c) {
  if (!c) return null
  if (c.old) return h('p', { class: 'quiet', lang: web.settings().only ? null : 'en', dir: web.settings().only ? null : 'ltr' }, web.settings().only ? out(tr('The drawing is from an old book. See the book'), c.url) : [`An old tale, told in our own words. Drawing by ${c.cover}, from `, out('The Tortoise and the Geese', c.url), ' (1908), which is out of copyright.'])
  if (web.settings().only) return h('p', { class: 'quiet' }, out(tr('A story from Pratham Books. See the original and who made it'), c.url))
  return h('p', { class: 'quiet', lang: 'en', dir: 'ltr' }, `By ${c.author}. `, c.hindi && c.hindi !== c.author && `Hindi by ${c.hindi}. `, c.english && c.english !== c.author && `English by ${c.english}. `, 'Published by Pratham Books on ', out('StoryWeaver', c.url), ' under ', out('CC BY 4.0', 'https://creativecommons.org/licenses/by/4.0/'),
    `. Changed for this app: the Urdu script was made from the Hindi and roman added, some words were made simpler, and the English was fitted to the Hindi. ${c.changed}`.trimEnd(), c.cover && ` Cover picture by ${c.cover}, made smaller.`)
}

async function talk(id) {
  const mine = here()
  try { await loadTalks() } catch { return mine === here() && page({ title: tr('Conversations'), back: '/talks' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => talk(id), 'main')) }
  await voice.ready(); if (mine !== here()) return
  let c = web.talk(id); if (!c) return lost()
  const n = c.turns.length, firsts = [], { title } = c.card, tools = share(title, mine), back = '/talks', [time, to] = timed(), top = { title, back, tools }
  const theirs = i => ({ ...c.turns[i].partner, man: c.man }), ours = l => ({ ...l, man: !web.settings().woman }), say = (x, l) => voice.say(x, [l])
  const hear = (x, l) => voice.can() && button(tr('Listen'), () => say(x, l), 'tonal', 'play')
  function turn(i, shown = false) {
    const t = c.turns[i]; let hidden = !shown && voice.can(), pick = null, english = false; const bubble = h('div', { class: 'panel' }), answers = h('div', { class: 'list' }), head = h('h2', {}), next = button(i === n - 1 ? tr('End the conversation') : tr('Continue'), () => to(i === n - 1 ? end : () => turn(i + 1)), 'main'); next.disabled = true
    const heard = () => bubble.replaceChildren(...[hear('partner', theirs(i)), hidden ? h('div', {}, button(tr('Show the text'), () => { hidden = false; heard() })) : asking(t.partner, english), !hidden && !english && !web.settings().only && h('div', {}, button(tr('Show English'), () => { english = true; heard() }))].filter(Boolean))
    function replies() {
      const ok = pick && pick.q !== '-'; next.disabled = !ok; head.textContent = !pick ? tr('Which is the best thing to say?') : ok ? tr('Compare them all') : tr('Try another')
      answers.replaceChildren(...t.replies.map(r => { const judged = ok || pick === r, kind = !judged ? '' : r.q === '+' ? ' right' : r.q === '-' ? ' wrong' : ' fine'
        return judged ? h('div', { class: 'choice reply' + kind }, asking(r.line, true), h('b', {}, (r.q === '+' ? tr('Lucknow style') : r.q === '~' ? tr('Natural') : tr('Misses the mark')) + (r === firsts[i] ? ` (${tr('your pick')})` : '')), !web.settings().only && r.note && h('p', { lang: 'en' }, r.note), hear('reply', ours(r.line)))
          : h('button', { type: 'button', class: 'choice reply', onclick: () => { pick = r; firsts[i] ??= r; if (voice.can()) say('reply', ours(r.line)); replies(); head.focus() } }, scripts(r.line, { en: false })) }))
    }
    head.tabIndex = -1; const chips = pickers(() => { heard(); if (shown) replies() })
    const swap = () => { const turned = c.turns[i].replies.map(r => r.q); c = web.talk(id); c.turns[i].replies.sort((a, b) => turned.indexOf(a.q) - turned.indexOf(b.q)); to(() => turn(i, shown)) }
    const talkScene = web.settings().scenePics && web.sceneArt('talk', id)[0]
    page({ ...top, progress: 100 * i / n, bottom: shown ? next : button(tr("I've said it. Show replies"), () => to(() => turn(i, true)), 'main') }, h('div', { class: 'front' + (i === 0 && !shown ? '' : ' beside') }, talkScene ? sceneImg(talkScene.file) : picture(c.card.pic)), i === 0 && !shown && [quiet(c.card.sub), mute()], bubble,
      h('div', { class: 'panel soft' }, h('h3', {}, tr('Your turn')), h('p', {}, t.goal), !shown && quiet('Say your own reply aloud first. Then compare.'), !shown && i === 0 && me(swap)), shown && [head, answers], chips)
    heard(); if (shown) replies(); else if (voice.can()) say('partner', theirs(i))
  }
  function end() {
    web.finished('talk', id); const both = c.turns.flatMap((t, i) => [{ line: theirs(i) }, { line: ours(t.best), mine: true }]), all = both.map(b => b.line), can = voice.can(), t = lined(both, { english: false, words: x => web.spots(all[x], voice.script()), hear: can ? x => voice.say(id, [all[x]], { first: x }) : null })
    page({ ...top, progress: 100, bottom: [link(tr('All the conversations'), '/talks', 'main'), button(tr('Play it again'), () => { firsts.length = 0; c = web.talk(id); to(() => turn(0)) })] }, h('h2', {}, tr('%d of %d replies in full Lucknow style', firsts.filter(r => r?.q === '+').length, n)), can && teller(id, all, { label: k('Hear the whole conversation') }), t.chips, t.lines)
    along(id, t)
  }
  leave = time; turn(0)
}
/** A line whose words can be asked about with one tap. */
function asking(line, en) {
  const s = web.settings(), single = s.ur !== s.hi
  const box = scripts(line, { split: true, en }), ask = e => { const w = e.target.closest?.('.w'); if (!w) return; hush(); const got = web.word(line, w.dataset.s, +w.dataset.at); if (got) sheet(got, line, '') }
  box.addEventListener('click', ask); box.addEventListener('keydown', e => { if ((e.key === 'Enter' || e.key === ' ') && e.target.closest('.w')) { e.preventDefault(); ask(e) } })
  box.querySelectorAll('.w').forEach(w => { w.setAttribute('role', 'button'); w.tabIndex = 0 }); box.classList.add('asks')
  if (single && line.hi && line.ur) {
    let t = null
    const btn = h('button', { type: 'button', class: 'chip', 'aria-label': tr('Flash other script'), onclick: e => {
      e.stopPropagation(); box.querySelector('.flash-pill')?.remove()
      const pill = h('p', { class: 'quiet flash-pill', role: 'status', lang: s.hi ? 'ur' : 'hi', dir: s.hi ? 'rtl' : 'ltr' }, s.hi ? line.ur : line.hi)
      box.append(pill); clearTimeout(t); t = setTimeout(() => pill.remove(), 1800)
    } }, '↔')
    box.append(btn)
  }
  return box
}


// ---- Words the learner kept, and Recall, which brings them back.
function myWords() {
  const all = web.keptWords(), due = web.dueWords()
  page({ title: tr('My words'), bottom: due.length > 0 && button(tr('Recall'), () => go('/recall'), 'main') },
    all.some(k => k.off) && button(tr('Turn new cards on'), () => { web.newCardsOn(); myWords(); focus() }, 'edge'),
    all.length === 0 ? [h('h2', {}, tr('No words yet')), quiet('Press and hold any word, in a recording, a story or a conversation, and choose Keep this word. It will come back in Recall from the next day.')]
      : [all.length === 1 ? quiet('The word you kept. It comes back in Recall.') : quiet('%d words you kept. They come back in Recall, a few a day.', all.length), all.map(k => {
        const e = h('section', { class: 'panel' }, scripts(k.word, { en: false }), k.meaning && own(k.meaning), h('p', { class: 'quiet' }, k.back))
        const remove = button(tr('Remove this word'), () => {
          const cancel = button(tr('Cancel'), () => { sure.replaceWith(remove); remove.focus() }), sure = h('div', { class: 'part' }, h('p', {}, h('b', {}, tr('Remove this word?'))), h('div', { class: 'row' }, button(tr('Remove'), () => { web.dropWord(k.id); myWords(); focus() }, 'danger edge'), cancel))
          remove.replaceWith(sure); cancel.focus()
        })
        e.append(remove); return e
      })])
}
/** Asks about each phrase and word that's due. As in the app, one that's missed comes round again until it sticks. */
async function recall() {
  const mine = here(); await Promise.allSettled([loadPhrases(), loadTalks(), allWords()]); if (mine !== here()) return
  const queue = web.recall(), [time] = timed(), back = web.keptWords().length ? '/words' : '/'
  leave = time
  const done = () => history.state?.inside ? history.back() : go(back, true)
  const drawn = () => { scrollTo(0, 0); focus() }
  /** The buttons that say how well it went, each with when the card would come back. */
  function grades(ask, days, key, isNew) {
    let graded = false
    const grade = n => () => { if (graded) return; graded = true; hush(); web.grade(key, n); time(); queue.shift(); if (n === 0) queue.splice(Math.min(4, queue.length), 0, { key, isNew: false }); next() }
    return [quiet(ask), h('div', { class: 'row grades' }, [k('Again'), k('Hard'), k('Good'), k('Easy')].map((label, n) => button([tr(label), h('small', {}, n === 0 ? tr('soon') : days[n] < 60 ? tr('%dd', days[n]) : tr('%dmo', Math.floor(days[n] / 30)))], grade(n), 'tonal')))]
  }
  /** A button that makes way for [shown], which takes the focus. */
  const reveal = (label, shown) => { const b = button(label, () => { shown.tabIndex = -1; b.replaceWith(shown); shown.focus() }); return b }
  async function next() {
    if (!queue.length) return done()
    const { key, isNew } = queue[0], c = web.recallCard(key), was = root.firstChild
    const w = c?.mode === 'WORD' && web.keptWords().find(x => x.id === c.id)
    if (!c) { queue.shift(); return next() }   // removed in another tab
    if (w?.clip && web.has(w.clip)) await fetched(w.clip).catch(() => {})
    await voice.ready(); if (was !== root.firstChild) return   // they've gone elsewhere
    hush()
    if (w) word(w, c, key, isNew); else phrase(c, key, isNew)
  }
  function phrase(c, key, isNew, open = false) {
    hush()
    const listen = c.mode === 'LISTEN', only = web.settings().only, plain = only && c.plain
    // Made anew for each page: the voice stops being followed once its page has gone.
    const player = () => voice.can() && teller(key, [c.line], { label: k('Listen') })
    const show = () => { phrase(c, key, isNew, true) }
    let body, heard
    if (listen) {
      const text = scripts(c.line, { en: open }); heard = player()
      body = [quiet(heard ? 'Listen. What does it mean?' : 'Read it aloud. What does it mean?'), heard, open || !heard ? text : reveal(tr('Show the text'), text),
        open && plain && [quiet('In simpler words'), scripts(plain)]]
    } else {
      heard = open && player()
      body = [plain ? [quiet('Say this more beautifully'), scripts(plain)] : [quiet('Say this aloud'), h('p', { lang: 'en', dir: 'ltr' }, h('b', {}, c.line.en))],
        open ? [scripts(c.line, { en: false }), heard] : reveal(tr('Give me a hint'), h('p', { class: 'quiet' }, tr('Starts: %s …', c.start)))]
    }
    page({ title: tr(isNew ? 'New phrase' : 'Recall'), back, bottom: open ? grades(listen ? 'Did you understand it?' : 'Could you say it, or something as good?', c.days, key, isNew)
      : button(tr(listen ? 'Show meaning' : 'Show the answer'), show, 'main') },
      h('div', { class: 'panel' }, body), open && !only && c.note && h('div', { class: 'panel soft' }, h('p', { lang: 'en' }, c.note)))
    drawn()
    if (heard) voice.say(key, [c.line], { whole: true })
  }
  function word(w, c, key, isNew) {
    const at = sound.playable && (navigator.onLine || off.kept.has(w.clip)) && web.source(w.id), gap = w.gap, said = scripts(w.line, { en: false }), top = { title: tr('A word you kept'), back }
    // Made anew for each page: a player stops following once its page has gone.
    const player = () => at ? bar(w.clip, at.start, at.end) : voice.can() && teller(w.id, [w.line], { label: k('Listen') })
    const show = () => {
      hush()
      const about = h('div', {}, meaning(w.word, w.line, null, true))
      ask({ entry: w.word, dict: new URL(A.dict, location).href, spectrum: web.settings().spectrum }).catch(() => null).then(e => about.replaceChildren(meaning(w.word, w.line, e)))
      page({ ...top, bottom: grades(gap ? 'Did you remember it?' : 'Did you know what it means?', c.days, key, isNew) },
        h('div', { class: 'panel' }, scripts(w.word, { en: false }), w.meaning && own(w.meaning)), about, h('div', { class: 'panel' }, own(w.own), player(), said))
      drawn()
    }
    const hear = w.own == null && player()
    const text = w.own == null && (!hear ? said : h('div', {}, reveal(tr('Show the text'), said)))
    page({ ...top, bottom: button(tr(gap ? 'Show the word' : 'Show meaning'), show, 'main') },
      w.own != null ? h('div', { class: 'panel' }, quiet(gap ? 'Your own sentence. Which word is missing?' : 'Your own sentence'), own(gap || w.own), !gap && scripts(w.word, { en: false }))
        : h('div', { class: 'panel' }, scripts(w.word, { en: false }), quiet('Listen to the line you met it in. What does it mean there?'), hear, text))
    drawn()
  }
  return next()
}
/** Keeps the word [w] of [line], or says when it comes back. */
function keeping(w, line, from, leave) {
  const box = h('div', { class: 'part' })
  const draw = () => {
    const kept = web.kept(w), see = h('a', { href: '/words', onclick: leave }, tr('See my words'))
    box.replaceChildren(...kept ? [h('p', { role: 'status' }, h('b', {}, tr('Kept in My words.')), ' ', kept.back), see] : [button(tr('Keep this word'), () => { web.keepWord(w, line, from); draw(); box.querySelector('a')?.focus() }, 'main')])
  }
  draw(); return box
}

// ---- A word, as other people say it.
function sheet(w, line, from) {
  document.getElementById('word')?.remove()
  let shown = new AbortController()
  const box = h('div', { class: 'play' }, quiet('One moment…')), other = h('span', {}), about = h('div', {}, meaning(w, line, null, true)), close = () => d.close()
  const d = h('dialog', { id: 'word', 'aria-label': w.hi || w.ur, onclose: () => { hush(); shown.abort(); d.remove() }, onclick: e => { if (e.target === d) close() } }, h('div', {}, h('div', { class: 'row' }, h('div', { class: 'grow' }, scripts(w, { big: true, en: false })), h('button', { type: 'button', class: 'icon', 'aria-label': tr('Send feedback'), onclick: () => feedbackModal({ kind: 'word', target: (w.ur || w.hi || 'word').slice(0, 120) }) }, icon('feedback'))), keeping(w, line, from, () => d.close()), about, h('h2', {}, tr('Real people saying it')), box),
    h('div', { class: 'foot' }, h('div', { class: 'notes', role: 'status' }), other, button(tr('Close'), close)))
  document.body.append(d); d.showModal(); d.scrollTop = 0
  Promise.all([allWords().catch(() => {}), ask({ entry: { ur: w.ur, hi: w.hi, ro: w.ro }, dict: new URL(A.dict, location).href, spectrum: web.settings().spectrum }).catch(() => null)]).then(([, e]) => about.replaceChildren(meaning(w, line, e, false, t => sheet(t, t, null))))
  ask({ word: w.ur, known: web.known() }).then(found => {
    // First someone else, and offline only what can be played.
    const l = found.filter(e => web.has(e.id) && (navigator.onLine || off.kept.has(e.id))).sort((a, b) => (a.id === from) - (b.id === from)); let at = 0
    const show = () => {
      sound.stop(); shown.abort(); shown = new AbortController(); box.replaceChildren(...l.length === 0 ? [quiet('Nobody says this in the recordings you can hear now.')] : [h('p', { class: 'quiet' }, count(l.length)),
        ...l.slice(at, at + 3).map(e => { const r = web.row(e.id), text = scripts(e.line, { mark: web.marks(e.line, w.ur), split: true }); spoken(text, e, shown.signal); return h('div', { class: 'panel' }, text, bar(e.id, e.start, e.end, { signal: shown.signal }), h('p', { class: 'quiet' }, r.who + ' · ', h('a', { href: `/r/${e.id}` }, r.name))) })])
    }
    if (l.length > 3) other.append(button(tr('Other examples'), () => { at = at + 3 < l.length ? at + 3 : 0; show(); d.scrollTop = 0 }))
    show()
  }).catch(() => box.replaceChildren(quiet('Hearing other people say it needs the internet the first time.')))
}
/** Marks each word in [box] as it's said in the example [e]. Its times come once it's played. */
function spoken(box, e, signal) {
  let mark = null
  sound.watch(p => {
    const now = p.id === e.id && p.from === e.start && p.to === e.end
    if (now && p.state === 'loading' && !mark) { mark = () => {}; fetched(e.id).then(() => { mark = follow(box, web.words(e.id, e.n)) }, () => { mark = null }) }
    mark?.(now && p.state === 'playing' ? p.at : undefined)
  }, signal)
}
/** What is known about a word's meaning: its entry [e] in the dictionary, once that's here, and what the app's own texts say. While the dictionary is [coming], nothing is said to be missing. */
function meaning(w, line, e, coming, onWord) {
  const m = web.meaning(w, line), only = web.settings().only, out = []
  if (e) {
    out.push(quiet(e.parts[0].kind)); if (e.head) out.push(quiet("It's a form of this word:"), scripts(e.head, { en: false }))
    if (e.rude) out.push(quiet("This word is rude. Know it, but don't say it."))
  }
  if (only) { if (m.simple) out.push(quiet('In simpler words'), scripts(m.simple), speak(m.simple)); else if (m.plainLine) out.push(quiet('The whole line, in simpler words'), scripts(m.plainLine), speak(m.plainLine)) }
  else {
    if (m.english) out.push(h('p', { lang: 'en' }, h('b', {}, m.english)))
    if (e) e.parts.forEach((p, i) => { if (i) out.push(quiet(p.kind)); out.push(p.senses.length > 1 ? h('ol', { lang: 'en' }, p.senses.map(s => h('li', {}, s))) : h('p', { lang: 'en' }, p.senses[0])) })
    else if (m.english) {}
    else if (m.part) out.push(quiet("It's part of"), scripts(m.part), speak(m.part))
    else if (m.phrase) out.push(quiet('The same word in a phrase'), scripts(m.phrase), speak(m.phrase))
    if (m.lineEnglish) out.push(quiet('The whole line means'), h('p', { lang: 'en' }, m.lineEnglish))
  }
  if (e?.twins?.length || e?.same?.length) {
    out.push(quiet('Also said'))
    if (e.twins?.length) {
      out.push(quiet('Across Hindi and Urdu'))
      out.push(h('div', { class: 'twins' }, e.twins.map(t => onWord
        ? h('button', { class: 'twin', type: 'button', onclick: () => onWord(t.line) }, h('span', { class: 'band' }, tr(t.band)), scripts(t.line, { en: false }))
        : h('span', { class: 'twin' }, h('span', { class: 'band' }, tr(t.band)), scripts(t.line, { en: false })))))
    }
    if (e.same?.length) out.push(e.same.map(l => scripts(l, { en: false })))
  }
  if (e?.ours) out.push(quiet('This entry was written for the app and nobody has checked it yet.'))
  return out.length ? h('div', { class: 'panel' }, out) : coming ? quiet('One moment…') : quiet('There is no meaning for this word here yet. Guess it from the lines below.')
}

// ---- Settings, offline and backups.
// ---- Reading lessons, in either script.
let script = null   // the one the list shows, if the learner has picked one
const inScript = (lang, text, cls) => h('p', { class: cls, lang: LANG[lang], dir: lang === 'ur' ? 'rtl' : 'ltr' }, text)
const speak = (line, id = 'word') => voice.can() && button(tr('Listen'), () => voice.say(id, [line]), 'tonal listen', 'play')
// A lesson's page says for itself how its voice fares, so what it reads goes under a name of its own.
const inLesson = line => speak(line, 'lesson')
/** What a lesson's page says about the voice: that it works online, or that it didn't play. With no voice left, [mute] is called then. To be made once the page is up. */
function voiceNotes(mute) {
  const online = quiet(ONLINE), silent = quiet("The voice didn't play. You can read it instead.")
  // These pages are long. What turns up later goes by the button that stays in reach; what is so from the start is read first, at the top.
  // The place by the button is there from the start, empty, so that what is put in it is read out.
  const notes = h('div', { class: 'notes', role: 'status' })
  root.querySelector('.bottom > div').prepend(notes)
  if (voice.online()) root.querySelector('main').prepend(online)
  voice.watch(p => {
    const lost = p.id === 'lesson' && p.state === 'failed'
    if (!lost) return silent.remove()
    if (!online.isConnected && voice.online()) notes.prepend(online)   // asked only now: asking lets the next reading go out
    if (voice.can()) return notes.append(silent)
    // Nothing more will be sent, so that it failed goes first, where the capped box shows it.
    notes.prepend(silent); notes.scrollTop = 0
    root.querySelectorAll('.listen').forEach(b => b.remove()); mute?.()
  }, view.signal)
}
async function lessons() {
  const mine = here(); await Promise.allSettled([loadLessons(), loadPhrases()]); if (mine !== here()) return
  if (!web.hasLessons()) return page({ title: tr('Reading'), back: '/' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => lessons(), 'main'))
  const s = script ??= web.reading(), pick = (id, name, lang) => chip(name, s === id, () => { script = id; lessons() }, lang)
  page({ title: tr('Reading') }, h('h2', {}, tr('Learn to read')), h('div', { class: 'row' }, pick('deva', 'देवनागरी', 'hi'), pick('script', 'نستعلیق', 'ur')),
    quiet('You already know these words by ear. Learn to recognise them on the page, a few letters at a time.'),
    wholeCard(s),
    h('ul', { class: 'list' }, web.lessons(s).map(l => h('li', {}, h('a', { class: 'card', href: `/reading/${s}-${l.index}` }, h('b', {}, `${l.index + 1}. ${l.title}`), inScript(s === 'deva' ? 'hi' : 'ur', l.sample, 'face small'),
      l.letters && [h('span', { class: 'quiet' }, tr('New letters:')), inScript(s === 'deva' ? 'hi' : 'ur', l.letters)], l.done && h('span', { class: 'fit' }, tr('Done')))))))
}
const WRITING = [k('Trace it with your finger, saying its sound'), k('Write it from memory'), k('How close is it?')]
async function lesson(id = '') {
  const mine = here(), [s, n] = id.split('-'); await Promise.allSettled([loadLessons(), voice.ready()]); if (mine !== here()) return
  if (!web.hasLessons()) return page({ title: tr('Reading'), back: '/reading' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => lesson(id), 'main'))
  const l = ['deva', 'script'].includes(s) && web.lesson(s, Number(n)); if (!l) return lost()
  script = s
  const top = { title: l.title, back: '/reading' }, [time, to] = timed(), tasks = [...l.tasks], mix = a => a.map(x => [Math.random(), x]).sort((x, y) => x[0] - y[0]).map(x => x[1])
  let count = 0, wrong = 0
  const parts = w => h('div', { class: 'panel' }, h('div', { class: 'row', dir: l.written === 'ur' ? 'rtl' : 'ltr' }, w.parts.map(p => h('div', {}, inScript(l.written, p.piece, 'face small'), p.sound && inScript(l.plain, p.sound)))), inScript(l.written, w.written, 'face small'), inScript(l.plain, w.plain), inLesson(w.line))
  function meet() {
    page({ ...top, progress: 0, bottom: button(tr('Start reading'), () => to(ask), 'main') }, l.tip && h('div', { class: 'panel soft' }, h('p', {}, l.tip)), mute(),
      l.letters.map(x => h('div', { class: 'panel' }, inScript(l.written, x.glyph, 'face'), x.desc ? h('p', {}, x.desc) : inScript(l.plain, x.sound), x.word && [inScript(l.written, x.word.written, 'face small'), inScript(l.plain, x.word.plain), inLesson(x.word.line)],
        x.shapes && [quiet(x.shapes.length === 3 ? 'At the start, in the middle, at the end' : 'Alone, and after another letter'), inScript('ur', x.shapes.join('\u00a0\u00a0\u00a0 '), 'face small')])),
      l.letters.length ? [h('h2', {}, tr('Run the sounds together')), l.words.slice(0, 3).map(parts)] : l.words.map(parts))
    voiceNotes()
  }
  function ask() {
    const t = tasks[0]; if (!t) return end()
    if (t.kind === 'WRITE') return write(t)
    if (t.kind === 'SPELL') return spell(t)
    const ear = t.kind === 'HEAR' && voice.can(), lang = t.kind === 'HEAR' ? l.written : l.plain, verdict = h('p', { role: 'status' }), after = h('div', { class: 'part' }), face = h('div', { class: 'panel' })
    let picked = null
    const next = button(tr('Next'), () => { tasks.shift(); if (picked !== t.right) tasks.splice(Math.min(3, tasks.length), 0, t); count++; to(ask) }, 'main'); next.disabled = true
    const choices = mix(t.options).map(o => h('button', { type: 'button', class: 'choice', lang: LANG[lang], dir: lang === 'ur' ? 'rtl' : 'ltr', onclick: e => {
      if (picked != null) return; picked = o; next.disabled = false; if (o !== t.right) wrong++
      for (const b of choices) { const right = b.value === t.right; if (right || b === e.currentTarget) { b.classList.add(right ? 'right' : 'wrong'); b.append(h('i', { 'aria-hidden': 'true' }, right ? '✓' : '✗')) } b.setAttribute('aria-disabled', 'true') }
      verdict.textContent = o === t.right ? tr("Yes, that's it.") : tr('Not quite. The right one has a tick.')
      if (!t.word) return; web.answered(t.word.written, o === t.right); if (o !== t.right) after.append(parts(t.word)); if (voice.can()) voice.say('lesson', [t.word.line])
    } }, o)); for (const b of choices) b.value = b.textContent
    const seen = () => inScript(l.plain, t.word.plain, 'face')
    const question = quiet(t.kind === 'LETTER' ? 'Which sound is this?' : t.kind === 'READ' ? 'What does this say?' : ear ? 'Which one did you hear?' : 'Which one is this?'), shown = t.kind !== 'HEAR' ? inScript(l.written, t.face, 'face') : ear ? inLesson(t.word.line) : seen()
    face.append(question, shown)
    page({ ...top, progress: 100 * count / (count + tasks.length), bottom: next }, face, h('div', { class: 'list' }, choices), verdict, after)
    // With no voice to hear it from, a listening question not yet answered shows the sound instead.
    voiceNotes(() => { if (!ear || picked != null || face.querySelector('.face')) return; question.textContent = tr('Which one is this?'); shown.remove(); question.after(seen()) })
    if (ear) voice.say('lesson', [t.word.line])
  }
  /** A new letter written by hand: over the model first, then from memory. The learner compares; nothing is marked. */
  function write(t) {
    // 0 traces, 1 writes from memory, 2 compares. A point is kept from the pad's middle, in pad heights, so it stays by the model when the pad changes size.
    let stage = 0, strokes = [], pointer = null
    const canvas = h('canvas', { role: 'img', tabindex: -1, 'aria-label': tr('Writing area') }), pen = canvas.getContext('2d')
    const model = h('p', { class: 'model', lang: LANG[l.written], dir: l.written === 'ur' ? 'rtl' : 'ltr' }, t.glyph), pad = h('div', { class: 'pad' }, canvas), title = h('h2')
    const draw = () => {
      const w = canvas.clientWidth, tall = canvas.clientHeight, dense = devicePixelRatio || 1, W = Math.round(w * dense), H = Math.round(tall * dense)
      if (canvas.width !== W || canvas.height !== H) { canvas.width = W; canvas.height = H }
      pen.setTransform(dense, 0, 0, dense, 0, 0); pen.clearRect(0, 0, w, tall)
      pen.strokeStyle = pen.fillStyle = getComputedStyle(canvas).color; pen.lineWidth = 9; pen.lineCap = pen.lineJoin = 'round'
      for (const points of strokes) {
        const at = points.map(([x, y]) => [w / 2 + x * tall, tall / 2 + y * tall])
        pen.beginPath()
        if (at.length === 1) { pen.arc(...at[0], pen.lineWidth / 2, 0, 2 * Math.PI); pen.fill() } else { for (const p of at) pen.lineTo(...p); pen.stroke() }
      }
    }
    const buttons = () => {
      main.disabled = stage < 2 && !strokes.length
      clear.classList.toggle('hide', stage === 2 || !strokes.length)
    }
    const show = () => {
      title.textContent = tr(WRITING[stage])
      if (stage === 1) model.remove(); else pad.prepend(model)
      main.textContent = stage === 0 ? tr('Now from memory') : stage === 1 ? tr('Compare') : tr('Next')
      skip.classList.toggle('hide', stage === 2); again.classList.toggle('hide', stage !== 2)
      buttons(); draw()
    }
    const turn = to => { stage = to; pointer = null; if (to !== 2) strokes = []; show(); (to === 2 ? main : canvas).focus({ preventScroll: true }) }
    const main = button('', () => { if (stage < 2) return turn(stage + 1); tasks.shift(); count++; to(ask) }, 'main')
    const skip = button(tr('Skip writing'), () => { for (let i = tasks.length; i--;) if (tasks[i].kind === 'WRITE') tasks.splice(i, 1); count++; to(ask) }, 'skip')
    const again = button(tr('Write it again'), () => turn(0))
    // The button that had the focus goes, and the pad is where to go on.
    const clear = button(tr('Clear'), () => { strokes = []; pointer = null; buttons(); draw(); canvas.focus({ preventScroll: true }) })
    const point = e => { const r = canvas.getBoundingClientRect(); return [(e.clientX - r.left - r.width / 2) / r.height, (e.clientY - r.top - r.height / 2) / r.height] }
    canvas.addEventListener('pointerdown', e => {
      if (stage === 2 || pointer !== null || e.button) return
      e.preventDefault(); pointer = e.pointerId; canvas.setPointerCapture(pointer); strokes.push([point(e)]); buttons(); draw()
    })
    canvas.addEventListener('pointermove', e => { if (e.pointerId === pointer) { strokes[strokes.length - 1].push(point(e)); draw() } })
    for (const end of ['pointerup', 'pointercancel', 'lostpointercapture']) canvas.addEventListener(end, e => { if (e.pointerId === pointer) pointer = null })
    const urdu = l.written === 'ur'
    page({ ...top, progress: 100 * count / (count + tasks.length), bottom: [main, skip, again] }, h('div', { role: 'status' }, title), t.desc ? h('p', {}, t.desc[0].toUpperCase() + t.desc.slice(1)) : inScript(l.plain, t.sound),
      pad, h('div', { class: 'row' }, clear), quiet(urdu ? 'Write from right to left, and add the dots last.' : 'Write from left to right, and draw the line on top last.'))
    show()
    const sized = new ResizeObserver(draw); sized.observe(canvas); view.signal.addEventListener('abort', () => sized.disconnect())
  }
  /** A word heard, spelt piece by piece. Each right piece joins on, so the word can be seen taking shape. */
  function spell(t) {
    const w = t.word, built = h('p', { class: 'face built', role: 'status', lang: LANG[l.written], dir: l.written === 'ur' ? 'rtl' : 'ltr' }, '…'), verdict = h('p', { role: 'status' }), after = h('div', { class: 'part' })
    let used = 0, slips = 0
    const next = button(tr('Next'), () => { tasks.shift(); if (slips) tasks.splice(Math.min(3, tasks.length), 0, t); count++; to(ask) }, 'main'); next.disabled = true
    const tiles = mix(t.tiles).map(x => h('button', { type: 'button', class: 'letter', lang: LANG[l.written], onclick: e => {
      const tile = e.currentTarget
      // A two-word entry keeps its space on the letter before it, which the tile doesn't show.
      if (x.piece.trim() !== t.pieces[used].trim()) {
        if (!slips++) wrong++
        for (const b of tiles) b.classList.toggle('wrong', b === tile)
        verdict.textContent = tr('Not that one yet. Listen for the next sound.'); return
      }
      verdict.textContent = ''; built.textContent = t.pieces.slice(0, ++used).join('')
      for (const b of tiles) b.classList.remove('wrong')
      tile.remove()
      const done = used === t.pieces.length
      if (done) { for (const b of tiles) b.disabled = true; next.disabled = false; web.answered(w.written, !slips); if (slips) after.append(parts(w)); if (voice.can()) voice.say('lesson', [w.line]) }
      // The button that had the focus has gone.
      ;(done ? next : tiles.find(b => b.isConnected)).focus({ preventScroll: true })
    } }, x.face))
    page({ ...top, progress: 100 * count / (count + tasks.length), bottom: next }, h('div', { class: 'panel' }, quiet('Spell the word'), inScript(l.plain, w.plain, 'face small plain'), inLesson(w.line), built),
      h('div', { class: 'row letters', dir: l.written === 'ur' ? 'rtl' : 'ltr' }, tiles), verdict, after)
    voiceNotes()
    if (voice.can()) voice.say('lesson', [w.line])
  }
  function end() {
    web.finished(s, n)
    page({ ...top, progress: 100, bottom: link(tr('Finish'), '/reading', 'main') }, h('h2', {}, wrong ? tr('Finished, with %d to look at again', wrong) : tr('Everything right first time')),
      l.words.map(w => h('div', { class: 'panel' }, inScript(l.written, w.written, 'face small'), inScript(l.plain, w.plain))))
  }
  leave = time; meet()
}

function wholeCard(s) {
  const c = web.linesCard(s)
  return h('a', { class: 'card', href: `/reading/lines-${s}` }, h('b', {}, tr('Read whole lines')), h('span', { class: 'quiet' }, tr(c.ready ? "Four lines made only of letters you've met" : "Four short lines. After more lessons they'll use only letters you've met.")), c.done && h('span', { class: 'fit' }, tr('Done')))
}
const ROUND = [k('Read it aloud, then check yourself.'), k('Once more, a little smoother.'), k("Last time, the way you'd say it to a friend.")]
/** Whole lines in one script, each read aloud a few times: once slowly, with something to check against, and then for flow. */
async function wholeLines(s) {
  const mine = here(); await Promise.allSettled([loadLessons(), loadPhrases(), voice.ready()]); if (mine !== here()) return
  if (!web.hasLessons() || !web.hasPhrases()) return page({ title: tr('Read whole lines'), back: '/reading' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => wholeLines(s), 'main'))
  if (!['deva', 'script'].includes(s)) return lost()
  script = s
  const { rounds, lines } = web.wholeLines(s), lang = s === 'deva' ? 'hi' : 'ur', top = { title: tr('Read whole lines'), back: '/reading' }, [time, to] = timed(), took = lines.map(() => [])
  let at = 0, round = 1
  const onward = () => { at++; round = 1; to(read) }, again = () => { round++; to(read) }
  function read() {
    const x = lines[at]; if (!x) return end()
    const since = performance.now(), checks = h('div', { class: 'part' }), keys = h('div', { class: 'play' })
    const check = button(tr(round === 1 ? 'Check' : "I've read it"), () => {
      took[at].push((performance.now() - since) / 1000)
      const other = ['ur', 'hi', 'ro', 'en'].filter(o => x.other[o])
      checks.append(h('p', { class: 'quiet times', dir: 'ltr' }, took[at].map(t => web.clock(t)).join(' → ')), inLesson(x.line) || '',
        h('div', { class: 'panel checks' }, h('div', { class: 't big' }, other.map(o => h('p', { class: o, lang: LANG[o] || 'en', dir: o === 'ur' ? 'rtl' : 'ltr' }, x.other[o])))))
      const main = button(tr(round < rounds ? 'Read it again' : 'Next line'), round < rounds ? again : onward, 'main')
      keys.replaceChildren(main, ...round < rounds ? [button(tr('Next line'), onward)] : [])
      // The button that had the focus has gone.
      main.focus({ preventScroll: true })
      if (voice.can()) voice.say('lesson', [x.line])
    }, 'main')
    keys.append(check)
    page({ ...top, progress: 100 * (at + (round - 1) / rounds) / lines.length, bottom: keys }, mute(), quiet(ROUND[round - 1]), h('div', { class: 'panel' }, inScript(lang, x.written, 'face small line')), checks)
    voiceNotes()
  }
  function end() {
    web.finished('lines', s)
    // Only lines read all the way through can be compared.
    const whole = took.filter(t => t.length === rounds), sum = i => web.clock(whole.reduce((n, t) => n + t[i], 0))
    page({ ...top, progress: 100, bottom: link(tr('Finish'), '/reading', 'main') }, h('h2', {}, tr('Lines read: %d', lines.length)),
      whole.length > 0 && h('p', {}, tr('First reading %s, last reading %s', sum(0), sum(rounds - 1))), quiet('Reading the same lines again is what makes reading quick.'))
  }
  leave = time; read()
}

// ---- Videos on YouTube, and the clips a learner keeps from them.
const span = c => h('b', { dir: 'ltr' }, `${web.clock(c.from)} – ${web.clock(c.to)}`), own = text => text && h('p', { dir: 'auto' }, text)
async function videos() {
  const mine = here(); try { await loadShows() } catch { return mine === here() && page({ title: tr('Clips from YouTube'), back: '/' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => videos(), 'main')) } if (mine !== here()) return
  const q = new URLSearchParams(location.search), one = web.video('https://youtu.be/' + q.get('v'))
  if (one) return video(one.id, Math.min(Math.max(parseInt(q.get('t')) || 0, 0), 99999))
  const wrong = h('p', { class: 'quiet hide', role: 'alert' }, tr("That isn't a link to one video on YouTube.")), text = h('input', { type: 'text', inputmode: 'url', dir: 'ltr', autocomplete: 'off', oninput: () => wrong.classList.add('hide') })
  const scenes = web.scenes('')
  page({ title: tr('Clips from YouTube') }, h('h2', {}, tr('Learn from any video on YouTube')), quiet('Paste a link. Then keep the sentences you like.'),
    h('form', { class: 'panel', onsubmit: e => { e.preventDefault(); const l = web.video(text.value); if (l) go(`/videos?v=${l.id}&t=${l.at}`); else wrong.classList.remove('hide') } }, h('label', {}, tr('Link to a video'), text), wrong, h('button', { class: 'main' }, tr('Go to this video'))),
    scenes.length > 0 && [h('h2', {}, tr('Your clips')), h('ul', { class: 'list' }, scenes.map(c => h('li', {}, h('a', { class: 'card', href: `/videos?v=${c.video}&t=${Math.floor(c.from)}` }, h('b', {}, c.title), span(c), own(c.ask || c.note)))))],
    quiet('How hard each one is, is our guess from what it is. Nobody here has listened to judge.'),
    PHASES.slice(3, 6).map(([num, title]) => {
      const list = web.shows().filter(v => v.phase === +num).sort((a, b) => (b.matches ? 1 : 0) - (a.matches ? 1 : 0))
      return list.length > 0 && [h('h2', {}, tr('Level %d: %s', +num, tr(title))), h('ul', { class: 'list' }, list.map(v => h('li', {}, h('a', { class: 'card', href: `/videos?v=${v.video}` }, h('b', {}, v.title), h('span', { class: 'quiet' }, v.sub), v.notes && h('span', { class: 'quiet' }, v.notes)))))]
    }).filter(Boolean))
}
/** One video. Nothing of it is asked for until the learner taps the button that says who will see it. */
async function video(id, at) {
  const mineUrl = location.href; try { await loadShows() } catch { } if (mineUrl !== location.href) return
  const show = web.shows().find(v => v.video === id), signal = coming.signal, box = h('div', { class: 'tube hide' }), offer = h('section', { class: 'panel' }), rest = h('div', { class: 'part' })
  const outside = () => h('a', { href: web.outside(id, at), target: '_blank', rel: 'noopener noreferrer', onclick: () => p?.rest() }, tr('Open it on YouTube instead'))
  let p = null, from = null, to = null, shown = 0, done = false, name = web.scenes(id)[0]?.named || '', ask = '', note = '', visit = null
  signal.addEventListener('abort', () => visit?.abort())
  function start() {
    visit?.abort(); visit = new AbortController(); shown = 0; box.classList.remove('hide')
    offer.replaceChildren(quiet('One moment…'), outside())
    p = watch(box, id, at, app() === 'en' ? '' : app(), tell, visit.signal); draw(); box.scrollIntoView({ block: 'nearest' })
  }
  function tell(x) {
    if (x.problem && !shown) {
      shown = x.problem; visit.abort(); p = null; box.classList.add('hide'); rest.replaceChildren()
      return offer.replaceChildren(h('p', { role: 'alert' }, h('b', {}, web.problem(x.problem))), x.problem !== 100 && button(tr('Try again'), start, 'edge') || '', outside())
    }
    if (x.ready && offer.childElementCount > 1) { offer.replaceChildren(outside()); draw() }
    first.disabled = !x.ready; last.disabled = !x.ready || from == null || x.at - from < 1
  }
  const first = button(tr('Start here'), () => { from = p.at; to = null; done = false; draw() }, 'edge'), last = button(tr('Stop here'), () => { to = p.at; p.rest(); draw() }, 'edge'), box2 = h('div', { class: 'part' })
  const shift = (label, get, by) => h('div', { class: 'row' }, h('span', { class: 'grow' }, label, ' ', h('bdi', {}, web.clock(get))), button('−', () => by(-1), 'tonal'), button('+', () => by(1), 'tonal'))
  const moved = (row, label) => { const [less, more] = row.querySelectorAll('button'); less.setAttribute('aria-label', tr('%s, one second earlier', label)); more.setAttribute('aria-label', tr('%s, one second later', label)); return row }
  const field = (label, value, on, tag = 'input') => { const e = h(tag, { dir: 'auto', ...tag === 'input' ? { type: 'text' } : { rows: 2 }, oninput: () => on(e.value) }); e.value = value; return h('label', {}, label, e) }
  function draw() {
    const mine = web.scenes(id), ends = [tr('The start'), tr('The end')]
    box2.replaceChildren(...[from == null && quiet('When you hear something worth learning, mark where it starts and where it stops. One or two sentences is best.'), from != null && to == null && h('p', { class: 'quiet', role: 'status' }, tr('Starts at %s. Now let it play, and tap Stop here.', web.clock(from))),
      ...from != null && to != null ? [moved(shift(ends[0], from, d => { from = Math.min(Math.max(from + d, 0), to - 1); draw() }), ends[0]), moved(shift(ends[1], to, d => { to = Math.min(Math.max(to + d, from + 1), Math.max(p.length, to)); draw() }), ends[1]),
        button(tr('Play just this clip'), () => p.play(from, to), 'edge', 'play'), !show && field(tr('A name for this video, if you like'), name, x => name = x),
        field(tr('A question to ask yourself later, if you like'), ask, x => ask = x), field(tr('What was said, in your own words, if you like'), note, x => note = x, 'textarea'),
        button(tr('Keep this clip'), () => { web.keep(id, from, to, show ? show.key : name, ask, note); from = to = null; ask = note = ''; done = true; draw() }, 'main')] : [],
      done && h('p', { class: 'quiet', role: 'status' }, tr('Kept in this browser. For reviews that come back on the right day, take it to the Android app with a backup.'))].filter(Boolean))
    const ready = !!p?.ready; if (from == null || to != null) last.disabled = true
    rest.replaceChildren(...[ready && h('section', { class: 'panel' }, h('h3', {}, tr('Keep a clip')), h('div', { class: 'row' }, first, last), box2),
      mine.length > 0 && h('h2', {}, tr('Your clips from this video')), ...mine.map(c => {
        const e = h('section', { class: 'panel' }, span(c), own(c.ask), own(c.note)), usual = h('div', { class: 'row' }, ready && button(tr('Play just this clip'), () => p.play(c.from, c.to), 'edge', 'play'),
          button(tr('Remove this clip'), () => usual.replaceWith(h('div', { class: 'part' }, h('p', {}, h('b', {}, tr('Remove this clip?')), ' ', tr('What you wrote about it goes too. The video stays on YouTube.')), h('div', { class: 'row' }, button(tr('Remove'), () => { web.drop(c.id); draw() }, 'danger edge'), button(tr('Cancel'), draw))))))
        e.append(usual); return e })].filter(Boolean))
  }
  offer.append(button(tr('Watch it here. YouTube will see your visit'), start, 'main', 'play'), quiet('Nothing comes from YouTube until you tap. Then its own player opens here, and YouTube and Google learn your internet address and what you watch. They may show ads.'), outside(),
    quiet("Guftagu uses YouTube API Services. By playing a video you agree to YouTube's terms."), h('div', { class: 'row' }, out(tr("YouTube's terms"), web.terms), out(tr("Google's privacy policy"), web.google)))
  first.disabled = last.disabled = true; draw()
  const slow = web.watching().find(v => v.video === id)
  page({ title: show?.title || slow?.title || web.scenes(id)[0]?.title || tr('A video from YouTube'), back: slow ? '/watching' : '/videos', ...slow && { bottom: button(tr("I've watched it"), () => { web.finished('watch', id); go('/watching') }, 'main') } }, show && h('p', {}, show.sub), show?.notes && quiet(show.notes), offer, slow && quiet("If you followed most of it, it's right for you. If not, watch it again another day: the second time is much easier."), rest, quiet("The video isn't ours, nobody here has checked it, and it may be taken down one day."))
  root.querySelector('.top').after(box)
}

let settingsOpen = false   // Shut until asked for, so that You opens on how the learner is getting on.
function you() {
  const s = web.settings(), again = () => { const y = scrollY; you(); scrollTo(0, y) }
  const file = h('input', { type: 'file', accept: '.json,application/json', class: 'sr', 'aria-label': tr('Restore'), onchange: async () => { const f = file.files[0]; file.value = ''; if (f) sure(await f.text()) } })
  function sure(json) {
    const d = h('dialog', { 'aria-label': tr('Replace progress?'), onclose: () => d.remove() }, h('div', {}, h('h2', {}, tr('Replace progress?')), h('p', {}, tr('Merge combines both devices and keeps your current settings. Replace overwrites everything in this browser.')),
      h('div', { class: 'row' },
        button(tr('Merge'), async () => { d.close(); try { web.merge(json); web.welcomed(); await tongues(); again(); said(tr('Backup merged.')) } catch { said(tr("That file isn't a Guftagu backup. Nothing was changed.")) } }, 'tonal'),
        button(tr('Replace'), async () => { d.close(); try { web.restore(json); web.welcomed(); await tongues(); again(); said(tr('Backup restored.')) } catch { said(tr("That file isn't a Guftagu backup. Nothing was changed.")) } }, 'edge'),
        button(tr('Keep current'), () => d.close()))))
    document.body.append(d); d.showModal()
  }
  async function download(f) {
    // An iPhone's Home Screen apps can't download, but can hand a file on.
    if (apple && navigator.canShare?.({ files: [f] })) return navigator.share({ files: [f] }).catch(() => {})
    const url = URL.createObjectURL(f); h('a', { href: url, download: f.name }).click(); setTimeout(() => URL.revokeObjectURL(url), 1e4)
  }
  const save = () => download(new File([web.export()], 'guftagu-backup.json', { type: 'application/json' }))
  const saveCsv = () => download(new File([web.exportWordsCsv()], 'guftagu-words.csv', { type: 'text/csv;charset=utf-8' }))
  const kept = [...off.kept].filter(i => web.has(i)), size = kept.reduce((n, i) => n + web.row(i).bytes, 0), set = x => () => { web.show(x, !web.settings()[x]); again() }
  const streak = web.streak(), heard = web.heard(), wordsKept = web.keptWords().length
  const phaseRow = PHASES.find(([num]) => +num === s.phase)
  page({ title: tr('You'), back: null },
    h('section', { class: 'panel soft' },
      h('h3', {}, tr('Your learning')),
      h('p', {}, [tr('%d days in a row', streak), tr('%d heard', heard), tr('Kept: %d', wordsKept)].join(' · ')),
      phaseRow && quiet('Level %d: %s', +phaseRow[0], tr(phaseRow[1])),
      web.play.offer().try && h('p', {}, tr("Think you're ready for the next level?")), h('div', { class: 'row' }, web.play.offer().try && link(tr('Take the short check'), '/check', 'edge'), link(tr('Check by ear'), '/placement', 'edge'))),
    h('details', { id: 'settings', open: settingsOpen, ontoggle: e => { settingsOpen = e.target.open } }, h('summary', {}, tr('Settings')),
    h('section', { class: 'panel' }, h('h3', {}, tr('Learning path')), h('h4', {}, tr('Where on the Hindi–Urdu spectrum?')), h('div', { class: 'row' }, SPECTRA.map(([stop, label]) => chip(tr(label), s.spectrum === +stop, () => { web.spectrum(+stop); again() }))), quiet(SPECTRA.find(([stop]) => +stop === s.spectrum)?.[2] ?? ''),
      h('h4', {}, tr('Where are you starting from?')), h('div', { class: 'row' }, PHASES.map(([num, title]) => chip(tr('Level %d: %s', +num, tr(title)), s.phase === +num, () => { web.phase(+num); again() }))),
      h('h4', {}, tr('How well do you speak now?')), h('div', { class: 'row' }, LEVELS.map(([l], i) => chip(tr(l), s.level === i + 1, () => { web.level(i + 1); again() }))), quiet('A first guess is enough. The app adjusts as you go.')),
    h('section', { class: 'panel' }, h('h3', {}, tr('Practice & voice')),
      h('label', { class: 'tick' }, h('input', { type: 'checkbox', checked: s.listenOnly, onchange: e => { web.listenOnly(e.target.checked); again() } }), h('span', {}, h('b', {}, tr('Listening-only start')), h('br'), h('span', { class: 'quiet' }, tr('Just listen and understand at first, with no speaking or flashcard drills on Today. Everything stays open in the Library.')))),
      h('label', { class: 'tick' }, h('input', { type: 'checkbox', checked: s.alone, onchange: e => { web.alone(e.target.checked); again() } }), h('span', {}, h('b', {}, tr('I have nobody to practise with')), h('br'), h('span', { class: 'quiet' }, tr('Today leaves out what takes two people.')))),
      h('h4', {}, tr('How you speak of yourself')), me(() => {}), quiet('Hindi and Urdu verbs change with who is speaking.')),
    h('section', { class: 'panel' }, h('h3', {}, tr('Reading & display')), h('h4', {}, tr('Show the words in')), h('div', { class: 'row' }, chip('देवनागरी', s.hi, set('hi'), 'hi'), chip('نستعلیق', s.ur, set('ur'), 'ur'), !s.only && chip(tr('Roman'), s.ro, set('ro'))),
      h('label', { class: 'tick' }, h('input', { type: 'checkbox', checked: s.scenePics, onchange: e => { web.scenePics(e.target.checked); again() } }), h('span', {}, h('b', {}, tr('Show scene pictures')), h('br'), h('span', { class: 'quiet' }, tr('Illustrations for stories, conversations and recordings.')))),
      h('label', { class: 'tick' }, h('input', { type: 'checkbox', checked: s.only, onchange: async e => { web.only(e.target.checked); await tongues().catch(() => {}); again() } }), h('span', {}, h('b', {}, tr('No English')), h('br'), h('span', { class: 'quiet' }, tr('No English and no roman letters anywhere'))))),
    off.can && h('section', { class: 'panel' }, h('h3', {}, tr('Without the internet')), kept.length ? [h('p', {}, `${count(kept.length)} · ${mb(size)}`), quiet('They play without the internet.'), button(tr('Remove them all'), async () => { await off.drop(kept); again() }, 'edge')] : quiet('Keep a recording, or a whole theme, with the button at the end of its page. Then it plays without the internet.')),
    h('section', { class: 'panel' }, h('h3', {}, tr('Backup')), quiet('Your progress stays on this device. Save or link a file in Google Drive, iCloud Drive, or Files to back up and sync across devices — no account needed.'), apple && !installed() && quiet('Safari may clear your progress if you stay away for a week. Add Guftagu to the Home Screen to keep it: tap Share, then Add to Home Screen.'),
      h('div', { class: 'row' }, button(tr('Save backup'), save, 'edge'), button(tr('Restore'), () => file.click(), 'edge'), button(tr('Export words'), saveCsv, 'edge')), file),
    h('section', { class: 'panel' }, h('h3', {}, tr('Send feedback')), quiet('Spot a typo, bad audio, or an idea? Tell us in a tap, with no account.'),
      queuedFeedbackCount() > 0 && quiet('Saved — will send when online.'),
      h('div', { class: 'row' }, button(tr('Send feedback'), () => feedbackModal({ kind: 'app', target: 'settings' }, () => again()), 'edge'),
        (hasSentFeedback() || queuedFeedbackCount() > 0) && button(tr('Delete what I sent'), async () => {
          const res = await deleteFeedback()
          if (res.ok) { said(tr('What you sent has been deleted.')); again() }
          else said(tr('Check the connection and try again.'))
        }, 'danger'))),
    h('section', { class: 'panel' }, h('h3', {}, tr('Privacy')), quiet('No account, no cookies and no tracking.'), quiet('Only a YouTube video you choose to play comes from someone else.'), out(tr('Privacy policy'), PRIVACY)), h('section', { class: 'panel' }, credits())))
}
const lost = () => page({ title: tr("This page isn't here") }, h('p', {}, tr('The link may be old, or the recording may have been taken out.')), link(tr('Go to the start'), '/', 'main'))

// ---- Getting about.
let leave = null   // what to do on the way out of a recording
let drawing = ''   // the address of the page last asked for
addEventListener('pagehide', () => { voice.stop(); leave?.() })
// ---- Local-only private recording studio (IndexedDB, zero network uploads).
/** Somebody's recording in [audio], where one tap puts the place it has reached on the list to ask more about. */
function askHere(st, audio) {
  const own = web.mine, count = h('p', { class: 'quiet', role: 'status' }), from = own.askedHere(st.id).origin, add = button(tr('Ask more about this'), () => { own.askHere(st.id, audio.currentTime); show() }, 'edge')
  const show = () => { const n = own.askedHere(st.id).count; count.replaceChildren(...n ? [tr('On your list from this recording: %d', n), ' ', h('a', { href: '/askmore' }, tr('What to ask more about'))] : []) }
  const look = () => { add.disabled = !(audio.currentTime > 0) }; audio.addEventListener('timeupdate', look); look(); show()
  return [audio, add, count, from && h('a', { class: 'card', href: `/askmore?n=${from.key}` }, h('b', {}, tr('This came from another story')), h('span', { class: 'quiet', dir: 'auto' }, from.source))]
}
/** Pairing with a learner's phone (pair.js), for whoever helps them. */
async function pairPage() {
  const at = here(), signal = coming.signal, m = await import(A.pair).catch(() => null)
  if (at !== here() || signal.aborted) return
  if (!m) return page({ title: 'Guftagu' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), pairPage, 'main'))
  // Whoever comes here from a link has never been asked which language they read.
  const tongue = again => !web.settings().welcomed && h('div', { class: 'row tongues', role: 'group', 'aria-label': 'Language · भाषा · زبان' }, [['en', 'English'], ['hi', 'हिन्दी'], ['ur', 'اردو']].map(([l, name]) => chip(name, app() === l, async () => { web.reads(l === 'hi', l === 'ur', l !== 'en'); await tongues().catch(() => {}); again() }, l)))
  m.default({ tr, quiet, page: (...a) => { const s = coming.signal; page(...a); return s }, button, chip, said, wasm: A.pairwasm, script: () => web.settings().hi || !web.settings().ur ? 'hi' : 'ur', studio: () => import(A.studio), tongue })()
}
async function studioPage() {
  const mine = here(), signal = coming.signal
  const studio = await import(A.studio)
  if (mine !== here() || signal.aborted) return
  const urls = []
  const revokeAll = () => { while (urls.length) { try { URL.revokeObjectURL(urls.pop()) } catch {} } }
  let activeRec = null, activeStream = null, activeAudio = null
  const stopAudio = () => { if (activeAudio) { try { activeAudio.pause(); activeAudio.src = '' } catch {} activeAudio = null } }
  const stopRec = () => { if (activeRec && activeRec.state !== 'inactive') { try { activeRec.stop() } catch {} } activeRec = null; activeStream?.getTracks().forEach(t => t.stop()); activeStream = null }
  signal.addEventListener('abort', () => { stopRec(); stopAudio(); revokeAll() })

  let draftBlob = null, draftName = '', draftScript = web.settings().hindiFirst ? 'hi' : 'ur', recStory = false, status = ''
  const titleEl = h('input', { type: 'text', maxlength: '80', 'aria-label': tr('Story title'), placeholder: tr('Story title') })
  const speakerEl = h('input', { type: 'text', maxlength: '40', 'aria-label': tr('Speaker'), placeholder: tr('Speaker') })
  const textEl = h('textarea', { rows: '3', dir: 'auto', 'aria-label': tr('Transcript'), placeholder: tr('Transcript') })
  const fileEl = h('input', { type: 'file', accept: 'audio/*', 'aria-label': tr('Choose audio file') })
  const statusEl = h('p', { class: 'quiet', role: 'status' })
  const listBox = h('div', { class: 'play' })
  const draftBox = h('div', { class: 'play' })

  fileEl.addEventListener('change', () => {
    const f = fileEl.files?.[0]
    if (f) { draftBlob = f; draftName = f.name; status = ''; drawDraft() }
  })

  function drawDraft() {
    statusEl.textContent = status
    const parts = []
    if (draftBlob) {
      const u = URL.createObjectURL(draftBlob); urls.push(u)
      parts.push(h('p', { class: 'quiet' }, draftName || tr('Import audio')), h('audio', { controls: true, src: u }))
    }
    draftBox.replaceChildren(...parts)
  }

  async function toggleRecordStory() {
    if (recStory) { stopRec(); return }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true })
      const chunks = []
      activeStream = stream
      const mr = new MediaRecorder(stream)
      activeRec = mr
      recStory = true
      mr.ondataavailable = e => { if (e.data?.size) chunks.push(e.data) }
      mr.onstop = () => {
        recStory = false
        stream.getTracks().forEach(t => t.stop())
        if (signal.aborted) return
        const b = new Blob(chunks, { type: mr.mimeType || 'audio/webm' })
        if (b.size > 0) { draftBlob = b; draftName = ''; status = '' } else status = tr('Nothing was recorded this time.')
        recBtn.textContent = tr('Record a story')
        drawDraft()
      }
      recBtn.textContent = tr('Stop recording')
      mr.start()
    } catch {
      recStory = false
      status = tr('Could not open the microphone.')
      statusEl.textContent = status
    }
  }
  const recBtn = button(tr('Record a story'), toggleRecordStory, 'tonal', 'mic')

  async function drawStories() {
    stopAudio()
    const rows = (await studio.listStories()).filter(s => !s.about) // What is of a picture story is on a page of its own, and so is a talk about a recording.
    if (mine !== here() || signal.aborted) return
    web.mine.holds(rows.map(({ id, title, speaker, seconds, createdAt, apart, talk }) => ({ id, title, speaker, seconds, createdAt, apart: !!apart, talk })))
    const told = rows.filter(s => !s.talk)
    if (!told.length) {
      listBox.replaceChildren(quiet('No stories saved here yet.'))
      return
    }
    listBox.replaceChildren(...told.map(st => {
      const u = st.blob ? URL.createObjectURL(st.blob) : ''
      if (u) urls.push(u)
      const clarWord = h('input', { type: 'text', maxlength: '40', 'aria-label': tr('Word to clarify'), placeholder: tr('Word to clarify') })
      const clarFile = h('input', { type: 'file', accept: 'audio/*', 'aria-label': tr('Choose audio file') })
      const clarStatus = h('p', { class: 'quiet', role: 'status' })
      let clarBlob = null, clarRec = false
      clarFile.addEventListener('change', () => { clarBlob = clarFile.files?.[0] || null })
      const clarRecBtn = button(tr('Record word clip (W · S · W)'), async () => {
        if (clarRec) { stopRec(); return }
        try {
          const stream = await navigator.mediaDevices.getUserMedia({ audio: true })
          const chunks = []
          activeStream = stream
          const mr = new MediaRecorder(stream)
          activeRec = mr
          clarRec = true
          mr.ondataavailable = e => { if (e.data?.size) chunks.push(e.data) }
          mr.onstop = () => {
            clarRec = false
            stream.getTracks().forEach(t => t.stop())
            if (signal.aborted) return
            const b = new Blob(chunks, { type: mr.mimeType || 'audio/webm' })
            if (b.size > 0) { clarBlob = b; clarStatus.textContent = tr('Word clip') } else clarStatus.textContent = tr('Nothing was recorded this time.')
            clarRecBtn.textContent = tr('Record word clip (W · S · W)')
          }
          clarRecBtn.textContent = tr('Stop word clip')
          mr.start()
        } catch {
          clarRec = false
          clarStatus.textContent = tr('Could not open the microphone.')
        }
      }, 'edge', 'mic')

      const clarChips = (st.clarifications || []).map(c => {
        const cu = c.blob ? URL.createObjectURL(c.blob) : ''
        if (cu) urls.push(cu)
        return h('div', { class: 'row' },
          button(`● ${c.word}`, () => {
            stopAudio()
            if (cu) { activeAudio = new Audio(cu); activeAudio.play().catch(() => {}) }
          }, 'chip'),
          button(tr('Delete'), async () => {
            await studio.deleteClarification(st.id, c.id)
            drawStories()
          }, 'edge'))
      })

      return h('section', { class: 'panel', 'data-story-id': st.id },
        h('h3', {}, st.title),
        st.speaker && h('p', { class: 'quiet' }, st.speaker),
        u && askHere(st, h('audio', { controls: true, src: u })),
        st.transcript && h('p', { dir: 'auto' }, st.transcript),
        clarChips.length > 0 && h('div', { class: 'play' }, h('b', {}, tr('Clarifying words (Word · Sentence · Word)')), ...clarChips),
        h('details', {},
          h('summary', {}, tr('Add word clip')),
          h('div', { class: 'play' },
            quiet('Add a short word explanation clip'),
            clarWord,
            clarRecBtn,
            clarFile,
            clarStatus,
            button(tr('Save'), async () => {
              const w = clarWord.value.trim()
              if (!w || !clarBlob) { clarStatus.textContent = tr('Please enter a word and record or choose a clip.'); return }
              await studio.addClarification(st.id, { word: w, blob: clarBlob, mimeType: clarBlob.type || 'audio/webm' })
              drawStories()
            }, 'tonal'))),
        u && [link(tr('Talk about it, and record the talk'), `/discuss?n=${st.id}`, 'edge', 'mic'), web.mine.talks(st.id).map(t => h('a', { class: 'card', href: `/discussed?n=${t.id}` }, h('b', { dir: 'auto' }, t.title), h('span', { class: 'quiet' }, t.sub)))],
        removing(st.id))
    }))
  }

  /** The button that deletes a recording. Talks about it have pieces of it in them, so where there are any it asks whether they go too. */
  function removing(id) {
    const box = h('div', { class: 'play' }), gone = async all => { for (const x of [...all ? web.mine.talksWith(id) : [], id]) await studio.deleteStory(x); drawStories() }
    const still = () => box.replaceChildren(button(tr('Delete story'), () => web.mine.talksWith(id).length ? box.replaceChildren(h('div', { class: 'panel' }, h('p', {}, tr('Pieces of it can still be heard in the talks you recorded about it.')), h('div', { class: 'row' }, button(tr('Delete the talks too'), () => gone(true), 'danger'), button(tr('Delete only this'), () => gone(false), 'danger'), button(tr('Cancel'), still)))) : gone(false), 'danger'))
    still(); return box
  }

  const hiChip = chip('हिन्दी', draftScript === 'hi', () => { draftScript = 'hi'; hiChip.setAttribute('aria-pressed', 'true'); urChip.setAttribute('aria-pressed', 'false') }, 'hi')
  const urChip = chip('اردو', draftScript === 'ur', () => { draftScript = 'ur'; urChip.setAttribute('aria-pressed', 'true'); hiChip.setAttribute('aria-pressed', 'false') }, 'ur')

  const saveBtn = button(tr('Save story'), async () => {
    const t = titleEl.value.trim()
    if (!draftBlob || !t) { status = tr('Please choose an audio file and enter a title.'); statusEl.textContent = status; return }
    const id = `private_${Date.now()}_${Math.random().toString(16).slice(2, 8)}`
    await studio.saveStory({
      id,
      title: t,
      speaker: speakerEl.value.trim(),
      transcript: textEl.value.trim(),
      script: draftScript,
      blob: draftBlob,
      mimeType: draftBlob.type || 'audio/webm',
      createdAt: Date.now(),
      clarifications: [],
    })
    draftBlob = null; draftName = ''; titleEl.value = ''; speakerEl.value = ''; textEl.value = ''; fileEl.value = ''; status = ''
    drawDraft()
    await drawStories()
  }, 'main')

  page({ title: tr('Private recording studio'), back: '/' },
    quiet('Saved on this browser only. Never uploaded.'),
    h('section', { class: 'panel soft' },
      h('h2', {}, tr('Record a story')),
      h('div', { class: 'row' }, hiChip, urChip),
      titleEl,
      speakerEl,
      textEl,
      h('div', { class: 'row' }, recBtn),
      h('label', {}, tr('Import audio'), fileEl),
      draftBox,
      statusEl,
      saveBtn),
    h('h2', {}, tr('Saved on this device only')),
    listBox)
  await drawStories()
  // Coming from the steps of somebody's story, to keep the new words in it.
  const wanted = new URLSearchParams(location.search).get('story'), found = wanted && listBox.querySelector(`[data-story-id="${CSS.escape(wanted)}"]`)
  if (found) { found.querySelector('details').open = true; setTimeout(() => found.scrollIntoView()) }
}

// ---- Local-only sketch-anchored personal life stories (IndexedDB, zero network uploads).
async function sketchesPage() {
  const mine = here(), signal = coming.signal
  const [skMod] = await Promise.all([import(A.sketches), loadLifePrompts()])
  if (mine !== here() || signal.aborted) return
  const prompts = web.lifePrompts()
  const urls = []
  const revokeAll = () => { while (urls.length) { try { URL.revokeObjectURL(urls.pop()) } catch {} } }
  let activeRec = null, activeStream = null
  const stopRec = () => { if (activeRec && activeRec.state !== 'inactive') { try { activeRec.stop() } catch {} } activeRec = null; activeStream?.getTracks().forEach(t => t.stop()); activeStream = null }
  signal.addEventListener('abort', () => { stopRec(); revokeAll() })

  const asked = new URLSearchParams(location.search).get('q')
  let selectedPrompt = prompts.find(p => p.id === asked) || prompts[0] || null
  let mode = selectedPrompt?.mode || 'live'
  let activeColor = 0, activeFrame = 0, frameCount = 4
  let strokes = [], pins = [], draftStroke = null
  let draftBlob = null, draftName = '', recOn = false, recStartMs = 0

  const promptBox = h('div', { class: 'row' })
  const promptCard = h('section', { class: 'panel soft' })
  const modeBox = h('div', { class: 'row' })
  const subBox = h('div', { class: 'row' })
  const pinInput = h('input', { type: 'text', maxlength: '24', 'aria-label': tr('Pin label'), placeholder: tr('Pin label') })
  const pinRow = h('div', { class: 'row' })
  const colorBox = h('div', { class: 'row' })
  const canvas = h('canvas', { class: 'sketch-canvas', width: '640', height: '480' })
  const titleEl = h('input', { type: 'text', maxlength: '80', 'aria-label': tr('Story title'), placeholder: tr('Story title') })
  const speakerEl = h('input', { type: 'text', maxlength: '40', 'aria-label': tr('Speaker'), placeholder: tr('Speaker') })
  const fileEl = h('input', { type: 'file', accept: 'audio/*', 'aria-label': tr('Choose audio file') })
  const draftAudioBox = h('div', { class: 'play' })
  const statusEl = h('p', { class: 'quiet', role: 'status' })
  const savedBox = h('div', { class: 'play' })

  const sketchObj = () => ({ mode, promptId: selectedPrompt?.id || '', frameCount, strokes, pins })
  const repaint = () => skMod.renderSketchCanvas(canvas, sketchObj(), -1, { interactive: true, activeFrame, draftStroke })

  function drawControls() {
    promptBox.replaceChildren(...prompts.map(p => {
      const s = web.settings(), label = s.ur && !s.hindiFirst ? p.line.ur : p.line.hi
      const b = chip(label, selectedPrompt?.id === p.id, () => {
        selectedPrompt = p; mode = p.mode || 'live'
        if (mode === 'map' && !pins.length) pins = skMod.MAP_TEMPLATES.home.map(x => ({ ...x }))
        drawControls(); repaint()
      }, s.ur && !s.hindiFirst ? 'ur' : 'hi')
      b.setAttribute('data-prompt-id', p.id)
      return b
    }))
    promptCard.replaceChildren(...(selectedPrompt ? [
      scripts(selectedPrompt.line, { en: !web.settings().only }),
      ...selectedPrompt.cues.map(c => scripts(c, { en: false })),
    ] : []))
    modeBox.replaceChildren(
      chip(tr('Draw as you go'), mode === 'live', () => { mode = 'live'; drawControls(); repaint() }),
      chip(tr('Story frames'), mode === 'frames', () => { mode = 'frames'; drawControls(); repaint() }),
      chip(tr('Setting map'), mode === 'map', () => {
        mode = 'map'
        if (!pins.length) pins = skMod.MAP_TEMPLATES.home.map(x => ({ ...x }))
        drawControls(); repaint()
      }),
    )
    if (mode === 'frames') {
      subBox.replaceChildren(...Array.from({ length: frameCount }, (_, i) =>
        chip(String(i + 1), activeFrame === i, () => { activeFrame = i; drawControls(); repaint() })))
      pinRow.replaceChildren()
      colorBox.replaceChildren(
        chip(tr('Ink blue'), activeColor === 0, () => { activeColor = 0; drawControls() }),
        chip(tr('Clay red'), activeColor === 1, () => { activeColor = 1; drawControls() }),
        chip(tr('Leaf green'), activeColor === 2, () => { activeColor = 2; drawControls() }),
      )
    } else if (mode === 'map') {
      subBox.replaceChildren(
        ...[['home', 'Home'], ['bazaar', 'Bazaar'], ['village', 'Village']].map(([k, l]) =>
          button(tr(l), () => { pins = skMod.MAP_TEMPLATES[k].map(x => ({ ...x })); repaint() }, 'edge')))
      pinRow.replaceChildren(pinInput)
      colorBox.replaceChildren()
    } else {
      subBox.replaceChildren()
      pinRow.replaceChildren()
      colorBox.replaceChildren(
        chip(tr('Ink blue'), activeColor === 0, () => { activeColor = 0; drawControls() }),
        chip(tr('Clay red'), activeColor === 1, () => { activeColor = 1; drawControls() }),
        chip(tr('Leaf green'), activeColor === 2, () => { activeColor = 2; drawControls() }),
      )
    }
  }

  function normPt(e) {
    const r = canvas.getBoundingClientRect()
    const nx = Math.max(0, Math.min(1, (e.clientX - r.left) / Math.max(1, r.width)))
    const ny = Math.max(0, Math.min(1, (e.clientY - r.top) / Math.max(1, r.height)))
    if (mode === 'frames') {
      const cols = frameCount > 4 ? 3 : 2, cw = 1 / cols, ch = 0.5
      const fc = activeFrame % cols, fr = Math.floor(activeFrame / cols)
      return [Math.max(0, Math.min(1, (nx - fc * cw) / cw)), Math.max(0, Math.min(1, (ny - fr * ch) / ch))]
    }
    return [nx, ny]
  }
  let drawingOn = false
  canvas.addEventListener('pointerdown', e => {
    if (mode === 'map') {
      const r = canvas.getBoundingClientRect()
      const nx = Math.max(0, Math.min(1, (e.clientX - r.left) / Math.max(1, r.width)))
      const ny = Math.max(0, Math.min(1, (e.clientY - r.top) / Math.max(1, r.height)))
      const hit = pins.find(p => Math.hypot(p.x - nx, p.y - ny) <= 0.1)
      const atMs = recOn ? Math.max(1, Date.now() - recStartMs) : 0
      if (hit && recOn) { hit.atMs = atMs; repaint() }
      else if (pinInput.value.trim()) {
        pins = [...pins, { id: `pin_${Date.now()}_${pins.length}`, label: pinInput.value.trim(), x: nx, y: ny, atMs }]
        pinInput.value = ''; repaint()
      }
      return
    }
    drawingOn = true
    canvas.setPointerCapture?.(e.pointerId)
    const atMs = recOn ? Math.max(0, Date.now() - recStartMs) : 0
    draftStroke = { color: activeColor, frame: activeFrame, atMs, points: [normPt(e)] }
    repaint()
  })
  canvas.addEventListener('pointermove', e => {
    if (!drawingOn || !draftStroke) return
    draftStroke.points.push(normPt(e))
    repaint()
  })
  const endStroke = () => {
    if (!drawingOn) return
    drawingOn = false
    if (draftStroke && draftStroke.points.length) strokes = [...strokes, draftStroke]
    draftStroke = null
    repaint()
  }
  canvas.addEventListener('pointerup', endStroke)
  canvas.addEventListener('pointercancel', endStroke)

  fileEl.addEventListener('change', () => {
    const f = fileEl.files?.[0]
    if (f) { draftBlob = f; draftName = f.name; drawDraftAudio() }
  })
  function drawDraftAudio() {
    if (!draftBlob) { draftAudioBox.replaceChildren(); return }
    const u = URL.createObjectURL(draftBlob); urls.push(u)
    draftAudioBox.replaceChildren(h('p', { class: 'quiet' }, draftName || tr('Import audio')), h('audio', { controls: true, src: u }))
  }
  const recBtn = button(tr('Record a story'), async () => {
    if (recOn) { stopRec(); return }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true })
      const chunks = []
      activeStream = stream
      const mr = new MediaRecorder(stream)
      activeRec = mr; recOn = true; recStartMs = Date.now()
      mr.ondataavailable = e => { if (e.data?.size) chunks.push(e.data) }
      mr.onstop = () => {
        recOn = false; stream.getTracks().forEach(t => t.stop())
        if (signal.aborted) return
        const b = new Blob(chunks, { type: mr.mimeType || 'audio/webm' })
        if (b.size > 0) { draftBlob = b; draftName = ''; statusEl.textContent = '' } else statusEl.textContent = tr('Nothing was recorded this time.')
        recBtn.textContent = tr('Record a story'); drawDraftAudio()
      }
      recBtn.textContent = tr('Stop recording'); mr.start()
    } catch {
      recOn = false; statusEl.textContent = tr('Could not open the microphone.')
    }
  }, 'tonal', 'mic')

  async function drawSaved() {
    const rows = await skMod.listSketches()
    if (mine !== here() || signal.aborted) return
    if (!rows.length) { savedBox.replaceChildren(quiet('No sketches saved here yet.')); return }
    savedBox.replaceChildren(...rows.map(item => {
      const cv = h('canvas', { class: 'sketch-canvas', width: '640', height: '480' })
      skMod.renderSketchCanvas(cv, item.sketch, -1)
      let audio = null
      if (item.blob) {
        const u = URL.createObjectURL(item.blob); urls.push(u)
        audio = h('audio', { controls: true, src: u })
        audio.addEventListener('timeupdate', () => skMod.renderSketchCanvas(cv, item.sketch, audio.currentTime * 1000))
        audio.addEventListener('ended', () => skMod.renderSketchCanvas(cv, item.sketch, -1))
      }
      return h('section', { class: 'panel', 'data-sketch-id': item.id },
        h('h3', {}, item.title),
        item.speaker && h('p', { class: 'quiet' }, item.speaker),
        cv,
        audio,
        button(tr('Delete sketch'), async () => { await skMod.deleteSketch(item.id); drawSaved() }, 'danger'))
    }))
  }

  const saveBtn = button(tr('Save sketch story'), async () => {
    const t = titleEl.value.trim()
    if (!t || (!draftBlob && !strokes.length && !pins.length)) {
      statusEl.textContent = tr('Please enter a title and draw or add audio.')
      return
    }
    await skMod.saveSketch({
      id: `private_sk_${Date.now()}_${Math.random().toString(16).slice(2, 8)}`,
      title: t,
      speaker: speakerEl.value.trim(),
      promptId: selectedPrompt?.id || '',
      blob: draftBlob,
      mimeType: draftBlob?.type || 'audio/webm',
      createdAt: Date.now(),
      sketch: sketchObj(),
    })
    strokes = []; pins = []; draftBlob = null; draftName = ''; titleEl.value = ''; speakerEl.value = ''; fileEl.value = ''; statusEl.textContent = ''
    drawDraftAudio(); repaint(); await drawSaved()
  }, 'main')

  page({ title: tr('Sketch a life story'), back: '/' },
    quiet('Saved on this browser only. Never uploaded.'),
    h('h2', {}, tr('Choose a story prompt')),
    promptBox,
    promptCard,
    modeBox,
    subBox,
    pinRow,
    colorBox,
    canvas,
    h('div', { class: 'row' },
      button(tr('Undo'), () => { if (mode === 'map') pins = pins.slice(0, -1); else strokes = strokes.slice(0, -1); repaint() }, 'edge'),
      button(tr('Clear'), () => { if (mode === 'map') pins = []; else strokes = []; repaint() }, 'edge')),
    h('section', { class: 'panel soft' },
      titleEl,
      speakerEl,
      h('div', { class: 'row' }, recBtn),
      h('label', {}, tr('Import audio'), fileEl),
      draftAudioBox,
      statusEl,
      saveBtn),
    h('h2', {}, tr('Saved on this device only')),
    savedBox)
  drawControls(); repaint(); await drawSaved()
}

// ---- Phase 3A-4 structured interviews, reminiscing, tours, and observation guides.
async function interviewsList() {
  const mine = here()
  try { await loadInterviews() } catch { return mine === here() && page({ title: tr('Interviews & walk-of-life tours'), back: '/' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => interviewsList(), 'main')) }
  if (mine !== here()) return
  const all = web.interviews()
  const groups = [
    ...web.eventAreas().map(a => [a.label, all.filter(g => g.area === a.id)]),
    [k('Shared memories'), all.filter(g => g.kind === 'reminisce')],
    [k('A day in someone\'s work'), all.filter(g => g.kind === 'work')],
    [k('Walk-of-life tours'), all.filter(g => g.kind === 'grand_tour' || g.kind === 'mini_tour')],
    [k('Lists of life'), all.filter(g => g.kind === 'lists')],
    [k('Observation & gaps'), all.filter(g => g.kind === 'observe')],
  ]
  page({ title: tr('Interviews & walk-of-life tours'), back: '/' },
    quiet('Pick a guide to listen to real routines, memories, or everyday spaces with someone who speaks the language.'),
    groups.filter(([, list]) => list.length > 0).flatMap(([heading, list]) => [
      h('h2', {}, tr(heading)),
      list[0].kind === 'work' && quiet('Pick someone whose work you often see. First ask about the whole day, then about smaller and smaller parts of it.'),
      h('ul', { class: 'list' }, list.map(g => h('li', {}, h('a', { class: 'card', href: `/interview/${g.id}`, 'data-interview-id': g.id },
        h('b', {}, g.title),
        (g.lived || g.kind !== 'work') && h('span', { class: 'quiet' }, g.lived ? tr("You've done this yourself") : g.kindLabel),
        g.done && h('span', { class: 'fit' }, tr('Finished')))))),
    ]))
}

async function interviewDetail(id) {
  const mine = here()
  try { await loadInterviews() } catch { return mine === here() && page({ title: tr('Interviews & walk-of-life tours'), back: '/interviews' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => interviewDetail(id), 'main')) }
  await voice.ready(); if (mine !== here()) return
  const g = web.interview(id); if (!g) return lost()
  const noteEl = h('textarea', { maxlength: '300', rows: '2', dir: 'auto', placeholder: tr('What stood out? (optional)'), 'aria-label': tr('What stood out? (optional)') })
  const only = web.settings().only, ask = q => h('section', { class: 'panel half' }, scripts(q, { en: !only }), speak(q))
  page({
    title: g.title,
    back: '/interviews',
    bottom: button(tr('Mark finished'), () => { web.interviewDone(g.id, noteEl.value); go('/interviews') }, 'main'),
  },
    h('p', { class: 'quiet' }, g.kindLabel),
    h('section', { class: 'panel soft' }, scripts(g.line, { en: !only }), speak(g.line)),
    g.area && h('label', { class: 'tick' }, h('input', { type: 'checkbox', checked: g.lived, onchange: e => web.setLived(g.id, e.target.checked) }), h('span', {}, h('b', {}, tr("I've done this myself")))), g.area && link(tr('Go step by step'), `/events?n=${g.id}`, 'tonal'),
    g.before.length > 0 && [h('h2', {}, tr('Before you begin')), g.before.map(ask)],
    g.asks.length > 0 ? g.asks.map(a => [h('h2', { 'data-ask': a.id }, tr(a.label)), quiet(a.sub), a.lines.map(ask)]) : [h('h2', {}, tr('Questions to ask')), g.questions.map(ask)],
    g.probes.length > 0 && [
      h('h2', {}, tr(g.asks.length > 0 ? 'To hear more about anything they say' : 'Follow-up probes')),
      g.probes.map(ask),
    ],
    link(tr('Record in Studio'), '/studio', 'edge'),
    h('label', {}, tr('What stood out? (optional)'), noteEl))
}

// ---- Role-plays for two people with one screen. RoleRun in the core says where they are.
const rolesAgain = (back, go) => page({ title: tr('Role-plays for two'), back }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), go, 'main'))
async function roleList() {
  const mine = here(); try { await loadRoles() } catch { return mine === here() && rolesAgain('/', roleList) } if (mine !== here()) return
  page({ title: tr('Role-plays for two'), back: '/' },
    quiet("Each of you gets a card that says what you want. Keep it secret, and talk until you've settled it."),
    h('ul', { class: 'list' }, web.rolePlays().map(r => h('li', {}, h('a', { class: 'card', href: `/role/${r.id}`, 'data-role': r.id },
      h('b', {}, r.title), h('span', { class: 'quiet' }, r.sub), r.done && h('span', { class: 'fit' }, tr('Finished')))))))
}
async function rolePlay(id) {
  const mine = here(); try { await loadRoles() } catch { return mine === here() && rolesAgain('/roles', () => rolePlay(id)) } if (mine !== here()) return
  if (!web.roleStep(id, '')) return lost()
  const words = web.roleWords(); let state = '', script = web.settings().hindiFirst ? 'hi' : 'ur', again = ''
  // What the helper reads is in their own script, with no English.
  const theirs = (line, tag = 'p', cls = '') => h(tag, { lang: script, dir: script === 'ur' ? 'rtl' : 'ltr', class: cls }, line[script])
  const finish = () => { web.roleDone(id); go('/roles') }
  function draw(moved) {
    const s = web.roleStep(id, state), to = next => () => { state = next; again = ''; draw(true) }
    const helperButton = (line, act, cls) => { const b = button(line[script], act, cls); b.lang = script; return b }
    const learnerCard = secret => h('section', { class: 'panel soft', 'data-card': 'learner' }, secret && quiet('This card is only for you.'), h('h2', {}, s.learner.who), s.learner.gist.map(g => h('p', {}, g)))
    const helperCard = secret => h('section', { class: 'panel soft', 'data-card': 'helper' }, secret && theirs(words.secret, 'p', 'quiet'), theirs(s.helper.whoLine, 'h2'), s.helper.card.map(c => theirs(c)))
    const flip = who => () => { again = again === who ? '' : who; draw() }
    const body = {
      CHOOSE: () => [h('h2', {}, tr('The helper reads')), h('div', { class: 'row' }, chip('हिन्दी', script === 'hi', () => { script = 'hi'; draw() }, 'hi'), chip('اردو', script === 'ur', () => { script = 'ur'; draw() }, 'ur')),
        h('h2', {}, tr('Who does the learner play first?')), s.parts.map(p => button(p.who, to(p.go), 'edge')), quiet('You swap parts afterwards.')],
      LEARNER: () => [s.last && quiet('Now the other part. Something is different this time.'), learnerCard(true)],
      PASS: () => h('h2', {}, tr('Give the phone to your helper.')),
      HELPER: () => helperCard(true),
      TALK: () => [h('h2', {}, tr('Now talk')), quiet('Put the phone down between you. Use the words you have, and your hands.'),
        again === 'learner' && learnerCard(true), again === 'helper' && helperCard(true),
        button(again === 'learner' ? tr('Hide') : tr("The learner's card"), flip('learner'), 'edge'), helperButton(again === 'helper' ? words.hide : words.again, flip('helper'), 'edge')],
      AFTER: () => [h('h2', {}, tr('Did you both get what you wanted?')), quiet('Here are both cards. Talk about what was hard to say.'), learnerCard(), helperCard()],
    }[s.step]()
    const bottom = {
      LEARNER: () => button(tr('Hide it and pass the phone'), to(s.next), 'main'), PASS: () => helperButton(words.ready, to(s.next), 'main'), HELPER: () => helperButton(words.begin, to(s.next), 'main'),
      TALK: () => button(tr("We've settled it"), to(s.next), 'main'), AFTER: () => s.last ? button(tr('Finish'), finish, 'main') : [button(tr('Swap parts'), to(s.next), 'main'), button(tr('Finish'), finish, 'plain')],
    }[s.step]?.()
    page({ title: s.step === 'HELPER' ? s.titleLine[script] : s.title, back: '/roles', bottom },
      s.step !== 'HELPER' && [!s.step.match(/LEARNER|AFTER/) && PICS[s.pic] && h('img', { src: PICS[s.pic], alt: '', class: 'leaf wide' }), h('section', { class: 'panel' }, h('p', {}, s.scene), theirs(s.sceneLine))], body)
    if (moved) { scrollTo(0, 0); focus() }
  }
  draw()
}

// ---- Phase 6 Needs Matrix, Stage A -> B sprints, and 90-day lifestyle check-in.
function sprintsPage() {
  let expandedId = ''
  function render() {
    const st = web.sprintState()
    const active = st.domains.find(d => d.active) || st.domains[0]
    const gapEl = h('textarea', { maxlength: '240', rows: '2', dir: 'auto', 'aria-label': tr('Recurring gaps to work on'), oninput: () => web.setSprintNotes(gapEl.value, habitEl.value) })
    gapEl.value = st.gapNote
    const habitEl = h('textarea', { maxlength: '240', rows: '2', dir: 'auto', 'aria-label': tr('Everyday habit in Hindi or Urdu'), oninput: () => web.setSprintNotes(gapEl.value, habitEl.value) })
    habitEl.value = st.habit
    const ratingsRow = (label, current, onPick) => h('div', { class: 'part' },
      h('p', { class: 'quiet' }, tr(label)),
      h('div', { class: 'row', role: 'group', 'aria-label': tr(label) }, [1, 2, 3, 4, 5].map(n => chip(String(n), current === n, () => onPick(n)))))
    const domainCards = st.domains.map(d => {
      const open = expandedId === d.id
      return h('section', { class: d.active ? 'panel soft' : 'panel', 'data-domain-id': d.id },
        h('div', { class: 'row' },
          h('div', { class: 'grow' },
            h('b', {}, d.title),
            h('p', { class: 'quiet' }, tr('Priority score: %d', d.priority))),
          button(tr(open ? 'Hide' : 'Rate'), () => { expandedId = open ? '' : d.id; render() }, 'edge')),
        open && [
          ratingsRow(k('Frequency'), d.freq, n => { web.rateSprintDomain(d.id, n, d.imp, d.skill); render() }),
          ratingsRow(k('Importance'), d.imp, n => { web.rateSprintDomain(d.id, d.freq, n, d.skill); render() }),
          ratingsRow(k('Current comfort'), d.skill, n => { web.rateSprintDomain(d.id, d.freq, d.imp, n); render() }),
          button(tr('Focus on this domain'), () => { web.focusSprintDomain(d.id); expandedId = ''; render() }, 'tonal'),
        ])
    })
    const stepList = (stage, steps) => steps.map(step => h('label', { class: 'tick' },
      h('input', { type: 'checkbox', checked: step.done, onchange: e => { web.toggleSprintStep(stage, step.index, e.target.checked); render() } }),
      h('span', {}, step.label)))
    const statusText = st.lastCheckinDays < 0 ? tr('No check-in logged yet.') : tr('Last check-in: %d days ago', st.lastCheckinDays)
    page({ title: tr('Focus sprints & lifestyle'), back: '/' },
      h('h2', {}, tr('What do you need most?')),
      quiet('Rate real-life domains by how often you meet them, how much they matter, and your current comfort.'),
      domainCards,
      h('h2', {}, tr('Two-stage sprint')),
      h('section', { class: 'panel', 'data-active-domain': active.id },
        h('h3', {}, active.title),
        st.doneCount > 0 && h('p', { class: 'quiet' }, tr('Sprints finished: %d', st.doneCount)),
        h('h3', {}, tr('Stage A: Listen & collect')),
        stepList('A', st.stageA),
        h('h3', {}, tr('Stage B: Retell & tighten')),
        stepList('B', st.stageB),
        h('label', {}, tr('Recurring gaps to work on'), gapEl),
        button(tr('Finish sprint'), () => { web.finishSprint(active.id); render() }, 'main')),
      h('h2', {}, tr('Living in the language')), card('/week', k('Your week in the language'), k('Home, work, friends: small changes you choose')),
      h('section', { class: 'panel' },
        h('p', { class: 'quiet' }, statusText),
        st.checkinDue && quiet('Time for a gentle check-in on your everyday habits.'),
        h('label', {}, tr('Everyday habit in Hindi or Urdu'), habitEl),
        button(tr('Log 90-day check-in'), () => { web.checkinUn6(habitEl.value); render() }, 'edge')))
  }
  render()
}

function route() {
  hush(); const p = here().replace(/\/$/, '') || '/', arg = p.split('/')[2]
  drawing = p
  leave?.(); leave = null
  if (p === '/') { const s = web.settings(); if (s.welcomed) home(); else { Object.assign(first, { app: s.app, hi: s.readsHi, ur: s.readsUr }); welcome() } }
  else if (p.startsWith('/r/')) return recording(arg)
  else if (p.startsWith('/theme/')) all(arg)
  else if (p.startsWith('/story/')) return story(arg)
  else if (p.startsWith('/talk/')) return talk(arg)
  else if (p.startsWith('/book/')) return book(arg)
  else if (p.startsWith('/strip/')) return strip(arg)
  else if (p === '/watching') watching()
  else if (p === '/library') library()
  else if (p === '/library/videos') videoRooms()
  else if (p === '/practise') practise()
  else if (p.startsWith('/practise/')) part(arg)
  else if (p === '/books') return books()
  else if (p === '/strips') return strips()
  else if (p === '/stories') return stories()
  else if (p === '/talks') return talks()
  else if (p === '/reading') return lessons()
  else if (p.startsWith('/reading/lines-')) return wholeLines(arg.slice(6))
  else if (p.startsWith('/reading/')) return lesson(arg)
  else if (p === '/words') myWords()
  else if (p === '/recall') return recall()
  else if (p === '/all') { const old = new URLSearchParams(location.search).get('theme'); if (old) return go(`/theme/${old}`, true); all() }
  else if (p === '/you' || p === '/profile') you()
  else if (p === '/videos') return videos()
  else if (p === '/speaking') return speaking()
  else if (p === '/say') return sayAlone()
  else if (['/alone', '/tell', '/told', '/topics', '/life', '/asking', '/week', '/askmore', '/sentences', '/discuss', '/discussed', '/tales', '/swaps', '/events', '/known', '/lists', '/pictures', '/newwords', '/past', '/recap', '/phrases', '/look', '/sayings', '/routines', '/calls', '/acts', '/forms', '/shows', '/shelf', '/listen', '/check', '/placement', '/refresh', '/race'].includes(p)) return mine(p.slice(1))
  else if (p === '/together') return sitting(tr('Practise with someone'), '/', together)
  else if (p === '/smalltalk') return sitting(tr("What you've learned about people"), '/together', smallNotes)
  else if (p === '/meeting') return meeting()
  else if (p.startsWith('/met/')) return metOne(+arg)
  else if (p === '/partner') return sitting(tr('Half the facts each'), '/', partner)
  else if (p === '/recordings') return recordings()
  else if (p === '/studio') return studioPage()
  else if (p === '/pair') return pairPage()
  else if (p === '/sketches') return sketchesPage()
  else if (p === '/interviews') return interviewsList()
  else if (p.startsWith('/interview/')) return interviewDetail(arg)
  else if (p === '/roles') return roleList()
  else if (p.startsWith('/role/')) return rolePlay(arg)
  else if (p === '/bingo') return bingo()
  else if (p === '/sprints') return sprintsPage()
  else if (p === '/phonemes') return phonemesList()
  else if (p.startsWith('/phonemes/')) return phonemeSession(arg)
  else if (p === '/point') return pointList()
  else if (p.startsWith('/point/')) return pointSession(arg)
  else if (p === '/yesno') return yesNo()
  else if (p === '/do') return doList()
  else if (p.startsWith('/do/')) return doRoutine(arg)
  else if (p === '/put') return putList()
  else if (p.startsWith('/put/')) return putSession(arg)
  else if (p === '/pointed') return pointed()
  else if (p === '/si') return siList()
  else if (p.startsWith('/si/')) return siSession(arg)
  else if (p === '/silent') return silentList()
  else if (p.startsWith('/silent/')) return silentVideo(arg)
  else lost()
}
const places = new Map()   // how far down each page was, for coming back to it
async function go(to, instead = false) {
  if (paired(to) !== PAIRED) return location[instead ? 'replace' : 'assign'](to)
  places.set(history.state?.n ?? 0, scrollY); const n = (history.state?.n ?? 0) + (instead ? 0 : 1)
  history[instead ? 'replaceState' : 'pushState']({ n, inside: n > 0 }, '', to); await route(); scrollTo(0, 0); focus()
}
addEventListener('popstate', async () => { const was = drawing; await route(); scrollTo(0, places.get(history.state?.n ?? 0) || 0); if (was === '/recall') focus() })
addEventListener('pageshow', e => { if (e.persisted && PAIRED) location.reload() })
addEventListener('hashchange', () => { if (web && here().replace(/\/$/, '') === '/partner') partner() })
addEventListener('click', e => {
  const a = e.target.closest?.('a[href]'); if (!a || a.target || a.hasAttribute('download') || a.origin !== location.origin || e.ctrlKey || e.metaKey || e.shiftKey || e.defaultPrevented) return
  e.preventDefault(); go(a.pathname + a.search)
})
for (const n of ['online', 'offline']) addEventListener(n, () => {
  if (n === 'online') flushFeedback().catch(() => {})
  if (web && !document.querySelector('dialog') && here() === '/' && web.settings().welcomed) home()
})
addEventListener('storage', e => { if (e.key === SAVED && e.newValue && web) { try { web.restore(e.newValue) } catch { } } })   // practice in another tab
addEventListener('beforeinstallprompt', e => { e.preventDefault(); install = e })
history.scrollRestoration = 'manual'

const saved = store.get(SAVED), loaded = (async () => {
  const [core, content, index, titles] = await Promise.all([import('core'), reading(A.content), reading(A.index), reading(A.titles), off.look().catch(() => {})]), parts = JSON.parse(content)
  let full = false
  web = new core.Web(n => parts[n] || '', index, titles, saved, today, json => { if (!store.set(SAVED, json) && !full) { full = true; said(tr("This browser isn't saving your progress. Private windows don't.")) } }); web.smallNotes(store.get(SMALL), json => store.set(SMALL, json)); web.people(store.get(PEOPLE), json => store.set(PEOPLE, json)); web.week(store.get(WEEK), json => store.set(WEEK, json))
  if (!web.settings().welcomed && !saved) web.reads(first.hi, first.ur, first.app !== 'en')
  await tongues()
})()
// The page arrives saying "One moment…" in English. Those who chose No English shouldn't read that while the rest loads.
if (saved) try {
  const s = JSON.parse(saved).settings, ur = !s.hi || !s.readsHi && s.readsUr
  if (s.only) { document.documentElement.lang = ur ? 'ur' : 'hi'; document.getElementById('app').replaceChildren(h('main', { class: 'page', dir: ur ? 'rtl' : 'ltr' }, h('p', { class: 'mark' }, ur ? NAME.ur : NAME.hi), h('p', { class: 'quiet' }, ur ? 'ایک لمحہ…' : 'एक लम्हा…'))) }
} catch {}
if (!saved) { const l = (navigator.language || '').slice(0, 2); if (l === 'hi' || l === 'ur') { first.app = l; first[l] = true } }
if (!saved && here() === '/') { welcome(); loaded.catch(() => {}) }
else loaded.then(route, e => { console.error(e); broken() })
loaded.then(() => {
  // Once the page is up: simpler wordings for meanings, and the pages themselves for offline use.
  const later = window.requestIdleCallback || (f => setTimeout(f, 1500))
  later(() => { if (!words && app() !== 'en') allWords().catch(() => {}) })
  if (!('serviceWorker' in navigator)) return
  let touched = false; addEventListener('pointerdown', () => { touched = true }, { once: true })
  navigator.serviceWorker.register('/sw.js').then(r => { if (r.waiting && navigator.serviceWorker.controller) { navigator.serviceWorker.addEventListener('controllerchange', () => { if (!touched) location.reload() }); r.waiting.postMessage('go') } }).catch(() => {})
}, () => {})
