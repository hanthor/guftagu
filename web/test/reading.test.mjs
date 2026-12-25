// Goes through a first reading lesson as someone who reads neither script. See web.test.mjs.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { SMALL, person, latin, begin, U } from './people.mjs'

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
