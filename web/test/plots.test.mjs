// The plot of a story, read over several days before the story is heard. See web.test.mjs.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, LAPTOP, SMALL, person, speaks, begin, day, large, fits, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }, LEVEL = [/^Comfortable/, [/Hindi letters/]]
const finished = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')).finished), plots = (p, text) => p.locator('main .panel').filter({ hasText: text })

test('a plot is read a part a day, and then the story is heard', async t => {
  const p = await person(t, SCREEN); await speaks(p); await day(p, 1); await begin(p, ...LEVEL); await p.goto(U); await p.getByRole('heading', { name: 'Use it' }).waitFor(); assert.equal(await p.getByRole('link', { name: 'Know the plot first' }).count(), 0, 'nothing begun yet')
  await p.goto(U + '/stories'); await p.getByRole('link', { name: 'Know the plot first' }).click(); await p.getByText('In 2 parts').first().waitFor(); assert.equal(await p.locator('main .card').count(), 39); await p.shot('plots-list')
  await p.getByRole('link', { name: /The lion in the well/ }).click(); await plots(p, 'Part 1 of 4').waitFor(); assert.equal(await p.locator('main .panel').count(), 1); assert.equal(await p.getByText('What has happened so far?').count(), 0); await p.shot('plots-first')
  await p.tap1("I've read it"); await p.getByText('What do you think happens next?').waitFor(); assert.equal(await plots(p, 'Part 2 of 4').count(), 0); await p.shot('plots-wait'); await p.getByRole('link', { name: 'Finish' }).click(); await p.getByText('The next part is for tomorrow').waitFor()
  for (const n of [2, 3, 4]) {
    await day(p, n); await p.goto(U); await p.getByRole('link', { name: 'Know the plot first' }).click(); await p.getByText(`Today: part ${n} of 4`).waitFor(); await p.locator('main .card').first().click()
    await plots(p, `Part ${n} of 4`).waitFor(); await p.getByText('What has happened so far?').waitFor(); assert.equal(await p.locator('main .panel').count(), 1, 'first they try to remember it'); if (n === 3) await p.shot('plots-remember')
    await p.tap1("Show what I've read"); assert.equal(await p.locator('main .panel').count(), n); await p.tap1("I've read it")
  }
  await p.getByText('Sleep on it').waitFor(); await p.shot('plots-sleep'); await day(p, 5); await p.reload(); await p.getByText('You know what happens. Now hear it.').waitFor(); assert.equal(await p.locator('main .panel').count(), 0); await p.shot('plots-hear')
  await p.getByRole('link', { name: 'Hear the story' }).click(); await p.waitForURL('**/story/kuan'); await p.tap1('Play the story'); await p.waitForFunction(() => window.said.length); await p.locator('main summary', { hasText: 'Before you listen' }).click(); await p.shot('plots-story')
  await p.tap1('Now read it'); await p.tap1('Check my understanding'); while (await p.locator('.choice').count()) { await p.locator('.choice').first().click(); await p.locator('.bottom button').click() } await p.getByText('Another one?').waitFor()
  const f = await finished(p); assert.ok(f['plot:kuan'] > f['plot:kuan:0'] && f['story:kuan'] > f['plot:kuan'], 'as the Android app keeps it')
  await p.goto(U + '/story/kuan'); await p.locator('main summary', { hasText: 'Before you listen' }).click(); await p.getByRole('link', { name: 'Read the plot again' }).click(); await plots(p, 'Part 4 of 4').waitFor(); assert.equal(await p.locator('main .panel').count(), 4)
})

test('whoever cannot wait reads on, from the story itself', async t => {
  const p = await person(t, LAPTOP); await speaks(p); await begin(p, ...LEVEL); await p.goto(U + '/story/kuan'); await p.locator('main summary', { hasText: 'Before you listen' }).click(); await p.getByRole('link', { name: 'Read the whole plot first, a little each day' }).click()
  for (const n of [1, 2, 3]) { await plots(p, `Part ${n} of 4`).waitFor(); if (n === 2) await p.shot('plots-laptop'); await p.tap1("I've read it"); await p.tap1('Read on now') }
  await p.tap1("I've read it"); await p.getByRole('link', { name: 'Hear it now' }).click(); await p.waitForURL('**/story/kuan'); await p.getByRole('button', { name: 'Play the story' }).waitFor()
  await p.goto(U + '/story/br_hare'); await p.locator('main summary', { hasText: 'Before you listen' }).click(); assert.equal(await p.locator('main details a').count(), 0, 'its plot is known already')
})

test('a plot fits a small screen with large text, and there is none in No English', async t => {
  const p = await person(t, SMALL); await begin(p, ...LEVEL); await p.goto(U + '/plots?id=kuan'); await plots(p, 'Part 1 of 4').waitFor(); await large(p); await fits(p, 'plot'); await p.tap1("I've read it"); await p.tap1('Read on now'); await p.tap1("Show what I've read"); await fits(p, 'plot read'); await p.goto(U + '/plots'); await p.locator('main .card').first().waitFor(); await large(p); await fits(p, 'plots')
  const q = await person(t, SMALL); await q.goto(U); await q.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await q.locator('.pick').nth(2).click(); await q.locator('.bottom button').click(); await q.waitForURL('**/r/*')
  await q.goto(U + '/plots?id=kuan'); await q.waitForURL('**/stories'); await q.locator('.tile').first().waitFor(); assert.equal(await q.locator('main a[href="/plots"]').count(), 0); await q.goto(U + '/story/kuan'); await q.locator('.bottom button').waitFor(); assert.equal(await q.locator('main a[href^="/plots"]').count(), 0)
})

test('plots are fetched only when the page is opened, and again if that failed', async t => {
  const p = await person(t, { ...SCREEN, serviceWorkers: 'block' }); await begin(p, ...LEVEL); let asked = 0; await p.route('**/a/plots-*.txt', r => ++asked === 1 ? r.abort() : r.continue())
  await p.goto(U + '/stories'); await p.getByRole('link', { name: 'Know the plot first' }).click(); await p.tap1('Try again'); await p.locator('main .card').first().waitFor(); assert.equal(asked, 2)
  await p.goto(U + '/plots?id=nobody'); await p.locator('main .card').count(); assert.equal(await p.locator('main .panel').count(), 0)
})
