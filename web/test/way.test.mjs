import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, person, speaks, latin, begin, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }
const heading = p => p.locator('main h2').first().innerText()
const halt = (p, n) => p.getByRole('button', { name: `Place ${n}`, exact: true })

test('the car goes where the voice says, and a miss is shown before it goes on', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/practise/ear')
  await p.getByRole('link', { name: /Find the way/ }).click(); await p.waitForURL('**/way')
  await p.getByRole('link', { name: /In the neighbourhood/ }).click(); await p.waitForURL('**/way/near')
  await halt(p, 1).or(p.locator('.spot.marked')).first().waitFor()
  assert.equal(await heading(p), 'Listen, then tap the car'); assert.equal(await p.locator('.spot').count(), 1); assert.match(await p.evaluate(() => window.said.at(-1)[1]), /तक जाइए/); await p.shot('way-shown')
  await p.locator('.spot.marked').click()
  // Whoever taps the first stop there is will miss, is shown where the car goes, and taps it there. So every step of the way is seen, to the end.
  let asked = 0, right = 0, n = 0
  for (; n < 200; n++) {
    const now = await heading(p); if (now.startsWith('You found')) break
    if (now === 'Listen, then tap the car') { assert.equal(await p.locator('.spot').count(), 1); assert.ok((await p.locator('.spot.marked').boundingBox()).width < 60, 'a ring, not the whole map'); await p.locator('.spot').click(); continue }
    assert.equal(now, 'Listen, and tap where the car goes'); if (++asked === 4) await p.shot('way-asked')
    assert.equal(await p.locator('.spot').count(), 14, 'everywhere but where the car is'); await p.locator('.spot').nth(asked % 14).click()
    if (await heading(p) !== 'Listen, then tap the car') right++
  }
  assert.ok(n < 200 && asked > 10, `${asked} asked, ${right} right`)
  await p.getByRole('button', { name: 'Show the words' }).click(); assert.equal(await p.locator('main .t').count() > 10, true); await p.shot('way-end', true)
  assert.ok(await p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')).finished['way:near']) > 0, 'the map is kept')
})

test('a guide reads the words, sees where the car goes, and says how it went', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/way/river'); await p.getByRole('button', { name: 'With a guide' }).click()
  await p.getByText(/^A toy car, and a big sheet/).waitFor(); await p.getByText(/तक जाइए।/).waitFor()
  const next = p.getByRole('button', { name: 'Next', exact: true }); do await next.click(); while (await next.count())
  await p.getByText('Say this. They drive the car.').waitFor(); assert.equal(await p.locator('.spot').count(), 1); await p.shot('way-guide')
  await p.getByRole('button', { name: 'Not yet' }).click(); await p.getByText('Drive there yourself, and say this.').waitFor()
})

test('the maps have no Latin text in No English mode, and are wide enough for a finger', async t => {
  const p = await person(t, SCREEN); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click()
  await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  await p.goto(U + '/way'); await p.locator('main .card').first().waitFor(); assert.deepEqual(await latin(p), [], '/way')
  for (const id of ['near', 'river', 'city']) {
    await p.goto(U + '/way/' + id); await p.locator('.spot').first().waitFor(); assert.deepEqual(await latin(p), [], id)
    const box = await p.locator('.spot').first().boundingBox(); assert.ok(box.width >= 40 && Math.abs(box.width - box.height) < 1, JSON.stringify(box))
    await p.locator('.chip').nth(1).click(); assert.deepEqual(await latin(p), [], id + ' with a guide')
  }
})
