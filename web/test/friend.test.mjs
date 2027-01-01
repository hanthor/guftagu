// A story the learner knows, told once more by their guide to a friend, and both kept side by side.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, LAPTOP, person, speaks, latin, begin, U } from './people.mjs'

const main = p => p.locator('.bottom .main')
/** Puts a short recording of a guide's in this browser. */
const story = (p, id, title, more = {}) => p.evaluate(async ([id, title, more]) => {
  const c = new AudioContext(), to = c.createMediaStreamDestination(), o = c.createOscillator(); o.connect(to); o.start(); const r = new MediaRecorder(to.stream), got = []; r.ondataavailable = e => got.push(e.data); r.start(); await new Promise(ok => setTimeout(ok, 400)); await new Promise(ok => { r.onstop = ok; r.stop() })
  const db = await new Promise((ok, no) => { const q = indexedDB.open('guftagu-private-studio', 1); q.onupgradeneeded = () => q.result.createObjectStore('stories', { keyPath: 'id' }); q.onsuccess = () => ok(q.result); q.onerror = no })
  await new Promise(ok => { const t = db.transaction('stories', 'readwrite'); t.objectStore('stories').put({ id, title, speaker: 'Dadi', transcript: '', script: 'hi', blob: new Blob(got, { type: r.mimeType }), mimeType: r.mimeType, seconds: 30, createdAt: +id.split('_')[1], clarifications: [], ...more }); t.oncomplete = ok }); db.close()
}, [id, title, more])

test('a guide tells an old story to a friend, and the learner hears it beside the first', async t => {
  const p = await person(t, IPHONE); await speaks(p); await begin(p, /^Getting by/, [/Hindi letters/])
  await p.goto(U + '/friend'); await p.getByText('First you need a story from your guide.', { exact: false }).waitFor()
  await story(p, 'private_1_a', 'The flood'); await story(p, 'private_2_b', 'A wedding'); await story(p, 'private_3_c', 'A word', { about: { what: 'word' } })
  await p.reload(); await p.locator('.list a', { hasText: 'The flood' }).waitFor(); assert.deepEqual(await p.locator('.list a b').allTextContents(), ['The flood', 'A wedding'], 'the oldest first, and only stories'); await p.shot('friend-list', true)
  await p.locator('.list a', { hasText: 'The flood' }).click(); await p.getByText('Lend them this screen', { exact: false }).waitFor(); await p.shot('friend-ask', true)
  await main(p).click(); await p.tap1('Start recording'); await p.waitForTimeout(1200); await p.tap1('Stop recording'); await p.getByLabel('Who is speaking?').fill('Dadi'); await p.shot('friend-record', true); await p.tap1('Keep this recording')
  await p.locator('h3', { hasText: 'Told to a friend' }).waitFor(); assert.equal(await p.locator('.twos .tape').count(), 2); await p.shot('friend-both', true)
  await main(p).click(); await p.locator('.list a', { hasText: 'The flood' }).getByText('Finished').waitFor()
  // The page of all recordings leads back to the two of them, and the second can be deleted by itself.
  await p.goto(U + '/recordings'); await p.locator('.list a[href="/friend?n=private_1_a"]').click(); await p.tap1('Delete the telling to a friend'); await p.locator('.panel .danger').click(); await p.getByText('Lend them this screen', { exact: false }).waitFor()
})

test('one that is here already is chosen, on a laptop, and with no English', async t => {
  const p = await person(t, LAPTOP); await speaks(p); await begin(p, /^Getting by/, [/Hindi letters/]); await p.goto(U + '/friend'); await story(p, 'private_1_a', 'The flood'); await story(p, 'private_2_b', 'The flood, for Asha')
  await p.goto(U + '/friend?n=private_1_a'); await p.tap1("It's in this browser already"); await p.locator('button.card', { hasText: 'for Asha' }).click(); await p.locator('h3', { hasText: 'Told to a friend' }).waitFor()
  const [a, b] = await p.locator('.twos > section').evaluateAll(all => all.map(e => e.getBoundingClientRect())); assert.ok(a.right <= b.left && a.top === b.top, 'side by side'); await p.shot('friend-laptop')
  await p.tap1("These two aren't the same story"); await p.getByText('Lend them this screen', { exact: false }).waitFor()
  await p.goto(U + '/friend?n=private_9_x'); await p.getByText("These recordings aren't in this browser any more.").waitFor()
  const q = await person(t, IPHONE); await speaks(q); await q.goto(U); await q.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await q.locator('.pick').nth(2).click(); await q.locator('.bottom button').click(); await q.waitForURL('**/r/*')
  await q.goto(U + '/friend'); await q.locator('.list a').first().waitFor(); assert.deepEqual(await latin(q), []); await story(q, 'private_1_a', 'बाढ़', { speaker: 'दादी' }); await q.goto(U + '/friend?n=private_1_a'); await main(q).waitFor(); assert.deepEqual(await latin(q), [])
  await story(q, 'private_2_b', 'बाढ़ · दोस्त को', { speaker: 'दादी', friend: 'private_1_a' }); await q.reload(); await q.locator('.twos').waitFor(); assert.deepEqual(await latin(q), [])
})
