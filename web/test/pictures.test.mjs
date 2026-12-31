// Stories a learner and a helper make up from pictures: the sitting, its new words, the story told in the past, and situations.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { LAPTOP, SMALL, person, speaks, latin, large, fits, U } from './people.mjs'
import { talker, heading, talks, plays } from './talkers.mjs'

/** Goes from the first page to the end of the sitting, and marks two new words in the first picture and one that can't be seen in the second. */
async function sat(p, mark = true) {
  await p.goto(U + '/pictures'); await heading(p, 'Make up a story from pictures'); await p.tap1('Start')
  if (mark) { const pic = p.locator('.marked img'); await pic.click({ position: { x: 60, y: 80 } }); await pic.click({ position: { x: 150, y: 120 } }); assert.deepEqual(await p.locator('.marked .dot').allTextContents(), ['1', '2']); await p.shot('sitting', true) }
  await p.tap1('Next'); if (mark) { assert.equal(await p.locator('.marked .dot').count(), 0); await p.tap1("Add a word you can't point at"); await p.getByRole('button', { name: 'Take away new word 3' }).waitFor() }
  for (let i = 0; i < 5; i++) await p.tap1('Next')
  assert.equal(await p.locator('.whiches img').count(), 6); await p.tap1('Next'); assert.equal(await p.locator('.page img').count(), 0); await p.tap1('Show the pictures'); assert.equal(await p.locator('.whiches img').count(), 6); await p.tap1('Next'); await p.getByText('Well done, both of you.').waitFor()
}
const main = p => p.locator('.bottom .main')
async function one(p) { await main(p).click(); await p.locator('.bottom button', { hasText: 'Stop recording' }).waitFor(); await p.waitForTimeout(500); await main(p).click() }

test('new words are numbered in the pictures, recorded, and found again', async t => {
  const p = await talker(t); await sat(p); await p.shot('ending', true); await p.locator('.pick', { hasText: 'Record the new words' }).click()
  await p.shot('words-recording'); for (let i = 1; i <= 3; i++) { await one(p); await p.locator('.chip', { hasText: '●' }).nth(i - 1).waitFor() }
  await main(p).click(); await p.getByText('3 of 3').waitFor(); await p.getByRole('link', { name: 'Hear them and find the picture' }).click()
  const seen = []; for (let i = 0; i < 3; i++) { await p.getByText('Listen. Which picture is it from?').waitFor(); await p.locator('.tape button', { hasText: 'Stop' }).waitFor(); assert.equal(await p.locator('.page .dot').count(), 0); await p.locator('.whiches button').nth(0).click(); const ok = await p.getByText("Yes, that's the one.").count(); seen.push(ok); if (!ok) assert.equal(await p.locator('.whiches button.right').count(), 1); if (i === 0) await p.shot('word-found', true); await main(p).click() }
  assert.equal(seen.filter(Boolean).length, 2); await p.locator('.whiches button').nth(1).click(); await main(p).click() // The one that was missed comes back once.
  await p.getByText('You found 2 of 3 by ear').waitFor(); assert.equal(await p.locator('.whiches .dot').count(), 3); await p.shot('words-over', true); await p.locator('.whiches button').nth(1).click(); await p.locator('.tape button', { hasText: 'Stop' }).waitFor(); await p.tap1('Finish')
  await p.getByText('Well done, both of you.').waitFor(); await p.goto(U + '/studio'); await p.getByText('No stories saved here yet.').waitFor()
  await p.goto(U + '/pictures'); await p.locator('.list a', { hasText: 'Words: 3' }).getByText('Finished').waitFor(); await p.locator('.list a', { hasText: 'Words: 3' }).click(); await p.goto(U + '/pictures'); await p.getByText('Words: 3').waitFor()
})

test('the helper tells the story in the past three times, and then it is the learner\'s turn', async t => {
  const p = await talker(t); await sat(p, false); await p.locator('.pick', { hasText: 'in the past' }).click(); await main(p).click()
  await p.waitForTimeout(600); await p.locator('.bottom button', { hasText: 'Next picture' }).click(); await p.locator('.bottom button', { hasText: 'Carry on recording' }).waitFor(); const held = await p.locator('.clock').textContent(); await p.waitForTimeout(1500); assert.equal(await p.locator('.clock').textContent(), held, 'it waits'); await p.getByText('Picture 2 of 6').waitFor(); await p.shot('past-held')
  await main(p).click(); await p.waitForTimeout(600); await p.locator('.bottom button', { hasText: 'The story is finished' }).click(); await p.locator('.chip', { hasText: '1 ●' }).waitFor()
  for (const n of [2, 3]) { await main(p).click(); await p.locator('.bottom button', { hasText: 'The story is finished' }).waitFor(); await p.waitForTimeout(500); assert.equal(await p.locator('.bottom button', { hasText: 'Next picture' }).count(), n === 2 ? 1 : 0); assert.equal(await p.locator('.marked').count(), n === 2 ? 1 : 0); await p.locator('.bottom button', { hasText: 'The story is finished' }).click(); await p.locator('.chip', { hasText: `${n} ●` }).waitFor() }
  await main(p).click(); await p.getByRole('link', { name: 'Hear the story, then tell it' }).click(); await heading(p, 'A picture story, told in the past'); await p.locator('.strip button').nth(1).click(); await p.locator('.strip button[aria-current]').nth(0).waitFor(); await p.waitForFunction(() => document.querySelectorAll('.strip button')[1].getAttribute('aria-current')); await p.shot('past', true)
  await p.tap1('Hear the next telling'); await p.tap1('Hear the next telling'); assert.equal(await p.locator('.whiches img').count(), 6); await p.tap1('Now tell it yourself'); assert.equal(await p.locator('.whiches img').count(), 6); await p.shot('tell-back', true); await talks(p); await heading(p, 'Listen back')
  await p.goto(U + '/pictures'); await p.locator('.list a', { hasText: 'told in the past' }).click(); await p.getByRole('link', { name: /^Your own telling/ }).waitFor(); await p.tap1('Delete these recordings'); await p.locator('.panel .danger').click(); await heading(p, 'Make up a story from pictures'); assert.equal(await p.getByText('From your picture stories').count(), 0)
})

test('an everyday situation ends in a recap among the stories', async t => {
  const p = await talker(t); await p.goto(U + '/practise/together'); await p.locator('a.card', { hasText: 'Everyday situations' }).click(); await heading(p, 'Everyday situations'); const was = await p.locator('.page h2').first().textContent(); await p.tap1('Another one'); await p.waitForFunction(w => document.querySelector('.page h2').textContent !== w, was)
  await p.tap1('Start'); for (let i = 0; i < 6; i++) await p.tap1('Next'); await p.locator('.pick', { hasText: 'Record session recap' }).click(); await p.tap1('Start recording'); await p.waitForTimeout(700); await p.tap1('Stop recording'); await p.tap1('Keep this recording'); await heading(p, 'Recordings and stories'); await p.getByText('Session recap').waitFor()
})

test('the pictures stay beside the words on a laptop', async t => {
  const p = await talker(t, LAPTOP); await p.goto(U + '/pictures'); await p.tap1('Start'); await p.locator('.marked img').click({ position: { x: 90, y: 90 } }); await p.shot('sitting-laptop')
  const [a, b] = await Promise.all(['.look', '.panel.soft'].map(x => p.locator(x).first().boundingBox())); assert.ok(a.x + a.width <= b.x || b.x + b.width <= a.x)
})

test('No English shows no Latin letters, and all of it fits a small phone with large text', async t => {
  const p = await person(t, SMALL); await speaks(p); await p.goto(U); await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  const look = async name => { await p.locator('main img').first().waitFor(); assert.deepEqual(await latin(p), [], name); await large(p); await fits(p, name) }, next = () => p.locator('.bottom .main').click()
  await p.goto(U + '/pictures?kind=strip'); await look('situations'); await p.goto(U + '/pictures'); await look('stories'); await next(); await p.locator('.marked img').click({ position: { x: 60, y: 60 } }); await look('sitting'); for (let i = 0; i < 6; i++) await next(); await look('telling'); await next(); await next(); await p.locator('.pick').first().waitFor()
  assert.deepEqual(await latin(p), []); await fits(p, 'ending'); await p.locator('.pick').first().click(); await look('words'); await p.goBack().catch(() => {}); await p.goto(U + '/recap'); await p.locator('.panel').first().waitFor(); assert.deepEqual(await latin(p), []); await fits(p, 'recap')
})
