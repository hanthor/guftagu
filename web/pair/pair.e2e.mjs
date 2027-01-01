// Pairs the real page with a stand-in for a learner's phone (phone/), through a relay on this machine that answers to the names of iroh's own.
// Nothing leaves the machine. Needs the web version built, and: cargo build --manifest-path pair/phone/Cargo.toml
//   node --test pair/pair.e2e.mjs        (SHOTS=folder keeps pictures)
import { after, before, test } from 'node:test'
import assert from 'node:assert/strict'
import { execFileSync, spawn } from 'node:child_process'
import { mkdirSync, mkdtempSync, readFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { createInterface } from 'node:readline'
import { chromium } from 'playwright'
import { serve } from '../serve.mjs'

const SHOTS = process.env.SHOTS; if (SHOTS) mkdirSync(SHOTS, { recursive: true })
const dir = mkdtempSync(join(tmpdir(), 'phone-')), RELAYS = /^(https|wss):\/\/((use1-1|usw1-1|euc1-1|aps1-1)\.relay\.n0|dns)\.iroh\.link\.?\//
let server, browser, U, port
/** A phone, and a way to wait for what it says next about [event]. */
async function phone() {
  const run = spawn(join(import.meta.dirname, 'phone/target/debug/guftagu-test-phone'), [dir], { stdio: ['pipe', 'pipe', 'inherit'] }), heard = [], waiting = []
  createInterface({ input: run.stdout }).on('line', l => { heard.push(JSON.parse(l)); if (process.env.TALK) console.log(l.slice(0, 300)); waiting.forEach(f => f()) })
  const next = (event, ms = 30000) => new Promise((ok, no) => {
    const late = setTimeout(() => no(new Error(`no ${event}; heard ${JSON.stringify(heard).slice(0, 2000)}`)), ms)
    const look = () => { const i = heard.findIndex(e => e.event === event); if (i < 0) return; clearTimeout(late); waiting.splice(waiting.indexOf(look), 1); ok(heard.splice(i, 1)[0]) }
    waiting.push(look); look()
  })
  return { next, heard, tell: s => run.stdin.write(s + '\n'), port: (await next('ready')).port, off: () => run.kill() }
}
let learner
before(async () => {
  learner = await phone(); server = await serve(0); U = `http://127.0.0.1:${server.address().port}`
  // The relays' names lead to this machine, and any other address to a proxy that isn't there.
  browser = await chromium.launch({ proxy: { server: 'http://127.0.0.1:1', bypass: '127.0.0.1,.iroh.link,.iroh.link.' }, args: ['--use-fake-device-for-media-stream', '--use-fake-ui-for-media-stream', '--ignore-certificate-errors', `--host-resolver-rules=MAP *.relay.n0.iroh.link:443 127.0.0.1:${learner.port}, MAP *.relay.n0.iroh.link.:443 127.0.0.1:${learner.port}, MAP *.iroh.link 127.0.0.1:1, MAP *.iroh.link. 127.0.0.1:1`] })
})
after(async () => { learner?.off(); await browser?.close(); server?.close(); server?.closeAllConnections() })

test('a story recorded on a laptop reaches a phone that scanned its code, and only that phone', { timeout: 110000 }, async t => {
  const c = await browser.newContext({ viewport: { width: 1280, height: 900 }, locale: 'en-US', permissions: ['clipboard-read', 'clipboard-write', 'microphone'] }), p = await c.newPage(), out = [], wrong = []
  t.after(() => c.close()); p.setDefaultTimeout(40000)
  p.on('request', r => { if (!r.url().startsWith(U) && !/^(blob|data):/.test(r.url())) out.push(r.url()) }); p.on('websocket', w => out.push(w.url())); p.on('pageerror', e => wrong.push(e.stack))
  if (process.env.TALK) p.on('console', m => console.log('page:', m.text().slice(0, 400)))
  const shot = async name => { if (SHOTS) await p.screenshot({ path: join(SHOTS, name + '.png'), fullPage: true }) }, status = text => p.locator('[role=status]', { hasText: text }).waitFor()
  await p.goto(U + '/pair'); await p.getByLabel('Your name, as the learner knows you').fill('नानी'); await p.waitForTimeout(500)
  assert.deepEqual(out, [], 'nothing is contacted before Connect'); await shot('before')
  await p.getByRole('button', { name: 'Connect', exact: true }).click(); await p.locator('svg.qr').waitFor()
  assert.ok((await p.locator('svg.qr').boundingBox()).width > 250, 'big enough to scan')
  await p.getByRole('button', { name: 'Copy pairing link' }).click(); const link = await p.evaluate(() => navigator.clipboard.readText()); await shot('code')

  // Someone with an old or made-up code isn't let in. The learner is, once.
  learner.tell('scan ' + link.replace(/c=.*/, 'c=000000000000000000000000')); assert.equal((await learner.next('refused')).ack.reason, 'unauthorized')
  const code = await learner.next('code'); assert.equal(code.role, 'nurturer'); assert.equal(decodeURIComponent(code.alias), 'नानी'); assert.match(code.relays[0], RELAYS)
  learner.tell('scan ' + link); const met = await learner.next('connected'); assert.equal(met.ack.alias, 'नानी'); assert.equal(met.ack.role, 'nurturer')
  await status('Your learner is connected.')
  await p.getByRole('button', { name: 'Copy pairing link' }).click(); assert.notEqual(await p.evaluate(() => navigator.clipboard.readText()), link, 'the code works once')

  await p.getByRole('button', { name: 'Record a story' }).click(); await p.waitForTimeout(3000); await p.getByRole('button', { name: 'Stop recording' }).click()
  await p.getByPlaceholder('Story title').fill('चाय का किस्सा'); await p.getByRole('button', { name: 'Save', exact: true }).click(); await status('Saved in this browser.')
  await p.getByRole('button', { name: 'Send', exact: true }).click(); const got = await learner.next('story'); await status('“चाय का किस्सा” is on their phone.'); await shot('sent')
  assert.equal(got.story.title, 'चाय का किस्सा'); assert.equal(got.story.speaker, 'नानी'); assert.equal(got.story.id, got.offer.id); assert.match(got.story.id, /^private_\w+$/); assert.equal(got.offer.audioExt, 'ogg')
  assert.ok(got.story.seconds > 2 && got.story.seconds < 5, `${got.story.seconds} seconds`)
  // What arrived is sound that plays, for as long as it says, and can be started from the middle.
  const heard = await p.evaluate(async b64 => { const a = new Audio('data:audio/ogg;base64,' + b64), it = n => new Promise((ok, no) => { a.addEventListener(n, ok, { once: true }); a.addEventListener('error', no, { once: true }) }); let w = it('loadedmetadata'); a.load(); await w; w = it('seeked'); a.currentTime = 1.5; await w; return [a.duration, a.currentTime] }, readFileSync(got.file).toString('base64'))
  assert.ok(Math.abs(heard[0] - got.story.seconds) < .1, `${heard[0]} against ${got.story.seconds}`); assert.ok(Math.abs(heard[1] - 1.5) < .1)

  // A written story with a word explained, from the studio.
  await p.evaluate(async () => {
    const wav = (seconds, rate = 8000) => { const n = seconds * rate, v = new DataView(new ArrayBuffer(44 + n * 2)), t = (at, s) => [...s].forEach((c, i) => v.setUint8(at + i, c.charCodeAt(0))); t(0, 'RIFF'); v.setUint32(4, 36 + n * 2, true); t(8, 'WAVEfmt '); v.setUint32(16, 16, true); v.setUint16(20, 1, true); v.setUint16(22, 1, true); v.setUint32(24, rate, true); v.setUint32(28, rate * 2, true); v.setUint16(32, 2, true); v.setUint16(34, 16, true); t(36, 'data'); v.setUint32(40, n * 2, true); for (let i = 0; i < n; i++) v.setInt16(44 + i * 2, 9000 * Math.sin(i / 6), true); return new Blob([v], { type: 'audio/wav' }) }
    const db = await new Promise(ok => { const r = indexedDB.open('guftagu-private-studio', 1); r.onsuccess = () => ok(r.result) }), s = db.transaction('stories', 'readwrite').objectStore('stories')
    const story = (id, title, seconds, more) => new Promise(ok => { s.put({ id, title, speaker: 'नाना', transcript: 'सुबह की चाबी मिल गई।', script: 'hi', blob: wav(seconds), seconds: 0, createdAt: 5, clarifications: [], ...more }).onsuccess = ok })
    await story('private_1_aaaaaa', 'चाबी', 90, { clarifications: [{ id: 'wsw_1_bbbbbb', word: 'चाबी', startMs: 0, endMs: 0, blob: wav(1), seconds: 0 }] }); await story('private_2_cccccc', 'Too long', 1900); db.close(); dispatchEvent(new Event('focus'))
  })
  const row = id => p.locator(`[data-id=${id}]`); await row('private_1_aaaaaa').getByRole('button', { name: 'Send', exact: true }).click()
  const written = await learner.next('story'); assert.equal(written.story.segments[0].hi, 'सुबह की चाबी मिल गई।'); assert.ok(Math.abs(written.story.segments[0].end - 90) < .1); assert.ok(written.offer.bytes < 600000, `${written.offer.bytes} bytes`)
  const word = await learner.next('clip'); assert.equal(word.frame.word, 'चाबी'); assert.equal(word.frame.storyId, 'private_1_aaaaaa')
  await status('“चाबी” is on their phone.'); await row('private_1_aaaaaa').getByRole('button', { name: 'Send again' }).waitFor()
  await row('private_2_cccccc').getByRole('button', { name: 'Send', exact: true }).click(); await status('That recording is over 30 minutes.')

  // What only two phones can do ends at once, and nothing from the phone is taken in.
  learner.tell('start'); const end = await learner.next('frame'); assert.deepEqual([end.frame.type, end.frame.sessionId], ['SESSION_END', 'sess_1']); await status('They started something for two phones.')
  learner.tell('offer'); const no = await learner.next('answer'); assert.deepEqual([no.frame.type, no.frame.accepted], ['STORY_ACCEPT', false])

  // It leaves and comes back without a code, also after the page was closed and opened again.
  learner.tell('leave'); await status('Your learner left.'); learner.tell('again'); await learner.next('connected'); await status('Your learner is connected.')
  learner.heard.length = 0; await p.reload(); await learner.next('gone'); await p.getByRole('button', { name: 'Connect', exact: true }).click(); await p.locator('svg.qr').waitFor()
  learner.tell('again'); await learner.next('connected'); await status('Your learner is connected.'); await shot('back')
  // A second tab leaves the first alone.
  const two = await c.newPage(); await two.goto(U + '/pair'); await two.getByRole('button', { name: 'Connect', exact: true }).click(); await two.getByText('This page is open in another tab.').waitFor(); await two.close()
  // Leaving the page hangs up, and the rest of the site can't reach the relay.
  await p.getByRole('link', { name: 'Back' }).click(); await p.waitForURL('**/recordings'); await learner.next('gone')
  assert.equal(await p.evaluate(() => new Promise(ok => { addEventListener('securitypolicyviolation', () => ok('refused'), { once: true }); fetch('https://dns.iroh.link/').catch(() => {}) })), 'refused')
  // Forgotten, it is a stranger again.
  await p.goto(U + '/pair'); await p.getByRole('button', { name: 'Forget' }).click(); await p.getByRole('button', { name: 'Connect', exact: true }).click(); await p.locator('svg.qr').waitFor()
  learner.tell('again'); assert.equal((await learner.next('refused')).ack.reason, 'unauthorized')
  const elsewhere = out.filter(u => !RELAYS.test(u) && u !== 'https://dns.iroh.link/'); assert.deepEqual(elsewhere, []); assert.deepEqual(wrong, [])
})
