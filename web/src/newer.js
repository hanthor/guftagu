// Becoming someone's guide: what helps somebody newer, the activities to send them, and a message that asks a speaker to record.
// Newer in the core has the rules. Messages go out from the learner's own browser, to whom they choose. Nothing is published, and nothing about anyone is kept.
import { h } from './dom.js'

/** Makes this page, out of the pieces that all pages are made of (app.js) and those of own.js. */
export default function pages(kit, { at, play, entry, list, pass }) {
  const { tr, quiet, page, button, link, chip, scripts, speak, hush } = kit, FEW = 8, ASKING = () => entry('/newer?ask=1', tr('Ask a speaker to record'), tr('A message to someone you know, ready to send'), false, 'voices')
  // Drawn again in place after a choice, with the keyboard still where it was.
  const redo = (act, draw) => () => { const all = () => [...document.querySelectorAll('main button')], n = all().indexOf(document.activeElement); hush(); act(); draw(); all()[n]?.focus({ preventScroll: true }) }

  async function newer() {
    const here = location.href, q = at(), n = Math.trunc(+q.get('level')), level = n >= 1 && n <= 5 ? n : 0
    const loads = [kit.load.newer(), ...level ? play().pathFiles(level).map(x => kit.load[x]()) : []]
    try { await loads[0] } catch { return here === location.href && page({ title: tr("Be someone's guide"), back: '/practise/speaking' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), newer, 'main')) }
    // Without the stories, those heard aren't counted. That changes only the order.
    await Promise.allSettled(loads); if (here !== location.href) return
    return level ? help(level) : q.has('ask') ? ask() : start()
  }
  const start = () => page({ title: tr("Be someone's guide"), back: '/practise/speaking' }, h('p', {}, tr("You remember what helped and what didn't. Someone who has just begun needs exactly that. You needn't be their speaker: bring them to one, and keep them company.")),
    h('h2', {}, tr('Where are they now?')), list([1, 2, 3, 4, 5].map(n => entry(`/newer?level=${n}`, tr('Level %d: %s', n, play().level(n).title), play().path(n).canDo))),
    h('h2', {}, tr('Voices for both of you')), list([ASKING(), entry('/pair', tr("Send stories to a learner's phone"), tr('Pair once, and stories go straight from this browser to their phone.'), false, 'calls')]))

  /** What helps somebody at one level: a few things to try with them, and the activities that helped the learner, to send. */
  function help(level) {
    // Put in order once, so that one just tried stays where it is and none is passed over.
    const order = play().newerIdeas(level), helped = play().newerHelped(level), most = play().newerMost(), tried = new Set(order.filter(i => i.tried).map(i => i.id)), picked = new Set(); let turn = 0, more = false
    const pick = to => () => { if (!picked.delete(to)) picked.add(to) }
    function draw() {
      const send = button(tr('Send them these'), async () => { if (await pass(play().newerStart(level, [...picked]))) play().newerTried('start') }, 'main', 'share'); send.disabled = !picked.size
      page({ title: tr('Someone at level %d', level), back: '/newer' }, h('h2', {}, tr('To try together')),
        kit.web().meetingFew(order, turn).map(i => h('section', { class: 'panel' }, h('b', {}, i.todo), quiet('You could say'), scripts(i.say), speak(i.say), tried.has(i.id) ? quiet("You've tried this") : button(tr('I tried this'), redo(() => { play().newerTried(i.id); tried.add(i.id) }, draw), 'edge'))),
        button(tr('Other ideas'), redo(() => { turn++ }, draw), 'edge'),
        h('h2', {}, tr('What helped you?')), quiet('Choose up to five activities, and send them as links. What you did yourself comes first.'),
        h('div', { class: 'part', role: 'group', 'aria-label': tr('What helped you?') }, (more ? helped : helped.slice(0, FEW)).map(a => { const c = chip(a.title, picked.has(a.to), redo(pick(a.to), draw)); c.disabled = !picked.has(a.to) && picked.size >= most; return c })),
        !more && helped.length > FEW && button(tr('Show all of them'), redo(() => { more = true }, draw), 'plain'), send, list([ASKING()]))
    }
    draw()
  }
  /** Asks a speaker the learner knows to record something, for the learner or for somebody newer. */
  function ask() {
    const s = kit.web().settings(); let whom = 'other', about = '', script = s.hindiFirst || !s.ur ? 'hi' : 'ur'
    function draw() {
      const subjects = play().newerSubjects(whom); about ||= subjects[0].id; const lines = play().newerMessage(whom, about)
      const row = (label, all) => [h('h3', {}, label), h('div', { class: 'row', role: 'group', 'aria-label': label }, all)]
      page({ title: tr('Ask a speaker to record'), back: '/newer' }, quiet("Think of someone who'd enjoy being asked: a friend, a neighbour, someone's grandmother."),
        row(tr('Who is it for?'), play().newerWhom().map(w => chip(w.label, w.id === whom, redo(() => { whom = w.id; about = '' }, draw)))),
        row(tr('What could they record?'), subjects.map(x => chip(x.label, x.id === about, redo(() => { about = x.id }, draw)))),
        h('h2', {}, tr('Your message')), row(tr('Which script do they read?'), [['hi', 'हिन्दी', 'hi'], ['ur', 'اردو', 'ur'], !s.only && ['ro', tr('Roman')]].filter(Boolean).map(([id, label, lang]) => chip(label, id === script, redo(() => { script = id }, draw), lang))),
        h('section', { class: 'panel soft', id: 'message' }, lines.map(l => [h('div', { class: 't' }, h('p', { lang: script === 'ro' ? 'hi-Latn' : script, dir: script === 'ur' ? 'rtl' : 'ltr' }, l[script])), !s.only && h('p', { class: 'quiet' }, l.en), speak(l)])),
        button(tr('Send the message'), async () => { const a = about; if (await pass(play().newerText(whom, a, script))) play().newerTried('ask:' + a) }, 'main', 'share'),
        h('h2', {}, tr('When it comes')), quiet(whom === 'other' ? "Listen to it first, and then send it on to the one it's for. Anyone else may hear it only if the speaker says so." : 'Thank them, and tell them what you understood. Anyone else may hear it only if the speaker says so.'),
        link(tr('Record or bring in a story'), '/studio', 'edge'), whom === 'other' && link(tr("Send stories to a learner's phone"), '/pair', 'edge'))
    }
    draw()
  }
  return { newer }
}
