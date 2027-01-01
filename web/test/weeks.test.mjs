// A few weeks on one situation: each step opens the page that is made for it, and is done there.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { LAPTOP, SMALL, fits, large, latin, person, speaks, U } from './people.mjs'
import { heading, talker, talks } from './talkers.mjs'

const kept = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')))
const done = (p, step) => p.locator(`[data-step="${step}"]`).getByText('Finished', { exact: true }).waitFor()

test('each step opens the activity for it, and is done there', async t => {
  const p = await talker(t); await p.goto(U + '/practise/speaking'); await p.getByRole('link', { name: /^A few weeks on one part of life/ }).click(); await heading(p, 'A few weeks on one part of life'); await p.shot('weeks-start', true)
  await p.locator('[data-pick="mechanic"]').click(); await p.getByRole('heading', { name: 'Having the car repaired' }).waitFor(); assert.match(await p.locator('.bottom').innerText(), /Collect the words/); await p.shot('weeks-plan', true)
  await p.locator('.bottom button').click(); await p.getByRole('heading', { name: 'On the list: 0' }).waitFor()
  for (const x of ['a tyre', 'a jack', 'oil', 'brakes']) { await p.locator('[data-add=item] input').fill(x); await p.locator('[data-add=item] button').click() } await p.goBack(); await done(p, 'WORDS')
  await p.locator('[data-step="SAY"]').click(); await p.getByText('Speak as if you were there.', { exact: false }).waitFor(); await talks(p); await p.waitForURL('**/told?n=*'); await p.goBack(); await done(p, 'SAY'); await p.getByRole('link', { name: 'Go through what you said, with your guide' }).waitFor()
  await p.locator('[data-step="STEPS"]').click(); await p.waitForURL('**/events?n=car_repair'); await heading(p, 'Having the car repaired'); await p.goBack()
  await p.locator('[data-step="PLAY"]').click(); await p.waitForURL('**/swaps?n=gaadi'); await p.locator('[data-round]').first().waitFor(); await p.goBack()
  await p.locator('[data-step="GO"]').click(); await p.waitForURL('**/events?n=own-mechanic-day'); await heading(p, 'Having the car repaired'); await p.goBack(); await p.locator('[data-step]').first().waitFor()
  await p.evaluate(() => { const s = JSON.parse(localStorage.getItem('guftagu-progress')); for (const k of ['interview:car_repair', 'swap:gaadi', 'interview:own-mechanic-day']) s.finished[k] = 1; localStorage.setItem('guftagu-progress', JSON.stringify(s)) }); await p.reload()
  await p.getByText("You've been all the way through it.", { exact: false }).waitFor(); assert.equal(await p.locator('.bottom').count(), 0); await p.getByLabel('What still gives you trouble').fill('the noises'); await p.shot('weeks-done', true); await p.reload(); assert.equal(await p.getByLabel('What still gives you trouble').inputValue(), 'the noises')
  await p.tap1('Remove this plan'); await p.tap1('Remove'); await p.getByRole('heading', { name: 'Choose a situation' }).waitFor(); const s = await kept(p); assert.equal(s.weeks, undefined); assert.equal(s.lifeLists.length, 1); await p.goto(U + '/weeks?n=mechanic'); await heading(p, "This page isn't here")
})

test('one of their own can be acted out with cards that suit anything', async t => {
  const p = await talker(t, LAPTOP); await p.goto(U + '/weeks'); const start = p.getByRole('button', { name: 'Start with this' }); await start.waitFor(); assert.ok(await start.isDisabled()); await p.shot('weeks-laptop'); await p.getByLabel('Or something else you need to do').fill('Selling my bike <b>'); await start.click()
  await p.getByRole('heading', { name: 'Selling my bike <b>' }).waitFor(); await p.shot('weeks-plan-laptop'); await p.locator('[data-step="PLAY"]').click(); await p.getByText('You: The other person').waitFor(); await p.tap1('Act it out'); await p.locator('[data-card="learner"]').waitFor(); await p.tap1('Hide it and pass the phone'); await p.getByText('Give the phone to your guide.').waitFor()
  await p.goto(U + '/weeks'); await p.getByRole('link', { name: /^Selling my bike/ }).click(); await p.locator('[data-step="STEPS"]').click(); await heading(p, 'Selling my bike <b>')
})

test('it fits a small screen with large text, with no Latin in No English', async t => {
  const p = await person(t, SMALL); await speaks(p); await p.goto(U); await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  await p.goto(U + '/weeks'); await p.locator('[data-pick]').first().waitFor(); await large(p); await fits(p, 'the start'); assert.deepEqual(await latin(p), []); await p.locator('[data-pick]').first().click(); await p.locator('[data-step]').first().waitFor(); await large(p); await fits(p, 'one plan'); assert.deepEqual(await latin(p), [])
})
