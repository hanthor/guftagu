import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, person, speaks, latin, begin, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }

test('Stories renders Phase 3A Familiar stories shelf and opens bridge story', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Getting by/, [/Hindi letters/]); await p.goto(U)
  const fetchedBridge = []
  p.on('response', r => { if (/\/a\/bridge-.*\.txt/.test(r.url())) fetchedBridge.push(r.url()) })
  await p.getByRole('link', { name: 'Library' }).click()
  await p.getByRole('link', { name: /^Stories/ }).click()
  await p.waitForURL('**/stories')
  await p.getByRole('heading', { name: 'Familiar stories (Phase 3A)' }).waitFor()
  await p.locator('a.card[href="/story/br_hare"]').waitFor()
  assert.ok(fetchedBridge.length >= 1, 'bridge.txt was lazy-loaded on /stories')
  await p.locator('a.card[href="/story/br_hare"]').click()
  await p.waitForURL('**/story/br_hare')
  await p.getByText('Before you listen').waitFor()
  await p.tap1('Now read it')
  await p.locator('.say').first().waitFor()
})

test('Silent videos hub lazy-loads, requires explicit YouTube consent, and marks completion', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Getting by/, [/Hindi letters/]); await p.goto(U)
  const fetchedSilent = []
  p.on('response', r => { if (/\/a\/silent_videos-.*\.txt/.test(r.url())) fetchedSilent.push(r.url()) })
  await p.goto(U + '/silent')
  await p.locator('a.card[href^="/silent/"]').first().waitFor()
  assert.equal(await p.locator('a.card[href^="/silent/"]').count(), 7, 'seven CC-BY shorts listed')
  assert.ok(fetchedSilent.length >= 1, 'silent_videos.txt lazy-loaded on /silent')

  await p.locator('a.card[href="/silent/caminandes1"]').click()
  await p.waitForURL('**/silent/caminandes1')
  assert.equal(await p.locator('iframe').count(), 0, 'no YouTube iframe before explicit consent')
  await p.getByRole('button', { name: /Watch it here\. YouTube will see your visit/ }).waitFor()
  await p.getByRole('heading', { name: 'Pause moments' }).waitFor()
  await p.getByRole('heading', { name: 'Handy starters' }).waitFor()
  await p.getByRole('button', { name: "I've narrated it" }).click()
  await p.waitForURL('**/silent')
  const done = await p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')).finished['silent:caminandes1'])
  assert.ok(done > 0, 'silent video completion saved')
})

test('Silent videos and bridge story have zero Latin in Hindi-only No English mode', async t => {
  const p = await person(t, SCREEN); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click()
  await p.locator('.pick').nth(2).click()
  await p.locator('.bottom button').click()
  await p.waitForURL('**/r/*')

  await p.goto(U + '/story/br_crow')
  await p.locator('.bottom button').waitFor()
  assert.deepEqual(await latin(p), [], 'bridge story listen view has no Latin in Hindi-only mode')
  await p.locator('.bottom button').click()
  await p.locator('.say').first().waitFor()
  assert.deepEqual(await latin(p), [], 'bridge story read view has no Latin in Hindi-only mode')

  await p.goto(U + '/silent')
  await p.locator('a.card[href="/silent/caminandes1"]').waitFor()
  assert.deepEqual(await latin(p), [], 'silent videos hub has no Latin in Hindi-only mode')
  await p.locator('a.card[href="/silent/caminandes1"]').click()
  await p.waitForURL('**/silent/caminandes1')
  await p.locator('h2').first().waitFor()
  assert.deepEqual(await latin(p), [], 'silent video detail has no Latin in Hindi-only mode')
})
