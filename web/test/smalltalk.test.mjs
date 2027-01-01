import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, SMALL, person, speaks, latin, begin, large, fits, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }
const notes = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-smalltalk') || '[]'))
const next = p => p.getByRole('button', { name: 'Next', exact: true }).click()

test('a meeting opens with a new question, and its answer is asked about another day', async t => {
  const p = await person(t, SCREEN); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/together'); await p.getByRole('button', { name: 'Start' }).click()
  await p.getByText('आपको चाय ज़्यादा पसंद है या कॉफ़ी?').waitFor()
  await p.getByRole('button', { name: 'Another question' }).click()
  await p.getByText('आपका पसंदीदा रंग कौन सा है?').waitFor()
  await p.getByRole('textbox').fill('green door'); await fits(p, 'small talk'); await next(p)
  await p.getByRole('button', { name: 'Knew it' }).waitFor()
  assert.deepEqual((await notes(p)).map(n => [n.ask, n.note]), [['colour', 'green door']])
  assert.ok(!(await p.evaluate(() => localStorage.getItem('guftagu-progress'))).includes('green door'), 'not in what a backup takes')

  // As if it had been noted yesterday.
  await p.evaluate(() => { const l = JSON.parse(localStorage.getItem('guftagu-smalltalk')); l.forEach(n => { n.day--; n.last-- }); localStorage.setItem('guftagu-smalltalk', JSON.stringify(l)) })
  await p.goto(U + '/together'); await p.getByRole('button', { name: 'Start' }).click()
  await p.getByText('आपको कौन सा फल सबसे ज़्यादा पसंद है?').waitFor(); await next(p)
  await p.getByRole('button', { name: 'Show my note' }).waitFor(); assert.equal(await p.getByText('green door').count(), 0)
  await p.getByRole('button', { name: 'Show my note' }).click(); await p.getByText('green door').waitFor(); await next(p)
  await p.getByRole('button', { name: 'Knew it' }).waitFor(); assert.equal((await notes(p))[0].asked, 1)

  await p.goto(U + '/together'); await p.getByRole('link', { name: "What you've learned about people" }).click(); await p.getByText('green door').waitFor()
  await p.getByRole('button', { name: 'Remove' }).click(); await p.getByRole('button', { name: 'Tap again to remove it' }).click(); await p.getByText('No notes yet', { exact: false }).waitFor(); assert.deepEqual(await notes(p), [])
})

test('a drawing will do, beside the rest on a laptop, and leaving keeps it', async t => {
  const p = await person(t, { viewport: { width: 1280, height: 800 } }); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/together'); await p.getByRole('button', { name: 'Start' }).click(); await p.getByRole('textbox').fill('tea'); await p.getByRole('button', { name: 'Draw it' }).click()
  const box = await p.locator('canvas').boundingBox(), note = await p.getByRole('textbox').boundingBox(); assert.ok(note.x > box.x + box.width, 'side by side'); assert.equal(await p.getByRole('textbox').inputValue(), 'tea')
  await p.mouse.move(box.x + 50, box.y + 50); await p.mouse.down(); await p.mouse.move(box.x + 150, box.y + 120); await p.mouse.up()
  if (process.env.SHOTS) await p.screenshot({ path: process.env.SHOTS + '/smalltalk-laptop.png' })
  await p.getByRole('link', { name: 'Back' }).click(); await p.waitForFunction(() => localStorage.getItem('guftagu-smalltalk'))
  const [n] = await notes(p); assert.equal(n.ask, 'tea'); assert.equal(JSON.parse(n.drawing).strokes.length, 1)
})

test('small talk fits a small screen with large text, with no Latin in No English', async t => {
  const p = await person(t, SMALL); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  await p.goto(U + '/together'); await p.locator('main button.main').click(); await p.locator('.calendar').waitFor(); await p.locator('.bottom button.main').click(); await p.locator('textarea').waitFor(); await large(p)
  await fits(p, 'small talk'); assert.deepEqual(await latin(p), [])
  await p.goto(U + '/smalltalk'); await p.locator('main p').first().waitFor(); assert.deepEqual(await latin(p), [])
})
