// Somebody's recording played to them while a second one keeps the talk about it. Neither may leave the browser.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { LAPTOP, SMALL, U, fits, latin, large, person, speaks } from './people.mjs'
import { heading, plays, records, talker } from './talkers.mjs'

const rows = p => p.evaluate(() => new Promise(ok => { const o = indexedDB.open('guftagu-private-studio'); o.onsuccess = () => { const r = o.result.transaction('stories').objectStore('stories').getAll(); r.onsuccess = () => { o.result.close(); ok(r.result.map(({ id, title, speaker, talk }) => ({ id, title, speaker, talk })).sort((a, b) => a.id < b.id ? -1 : 1)) } } }))
/** Puts a silent talk of [seconds] about [of] there, as if it had been recorded. */
const put = (p, id, of, seconds, stories = []) => p.evaluate(([id, of, seconds, stories]) => new Promise(ok => { const n = 8000 * seconds, d = new DataView(new ArrayBuffer(44 + n)); [...'RIFF'].forEach((c, i) => d.setUint8(i, c.charCodeAt())); d.setUint32(4, 36 + n, true); [...'WAVEfmt '].forEach((c, i) => d.setUint8(8 + i, c.charCodeAt())); d.setUint32(16, 16, true); d.setUint16(20, 1, true); d.setUint16(22, 1, true); d.setUint32(24, 8000, true); d.setUint32(28, 8000, true); d.setUint16(32, 1, true); d.setUint16(34, 8, true); [...'data'].forEach((c, i) => d.setUint8(36 + i, c.charCodeAt())); d.setUint32(40, n, true); new Uint8Array(d.buffer, 44).fill(128)
  const o = indexedDB.open('guftagu-private-studio'); o.onsuccess = () => { const t = o.result.transaction('stories', 'readwrite'); t.objectStore('stories').put({ id, title: 'बातचीत', speaker: 'नाना', script: 'hi', blob: new Blob([d.buffer], { type: 'audio/wav' }), mimeType: 'audio/wav', seconds, createdAt: Date.now(), clarifications: [], pieces: [], apart: 'talk', talk: { of, stories } }); t.oncomplete = () => { o.result.close(); ok() } } }), [id, of, seconds, stories])
/** Has somebody tell a story, step by step, and goes on to clearing it up. */
async function told(p) { await p.goto(U + '/asking?q=day'); await p.tap1('Go step by step'); await p.getByLabel(/Who is telling it/).fill('नाना'); await records(p); await p.tap1('Stop recording'); await p.tap1('Next step'); await p.getByLabel("Something that wasn't clear").fill('गली का नाम'); await p.tap1('Add it'); await p.tap1('Skip ahead'); await p.tap1('Next step'); await heading(p, 'Clear it up together') }

test('the talk is recorded while the story plays, with the stories told in it', async t => {
  const p = await talker(t); await p.addInitScript(() => { const m = navigator.mediaDevices, was = m.getUserMedia.bind(m); m.getUserMedia = c => { window.heard = c.audio; return was(c) } })
  await told(p); await p.getByRole('link', { name: 'Talk about it, and record the talk' }).click(); await heading(p, 'Talk about the recording'); await p.shot('discuss')
  await records(p, 'Record our talk'); assert.equal((await p.evaluate(() => window.heard)).echoCancellation, false, 'the story itself is to be heard in it'); assert.equal(await p.locator('.listen:visible').count(), 0, 'no voice to end up in it')
  await plays(p.locator('.look')); await p.tap1('Ask more about this'); await p.getByText('On your list from this recording: 1').waitFor(); await p.tap1('Clear now'); await p.getByText('Everything you marked is clear now.').waitFor(); await p.shot('discuss-talking')
  await p.tap1("They've begun a story"); await p.getByText("You're there to listen").waitFor(); assert.equal(await p.locator('.tape:visible').count(), 0, 'the recording makes way'); await p.shot('discuss-story'); await p.waitForFunction(() => /0:0[6-9]|0:1/.test(document.querySelector('.clock').textContent)); await p.tap1('The story is over'); await p.locator('.tape:visible').waitFor(); await p.tap1('Stop recording')
  await p.waitForURL('**/discussed?n=*'); await p.getByRole('heading', { name: 'Stories inside' }).waitFor(); const [first, talk] = await rows(p); assert.equal(talk.talk.of, first.id); assert.equal(talk.speaker, 'नाना'); assert.equal(talk.talk.stories.length, 1); assert.equal(talk.talk.stories[0].from, 0, 'from a little before the tap')
  await p.getByLabel('What is it about?').fill('बाढ़ का साल'); await p.getByRole('button', { name: /^बाढ़ का साल · 0:0/ }).click(); await p.locator('time', { hasText: /^0:01/ }).waitFor(); await p.shot('discussed', true); await p.reload(); assert.equal(await p.getByLabel('What is it about?').inputValue(), 'बाढ़ का साल')
  // It isn't taken for somebody's answer, and is found from the recording and from the list of all of them.
  await p.goto(U + '/asking?q=food'); await p.tap1('Go step by step'); await p.getByRole('button', { name: 'Start recording' }).waitFor(); assert.equal(await p.getByText('Or choose one you have').count(), 0)
  await p.goto(U + '/studio'); await p.getByRole('link', { name: /^Talk: .*Stories inside: 1/ }).waitFor(); assert.equal(await p.locator('section[data-story-id]').count(), 1); await p.goto(U + '/recordings'); await p.getByRole('link', { name: /^Talk: / }).click(); await p.getByRole('heading', { name: 'Stories inside' }).waitFor()
})

test('stories are marked afterwards, put right and taken off, and a talk can be talked about too', async t => {
  const p = await talker(t, LAPTOP); await told(p); const [first] = await rows(p); await put(p, 'private_9_a', first.id, 60); await p.goto(U + '/discussed?n=private_9_a'); await p.getByText(/^None marked yet/).waitFor()
  const goTo = async s => { await p.locator('.tape input[type=range]').evaluate((e, x) => { e.value = x; e.dispatchEvent(new Event('change')) }, s * 1000 / 60); await p.locator('time', { hasText: new RegExp(`^0:${s}`) }).waitFor() }
  assert.ok(await p.getByRole('button', { name: 'A story begins here' }).isDisabled(), 'nothing heard yet'); await goTo(20); await p.tap1('A story begins here'); await p.getByText(/^It begins at 0:1[56]/).waitFor(); await goTo(40); await p.tap1('The story ends here'); await p.locator('[data-story]').waitFor(); await p.shot('discussed-laptop')
  const one = async () => (await rows(p)).find(r => r.id === 'private_9_a').talk.stories[0], was = await one(); assert.ok(was.from > 14 && was.from < 17 && was.to > 39 && was.to < 42, JSON.stringify(was))
  await p.tap1('Begin a little earlier'); await p.tap1('End a little later'); await p.waitForFunction(() => /0:3[4-6]/.test(document.querySelector('[data-story] button').textContent)); const now = await one(); assert.ok(Math.abs(was.from - now.from - 5) < .1 && Math.abs(now.to - was.to - 5) < .1)
  await p.getByRole('link', { name: 'Talk about it, and record the talk' }).click(); await heading(p, 'Talk about the recording'); await p.getByRole('button', { name: /^The story at/ }).waitFor(); await p.shot('discuss-laptop')
  await p.goBack(); await p.tap1('Remove the mark'); await p.getByText(/^None marked yet/).waitFor()
})

test('a talk is kept when the page is left, and goes with the recording if asked', async t => {
  const p = await talker(t); await told(p); await p.getByRole('link', { name: 'Talk about it, and record the talk' }).click(); await records(p, 'Record our talk'); await p.getByRole('link', { name: 'Back' }).click()
  await p.waitForFunction(() => new Promise(ok => { const o = indexedDB.open('guftagu-private-studio'); o.onsuccess = () => { const r = o.result.transaction('stories').objectStore('stories').count(); r.onsuccess = () => { o.result.close(); ok(r.result === 2) } } }))
  const talk = (await rows(p)).find(r => r.talk); await put(p, 'private_9_b', talk.id, 5)
  await p.goto(U + '/studio'); await p.tap1('Delete story'); await p.getByText(/^Pieces of it can still be heard/).waitFor(); assert.equal((await rows(p)).length, 3, 'it asks first'); await p.tap1('Delete the talks too'); await p.getByText('No stories saved here yet.').waitFor(); assert.deepEqual(await rows(p), [])
})

test('no Latin letters in No English, and it fits a small phone with large text', async t => {
  const p = await person(t, SMALL); await speaks(p); await p.goto(U); await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  const look = async (path, name) => { if (path) await p.goto(U + path); await p.locator('h1').first().waitFor(); await p.locator('main > *:visible').first().waitFor(); assert.deepEqual(await latin(p), [], name); await large(p); await fits(p, name) }
  await p.goto(U + '/studio'); await p.locator('main > .play > .quiet').waitFor(); await put(p, 'private_1', '', 9); await put(p, 'private_2', 'private_1', 60, [{ from: 5, to: 30, name: '' }]); await look('/discuss?n=private_2', 'before'); await p.locator('.bottom .main').click(); await p.locator('.clock', { hasText: '0:01' }).waitFor(); await look('', 'talking'); await p.locator('.bottom .main').click(); await look('', 'a story in it'); await p.locator('.bottom .edge').click(); await p.waitForURL('**/discussed?n=*'); await look('', 'what was kept'); await look('/discussed?n=private_2', 'with a story')
})
