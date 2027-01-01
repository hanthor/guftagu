// A journal written to somebody the learner knows, with room for their answer. Writing in the core has the rules.
// It is kept in this browser alone, apart from the progress that backups take, and nobody sees a page unless the learner shows it or sends it.
import { h } from './dom.js'

/** Makes these pages, out of the pieces that all pages are made of (app.js) and those of own.js. */
export default function pages(kit, { at, list, typed, surely, pass }) {
  const { tr, k, quiet, page, button, link, chip, scripts, speak, lost, go, hush, said } = kit, HOME = '/writing', WRITE = k('Write to someone')
  const ago = n => n > 0 ? tr('%d days ago', n) : tr('Today'), APART = () => quiet('Your journal stays on this device only, and out of every backup. Nobody sees a page unless you show it or send it.')
  const NAMES = [['deva', 'हिन्दी', 'hi'], ['script', 'اردو', 'ur']], lang = s => s === 'script' ? 'ur' : 'hi', ask = q => kit.ask({ ...q, dict: kit.dict })
  const spoken = t => /[\u0600-\u06ff]/.test(t) ? 'ur' : /[\u0900-\u097f]/.test(t) ? 'hi' : null, written = t => h('p', { dir: 'auto', lang: spoken(t) }, t)

  async function writing() {
    const mine = location.href; let failed = false; try { await kit.load.writing() } catch { failed = true }
    if (mine !== location.href) return
    if (failed) return page({ title: tr(WRITE), back: '/practise/speaking' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), writing, 'main'))
    const q = at(), web = kit.web(), n = +q.get('n'), p = n && web.penned(n); if (n && !p) return lost()
    if (q.has('new') || p && q.has('change') && !p.answered) return write(p || null)
    return p ? q.has('read') ? read(p) : one(n) : journal()
  }
  /** Every page, the latest first, or only those to one person. */
  function journal(only = null) {
    const web = kit.web(), all = web.pages(), whose = [...new Map(all.map(p => [p.to.toLowerCase(), p.to])).values()].reverse()
    page({ title: tr(WRITE), back: '/practise/speaking', bottom: link(tr(web.draft().text.trim() ? k('Carry on writing') : k('Write a page')), HOME + '?new', 'main') },
      h('p', {}, tr('Write a little to somebody you know: a friend, your guide, a neighbour. Then show it to them or send it, and keep what they write back.')), quiet("Don't stop over mistakes. They'll understand, and how they'd say it is what you learn from."),
      whose.length > 1 && h('div', { class: 'row' }, chip(tr('Everyone'), !only, () => journal()), whose.map(w => chip(w, only === w, () => journal(w)))),
      list(all.filter(p => !only || p.to.toLowerCase() === only.toLowerCase()).map(p => { const first = p.text.split('\n')[0]
        return h('li', {}, h('a', { class: 'card', href: `${HOME}?n=${p.id}` }, h('span', { class: 'quiet' }, tr('To %s', p.to) + ' · ' + ago(p.ago)), h('b', { dir: 'auto', lang: spoken(first) }, first.length > 90 ? first.slice(0, 90).trimEnd() + '…' : first), h('span', { class: 'quiet' }, tr(p.answered ? k("They've answered") : k('No answer yet'))))) })), APART())
  }
  /** Writing a new page, which is kept letter by letter until it's done, or changing [old]. */
  function write(old) {
    const web = kit.web(), d = web.draft(), { most, long } = web.penReader(); let who = old ? old.to : d.who, script = old?.script || d.script, turn = web.pages().length, asked = false, looked = null
    const keep = () => { if (!old) web.drafted(who, text.value, script) }, before = h('div', { class: 'part' }), spelled = h('div', { class: 'row', role: 'group', 'aria-label': tr('Pick the word') }), after = h('div', { class: 'part' })
    const text = h('textarea', { rows: 8, dir: 'auto', maxlength: most, oninput: () => { keep(); look() } }, old ? old.text : d.text), name = h('input', { type: 'text', dir: 'auto', maxlength: long, value: who, oninput: e => { who = e.target.value; keep(); look() } })
    const done = button(tr('Keep this page'), () => { hush(); if (old) { web.penRewrite(old.id, text.value); go(`${HOME}?n=${old.id}`, true) } else { const id = web.penKeep(); if (id) go(`${HOME}?n=${id}`, true) } }, 'main')
    const put = t => { text.value = t.slice(0, most); text.focus(); text.setSelectionRange(text.value.length, text.value.length); keep(); look() }
    const people = old ? [] : web.penPeople().map(p => chip(p, false, () => { who = name.value = p; keep(); look() })), names = NAMES.map(([id, label, l]) => chip(label, false, () => { script = id; keep(); looked = null; look() }, l))
    /** What the last word in Latin letters could be, for a keyboard without the letters. */
    async function spell() {
      const word = web.penLatin(text.value), now = word && script + word; if (now === looked) return; looked = now; if (!word) return spelled.replaceChildren()
      await new Promise(ok => setTimeout(ok, 150)); if (now !== looked) return
      const got = await ask({ spell: [word, script] }).catch(() => []); if (now !== looked || !text.isConnected) return
      spelled.replaceChildren(...got.map(w => h('button', { type: 'button', class: 'chip', lang: lang(script), onclick: () => put(web.penPut(text.value, w)) }, w)))
    }
    let drawn = ''
    function look() {
      const blank = !text.value.trim(), i = web.penIdea(turn), now = [blank, turn, asked].join(); done.disabled = blank || !who.trim()
      people.forEach(c => c.setAttribute('aria-pressed', String(c.textContent === who))); names.forEach((c, n) => c.setAttribute('aria-pressed', String(NAMES[n][0] === script))); spell()
      if (now === drawn) return; drawn = now
      before.replaceChildren(...blank ? [h('section', { class: 'panel soft' }, h('b', {}, i.todo), quiet('You could begin like this'), scripts(i.begin), speak(i.begin), h('div', { class: 'row' }, button(tr('Begin with this'), () => { hush(); asked = false; put(web.penAdd(text.value, i.begins[script])) }, 'tonal'), button(tr('Another idea'), () => { hush(); turn++; look(); before.querySelectorAll('.row button')[1]?.focus() }, 'plain')))] : [])
      after.replaceChildren(...blank ? [quiet("If your keyboard doesn't have the letters, type a word in Latin letters, or in English, and pick it from what comes up.")] : asked || old ? [] : [h('section', { class: 'panel' }, quiet("End with a question, and they'll have something to answer:"), scripts(i.ask), speak(i.ask), button(tr('Add this question'), () => { hush(); asked = true; put(web.penAdd(text.value, i.asks[script])) }, 'edge'))])
    }
    page({ title: tr(WRITE), back: old ? `${HOME}?n=${old.id}` : HOME, bottom: done }, old ? h('h2', { dir: 'auto' }, tr('To %s', old.to)) : [h('label', {}, tr('Who is it for?'), name), people.length > 0 && h('div', { class: 'row' }, people)],
      h('div', { class: 'row' }, names), before, h('label', {}, tr("What you'd like to tell them"), text), spelled, after, APART()); look()
  }
  /** What somebody wrote, as they wrote it, and on request a line at a time, to hear and to look its words up. */
  function body(text) {
    const box = h('section', { class: 'panel' }), plain = () => text.split('\n').filter(l => l.trim()).map(written)
    const still = () => box.replaceChildren(...plain(), ...!spoken(text) ? [] : [button(tr('Look at it word by word'), close, 'plain')])
    async function close() {
      const all = await ask({ both: text }).catch(() => null); if (!box.isConnected) return; if (!all) return said(tr('Check the connection and try again.'))
      box.replaceChildren(quiet('Tap any word to see what it means, and to keep it.'), ...all.flatMap(l => [kit.asking(l, false), speak(l)]).filter(Boolean), button(tr('As it was written'), () => { hush(); still() }, 'plain')); box.querySelector('.w')?.focus()
    }
    still(); return box
  }
  /** One page: what was written, ways to get it to them, and their answer. */
  function one(id, changing = false) {
    const web = kit.web(), p = web.penned(id), reader = `${HOME}?n=${id}&read`, show = (label, kind) => button(label, () => { hush(); web.penShown(id); go(reader) }, kind); let answer = p.answer, better = p.better
    const keep = button(tr('Keep their answer'), () => { web.penAnswer(id, answer, better); one(id) }, 'edge'), wrote = body(p.text), look = () => { keep.disabled = !answer.trim() && !better.trim() && !p.answered }; look()
    page({ title: tr('To %s', p.to), back: HOME, bottom: p.answered ? web.draft().text.trim() ? link(tr('Carry on writing'), HOME + '?new', 'main') : button(tr('Write back to them'), () => { web.drafted(p.to, '', web.draft().script); go(HOME + '?new') }, 'main') : show(tr('Show it to them'), 'main') },
      h('p', { class: 'quiet' }, ago(p.ago)), wrote,
      h('div', { class: 'row' }, navigator.share && button(tr('Share'), () => { web.penShown(id); pass(p.text) }, 'edge'), button(tr('Copy'), async () => { try { await navigator.clipboard.writeText(p.text); said(tr('Copied.')) } catch { getSelection().selectAllChildren(wrote) } }, 'edge'), p.answered ? show(tr('Show it to them'), 'edge') : link(tr('Change it'), `${HOME}?n=${id}&change`, 'edge')),
      p.shown >= 0 && quiet('You last showed or sent it: %s', ago(p.shown)), h('h2', {}, tr('Their answer')),
      p.answered && !changing ? [p.answer.trim() && body(p.answer), p.better.trim() && [h('h3', {}, tr("How they'd write it")), body(p.better), quiet('Put it beside yours. What did they say in another way?')], button(tr('Change their answer'), () => { hush(); one(id, true) }, 'plain')]
        : [quiet('They can write it here, or you can put in what they sent you or told you.'), typed(tr('What they answered'), answer, v => { answer = v; look() }, { maxlength: 4000 }), typed(tr("How they'd write it"), better, v => { better = v; look() }, { maxlength: 4000 }), keep],
      APART(), surely(tr('Remove this page'), tr('Remove this?'), tr('Remove'), () => { hush(); web.penRemove(id); go(HOME, true) }))
  }
  /** The page as the person it's for reads it, with nothing else of the journal in sight, and room for them to answer. What they write is kept letter by letter. */
  function read(p) {
    const web = kit.web(), r = web.penReader(), own = p.script || web.draft().script; let script = own, answer = p.answer, better = p.better
    const hello = h('p', {}), text = h('section', { class: 'panel soft' }), note = h('div', {}), keep = () => web.penAnswer(p.id, answer, better), field = (value, set) => h('textarea', { rows: 4, dir: 'auto', maxlength: r.most, oninput: e => { set(e.target.value); keep() } }, value)
    const names = NAMES.map(([id, label, l]) => chip(label, false, () => { script = id; draw() }, l)), a = h('span', {}), b = h('span', {})
    async function draw() {
      const now = script; for (const [e, t] of [[hello, r.hello], [a, r.answer], [b, r.better]]) { e.textContent = t[now]; e.lang = lang(now); e.dir = now === 'script' ? 'rtl' : 'ltr' }
      names.forEach((c, n) => c.setAttribute('aria-pressed', String(NAMES[n][0] === now))); note.replaceChildren()
      const all = now === own ? null : await ask({ both: p.text }).catch(() => 'failed'); if (now !== script) return
      if (all === 'failed') { script = own; said(tr('Check the connection and try again.')); return draw() }
      text.replaceChildren(...(all ? all.map(l => now === 'script' ? l.ur : l.hi) : p.text.split('\n').filter(l => l.trim())).map(written)); if (all) note.append(quiet('The app put it into this script, so a word may be spelled wrong.'))
    }
    page({ title: tr('For %s', p.to), back: `${HOME}?n=${p.id}`, bottom: link(tr('Done'), `${HOME}?n=${p.id}`, 'main') }, hello, text, p.script && h('div', { class: 'row' }, names), note, h('label', {}, a, field(answer, v => { answer = v })), h('label', {}, b, field(better, v => { better = v }))); draw()
  }
  return { writing }
}
