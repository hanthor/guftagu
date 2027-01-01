// Stories that are heard before they are seen: alone, later in the past, and with a guide who tells and records them.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { IPHONE, LAPTOP, SMALL, person, speaks, latin, begin, large, fits, U } from './people.mjs'
import { talker } from './talkers.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }
/** The Hindi of each part of the mango story, as it happens and in the past. */
const part = (when, id = 'mangoes') => readFileSync(new URL('../../core/src/texts/unseen.txt', import.meta.url), 'utf8').split(`# ${when} ${id}\n`)[1].split('\n').slice(0, 6).map(l => l.split('|')[1].trim())
const NOW = part('now'), THEN = part('then')
const said = p => p.evaluate(() => window.said.map(s => s[1])), last = async p => (await said(p)).at(-1), head = (p, name) => p.getByRole('heading', { name }).waitFor()
const finished = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')).finished)
/** Every picture is there to see, not only named. */
const drawn = p => p.waitForFunction(() => { const l = [...document.querySelectorAll('.page .leaf')]; return l.length && l.every(i => i.naturalWidth > 0) })
/** Waits for a part to be said that wasn't before, and gives its number. A part can come as more than one sentence. */
const heard = async (p, parts) => { await p.waitForFunction(ps => ps.some(x => x.endsWith(window.said.at(-1)?.[1])), parts); const l = await last(p); return parts.findIndex(x => x.endsWith(l)) }

test('a story is heard, then found in its pictures, and told in the past another day', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/practise/ear'); await p.getByRole('link', { name: /Heard first, seen later/ }).click(); await p.waitForURL('**/unseen'); await p.locator('.card').nth(11).waitFor(); await p.shot('unseen-list', true)
  await p.getByRole('link', { name: 'The mango basket' }).click(); await head(p, "Only listen. There's nothing to see yet."); assert.equal(await p.locator('main img').count(), 0); assert.equal(await heard(p, NOW), 0); await p.shot('unseen-listen')
  await p.getByRole('button', { name: 'Show the words' }).click(); assert.ok((await p.locator('main .t').innerText()).includes(NOW[0])); for (let i = 1; i < 6; i++) { await p.tap1('Next part'); assert.equal(await heard(p, NOW), i) }
  await p.tap1('Now the pictures'); await head(p, 'Which picture is it?'); await drawn(p); assert.equal(await p.locator('.whiches button').count(), 6); await p.shot('unseen-find')
  await p.locator('[data-page="4"]').click(); await head(p, 'Not that one. Listen again.'); await p.locator('[data-page="4"].wrong').waitFor(); await p.shot('unseen-miss')
  for (let i = 0; i < 6; i++) { assert.equal(await heard(p, NOW), i); await p.locator(`[data-page="${i}"]`).click() }
  await head(p, 'This is the story you heard'); await p.getByText('You found 5 of 6 by ear').waitFor(); await p.locator('[data-page="2"]').click(); assert.equal(await heard(p, NOW), 2); await p.shot('unseen-seen'); let f = await finished(p); assert.ok(f['unseen1:mangoes'] && !f['unseen:mangoes'])
  await p.getByRole('link', { name: 'Go on another day' }).click(); await p.waitForURL('**/unseen'); const first = p.locator('.card').first(); await first.getByText('Now the whole story, told in the past').waitFor(); await first.click()
  await head(p, 'Now the whole story, told in the past'); await p.waitForFunction(l => l.endsWith(window.said.at(-1)[1]), THEN[5]); await p.shot('unseen-whole'); await p.tap1('Now find each part')
  for (let i = 0; i < 6; i++) { await head(p, 'Which picture is it?'); await p.getByText(`${i + 1} of 6`).waitFor(); await p.locator(`[data-page="${await heard(p, THEN)}"]`).click() }
  await head(p, 'The story is yours now'); await p.locator('[data-page="1"]').click(); const both = await p.locator('main .look + .part').innerText(); assert.ok(both.includes(NOW[1]) && both.includes(THEN[1])); await p.shot('unseen-end', true); f = await finished(p); assert.ok(f['unseen:mangoes'])
  await p.getByRole('link', { name: 'Now tell it yourself' }).click(); await p.waitForURL('**/tell?q=*'); await p.getByRole('button', { name: 'Start talking' }).waitFor()
})

test('a guide tells it, says yes or no, and can record the whole of it', async t => {
  const p = await talker(t); await p.goto(U + '/unseen?id=kite'); await p.getByRole('button', { name: 'With a guide' }).click(); await head(p, 'For your guide only'); await drawn(p); await p.shot('unseen-guide'); const before = (await said(p)).length
  await p.tap1('Begin the story'); await drawn(p); assert.equal(await p.locator('main img').count(), 1); await p.shot('unseen-guide-tell'); for (let i = 0; i < 5; i++) await p.tap1('Next part'); await p.tap1('Now the pictures')
  await p.locator('[data-page="3"]').click(); await head(p, 'Is it this one?'); await p.tap1('No'); await p.locator('[data-page="3"].wrong').waitFor(); for (const i of [2, 3, 0, 1, 5, 4]) { await p.locator(`[data-page="${i}"]`).click(); await p.tap1('Yes') }
  await p.getByText('You found 5 of 6 by ear').waitFor(); await p.tap1('Hear the whole story'); await p.shot('unseen-guide-whole', true); assert.equal((await said(p)).length, before, 'the guide tells it, not the browser')
  await p.tap1('Tell the whole story in the past'); await p.locator('h1', { hasText: 'Tell the whole story in the past' }).waitFor(); const main = p.locator('.bottom .main')
  const over = p.locator('.bottom button', { hasText: 'The story is finished' }); for (const n of [1, 2, 3]) { await main.click(); await over.waitFor(); await p.waitForTimeout(500); await over.click(); await p.locator('.chip', { hasText: `${n} ●` }).waitFor() }
  await main.click(); await head(p, 'Which picture is it?'); for (let i = 0; i < 6; i++) { await p.locator(`[data-page="${i}"]`).click(); await p.tap1('Yes') }
  await p.getByRole('link', { name: 'Hear the story, then tell it' }).click(); await p.locator('h1', { hasText: 'A picture story, told in the past' }).waitFor(); await drawn(p)
})

test('on a laptop the pictures stand beside the rest', async t => {
  const p = await person(t, LAPTOP); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/]); await p.goto(U + '/unseen?id=bus'); for (let i = 0; i < 5; i++) await p.tap1('Next part'); await p.tap1('Now the pictures'); await drawn(p)
  const pics = await p.locator('.whiches').boundingBox(), words = await p.getByRole('heading', { name: 'Which picture is it?' }).boundingBox(); assert.ok(words.x >= pics.x + pics.width); assert.ok(pics.y + pics.height <= LAPTOP.viewport.height); await p.shot('unseen-laptop')
})

test('with no English and large text it fits a small screen, and there is no Latin', async t => {
  const p = await person(t, SMALL); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  const check = async name => { assert.deepEqual(await latin(p), [], name); await large(p); await fits(p, name) }
  await p.goto(U + '/unseen'); await p.locator('.card').first().waitFor(); await check('list'); await p.goto(U + '/unseen?id=nest'); const on = p.locator('.bottom .main'); await on.waitFor(); await check('listen')
  for (let i = 0; i < 6; i++) await on.click(); await p.locator('.whiches button').first().waitFor(); await check('find'); await p.goto(U + '/unseen?id=nest'); await p.locator('main .chip').nth(1).click(); await p.locator('.whiches').waitFor(); await check('guide')
})
