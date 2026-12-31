// "Be me for a while": the helper plays the learner first, and then they swap.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { LAPTOP, SMALL, person, speaks, latin, large, fits, U } from './people.mjs'
import { talker, heading, plays, records } from './talkers.mjs'

test('both rounds are recorded and gone through, with the helper as the learner first', async t => {
  const p = await talker(t), mine = p.locator('[data-card="learner"]'), theirs = p.locator('[data-card="helper"]'), on = p.locator('.bottom .main')
  await p.goto(U + '/practise/together'); await p.getByRole('link', { name: /^Be me for a while/ }).click(); await heading(p, 'Be me for a while'); await p.locator('.list a').nth(11).waitFor(); await p.shot('swaps', true)
  await p.locator('.list a[href$="n=savaari"]').click(); await p.locator('[data-round]').nth(1).waitFor(); assert.match(await p.locator('[data-round="0"]').textContent(), /You: The taxi driver.*Your helper: The passenger/); await p.shot('swap', true)
  const acts = async () => {
    await p.tap1('Act it out'); await mine.waitFor(); assert.equal(await theirs.count(), 0); await p.shot('swap-card'); await p.tap1('Hide it and pass the phone'); await p.getByText('Give the phone to your helper.').waitFor(); assert.equal(await mine.count(), 0)
    await p.tap1('मेरा कार्ड दिखाइए'); await theirs.waitFor(); assert.equal(await mine.count(), 0); assert.doesNotMatch(await p.locator('body').innerText(), /[A-Za-z]/, 'the helper reads no English'); await p.shot('swap-helper'); await p.tap1('छिपाइए और शुरू कीजिए'); await heading(p, 'Now talk')
  }
  await acts(); await records(p); await p.tap1("The learner's card"); await mine.waitFor(); await p.tap1('मददगार का कार्ड'); await theirs.waitFor(); assert.equal(await mine.count(), 0, 'one card at a time'); await p.shot('swap-recording')
  await p.tap1('Stop recording'); await p.tap1('Keep this recording'); await p.tap1('Clear it up'); await plays(p.locator('.look')); await p.getByLabel('A new word').fill('किराया'); await p.tap1('Add'); await p.locator('.cue', { hasText: 'किराया' }).waitFor(); await on.click()
  await p.tap1('Keep the new words'); await p.tap1('Record the explanation'); await p.waitForTimeout(500); await p.tap1('Stop recording'); await p.locator('.tape').waitFor(); await on.click()
  // Then the learner is themselves. A later visit goes on from there.
  await p.locator('[data-round="0"]').getByText('Done', { exact: true }).waitFor(); await p.goto(U + '/swaps'); await p.locator('.list li').first().getByText("Next: Now you're yourself").waitFor(); await p.locator('.list a').first().click(); assert.equal(await p.locator('[data-round]').first().getAttribute('data-round'), '1')
  await acts(); await records(p); await p.tap1('Stop recording'); await p.tap1('Keep this recording'); await on.click(); await p.getByText('How else is this said?').waitFor(); await on.click()
  for (const n of [0, 1]) await p.locator(`[data-round="${n}"]`).getByText('Done', { exact: true }).waitFor(); assert.equal(await p.locator('.bottom').count(), 0); await plays(p.locator('[data-round="1"]')); await p.shot('swap-done', true)
  // It can be acted out again, and a new recording is gone through from the start.
  await p.locator('[data-round="0"]').getByRole('button', { name: 'Act it out again' }).click(); await mine.waitFor(); await p.goto(U + '/swaps'); await p.locator('.list a[href$="n=savaari"]').getByText('Finished').waitFor()
})

test('it goes on without a recording, and on a laptop the pictures and cards stay beside it', async t => {
  const p = await talker(t, LAPTOP); await p.goto(U + '/swaps'); await p.locator('.list a').first().waitFor(); await p.shot('swaps-laptop'); await p.goto(U + '/swaps?n=savaari'); await p.locator('[data-round]').first().waitFor(); await p.shot('swap-laptop')
  const [a, b] = await Promise.all(['.leaf', '[data-round="0"]'].map(x => p.locator(x).boundingBox())); assert.ok(a.x + a.width <= b.x)
  await p.locator('.bottom button').click(); for (let i = 0; i < 3; i++) await p.locator('.bottom button').click(); await records(p); await p.tap1("The learner's card"); await p.shot('swap-recording-laptop'); await p.goto(U + '/swaps?n=savaari')
  await p.locator('.bottom button').click(); for (let i = 0; i < 3; i++) await p.locator('.bottom button').click(); await p.tap1('Go on without a recording'); await p.locator('[data-round="0"]').getByText('Done', { exact: true }).waitFor(); assert.equal(await p.locator('.tape').count(), 0)
})

test('no Latin letters in No English, and it all fits a small phone with large text', async t => {
  const p = await person(t, SMALL); await speaks(p); await p.goto(U); await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  const look = async name => { await p.locator('main > *:visible').first().waitFor(); assert.deepEqual(await latin(p), [], name); await large(p); await fits(p, name) }
  await p.goto(U + '/swaps'); await p.locator('.list a').first().waitFor(); await look('list'); await p.locator('.list a').first().click(); await p.locator('[data-round]').first().waitFor(); await look('situation')
  for (const x of ['card', 'pass', 'helper', 'talk']) { await p.locator('.bottom button').click(); await look(x) }
})
