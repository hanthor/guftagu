// Starts the Worker on this machine and talks to it as an assistant's app would.  npm test
// Needs `npm run data` first. Set GUFTAGU_URL to test one that is already running.
import test, { after, before } from 'node:test'
import assert from 'node:assert/strict'
import { spawn } from 'node:child_process'
import { existsSync, readdirSync, readFileSync, writeFileSync } from 'node:fs'
import { Client, StreamableHTTPClientTransport } from '@modelcontextprotocol/client'

const here = new URL('.', import.meta.url), PORT = 8791, BASE = process.env.GUFTAGU_URL || `http://localhost:${PORT}`
const { clips } = JSON.parse(readFileSync(new URL('src/data/index.json', here))), { tasks } = JSON.parse(readFileSync(new URL('src/data/talk.json', here)))
const textOf = id => JSON.parse(readFileSync(new URL(`public/text/${id}.json`, here))).segments.map(([, , speaker, roman, devanagari, nastaliq, english]) => ({ speaker, roman, devanagari, nastaliq, english }))
const words = s => s.split(/\s+/).length
const wait = ms => new Promise(r => setTimeout(r, ms))
let dev, c
/** The tests make more calls than one address may in a minute. On this machine each 400 come from a new address; a server online sees the real one. */
let calls = 0; const often = (url, o = {}) => { const headers = new Headers(o.headers); if (!process.env.GUFTAGU_URL) headers.set('CF-Connecting-IP', `192.0.2.${1 + Math.floor(calls++ / 400) % 250}`); return fetch(url, { ...o, headers }) }

const call = async (name, args = {}) => { const r = await c.callTool({ name, arguments: args }); return { ...(r.structuredContent ?? { text: r.content[0].text }), bad: !!r.isError } }
/** Nothing that gives the wording away. Very short lines ("haan") can occur anywhere. */
const silent = (d, id) => { const said = JSON.stringify(d); for (const s of textOf(id)) for (const k of ['roman', 'devanagari', 'nastaliq', 'english']) assert(words(s[k]) < 5 || !said.includes(s[k]), `leaked: ${s[k]}`) }

before(async () => {
  if (!process.env.GUFTAGU_URL) {
    if (!existsSync(new URL('.dev.vars', here))) writeFileSync(new URL('.dev.vars', here), 'TURN_KEY=only-for-local-testing-1234567890\n')
    dev = spawn('npx', ['cf', 'dev', '--port', String(PORT), '--strictPort'], { cwd: here, stdio: 'pipe', detached: true })
    let log = ''; dev.stdout.on('data', d => log += d); dev.stderr.on('data', d => log += d)
    for (let i = 0; ; i++) { try { if ((await fetch(BASE)).ok) break } catch {} if (i > 240 || dev.exitCode !== null) throw new Error('It did not start:\n' + log); await wait(500) }
  }
  c = new Client({ name: 'test', version: '1' }); await c.connect(new StreamableHTTPClientTransport(new URL(BASE + '/mcp'), { fetch: often }))
})
after(async () => { await c?.close(); if (dev?.exitCode === null) process.kill(-dev.pid) })

test('a whole session: listen, blocked text, gist, text, a call, a role-play, a note', async () => {
  assert.match(c.getInstructions(), /until the learner has listened/)
  // Listening. The shortest built-in recordings keep this quick; a real learner waits for theirs in just the same way.
  let d; for (let i = 0; i < 200; i++) { d = await call('start_listening_turn', { topic: 'phone order' }); if (d.clip_id === 'order') break }
  assert.equal(d.clip_id, 'order'); silent(d, 'order'); assert.equal(d.rights.licence, 'CC BY 4.0'); assert(d.rights.credit && d.rights.source && d.rights.licence_url)
  const sound = await fetch(d.audio_url); assert.equal(sound.headers.get('content-type'), 'audio/ogg'); assert.equal(Buffer.from(await sound.arrayBuffer()).subarray(0, 4).toString(), 'OggS')
  const page = await (await fetch(d.listen_url)).text(); assert.match(page, /const CLIP=\{/); silent(page, 'order')

  let r = await call('reveal_transcript', { turn_id: d.turn_id, include_english: true }); assert(r.bad); assert.equal(r.error.code, 'GIST_REQUIRED'); silent(r, 'order')
  r = await call('confirm_listen', { turn_id: d.turn_id, learner_says_they_listened: true }); assert.equal(r.error.code, 'NOT_HEARD_YET', 'no time to have heard it'); silent(r, 'order')
  await wait(d.duration_ms * .85)
  r = await call('confirm_listen', { turn_id: d.turn_id, learner_says_they_listened: false }); assert.equal(r.error.code, 'NOT_HEARD_YET', 'they have not said so')
  const heard = await call('confirm_listen', { turn_id: d.turn_id, learner_says_they_listened: true }); assert(heard.listened); silent(heard, 'order')
  r = await call('reveal_transcript', { turn_id: d.turn_id }); assert.equal(r.error.code, 'GIST_REQUIRED', 'the old turn stays shut')

  r = await call('reveal_transcript', { turn_id: heard.turn_id, scripts: ['nastaliq'] }); assert(!r.bad)
  assert.deepEqual(Object.keys(r.segments[0]).sort(), ['end_ms', 'nastaliq', 'seq', 'speaker', 'start_ms']); assert.equal(r.skipped_listening, false); assert.equal(r.rights.licence, 'CC BY 4.0')
  r = await call('reveal_transcript', { turn_id: heard.turn_id, scripts: ['devanagari', 'roman'], include_english: true }); assert.match(r.segments[0].english_idiomatic, /restaurant/i)

  d = await call('step_into_call', { clip_id: 'mol' }); assert.equal(d.learner_is, 'Fish-seller'); silent(d, 'mol')
  assert.equal((await call('next_call_line', { turn_id: d.turn_id, learner_has_answered: false })).error.code, 'ANSWER_FIRST')
  r = await call('next_call_line', { turn_id: d.turn_id, learner_has_answered: false, stuck: true }); assert(r.just_heard.length); assert.equal(r.turn_id, d.turn_id); assert.deepEqual(r.play, d.play)
  d = await call('next_call_line', { turn_id: d.turn_id, learner_has_answered: true }); assert(d.real_reply.length && d.play)

  const scene = (await call('list_tasks')).tasks[0]; assert(scene.persona_prompt)
  r = await call('evaluate_task_response', { task_id: 'mehmaan', user_utterance: 'tum andar aao, yeh tumhari ghar ka hai' }); assert.equal(r.register_fit, 'too_informal'); assert(r.single_recast.natural_phrase)

  r = await call('log_learner_interaction', { known_lemmas: ['खाना'], struggled_lemmas: ['ज़ायक़ा'], clip_ids: ['order', 'mol'], affective_signal: 'hesitant' })
  assert.equal(r.saved_on_server, false); assert.match(r.progress_note, /heard=order,mol; practise=ज़ायक़ा;/)
  d = await call('start_listening_turn', { progress_note: r.progress_note }); assert.deepEqual(d.words_to_practise, ['ज़ायक़ा']); assert(!['order', 'mol'].includes(d.clip_id))
})

test('a handle is ignored, for people who use the prompts for the home server', async () => {
  const d = await call('start_listening_turn', { learner_handle: 'my-alias' }); assert(!d.bad); assert(!JSON.stringify(d).includes('my-alias'))
})

test('skipping is allowed only when asked, and is said out loud', async () => {
  const d = await call('start_listening_turn'), r = await call('reveal_transcript', { turn_id: d.turn_id, force: true })
  assert(!r.bad && r.skipped_listening); assert.match(r.agent_guidance.do[0], /without them listening/)
})

test('a turn cannot be made up or changed', async () => {
  const { turn_id } = await call('start_listening_turn')
  for (const t of [turn_id.replace('new', 'heard'), turn_id.slice(0, -1) + (turn_id.endsWith('A') ? 'B' : 'A'), 'heard.order.0.0.0.zzzzzz.AAAAAAAAAAAAAAAA', '', '......'])
    for (const [tool, a] of [['reveal_transcript', { force: true }], ['confirm_listen', { learner_says_they_listened: true }], ['next_call_line', { learner_has_answered: true }]]) { const r = await call(tool, { turn_id: t, ...a }); assert.equal(r.error?.code, 'UNKNOWN_TURN', `${tool} ${t}`) }
})

test('no recording gives its wording away when it is offered', async () => {
  const seen = new Set(); let note
  for (let i = 0; i < 25; i++) {
    const d = await call('start_listening_turn', { progress_note: note }); silent(d, d.clip_id); assert(!seen.has(d.clip_id) || clips.length < 40, 'a new one each time'); seen.add(d.clip_id)
    note = (await call('log_learner_interaction', { clip_ids: [d.clip_id], progress_note: note })).progress_note
  }
  assert.equal((await call('start_listening_turn', { topic: 'xyzzy' })).error.code, 'NO_CLIP')
})

test('every call can be played through, and the real reply never comes early', async () => {
  for (const clip of clips.filter(x => x.call).filter((x, i) => x.id === 'mol' || i % 12 === 0)) for (const take_part of [0, 1]) {
    let d = await call('step_into_call', { clip_id: clip.id, take_part }), n = 0; const told = new Set(), all = textOf(clip.id)
    while (!d.finished) {
      assert(d.play.start_ms < d.play.end_ms && d.play.end_ms <= clip.ms + 50, clip.id); assert.match(d.listen_url, /from=\d+&to=\d+$/)
      const next = JSON.stringify({ ...d, just_heard: [], real_reply: [] }); for (const s of all) assert(words(s.devanagari) < 5 || !next.includes(s.devanagari))
      d = await call('next_call_line', { turn_id: d.turn_id, learner_has_answered: true }); assert(!d.bad, JSON.stringify(d))
      for (const s of [...d.just_heard, ...d.real_reply]) { assert(!told.has(s.seq), 'told twice'); told.add(s.seq) }
      assert(++n < 200)
    }
    assert.equal(told.size, all.length, `${clip.id}: every line was given in the end`)
  }
})

test('role-play: known replies are recognised, in any script', async () => {
  for (const t of tasks) for (const turn of t.turns) for (const r of turn.replies) {
    const d = await call('evaluate_task_response', { task_id: t.task_id, user_utterance: r[['roman', 'devanagari', 'nastaliq'][words(r.roman) % 3]] }); assert.equal(d.communicative_goal_met === true, r.kind !== 'off', `${t.task_id}: ${r.roman}`)
  }
  const d = await call('evaluate_task_response', { task_id: 'mehmaan', user_utterance: 'kela neela samundar' }); assert.equal(d.communicative_goal_met, null); assert.equal(d.single_recast, null)
  assert.equal((await call('get_pragmatic_breakdown', { phrase: 'daal mein kuchh kaala hai', target_register: 'street_hindustani' })).found, true)
  assert.equal((await call('get_pragmatic_breakdown', { phrase: 'xyzzy' })).found, false)
})

test('what an app sees when it connects', async () => {
  const { tools } = await c.listTools(); assert.equal(tools.length, 9)
  for (const t of tools) { assert.equal(t.annotations.readOnlyHint, true); assert(!JSON.stringify(t.inputSchema).includes('learner_handle'), 'it never asks who you are') }
  for (const n of ['start_listening_turn', 'step_into_call', 'next_call_line']) assert.equal(tools.find(t => t.name === n)._meta.ui.resourceUri, 'ui://guftagu/player.html')
  const [player] = (await c.readResource({ uri: 'ui://guftagu/player.html' })).contents; assert.equal(player.mimeType, 'text/html;profile=mcp-app'); assert.deepEqual(player._meta.ui.csp.resourceDomains, [BASE])
  const [clip] = (await c.readResource({ uri: 'hindiurdu://dialogues/order/audio' })).contents; assert.equal(Buffer.from(clip.blob, 'base64').subarray(0, 4).toString(), 'OggS')
  await assert.rejects(c.readResource({ uri: 'hindiurdu://dialogues/order/transcript' }))
  const extra = JSON.parse(readFileSync(new URL('../activities.json', here)))
  assert.equal((await c.listPrompts()).prompts.length, 3 + extra.length)
  for (const x of extra) {
    const say = async a => (await c.getPrompt({ name: x.name, arguments: a })).messages[0].content.text
    assert((await say({})).startsWith(x.open_without)); const t = await say({ [x.takes]: 'chai $&' }); assert(t.includes('chai $&') && t.endsWith(x.text) && !t.includes(`{${x.takes}}`))
  }
  assert((await c.getPrompt({ name: 'sla_real_call', arguments: {} })).messages.length)
})

test('older and newer apps both connect', async () => {
  const post = (body, headers = {}) => often(BASE + '/mcp', { method: 'POST', headers: { 'Content-Type': 'application/json', Accept: 'application/json, text/event-stream', ...headers }, body: JSON.stringify(body) })
  for (const v of ['2025-03-26', '2025-06-18', '2025-11-25']) { const r = await post({ jsonrpc: '2.0', id: 1, method: 'initialize', params: { protocolVersion: v, capabilities: {}, clientInfo: { name: 'old', version: '1' } } }); assert.equal(r.status, 200); const t = await r.text(); assert(t.includes(`"protocolVersion":"${v}"`), t) }
  const r = await post({ jsonrpc: '2.0', id: 2, method: 'tools/call', params: { name: 'list_tasks', arguments: {} } }, { 'MCP-Protocol-Version': '2025-06-18' }); assert.match(await r.text(), /mehmaan/, 'no session is needed')
})

test('files: byte ranges for iPhones, and the text is never served', async () => {
  const get = (p, h) => fetch(BASE + p, { headers: h }), whole = Buffer.from(await (await get('/audio/order.ogg')).arrayBuffer())
  for (const [range, a, z] of [['bytes=0-1', 0, 2], ['bytes=100-', 100, whole.length], ['bytes=-50', whole.length - 50, whole.length], ['bytes=5-99999999', 5, whole.length]]) {
    const r = await get('/audio/order.ogg', { Range: range }); assert.equal(r.status, 206); assert.equal(r.headers.get('content-range'), `bytes ${a}-${z - 1}/${whole.length}`); assert(Buffer.from(await r.arrayBuffer()).equals(whole.subarray(a, z)))
  }
  assert.equal((await get('/audio/order.ogg', { Range: 'bytes=99999999-' })).status, 416)
  for (const p of ['/text/order.json', '/text/order', '//text/order.json', '/audio/../text/order.json', '/audio/%2e%2e/text/order.json', '/audio/nope.ogg', '/listen/nope', '/src/data/index.json']) assert.equal((await get(p)).status, 404, p)
  assert.equal((await get('/listen/order?from=%3Cscript%3E&to=1e9')).status, 200)
})

test('limits on size and speed', async () => {
  const big = await often(BASE + '/mcp', { method: 'POST', headers: { 'Content-Type': 'application/json', Accept: 'application/json, text/event-stream' }, body: JSON.stringify({ jsonrpc: '2.0', id: 1, method: 'tools/list', pad: 'x'.repeat(40_000) }) }); assert.equal(big.status, 413)
  assert((await call('evaluate_task_response', { task_id: 'mehmaan', user_utterance: 'x'.repeat(601) })).bad)
  let last; for (let i = 0; i < 400 && last !== 429; i++) last = (await fetch(BASE + '/listen/order')).status; assert.equal(last, 429)   // keep this test last: it uses up the minute
})
