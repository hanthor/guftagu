// Games for two screens, or for one that goes back and forth: each side knows half of it. The rules are the app's (Barrier and Halves in the core).
// The address holds the whole game after its #, which browsers send nowhere. Nothing that is drawn here leaves the page.
import { h } from './dom.js'

export default function pages(kit) {
  const { tr, quiet, page, button, link, chip, scripts, voice, said, drawn, picture } = kit
  function partner() {
    const web = kit.web()
    const decoded = web.barrierDecode(location.hash)
    let game = decoded?.game || 'grid16'
    let seed = decoded?.seed ?? (Math.floor(Math.random() * 999000) + 1000)
    let role = decoded?.role || 'learner'
    let script = decoded?.script || (web.settings().hindiFirst ? 'hi' : 'ur')
    let byEar = !!decoded?.byEar
    let round = decoded?.round ?? 0
    let symmetric = role === 'peerA' || role === 'peerB'
    let picks = new Map(), revealed = false, revealCue = !byEar
    /** Where on the board a thing in hand came from, and what each side has drawn. */
    let held = null, strokes = {}
    const fresh = () => { picks = new Map(); revealed = false; held = null; strokes = {} }
    /** The other half on this same screen stays as it was, so that a phone can go back and forth across a table. */
    const turn = to => { role = to; held = null; render() }
    const partnerOf = () => symmetric ? (role === 'peerA' ? 'peerB' : 'peerA') : 'helper'
    const syncHash = () => history.replaceState(history.state, '', '/partner' + web.barrierEncode(game, seed, role, script, byEar, round))
    const speakNow = line => voice.say('partner', [line], { whole: true })
    const helperWord = (hi, ur) => script === 'ur' ? ur : hi
    const helperTitle = () => helperWord('आधी जानकारी', 'نصف معلومات')
    const hearLabel = () => helperWord('▶ सुनिए', '▶ سنیے')
    const badgeText = b => `${b.badge.n} · ${b.badge.word.hi} / ${b.badge.word.ur}`
    const imgOf = pic => pic && picture(pic) && h('img', { src: picture(pic), alt: '', class: 'leaf' })

    voice.ready()

    // ---- Games with things to arrange, to draw or to tell apart.
    const put = () => [...picks].map(([n, x]) => n + ':' + x).join(' ')
    const across = () => role === 'peerA' ? 'peerB' : role === 'peerB' ? 'peerA' : 'learner'
    const words = (line, english = true) => h('div', { class: 'grow' }, h('p', { class: 't', lang: script, dir: script === 'ur' ? 'rtl' : 'ltr' }, line[script]), english && !web.settings().only && h('p', { class: 'quiet' }, line.en))
    /** The board or the drawing: "" as this side has it, "whole" as it should be, "across" as the other side has it. [open] are the places to tap, [marks] and [amiss] those that stand out. */
    const board = (b, which = '', open = [], marks = [], amiss = [], tap = null) => h('div', { class: 'board' }, drawn(b.half.svg(put(), which)), open.map(id => {
      const n = b.half.spots.findIndex(p => p.id === id), p = b.half.spots[n], cls = 'spot' + (amiss.includes(id) ? ' amiss' : marks.includes(id) ? ' marked' : '') + (which === 'whole' || b.half.standing(put()).includes(id) ? ' taken' : '')
      const e = tap ? h('button', { type: 'button', class: cls, 'aria-label': tr('Place %d', n + 1), 'aria-pressed': String(marks.includes(id)), 'data-place': id, onclick: () => tap(id) }) : h('span', { class: cls, 'data-place': id, 'aria-hidden': 'true' })
      e.style.left = p.x / 1.2 + '%'; e.style.top = p.y / .8 + '%'; return e
    }))
    /** What [whose] side has drawn, over what was on their sheet to begin with. With [open] there can be more. */
    function sheet(b, which, whose, open) {
      const box = board(b, which), canvas = h('canvas', { class: 'over', width: '720', height: '480' }); let mod = null, draft = null
      const paint = () => { if (mod) mod.renderSketchCanvas(canvas, { mode: 'live', strokes: strokes[whose] || [] }, -1, { draftStroke: draft, bare: true }) }
      kit.sketches().then(m => { mod = m; paint() }).catch(() => said(tr('Check the connection and try again.')))
      if (open) {
        const part = (v, n) => Math.max(0, Math.min(1, v / Math.max(1, n))), at = e => { const r = canvas.getBoundingClientRect(); return [part(e.clientX - r.left, r.width), part(e.clientY - r.top, r.height)] }
        const end = () => { if (draft) strokes[whose] = [...strokes[whose] || [], draft]; draft = null; paint() }
        canvas.addEventListener('pointerdown', e => { canvas.setPointerCapture?.(e.pointerId); draft = { color: 0, points: [at(e)] }; paint() })
        canvas.addEventListener('pointermove', e => { if (draft) { draft.points.push(at(e)); paint() } })
        canvas.addEventListener('pointerup', end); canvas.addEventListener('pointercancel', end)
      }
      box.append(canvas); return [box, open && h('div', { class: 'row' }, button(tr('Undo'), () => { strokes[whose] = (strokes[whose] || []).slice(0, -1); paint() }, 'edge'), button(tr('Clear'), () => { strokes[whose] = []; paint() }, 'edge'))]
    }
    const view = b => board(b)
    /** What this side has to say. By ear, only what it is about can be read. */
    const factPanels = b => b.half.facts.map(f => h('section', { class: 'panel' }, h('div', { class: 'row' },
      (!byEar || revealCue) && h('div', { class: 'grow' }, h('p', { class: 't big', lang: script, dir: script === 'ur' ? 'rtl' : 'ltr' }, f.line[script])),
      byEar && !revealCue && h('div', { class: 'grow' }, h('p', { class: 't big', lang: script, dir: script === 'ur' ? 'rtl' : 'ltr' }, f.label[script])), h('button', { type: 'button', class: 'tonal', onclick: () => speakNow(f.line) }, hearLabel()))))
    function halfSection(b, asked) {
      const x = b.half, answers = asked.map(s => s.answer), chosen = [...picks.values()], asks = asked.length > 0, parts = []
      if (asks && !revealed) parts.push(h('h2', {}, tr('Ask your partner')), game === 'place' ? quiet('Tap the thing, then its place') : game === 'draw' ? quiet('Draw it here or on paper. Then let your partner see it, and change what they tell you to.')
        : quiet("This is your picture. Your partner's is different in three places. Tap those places."))
      if (game === 'place') {
        const known = b.slots.filter(s => s.knows).map(s => s.answer), right = asked.filter(s => picks.get(s.index) === s.answer).map(s => s.answer)
        if (revealed) parts.push(board(b, 'whole', answers, right, answers.filter(a => !right.includes(a))))
        else parts.push(board(b, '', asks ? x.spots.map(p => p.id).filter(id => !known.includes(id)) : [], [], [], id => {
          const there = [...picks].find(([, at]) => at === id)
          // What stands there already is picked up.
          if (there) held = there[0]; else if (held != null) { picks.set(held, id); held = null } else return
          render()
        }), asks && h('div', { class: 'tray' }, x.things.map((t, n) => h('button', { type: 'button', class: 'which' + (t.slot === held ? ' right' : ''), 'aria-label': tr('Picture %d', n + 1), 'aria-pressed': String(t.slot === held), 'data-slot': t.slot, onclick: () => { held = t.slot; render() } }, drawn(t.svg)))))
      } else if (game === 'differ') {
        if (revealed) parts.push(h('div', { class: 'part look' }, h('h3', {}, tr('Your picture')), board(b, '', [...new Set([...answers, ...chosen])], answers, chosen.filter(c => !answers.includes(c))), h('h3', {}, tr("Your partner's picture")), board(b, 'across', answers, answers)))
        else parts.push(board(b, '', asks ? x.spots.map(p => p.id) : [], chosen, [], id => { const m = x.mark(put(), id); if (!m) return; if (m.at) picks.set(m.slot, m.at); else picks.delete(m.slot); render() }))
      } else {
        if (!asks) parts.push(board(b))
        else if (revealed) parts.push(h('div', { class: 'part look' }, h('h3', {}, tr('The drawing')), board(b, 'whole'), strokes[role]?.length > 0 && [h('h3', {}, tr('Your drawing')), sheet(b, '', role, false)]))
        else parts.push(sheet(b, '', role, true))
        const other = across()
        if (!revealed && strokes[other]?.length) parts.push(h('div', { class: 'panel' }, h('h3', {}, tr("Your partner's drawing so far")), quiet('Tell them what to change.'), sheet(b, 'across', other, false)))
      }
      if (revealed && asks) parts.push(game === 'draw' && quiet('Tap what you got right.'), asked.map(s => {
        const ok = game === 'differ' ? chosen.includes(s.answer) : picks.get(s.index) === s.answer, mark = ok ? '✓ ' : '✗ '
        if (game === 'draw') return h('div', { class: 'row' }, chip(s.detail[script], ok, () => { if (ok) picks.delete(s.index); else picks.set(s.index, s.answer); render() }, script), button(hearLabel(), () => speakNow(s.detail), 'tonal'))
        const lines = game === 'differ' ? x.both(s.answer).map((l, n) => [n ? tr("Your partner's picture") : mark + tr('Your picture'), l]) : [[mark, s.detail]]
        return h('div', { class: 'panel' }, lines.map(([name, l]) => h('div', { class: 'row' }, h('b', {}, name), words(l), button(hearLabel(), () => speakNow(l), 'tonal'))))
      }))
      else if (x.facts.length) parts.push(h('section', { class: 'panel soft' }, h('h2', {}, tr('Your half to share')), h('p', { class: 't', lang: script, dir: script === 'ur' ? 'rtl' : 'ltr' }, b.helperCue[script]), button(hearLabel(), () => speakNow(b.helperCue), 'tonal'),
        x.facts.map(f => h('div', { class: 'panel' }, h('div', { class: 'row' }, words(byEar ? f.label : f.line), button(hearLabel(), () => speakNow(f.line), 'tonal'))))))
      return parts
    }

    function render() {
      const b = web.barrierBoard(game, seed, round, role)
      const known = b.slots.filter(sl => sl.knows), asked = b.slots.filter(sl => sl.asks)
      const isLinkHelper = decoded?.role === 'helper'
      const isHelper = role === 'helper'
      const nextRound = () => { round++; fresh(); revealCue = !byEar; if (decoded) syncHash(); render(); scrollTo(0, 0) }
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
          badge, b.half && view(b), cuePanel, b.half ? factPanels(b) : slotPanels)
        document.documentElement.lang = script
        document.documentElement.dir = script === 'ur' ? 'rtl' : 'ltr'
        document.title = helperTitle()
        return
      }

      const games = web.barrierGames()
      const setup = h('details', { class: 'panel', open: !decoded },
        h('summary', {}, tr('Choose a game')),
        h('div', { class: 'row' }, games.map(g => chip(g.title, game === g.wire, async () => {
          if (g.scene) try { await kit.halves() } catch { return said(tr('Check the connection and try again.')) }
          if (!setup.isConnected) return
          game = g.wire; round = 0; fresh(); render()
        }))),
        h('div', { class: 'row' },
          chip(tr('One helper'), !symmetric, () => { symmetric = false; role = 'learner'; fresh(); render() }),
          chip(tr('Two-way (50/50)'), symmetric, () => { symmetric = true; role = 'peerA'; fresh(); render() })),
        h('div', { class: 'row' },
          chip(symmetric ? tr('Side A') : tr("Learner's half"), role === 'learner' || role === 'peerA', () => turn(symmetric ? 'peerA' : 'learner')),
          chip(symmetric ? tr('Side B') : tr("Helper's half"), role === 'helper' || role === 'peerB', () => turn(symmetric ? 'peerB' : 'helper'))),
        h('div', { class: 'row' },
          chip('हिन्दी', script === 'hi', () => { script = 'hi'; render() }, 'hi'),
          chip('اردو', script === 'ur', () => { script = 'ur'; render() }, 'ur'),
          chip(tr('By ear (no reading)'), byEar, () => { byEar = !byEar; revealCue = !byEar; render() })),
        h('div', { class: 'row' },
          button(tr('Copy partner link'), async () => {
            const url = location.origin + '/partner' + web.barrierEncode(game, seed, partnerOf(), script, byEar, round)
            try { await navigator.clipboard.writeText(url); said(tr('Copied.')) } catch { said(url) }
          }, 'edge'),
          button(tr('New round'), () => { seed = Math.floor(Math.random() * 999000) + 1000; round = 0; fresh(); render() })))

      const knownSection = !b.half && known.length > 0 && h('section', { class: 'panel soft' },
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

      const rightCount = b.half ? b.half.right(put()) : asked.filter(sl => picks.get(sl.index) === sl.answer).length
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

      const slotsSection = !b.half && game !== 'grid16' && asked.length > 0 && h('section', { class: 'part' },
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
      if (!revealed && asked.length > 0 && picks.size === 0 && game !== 'draw') bottom.disabled = true

      page({ title: tr('Half the facts each'), back: '/', bottom },
        badge, setup, b.half && halfSection(b, asked), knownSection, gridSection, slotsSection,
        revealed && asked.length > 0 && h('section', { class: 'panel soft' }, h('h2', {}, tr('You matched %d of %d', rightCount, asked.length))))
    }
    render()
  }
  return partner
}
