// Phrases are met in Recall, come back when they're due, and go along in a backup. Build first, as for web.test.mjs.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { person, day, through, begin, speaks, latin, U } from './people.mjs'

const saved = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')))
const card = p => p.getByRole('link', { name: /^Recall/ })
const focused = p => p.evaluate(() => document.activeElement?.tagName)
/** Changes what is stored, and opens the start page on it. */
async function set(p, change) {
  const s = await saved(p); change(s); await p.goto(U + '/you'); await p.getByRole('button', { name: 'Save backup' }).waitFor()
  await p.evaluate(x => localStorage.setItem('guftagu-progress', x), JSON.stringify(s)); await p.goto(U)
}
/** Someone who has heard one recording on day 0, with [n] new cards a day. */
async function heard(t, n = 1, before) {
  const p = await person(t); await before?.(p); await day(p, 0); await begin(p); await p.goto(U); await p.locator('.home').waitFor()
  assert.equal(await card(p).count(), 0, 'a first visit stays as it was')
  await p.goBack(); await p.locator('.play').first().waitFor(); await p.tap1('Skip ahead'); await through(p)
  await set(p, s => { s.settings.new = n }); return p
}

test('a phrase is met, comes back when due, and a backup carries what is known of it', async t => {
  const p = await heard(t); await card(p).click()
  await p.getByRole('heading', { name: 'New phrase' }).waitFor(); assert.equal(await focused(p), 'H1'); await p.shot('recall-1-listen')
  assert.equal(await p.locator('main .en').count(), 0, 'the meaning waits')
  await p.tap1('Show meaning'); await p.locator('main .en').waitFor(); await p.shot('recall-2-meaning'); await p.getByRole('button', { name: /^Good/ }).click()
  await p.locator('.home').waitFor(); assert.equal(await card(p).count(), 0)
  const [[key, m]] = Object.entries((await saved(p)).memory); assert.match(key, /^[^:]+:L$/); assert.ok(m[3] > m[2])
  await p.goto(U + '/you'); const [file] = await Promise.all([p.waitForEvent('download'), p.tap1('Save backup')])

  // Another browser, the next day, with no new cards: the other side of the phrase opens.
  const q = await person(t); await day(q, 1); await q.goto(U + '/you'); await q.getByLabel('Restore').setInputFiles({ name: 'b.json', mimeType: 'application/json', buffer: readFileSync(await file.path()) })
  await q.tap1('Replace'); await q.getByText('Backup restored.').waitFor()
  assert.deepEqual((await saved(q)).memory[key], m)
  // As from a phone whose learner heard nothing here: what is remembered of phrases is enough.
  await set(q, s => { s.settings.new = 0; s.finished = {} }); await card(q).click()
  await q.getByText('Say this aloud').waitFor(); await q.tap1('Give me a hint'); await q.getByText(/^Starts: /).waitFor(); await q.shot('recall-3-speak')
  await q.tap1('Show the answer'); await q.getByRole('button', { name: /^Good/ }).waitFor(); assert.equal(await focused(q), 'H1'); await q.shot('recall-4-answer')
  await q.getByRole('button', { name: /^Good/ }).click(); await q.locator('.home').waitFor(); assert.ok((await saved(q)).memory[key.replace(/L$/, 'P')])

  await day(q, m[3] - m[2]); await q.goto(U); await card(q).click(); await q.tap1('Show meaning'); await q.getByRole('button', { name: /^Good/ }).click()
  await q.locator('.home').waitFor(); const again = (await saved(q)).memory[key]; assert.equal(again[4], 2); assert.ok(again[3] > m[3])
})

test('a phrase is read by the voice, which says when it is online, and Again brings it back', async t => {
  const p = await heard(t, 1, p => speaks(p, [['Far', 'hi-IN', false]])); await card(p).click()
  await p.getByText(/voice works online/).waitFor(); await p.waitForFunction(() => window.said.length === 1)
  assert.equal(await p.locator('main .t').count(), 0, 'by ear first')
  await p.tap1('Show the text'); await p.locator('main .t').waitFor()
  await p.tap1('Show meaning'); await p.getByRole('button', { name: /^Again/ }).click()
  await p.getByRole('heading', { name: 'Recall' }).waitFor(); await p.tap1('Show meaning'); await p.getByRole('button', { name: /^Good/ }).click()
  await p.locator('.home').waitFor(); assert.equal(Object.values((await saved(p)).memory)[0][4], 2)
})

test('a voice that fails is told of, and Back leaves Recall', async t => {
  const p = await heard(t, 1, p => speaks(p, [['Dumb', 'hi-IN', true, true]])); await card(p).click()
  await p.getByText("The voice didn't play. You can read it instead.").waitFor()
  await p.getByRole('link', { name: 'Back' }).click(); await card(p).waitFor()
})

test('with No English, Recall has none', async t => {
  const p = await heard(t); await set(p, s => Object.assign(s.settings, { only: true, hi: true, readsHi: true, ur: false, ro: false }))
  await p.locator('a[href="/recall"]').click(); await p.locator('.bottom button').waitFor(); assert.deepEqual(await latin(p), [])
  await p.locator('.bottom button').click(); await p.locator('.grades').waitFor(); assert.deepEqual(await latin(p), [])
  await p.locator('.grades button').nth(2).click(); await p.locator('.home').waitFor()
  await day(p, 1); await p.goto(U); await p.locator('a[href="/recall"]').click(); await p.locator('.bottom button').waitFor(); assert.deepEqual(await latin(p), [], 'speak')
  await p.locator('.bottom button').click(); await p.locator('.grades').waitFor(); assert.deepEqual(await latin(p), [], 'answer')
})
