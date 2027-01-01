// Pairs this browser with a learner's phone, and sends it stories recorded or kept here. The page is /pair, for whoever helps the learner.
// Everything goes over iroh, as between two phones (IrohTransport.kt), and the frames are those of PairProtocol.kt. A test there reads the ones made here.
// The only addresses this contacts are iroh's relays, which pass on what they can't read, and its directory of which relay to use. Only /pair may reach them (_headers), and only after someone taps Connect.
import init, { Node, qr } from '../pair/made/pair.js'
import { h } from './dom.js'
import { packed } from './opus.js'
import { clock, record } from './tape.js'

const KEPT = 'guftagu-pair', MOST = 1048576, hex = b => [...b].map(x => x.toString(16).padStart(2, '0')).join(''), random = n => crypto.getRandomValues(new Uint8Array(n))
const SAFE = /^private_[A-Za-z0-9_-]{1,64}$/, SAFE_CLIP = /^[A-Za-z0-9_-]{1,64}$/

// ---- What is said over a connection.
export const uri = ({ ticket, name, script, nonce }) => `guftagu://pair/v1?t=${encodeURIComponent(ticket)}&n=${encodeURIComponent(name)}&r=nurturer&s=${script}&c=${nonce}`
export const ack = (accepted, name, script) => ({ type: 'HELLO_ACK', version: 1, accepted, role: 'nurturer', alias: name, script, reason: accepted ? '' : 'unauthorized' })
export const offer = (s, sound, sum) => ({ type: 'STORY_OFFER', id: s.id, title: s.title, speaker: s.speaker, audioExt: sound.ext, bytes: sound.bytes.length, sha256: sum, seconds: sound.seconds, script: s.script, createdAt: s.createdAt })
/** The story as the phone keeps it. The phone works out the other script and the words in it. */
export const story = (s, sound, sum) => ({ id: s.id, title: s.title, speaker: s.speaker, source: 'nurturer', audioFile: '', audioExt: sound.ext, seconds: sound.seconds, createdAt: s.createdAt, script: s.script, sent: true, sha256: sum, segments: [{ start: 0, end: sound.seconds, ur: s.script === 'ur' ? s.transcript : '', hi: s.script === 'hi' ? s.transcript : '', ro: '', beats: '' }], linkedWords: [], ...s.friend ? { friend: s.friend } : {} })
export const clip = (id, c, sound, sum) => ({ type: 'CLARIFICATION_CLIP', storyId: id, clarificationId: c.id, word: c.word, startMs: Math.round(c.startMs || 0), endMs: Math.round(c.endMs || 0), audioExt: sound.ext, bytes: sound.bytes.length, sha256: sum, seconds: sound.seconds })
/** What to say to a phone that asks for something only another phone can do, or null if it needs no answer. */
export const refusal = f => ({ SESSION_START: { type: 'SESSION_END', sessionId: f.sessionId, reason: 'done' }, BARRIER_START: { type: 'SESSION_END', sessionId: f.sessionId, reason: 'done' }, STORY_OFFER: { type: 'STORY_ACCEPT', id: f.id, accepted: false, reason: 'browser' }, PANEL_RECORDING: { type: 'STORY_ACK', id: f.stepId, received: false, reason: 'browser' }, CLARIFICATION_CLIP: { type: 'STORY_ACK', id: f.clarificationId, received: false, reason: 'browser' }, SKETCH_BUNDLE: { type: 'STORY_ACK', id: f.storyId, received: false, reason: 'browser' } })[f.type] ?? null

export const packet = body => { const b = typeof body === 'string' ? new TextEncoder().encode(body) : body, out = new Uint8Array(4 + b.length); new DataView(out.buffer).setUint32(0, b.length); out.set(b, 4); return out }
const say = (pipe, frame) => pipe.write(packet(JSON.stringify(frame)))
async function listen(pipe, most = MOST) {
  const b = await pipe.read(4), n = new DataView(b.buffer, b.byteOffset).getUint32(0); if (!n || n > most) throw new Error('frame')
  return JSON.parse(new TextDecoder().decode(await pipe.read(n)))
}
const within = (ms, act) => { let t; return Promise.race([act, new Promise((_, no) => { t = setTimeout(() => no(new Error('slow')), ms) })]).finally(() => clearTimeout(t)) }
const digest = async bytes => hex(new Uint8Array(await crypto.subtle.digest('SHA-256', bytes)))

/** Sends [s] and its word clips over [link], telling [tick] how far it is, from 0 to 1. Throws if the phone doesn't say that it has all of it. */
async function send(link, s, tick) {
  const pour = async (pipe, bytes) => { for (let i = 0; i < bytes.length; i += 32768) { await pipe.write(bytes.subarray(i, i + 32768)); tick(Math.min(1, (i + 32768) / bytes.length)) } }
  const sound = await packed(s.blob), sum = await digest(sound.bytes), pipe = await link.open()
  await say(pipe, offer(s, sound, sum))
  if (!(await listen(pipe)).accepted) throw new Error('declined')
  await pour(pipe, sound.bytes); await say(pipe, story(s, sound, sum)); pipe.finish()
  if (!(await listen(pipe)).received) throw new Error('declined')
  for (const c of s.clarifications || []) if (c.blob && c.word && SAFE_CLIP.test(c.id)) {
    const small = await packed(c.blob), sum = await digest(small.bytes), pipe = await link.open()
    await say(pipe, clip(s.id, c, small, sum)); await pour(pipe, small.bytes); pipe.finish()
    if (!(await listen(pipe)).received) throw new Error('declined')
  }
}

// ---- The page.
export default function pairing(kit) {
  const { tr, quiet, page, button, chip, said, wasm } = kit
  const kept = (() => { try { return JSON.parse(localStorage.getItem(KEPT)) } catch { return null } })() || {}
  const me = { key: null, name: '', script: '', peers: [], sent: {}, ...kept }
  const save = () => { try { localStorage.setItem(KEPT, JSON.stringify(me)) } catch { /* Then the phone is paired again next time. */ } }
  const script = () => me.script || kit.script()   // as they read the page, until they choose
  let node = null, nonce = '', free = null   // the connection, the word that lets one new phone in, and a way to let another tab have it

  return function show() {
    const links = new Map(), going = new Map()   // the phones on the line, and what is being sent to them
    let state = 'off', note = '', rows = [], studio = null, take = null, tape = null, over = null
    const codeBox = h('section', { class: 'panel half' }), peerBox = h('section', { class: 'panel' }), storyBox = h('div', { class: 'play' }), recordBox = h('section', { class: 'panel half' }), status = h('p', { class: 'quiet', role: 'status' })
    const tell = text => { note = text; status.textContent = text }
    const title = h('input', { type: 'text', maxlength: 80, dir: 'auto', 'aria-label': tr('Story title'), placeholder: tr('Story title') })

    // ---- Being found, and letting phones in.
    async function start() {
      if (state !== 'off') return
      state = 'starting'; tell(''); draw()
      try {
        // Two tabs with one name would take each other's calls.
        if (navigator.locks && !free) { const got = await new Promise(ok => navigator.locks.request(KEPT, { ifAvailable: true }, lock => { ok(!!lock); return lock && new Promise(done => { free = done }) })); if (!got) { state = 'off'; tell(tr('This page is open in another tab. Use that one, or close it first.')); return draw() } }
        await init({ module_or_path: wasm })
        if (signal.aborted) return stop()
        if (!/^[0-9a-f]{64}$/.test(me.key || '')) { me.key = hex(random(32)); save() }
        const mine = await Node.start(Uint8Array.from(me.key.match(/../g), x => parseInt(x, 16)))
        node = mine
        await within(30000, mine.online())
        if (signal.aborted) return stop()
        nonce = hex(random(12)); state = 'on'; draw(); answer(mine)
      } catch (e) { if (signal.aborted) return stop(); console.warn(e); stop(); state = 'off'; tell(navigator.onLine ? tr("That didn't connect. Check the connection and try again.") : tr('Pairing needs the internet.')); draw() }
    }
    function stop() { for (const p of links.values()) p.link.close('bye'); links.clear(); node?.close(); node = null; free?.(); free = null }
    async function answer(mine) { for (let link; (link = await mine.accept());) greet(link).catch(() => link.close('')) }
    /** Lets in a phone that is known, or that holds the word in the code, which then stops working. */
    async function greet(link) {
      const pipe = await within(10000, link.accept()), hello = pipe && await within(10000, listen(pipe, 4096)), id = link.id(); if (hello?.type !== 'HELLO') return link.close('')
      const old = me.peers.find(p => p.id === id), welcome = !!old || !!nonce && hello.nonce === nonce
      if (welcome && !old) nonce = hex(random(12))
      await say(pipe, ack(welcome, me.name || tr('Guide'), script())); pipe.finish()
      // Time for it to hear why, before the line goes.
      if (!welcome) return void setTimeout(() => link.close('unauthorized'), 1000)
      const peer = old || { id, name: '' }; peer.at = Date.now(); if (!old) me.peers.push(peer); save()
      links.get(id)?.link.close('again'); const on = { link, peer }; links.set(id, on); tell(tr('%s is connected.', called(peer))); draw()
      for (let more; (more = await link.accept());) other(link, more).catch(() => {})
      if (links.get(id) === on) { links.delete(id); if (!signal.aborted) { tell(tr('%s left. They can tap Reconnect in the app.', called(peer))); draw() } }
    }
    async function other(link, pipe) {
      const f = await listen(pipe), no = refusal(f); if (!no) return
      if (no.type === 'SESSION_END') { tell(tr('They started something for two phones. That needs the app on both.')); const back = await link.open(); await say(back, no); back.finish() }
      else { await say(pipe, no); pipe.finish() }
    }
    const called = p => p.name || (me.peers.length > 1 ? tr('Learner %d', me.peers.indexOf(p) + 1) : tr('Your learner'))

    // ---- Stories.
    async function give(s, { link, peer }) {
      if (going.has(s.id)) return
      going.set(s.id, 0); drawStories()
      try {
        await send(link, { ...s, speaker: s.speaker || me.name || tr('Guide'), transcript: s.transcript || '' }, far => { going.set(s.id, far); const bar = storyBox.querySelector(`[data-id="${s.id}"] progress`); if (bar) bar.value = far })
        me.sent[s.id] = [...new Set([...me.sent[s.id] || [], peer.id])]; save(); tell(tr('“%s” is on their phone.', s.title))
      } catch (e) { tell(e.message === 'long' ? tr('That recording is over 30 minutes.') : e.name === 'EncodingError' ? tr("This recording didn't play.") : tr("“%s” didn't arrive. Try again.", s.title)) }
      going.delete(s.id); if (!signal.aborted) drawStories()
    }
    async function look() {
      // Not what was recorded for one activity, such as a talk about somebody's story: that never leaves this browser.
      try { studio ??= await kit.studio(); rows = (await studio.listStories()).filter(s => s.blob && !s.apart && SAFE.test(s.id)) } catch { rows = [] }
      if (!signal.aborted) drawStories()
    }
    function drawStories() {
      storyBox.replaceChildren(...rows.length ? rows.map(s => { const has = me.sent[s.id] || [], far = going.get(s.id)
        return h('section', { class: 'panel', 'data-id': s.id }, h('b', { dir: 'auto' }, s.title), s.speaker && h('p', { class: 'quiet', dir: 'auto' }, s.speaker),
          far != null ? h('progress', { max: 1, value: far, 'aria-label': tr('Sending…') }) : [...links.values()].map(on => h('div', { class: 'row' }, button(links.size > 1 ? tr('Send to %s', called(on.peer)) : has.includes(on.peer.id) ? tr('Send again') : tr('Send'), () => give(s, on), has.includes(on.peer.id) ? 'edge' : 'tonal'), has.includes(on.peer.id) && h('span', { class: 'quiet' }, tr('Sent')))),
          far == null && !links.size && has.length > 0 && h('p', { class: 'quiet' }, tr('Sent'))) }) : [quiet('No stories saved here yet.')])
    }

    // ---- Recording one here, so that the phone stays on the line.
    async function talk() {
      if (tape) return tape.stop()
      const time = h('p', { class: 'mark', role: 'timer' }, clock(0))
      try { tape = await record({ signal, most: 1800, tick: s => { time.textContent = clock(s) } }) } catch { tell(tr('Could not open the microphone.')); return }
      if (signal.aborted) return
      recordBox.replaceChildren(h('h2', {}, tr('Record a story')), time, button(tr('Stop recording'), () => tape?.stop(), 'main')); recordBox.querySelector('button').focus()
      const got = await tape.take; tape = null; if (signal.aborted) return
      take = got; if (!got) tell(tr('Nothing was recorded this time.')); drawRecord()
    }
    async function keep() {
      if (!title.value.trim()) { tell(tr('Give it a title first.')); return title.focus() }
      try { studio ??= await kit.studio(); await studio.saveStory({ id: `private_${Date.now()}_${hex(random(3))}`, title: title.value.trim(), speaker: me.name, script: script(), blob: take.blob, seconds: take.seconds, createdAt: Date.now() }) } catch { return tell(tr("This browser couldn't keep the recording. Private windows don't, and there may be no room left.")) }
      take = null; title.value = ''; tell(tr('Saved in this browser.')); drawRecord(); look()
    }
    function drawRecord() {
      if (over) URL.revokeObjectURL(over); over = take && URL.createObjectURL(take.blob)
      recordBox.replaceChildren(h('h2', {}, tr('Record a story')), ...take ? [h('audio', { controls: true, src: over }), title, h('div', { class: 'row' }, button(tr('Save'), keep, 'tonal'), button(tr("Don't keep it"), () => { take = null; drawRecord() }, 'edge'))]
        : [quiet('Something from your life, a minute or two long. Speak as you would to a friend.'), h('div', { class: 'row' }, button(tr('Record a story'), talk, 'tonal', 'mic')), h('p', {}, h('a', { href: '/studio', target: '_blank' }, tr('Choose a sound file, or write down what is said (opens a new tab)')))])
    }

    // ---- The rest of it.
    function code() {
      const link = uri({ ticket: node.ticket(), name: me.name || tr('Guide'), script: script(), nonce }), [wide, ...dark] = qr(link), NS = 'http://www.w3.org/2000/svg', svg = document.createElementNS(NS, 'svg'), p = document.createElementNS(NS, 'path')
      svg.setAttribute('viewBox', `-4 -4 ${wide + 8} ${wide + 8}`); svg.setAttribute('role', 'img'); svg.setAttribute('aria-label', tr('Pairing code')); svg.classList.add('qr')
      p.setAttribute('d', dark.map((d, i) => d ? `M${i % wide} ${Math.floor(i / wide)}h1v1h-1z` : '').join('')); svg.append(p)
      return [svg, button(tr('Copy pairing link'), async () => { try { await navigator.clipboard.writeText(link); said(tr('Copied.')) } catch { tell(link) } }, 'edge')]
    }
    function draw() {
      const known = me.peers.length > 0, ready = state === 'on'
      if (state === 'on') codeBox.replaceChildren(h('h2', {}, known ? tr('Pair another phone') : tr('Pair their phone')), h('ol', {}, h('li', {}, tr("On the learner's phone, open Guftagu and go to Recordings and stories.")), h('li', {}, tr('Tap “Pair with a guide”, then “Scan QR”.')), h('li', {}, tr('Point the phone at this code.'))), ...code(), quiet('Not in the same place? Send them the link. They paste it under “Scan QR”. It works once, while this page is open.'))
      else codeBox.replaceChildren(h('h2', {}, tr('Before you connect')), h('label', {}, tr('Your name, as the learner knows you'), h('input', { type: 'text', maxlength: 32, dir: 'auto', value: me.name, oninput: e => { me.name = e.target.value.trim(); save() } })),
        h('div', { class: 'row', role: 'group', 'aria-label': tr('The script you write in') }, h('span', {}, tr('The script you write in')), [['hi', 'हिन्दी'], ['ur', 'اردو']].map(([s, name]) => chip(name, script() === s, () => { me.script = s; save(); draw() }, s))),
        button(state === 'starting' ? tr('Connecting…') : tr('Connect'), start, 'main'), quiet('Stories go to the phone encrypted, through a relay run by the makers of iroh. The relay sees your internet address and how much you send. It can’t read what you send.'))
      const go = codeBox.querySelector('button.main'); if (go) go.disabled = state === 'starting'
      peerBox.classList.toggle('hide', !known)
      peerBox.replaceChildren(h('h2', {}, tr('Learners')), ...me.peers.map(p => { const on = links.get(p.id)
        return h('div', { class: 'play', 'data-peer': '' }, h('label', {}, tr('Name'), h('input', { type: 'text', maxlength: 32, dir: 'auto', value: p.name, placeholder: called(p), onchange: e => { p.name = e.target.value.trim(); save(); draw() } })),
          h('div', { class: 'row' }, h('span', { class: on ? 'fit' : 'quiet' }, on ? tr('Connected') : tr('Not connected')), on ? button(tr('Disconnect'), () => on.link.close('bye'), 'edge') : button(tr('Forget'), () => { me.peers = me.peers.filter(x => x !== p); save(); draw() }, 'edge'))) }),
        ...links.size ? [] : [quiet(ready ? 'In the app, they open “Pair with a guide” and tap Reconnect.' : 'Tap Connect here first. Then, in the app, they open “Pair with a guide” and tap Reconnect.')])
      drawStories()
    }
    const signal = page({ title: tr("Pair with a learner's phone"), back: '/recordings' },
      quiet('For someone who speaks the language: record stories on this computer and send them to a learner who has the Android app. Keep this page open while you send.'),
      kit.tongue(show), status, peerBox, codeBox, recordBox, h('h2', {}, tr('Your stories')), storyBox)
    signal.addEventListener('abort', () => { stop(); if (over) URL.revokeObjectURL(over) })
    addEventListener('pagehide', stop, { signal }); addEventListener('focus', look, { signal })
    draw(); drawRecord(); look()
  }
}
