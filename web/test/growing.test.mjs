// "Am I still growing?": two things asked every three months, and what would help when one of them isn't so. No level and no score.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { SMALL, LAPTOP, person, speaks, latin, large, fits, U } from './people.mjs'
import { talker, heading } from './talkers.mjs'

const kept = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')))
/** Puts the learner at the last level, with the last check [ago] days back if there was one. */
const last = (p, ago) => p.evaluate(ago => { const s = JSON.parse(localStorage.getItem('guftagu-progress')); s.settings.phase = 6; if (ago) { s.finished.growing -= ago; s.grown.day -= ago } localStorage.setItem('guftagu-progress', JSON.stringify(s)) }, ago)
const names = p => p.locator('main .list b').allTextContents(), says = (p, text) => p.getByRole('heading', { name: text }).waitFor()

test('following and hearing plenty is enough, and Today asks again after three months', async t => {
  const p = await talker(t); await last(p); await p.goto(U); await p.getByRole('link', { name: /^Am I still growing/ }).click(); await heading(p, 'Am I still growing?'); await p.shot('growing-ask')
  await p.tap1('Yes'); await says(p, /^In an ordinary week/); await p.tap1('Yes'); await says(p, "Yes, you're still growing."); await p.shot('growing-yes', true); assert.equal((await names(p)).length, 0)
  const s = await kept(p); assert.equal(s.grown.follows, 'among'); assert.equal(s.settings.phase, 6)
  await p.goto(U); await p.getByRole('link', { name: /^Where you are/ }).waitFor(); assert.equal(await p.getByRole('link', { name: /^Am I still growing/ }).count(), 0)
  await p.goto(U + '/growing'); await says(p, "Yes, you're still growing."); await last(p, 90)
  await p.goto(U); await p.getByRole('link', { name: /^Am I still growing/ }).click(); await says(p, /^People near you/)
})

test('a no leads to activities of the level that helps, and to where more can be heard', async t => {
  const p = await talker(t, LAPTOP); await last(p); await p.goto(U + '/growing'); await p.tap1('Not yet'); await says(p, /^Someone tells you about their life/); await p.tap1('Not yet'); await p.tap1('Yes'); await p.tap1('No')
  await says(p, 'What would help you follow more'); await p.getByText('These come from “Deep life sharing”', { exact: false }).waitFor(); await says(p, 'Where you could hear more'); await p.shot('growing-both-laptop', true)
  const all = await names(p); assert.equal(all.length, 8); assert.equal(all[0], 'Ask someone about their life'); assert.ok(all.includes('Making room in the week')); assert.doesNotMatch(await p.locator('main').textContent(), /Level \d|score/i)
  await p.getByRole('link', { name: 'See everything there' }).click(); await heading(p, 'Level 4: Deep life sharing'); assert.equal((await kept(p)).settings.phase, 6)
  await p.goBack(); await p.tap1('Answer again'); await says(p, /^People near you/)
})

test('stories are counted for the third level, and with no English it fits a small screen', async t => {
  const p = await person(t, SMALL); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  await p.goto(U + '/growing'); await p.locator('main h2').waitFor(); assert.deepEqual(await latin(p), []); await p.shot('growing-hindi')
  for (let i = 0; i < 3; i++) await p.locator('.bottom button').first().click()
  await p.locator('.bottom .main').click(); await p.locator('.bottom button').first().click(); await p.locator('main .list li').nth(7).waitFor(); assert.deepEqual(await latin(p), []); await p.shot('growing-hindi-help', true); await large(p); await fits(p, 'what would help')
})
