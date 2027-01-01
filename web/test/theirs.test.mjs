// A story from the guide's life: drawn and recorded, heard with its drawing, and told back.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, LAPTOP, person, speaks, latin, begin, U } from './people.mjs'

const main = p => p.locator('.bottom .main')
async function drawn(p) {
  await p.goto(U + '/theirs'); await p.getByRole('link', { name: 'Draw and tell a new one' }).click(); await p.getByText('Help with the drawing', { exact: false }).waitFor(); await p.locator('button[data-prompt-id]').first().waitFor()
  await p.getByPlaceholder('Story title').fill('The flood'); await p.getByPlaceholder('Speaker').fill('Dadi')
  await p.tap1('Save sketch story'); await p.getByText('Give it a title and record the story first.').waitFor()
  await p.tap1('Record a story'); await p.waitForTimeout(500)
  const cv = p.locator('canvas.sketch-canvas'); await cv.scrollIntoViewIfNeeded(); const box = await cv.boundingBox()
  for (const [x, y, u, v] of [[.2, .7, .5, .3], [.5, .3, .8, .7], [.2, .7, .8, .7]]) { await p.mouse.move(box.x + box.width * x, box.y + box.height * y); await p.mouse.down(); await p.mouse.move(box.x + box.width * u, box.y + box.height * v, { steps: 4 }); await p.mouse.up(); await p.waitForTimeout(300) }
  await p.tap1('Stop recording'); await p.locator('audio').waitFor(); await p.shot('theirs-draw', true); await p.tap1('Save sketch story'); await p.locator('h1', { hasText: 'The flood' }).waitFor()
}

test('a guide draws and tells, and the learner hears it and tells it back', async t => {
  const p = await person(t, IPHONE); await speaks(p); await begin(p, /^Getting by/, [/Hindi letters/]); await drawn(p)
  await p.getByText('watch the drawing grow', { exact: false }).waitFor(); await p.shot('theirs-hear', true)
  const ink = () => p.locator('canvas.sketch-canvas').evaluate(c => { const d = c.getContext('2d').getImageData(0, 0, c.width, c.height).data; let n = 0; for (let i = 0; i < d.length; i += 4) if (d[i] < 128) n++; return n })
  const whole = await ink(); await p.locator('.tape .tonal').click(); await p.waitForTimeout(150); assert.ok(await ink() < whole, 'the drawing starts again with the voice'); await p.locator('.tape .tonal:has-text("Listen"), .tape .tonal:has-text("Play")').first().waitFor(); assert.equal(await ink(), whole)
  await main(p).click(); await p.getByText('so say “they”', { exact: false }).waitFor(); assert.equal(await ink(), whole, 'the drawing is there to tell it from'); await p.shot('theirs-tell', true)
  await main(p).click(); await p.waitForTimeout(1200); await main(p).click(); await p.locator('h1', { hasText: 'Listen back' }).waitFor()
  await p.goto(U + '/theirs'); await p.locator('.list a', { hasText: 'The flood' }).getByText('Finished').waitFor(); await p.shot('theirs-list')
  await p.locator('.list a', { hasText: 'The flood' }).click(); await p.getByRole('link', { name: /^Your own telling/ }).waitFor()
  // It isn't among the learner's own sketches, and the page of all recordings leads back to it.
  await p.goto(U + '/sketches'); await p.getByText('No sketches saved here yet.').waitFor()
  await p.goto(U + '/recordings'); await p.locator('.list a', { hasText: 'The flood' }).click(); await p.tap1('Delete this recording'); await p.locator('.panel .danger').click(); await p.getByRole('link', { name: 'Draw and tell a new one' }).waitFor(); assert.equal(await p.locator('.list a').count(), 0)
})

test('on a laptop, told without recording, and with no English', async t => {
  const p = await person(t, LAPTOP); await speaks(p); await begin(p, /^Getting by/, [/Hindi letters/]); await drawn(p); await p.shot('theirs-laptop')
  await p.tap1("I've told it without recording"); await p.locator('.list a', { hasText: 'The flood' }).getByText('Finished').waitFor()
  const q = await person(t, IPHONE); await speaks(q); await q.goto(U); await q.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await q.locator('.pick').nth(2).click(); await q.locator('.bottom button').click(); await q.waitForURL('**/r/*')
  await q.goto(U + '/theirs'); await q.locator('.bottom a').waitFor(); assert.deepEqual(await latin(q), []); await q.goto(U + '/sketches?for=guide'); await q.locator('button[data-prompt-id]').first().waitFor(); assert.deepEqual(await latin(q), [])
})
