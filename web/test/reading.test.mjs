// Goes through a first reading lesson as someone who reads neither script. See web.test.mjs.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { SMALL, person, speaks, dumb, inSight, large, early, announced, share, latin, begin, U } from './people.mjs'

const saved = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')))

for (const [script, name] of [['deva', 'देवनागरी'], ['script', 'نستعلیق']]) test(`a first ${script} lesson, on a small phone, goes into the backup`, async t => {
  const p = await person(t, SMALL); await begin(p); await p.goto(U); await p.getByRole('link', { name: /^Reading/ }).click(); await p.waitForURL('**/reading')
  await p.getByRole('button', { name }).click(); await p.getByRole('link', { name: /^1\. / }).click(); await p.waitForURL(`**/reading/${script}-0`); await p.getByRole('button', { name: 'Start reading' }).waitFor(); await p.shot(`200-${script}-letters`, true)
  // Picking the first answer every time misses many, and each missed one comes back until it's right.
  await p.tap1('Start reading'); let asked = 0
  while (await p.locator('.choice').count()) { await p.locator('.choice').first().click(); assert.equal(await p.locator('.choice.right').count(), 1); if (!asked++) await p.shot(`201-${script}-answered`, true); assert.ok(asked < 500); await p.locator('.bottom button').click() }
  await p.getByText(/^Finished, with \d+ to look at again$/).waitFor(); await p.shot(`202-${script}-end`, true)
  const s = await saved(p); assert.ok(s.finished[`${script}:0`] > 0, 'as the Android app keeps it'); assert.ok(Object.keys(s.misses).length > 0); assert.ok(Object.keys(s.memory).some(k => k.endsWith(':R')))
  await p.getByRole('link', { name: 'Finish' }).click(); await p.waitForURL('**/reading'); await p.getByRole('button', { name }).click(); await p.getByRole('link', { name: /^1\. .*Done/ }).waitFor()
})

test('a reading lesson has no Latin letters for someone who wants no English', async t => {
  const p = await person(t, SMALL); await p.goto(U); await p.tap1('हिन्दी'); await p.locator('.pick').first().click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*'); await p.locator('.play').first().waitFor()
  await p.goto(U + '/reading/script-0'); await p.locator('.bottom button').waitFor(); assert.deepEqual(await latin(p), []); await p.locator('.bottom button').click(); await p.locator('.choice').first().click(); assert.deepEqual(await latin(p), [])
})

const ONLINE = /voice works online/, SILENT = "The voice didn't play. You can read it instead."
/** Opens the first lesson with stand-in [voices], on a clock that can be wound on. */
async function lesson(t, voices) { const p = await person(t, SMALL); await p.clock.install(); await speaks(p, voices); await begin(p); await p.goto(U + '/reading/deva-0'); await p.getByRole('button', { name: 'Start reading' }).waitFor(); return p }
/** Answers until the lesson asks which word was heard. */
async function listening(p) { await p.tap1('Start reading'); for (let n = 0; !await p.getByText('Which one did you hear?').count(); n++) { assert.ok(n < 300); await p.locator('.choice').first().click(); await p.locator('.bottom button').click() } }

test('a lesson read by a voice that works online says so', async t => {
  const p = await lesson(t, [['Far', 'hi-IN', false]]); await p.getByText(ONLINE).waitFor(); await p.tap1('Start reading'); await p.locator('.choice').first().waitFor(); await p.getByText(ONLINE).waitFor()
  const q = await lesson(t, [['Lekha', 'hi-IN', true]]); assert.equal(await q.getByText(ONLINE).isVisible(), false)
  // A voice on the device that fails gives way to the online one, and the lesson says so then.
  const r = await lesson(t, [['Dumb', 'hi-IN', true, true], ['Far', 'hi-IN', false]]); assert.equal(await r.getByText(ONLINE).isVisible(), false); await r.getByRole('button', { name: 'Listen' }).first().click(); await r.getByText(ONLINE).waitFor()
})

test('a listening question whose voice never starts shows the sound instead', async t => {
  const p = await lesson(t, [['Mute', 'hi-IN', true, 'mute']]); await listening(p); const choices = await p.locator('.choice').allInnerTexts()
  await p.clock.runFor(9000); await p.getByText('Which one is this?').waitFor(); await p.getByText(SILENT).waitFor(); assert.equal(await p.getByRole('button', { name: 'Listen' }).count(), 0); assert.equal(await p.locator('.panel .face').count(), 1)
  assert.deepEqual(await p.locator('.choice').allInnerTexts(), choices, 'the answers stay where they were')
})

test('a Listen button whose voice never starts gives way to a note', async t => {
  const p = await lesson(t, [['Mute', 'hi-IN', true, 'mute']]); await p.getByRole('button', { name: 'Listen' }).first().click(); await p.clock.runFor(9000); await p.locator('.bottom').getByText(SILENT).waitFor(); assert.equal(await p.getByRole('button', { name: 'Listen' }).count(), 0)
})

/** Answers questions, with the first choice each time, until [done]. */
async function answer(p, done) { for (let n = 0; ; n++) { assert.ok(n < 300); await p.locator('.choice').first().click(); if (await done()) return; await p.locator('.bottom button').click() } }
const said = (p, voice) => p.evaluate(v => window.said.filter(s => !v || s[0] === v).length, voice)
/** Sees that the note about the online voice can be seen before anything is sent to it, and that a tap on [listen] then does. */
async function toldThenPlays(p, listen) {
  const note = p.getByText(ONLINE); await note.waitFor(); assert.ok(await inSight(note), 'the note is in sight'); assert.equal(await said(p, 'Far'), 0, 'nothing is sent before that is said')
  assert.ok(await inSight(p.getByText(SILENT)), 'so is that the voice did not play')
  await listen.click(); await p.waitForFunction(() => window.said.some(s => s[0] === 'Far'))
}
const BOTH = [['Lekha', 'hi-IN', true], ['Far', 'hi-IN', false]]

test('a voice that fails after an answer, on a question that is not for the ear, breaks nothing', async t => {
  const p = await lesson(t, [['Dumb', 'hi-IN', true, true]]); await p.tap1('Start reading'); await answer(p, async () => await said(p) > 0)
  await p.getByText(SILENT).waitFor(); assert.ok(await inSight(p.getByText(SILENT))); await p.locator('.bottom button').click(); await p.locator('.choice:not([aria-disabled])').first().waitFor()
})

test('at the foot of a long first page, that only an online voice is left is said where it can be seen', async t => {
  const p = await lesson(t, [['Dumb', 'hi-IN', true, true], ['Far', 'hi-IN', false]]), listen = p.getByRole('button', { name: 'Listen' }).last()
  await listen.click(); await toldThenPlays(p, listen)
})

test('under a wrong answer, too, that is said where it can be seen', async t => {
  const p = await lesson(t, BOTH), listen = p.locator('.part').getByRole('button', { name: 'Listen' }); await p.tap1('Start reading'); await answer(p, async () => await listen.count() > 0)
  await dumb(p); await listen.click(); await toldThenPlays(p, listen)
})

test('a listening question keeps its Listen button while an online voice can still play it', async t => {
  const p = await lesson(t, BOTH); await listening(p); await dumb(p); const listen = p.locator('.panel .listen'); await listen.click()
  await p.getByText(ONLINE).waitFor(); assert.equal(await p.getByText('Which one did you hear?').count(), 1); assert.equal(await p.locator('.panel .face').count(), 0); await toldThenPlays(p, listen)
})

test('back online after the voice on the device failed, a lesson still says so before it sends anything', async t => {
  const p = await lesson(t, [['Dumb', 'hi-IN', true, true], ['Far', 'hi-IN', false]]); await p.context().setOffline(true); await p.tap1('Start reading')
  await answer(p, async () => await said(p) > 0); await p.getByText(SILENT).waitFor(); await p.locator('.bottom button').click(); await p.context().setOffline(false)
  await p.locator('.choice').first().click(); await p.clock.runFor(1000)
  // Only a question with a word to read says anything. After one without, the next opens with the note, before an answer there can send anything.
  if (!await p.getByText(ONLINE).isVisible()) { await p.locator('.bottom button').click(); await p.getByText(ONLINE).waitFor() }
  assert.equal(await said(p, 'Far'), 0); assert.ok(await inSight(p.getByText(ONLINE)))
})

test('that the voice failed, and that only an online one is left, is read out in a lesson', async t => {
  const p = await lesson(t, [['Dumb', 'hi-IN', true, true], ['Far', 'hi-IN', false]]); await early(p)
  await p.getByRole('button', { name: 'Listen' }).first().click(); await announced(p, ONLINE); await announced(p, SILENT)
})

test('with large text, the notes leave room to tap Listen again, at the start and at a question', async t => {
  const p = await lesson(t, BOTH), listen = p.getByRole('button', { name: 'Listen' }).first(); await large(p); await dumb(p)
  await listen.click(); await p.getByText(ONLINE).waitFor(); assert.ok(await share(p.locator('.bottom')) < 0.65)
  assert.equal(await said(p, 'Far'), 0); await listen.click({ timeout: 5000 }); await p.waitForFunction(() => window.said.some(s => s[0] === 'Far'))
  const q = await lesson(t, BOTH); await large(q); await listening(q); await dumb(q); const again = q.locator('.panel .listen')
  await again.click(); await q.getByText(ONLINE).waitFor(); assert.ok(await share(q.locator('.bottom')) < 0.65)
  await again.click({ timeout: 5000 }); await q.waitForFunction(() => window.said.some(s => s[0] === 'Far')); await q.locator('.choice').first().click({ timeout: 5000 })
})

test('with large text, that the last voice failed is in sight when the Listen buttons go', async t => {
  const p = await lesson(t, [['Dumb', 'hi-IN', true, true], ['Far', 'hi-IN', false, true]]), listen = p.getByRole('button', { name: 'Listen' })
  await large(p); await listen.first().click(); await p.getByText(ONLINE).waitFor(); await listen.first().click()
  await p.waitForFunction(() => !document.querySelector('.listen')); assert.ok(await inSight(p.getByText(SILENT)))
})
