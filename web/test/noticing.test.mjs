// What a learner saw somewhere: noted in four ways, described with the guesses kept back, and explained by one person after another.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readdirSync } from 'node:fs'
import { join } from 'node:path'
import { LAPTOP, SMALL, TOP, day, fits, large, latin, person, speaks, U } from './people.mjs'
import { heading, records, talker } from './talkers.mjs'

const saved = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-noticing') || 'null'))
const BUSY = join(TOP, 'app/src/main/assets/languages/ur/busy'), PHOTO = join(BUSY, readdirSync(BUSY).find(f => /\.(webp|jpg|png)$/.test(f)))
/** How many things [name]'s [store] holds. */
const held = (p, name, store) => p.evaluate(([name, store]) => new Promise(ok => { const o = indexedDB.open(name, 1); o.onsuccess = () => { const r = o.result.transaction(store).objectStore(store).count(); r.onsuccess = () => { o.result.close(); ok(r.result) } } }), [name, store])
const adds = async (p, label, text) => { const f = p.getByLabel(label, { exact: true }); await f.fill(text); await f.press('Enter') }
async function draws(p) {
  await p.tap1('Draw it'); const c = p.locator('canvas').first(); await c.scrollIntoViewIfNeeded(); const b = await c.boundingBox(); assert.ok(await p.getByRole('button', { name: 'Keep it' }).isDisabled())
  await p.mouse.move(b.x + b.width * .3, b.y + b.height * .3); await p.mouse.down(); await p.mouse.move(b.x + b.width * .7, b.y + b.height * .6, { steps: 5 }); await p.mouse.up()
}

test('noted by writing, voice, drawing and photo, and none of it leaves or is in a backup', async t => {
  const p = await talker(t); await p.goto(U + '/practise/speaking'); await p.getByRole('link', { name: /^Look closely/ }).click(); await heading(p, 'Look closely'); await p.shot('noticing-start', true); await p.tap1('A tea stall'); await heading(p, 'A tea stall'); assert.equal(await p.getByRole('link', { name: 'Tell someone what you saw' }).count(), 0)
  await adds(p, 'What do you see or hear?', 'A man poured tea from high up <b>'); await p.locator('[data-note=seen]').waitFor(); await p.getByRole('link', { name: 'Tell someone what you saw' }).waitFor()
  await p.tap1('Say it'); await p.locator('.clock', { hasText: '0:01' }).waitFor(); await p.tap1('Stop recording'); await p.locator('[data-note=voice]').getByRole('button', { name: 'Play', exact: true }).waitFor()
  await draws(p); await p.shot('noticing-drawing', true); await p.tap1('Keep it'); await p.locator('[data-note=drawing] canvas').waitFor()
  await p.locator('input[type=file]').setInputFiles(PHOTO); await p.waitForFunction(() => document.querySelector('[data-note=photo] img')?.naturalWidth > 0); await adds(p, 'A guess or a question', 'To cool it?'); await p.locator('[data-note=wonder]').waitFor(); await p.shot('noticing-notes', true)
  const [s] = await saved(p); assert.deepEqual(s.notes.map(n => n.sort), ['seen', 'voice', 'drawing', 'photo', 'wonder']); assert.equal(JSON.parse(s.notes[2].what).strokes.length, 1)
  assert.ok(!/poured|tea stall|cool it|mine\//.test(await p.evaluate(() => localStorage.getItem('guftagu-progress'))), 'not in what a backup takes')
  await p.reload(); await p.waitForFunction(() => document.querySelector('[data-note=photo] img')?.naturalWidth > 0); await p.locator('[data-note=voice]').getByRole('button', { name: 'Play', exact: true }).waitFor()
  // The page that clears away recordings nothing refers to leaves it be.
  await p.goto(U + '/told'); await heading(p, 'Recordings of you'); await p.waitForTimeout(300); assert.equal(await held(p, 'guftagu-own-voice', 'takes'), 1)
  await p.goto(U + '/noticing'); await p.locator('.list a').click(); await p.locator('[data-note=seen]').getByRole('button', { name: 'Remove' }).click(); await p.waitForFunction(() => !document.querySelector('[data-note=seen]'))
  await p.tap1('Delete these notes'); await p.tap1('Delete'); await p.getByRole('heading', { name: 'Good places to sit' }).waitFor(); assert.deepEqual(await saved(p), []); assert.equal(await held(p, 'guftagu-own-voice', 'takes'), 0); assert.equal(await held(p, 'guftagu-photos', 'photos'), 0)
})

test('described first, then explained by a first, a second and a third person', async t => {
  const p = await talker(t), on = p.locator('.bottom .main'); await day(p, 1); await p.goto(U + '/noticing'); await adds(p, 'Where are you?', 'Platform 3'); await heading(p, 'Platform 3'); await adds(p, 'What do you see or hear?', 'Everyone sat on bundles'); await adds(p, 'A guess or a question', 'Are they moving house?'); await p.locator('[data-note=wonder]').waitFor()
  await on.click(); await heading(p, 'Say what you saw'); await p.getByText('Everyone sat on bundles').waitFor(); assert.equal(await p.getByText('Are they moving house?').count(), 0, 'a guess waits'); assert.ok(await on.isDisabled()); await p.shot('noticing-describe', true)
  await p.getByLabel('Who are you telling?').fill('Nida'); await on.click(); await heading(p, 'Now they explain it'); await p.getByText('What was going on there?').waitFor(); await p.getByText('Are they moving house?').waitFor(); await p.shot('noticing-explain', true)
  await records(p); await p.tap1('Stop recording'); assert.equal(await p.getByLabel('Who is speaking?').inputValue(), 'Nida'); await p.tap1('Keep this recording'); await p.locator('[data-asked="0"]').getByRole('button', { name: 'Play', exact: true }).waitFor(); assert.equal(await on.textContent(), 'Ask a second person too'); await p.shot('noticing-explained', true)
  await p.goto(U + '/passon'); await heading(p, 'Tell it to many people'); assert.equal(await p.getByText('May you pass this on').count(), 0, 'it was told for this')

  await p.goto(U); await p.getByRole('link', { name: 'Recordings and stories' }).waitFor(); assert.equal(await p.getByText('Platform 3').count(), 0, 'not on the same day'); await day(p, 3); await p.goto(U); const card = p.locator('section', { hasText: 'Ask a second person too' }); await card.getByText('Platform 3').waitFor(); await p.shot('noticing-today', true)
  await card.getByRole('link', { name: 'Open it' }).click(); await on.click(); await p.getByText('or they may just agree', { exact: false }).waitFor(); await p.getByLabel('Who are you telling?').fill('Ravi'); await on.click(); await p.tap1('Go on without a recording')
  await p.getByRole('heading', { name: 'Where do they agree, and where not?' }).waitFor(); await p.getByLabel('A few words').fill('Both said a wedding'); await p.getByLabel('A few words').blur(); await p.shot('noticing-compared', true); assert.equal(await on.textContent(), 'Ask a third person too')
  await on.click(); await p.getByLabel('Who are you telling?').fill('Salma'); await on.click(); await p.tap1('Go on without a recording'); await p.locator('[data-asked="2"]').waitFor(); assert.equal(await p.locator('.bottom .main').count(), 0, 'three are enough')
  const [s] = await saved(p); assert.deepEqual(s.asked.map(a => a.who), ['Nida', 'Ravi', 'Salma']); assert.equal(s.between, 'Both said a wedding'); assert.ok(!/Nida|Ravi|Platform/.test(await p.evaluate(() => localStorage.getItem('guftagu-progress'))))
})

test('it fits a laptop, and a small phone with large text and no Latin letters in No English', async t => {
  const l = await talker(t, LAPTOP); await l.goto(U + '/noticing'); await l.tap1('A bus stop'); await heading(l, 'A bus stop'); await draws(l); await l.tap1('Keep it'); await l.locator('[data-note=drawing]').waitFor(); await l.shot('noticing-laptop'); await l.goto(U + '/explained?n=1'); await heading(l, 'Say what you saw'); await l.shot('noticing-laptop-describe')
  const p = await person(t, SMALL); await speaks(p); await p.goto(U); await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  const look = async name => { assert.deepEqual(await latin(p), [], name); await large(p); await fits(p, name) }
  await p.goto(U + '/noticing'); await p.locator('main .chip').first().waitFor(); await look('start'); await p.locator('main .chip').first().click(); await p.locator('input[type=file]').waitFor({ state: 'attached' }); await p.locator('.adding input').first().fill('एक आदमी आया'); await p.locator('.adding input').first().press('Enter'); await p.locator('[data-note=seen]').waitFor(); await look('notes')
  await p.locator('.bottom a').click(); await p.locator('main input[maxlength="40"]').fill('सलीम'); await look('describing'); await p.locator('.bottom button').click(); await p.locator('.bottom .main svg').waitFor(); await look('explaining')
})
