import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { build } from 'esbuild'
import { IPHONE, SMALL, LAPTOP, TOP, person, latin, large, fits, begin, U } from './people.mjs'

// What goes over the line is gone through with a stand-in for a phone in pair/pair.e2e.mjs, which needs Rust. Here is what doesn't need another device.
test('the pairing page fetches and contacts nothing until someone connects, and says so when it can’t', async t => {
  const p = await person(t, LAPTOP), had = []; p.on('request', r => had.push(r.url()))
  await begin(p); await p.goto(U + '/recordings'); assert.ok(!had.some(u => /\/a\/pair-/.test(u)), 'nobody else fetches it')
  await p.getByRole('link', { name: "Send stories to a learner's phone" }).click(); await p.waitForURL('**/pair'); await p.getByLabel('Your name, as the learner knows you').fill('Nani')
  assert.equal(await p.getByRole('group', { name: /^Language/ }).count(), 0, 'a learner’s own language stays as it is'); assert.ok(!had.some(u => u.endsWith('.wasm')))
  await p.shot('pair-laptop', true)
  await p.reload(); assert.equal(await p.getByLabel('Your name, as the learner knows you').inputValue(), 'Nani')
  await p.context().setOffline(true); await p.getByRole('button', { name: 'Connect', exact: true }).click(); await p.getByText('Pairing needs the internet.').waitFor(); await p.getByRole('button', { name: 'Connect', exact: true }).waitFor()
})

test('a story can be recorded on the pairing page before anyone is connected', async t => {
  const p = await person(t, IPHONE); await p.goto(U + '/pair')
  await p.getByRole('button', { name: 'Record a story' }).click(); await p.waitForTimeout(1200); await p.tap1('Stop recording')
  await p.tap1('Save'); await p.getByText('Give it a title first.').waitFor(); await p.getByPlaceholder('Story title').fill('Tea'); await p.tap1('Save')
  await p.locator('[data-id^=private_]', { hasText: 'Tea' }).waitFor(); assert.equal(await p.getByRole('button', { name: /^Send/ }).count(), 0)
  await p.shot('pair-phone', true); await p.setViewportSize(SMALL.viewport); await large(p); await fits(p, 'pairing with large text')
  // The same recording, had it been a talk about somebody's story, which the privacy policy says never leaves the browser.
  await p.evaluate(() => new Promise((ok, no) => { const open = indexedDB.open('guftagu-private-studio'); open.onerror = no; open.onsuccess = () => {
    const t = open.result.transaction('stories', 'readwrite'), s = t.objectStore('stories'), all = s.getAll(); all.onsuccess = () => all.result.forEach(r => s.put({ ...r, apart: 'talk' })); t.oncomplete = () => { open.result.close(); ok() } } }))
  await p.reload(); await p.getByText('No stories saved here yet.').waitFor(); assert.equal(await p.locator('[data-id^=private_]').count(), 0)
})

test('a helper who comes straight to the page can have it in Hindi or Urdu, with no English', async t => {
  const p = await person(t, LAPTOP); await p.goto(U + '/pair')
  for (const [name, title] of [['हिन्दी', 'सीखने वाले के फ़ोन से जोड़िए'], ['اردو', 'سیکھنے والے کے فون سے جوڑیے']]) {
    await p.getByRole('group', { name: /^Language/ }).getByRole('button', { name }).click(); await p.getByRole('heading', { level: 1, name: title }).waitFor()
    assert.deepEqual((await latin(p)).filter(x => !/^(English|Language)/.test(x)), []); await p.shot(`pair-${name === 'اردو' ? 'ur' : 'hi'}`, true)
  }
})

test('the frames are the ones the phone reads', async () => {
  // PairProtocolTest.kt reads the same file.
  const out = await build({ entryPoints: [join(TOP, 'web/src/pair.js')], bundle: true, write: false, format: 'esm', platform: 'browser', logLevel: 'error' })
  const m = await import('data:text/javascript;base64,' + Buffer.from(out.outputFiles[0].contents).toString('base64'))
  const s = { id: 'private_1_abcdef', title: 'चाय', speaker: 'नानी', transcript: 'यह चाय है।', script: 'hi', createdAt: 1798751716002 }, sound = { ext: 'ogg', bytes: { length: 8060 }, seconds: 2.94 }, clip = { id: 'wsw_1_abcdef', word: 'चाय', startMs: 1.4, endMs: 900 }
  const made = { uri: m.uri({ ticket: 'endpointabc', name: 'नानी', script: 'hi', nonce: '0a1b' }), ack: m.ack(true, 'नानी', 'hi'), refused: m.ack(false, 'नानी', 'hi'), offer: m.offer(s, sound, 'aa'), story: m.story(s, sound, 'aa'), clip: m.clip(s.id, clip, sound, 'bb'), end: m.refusal({ type: 'SESSION_START', sessionId: 'sess_1' }), no: m.refusal({ type: 'STORY_OFFER', id: s.id }) }
  assert.deepEqual(made, JSON.parse(readFileSync(join(TOP, 'core/src/commonTest/data/pair-web.json'))))
  assert.equal(m.refusal({ type: 'STEP_ADVANCE' }), null); assert.deepEqual([...m.packet('ab')], [0, 0, 0, 2, 97, 98])
})
