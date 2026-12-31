// Films and serials to go through scene by scene with a helper.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, LAPTOP, SMALL, person, speaks, latin, begin, large, fits, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }

test('a film is seen scene by scene, and later scenes stay hidden', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/practise/together'); await p.getByRole('link', { name: 'Watch a film together' }).click(); await p.getByRole('heading', { name: 'In Hindi' }).waitFor()
  assert.ok(await p.locator('main .list a').count() >= 10); await p.shot('cinema-list')
  await p.getByRole('link', { name: 'Juice' }).click(); const out = p.getByRole('link', { name: 'YouTube' }); await out.waitFor()
  assert.match(await out.getAttribute('href'), /^https:\/\/www\.youtube\.com\//); assert.equal(await out.getAttribute('rel'), 'noopener noreferrer'); assert.equal(await out.getAttribute('target'), '_blank')
  await p.getByText('2017 · Short film · 15 minutes').waitFor(); assert.equal(await p.getByText('In the kitchen', { exact: true }).count(), 0, 'not given away'); await p.shot('cinema-film', true)
  await p.getByRole('link', { name: 'Next: The guests are here' }).click()
  for (const step of ['1. Watch with the sound off', '2. Now with the sound', '3. Clear it up', '4. Ask why']) await p.getByRole('heading', { name: step }).waitFor()
  await p.getByRole('button', { name: 'Listen' }).nth(1).click(); await p.waitForFunction(() => window.said.some(s => s[1].includes('कौन कहाँ बैठा'))); await p.shot('cinema-scene', true)
  await p.tap1('Finished with this scene'); await p.getByRole('link', { name: 'Next: In the kitchen' }).click(); await p.tap1('Finished with this scene'); await p.getByRole('link', { name: /^Next: Manju/ }).click(); await p.tap1('Finished with this scene')
  await p.getByRole('link', { name: "Next: When you've seen it all" }).click(); await p.getByRole('heading', { name: 'Then talk about it' }).waitFor(); await p.shot('cinema-end'); await p.tap1('Finish')
  await p.getByRole('heading', { name: 'Where to watch' }).waitFor(); const done = await p.evaluate(() => localStorage.getItem('guftagu-progress')); assert.ok(done.includes('cinema:juice:2') && done.includes('"cinema:juice"'))
  await p.goto(U + '/cinema?n=nothing'); await p.locator('main').waitFor(); assert.equal(await p.getByRole('heading', { name: 'Where to watch' }).count(), 0)
})

test('it fits a laptop, and a small screen with large text and no Latin in No English', async t => {
  const l = await person(t, LAPTOP); await begin(l, /^Just starting/, [/Hindi letters/]); await l.goto(U + '/cinema'); await l.getByRole('heading', { name: 'In Urdu' }).waitFor(); await l.shot('cinema-laptop')
  const p = await person(t, SMALL); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  for (const path of ['/cinema', '/cinema?n=piku', '/cinema?n=parizaad&s=3', '/cinema?n=piku&s=4']) { await p.goto(U + path); await p.locator('main .panel').first().waitFor(); await large(p); await fits(p, path); assert.deepEqual(await latin(p), [], path) }
})

test('the films are fetched only when the page is opened, and again if that failed', async t => {
  const p = await person(t, { ...SCREEN, serviceWorkers: 'block' }); await begin(p, /^Just starting/, [/Hindi letters/]); let asked = 0
  await p.route('**/a/films-*.txt', r => ++asked === 1 ? r.abort() : r.continue())
  await p.goto(U + '/practise/together'); await p.getByRole('link', { name: 'Watch a film together' }).waitFor(); assert.equal(asked, 0)
  await p.getByRole('link', { name: 'Watch a film together' }).click(); await p.tap1('Try again'); await p.getByRole('heading', { name: 'In Hindi' }).waitFor(); assert.equal(asked, 2)
})
