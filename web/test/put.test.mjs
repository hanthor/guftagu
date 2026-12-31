import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, person, speaks, latin, begin, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }
const PLACES = ['मेज़ पर', 'मेज़ के नीचे', 'डिब्बे के अंदर', 'डिब्बे के सामने', 'डिब्बे के पीछे', 'डिब्बे की बग़ल में', 'कुर्सी पर', 'कुर्सी के नीचे']
const THINGS = { ball: 'गेंद', cup: 'कप', hat: 'टोपी', shoe: 'जूता' }
const heading = p => p.locator('main h2').first().innerText()
const said = p => p.evaluate(() => window.said.at(-1)[1])
const place = (p, n) => p.getByRole('button', { name: `Place ${n}`, exact: true })

test('things are put where the voice says, and stay there until they are moved', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/practise/ear')
  await p.getByRole('link', { name: /Put it there/ }).click(); await p.waitForURL('**/put')
  await p.getByRole('link', { name: /In the room/ }).click(); await p.waitForURL('**/put/room')
  await place(p, 1).waitFor()
  const rings = []; let puts = 0, wrong = false
  for (let n = 0; n < 150; n++) {
    const now = await heading(p); if (now.startsWith('You found')) break
    const words = await said(p), at = PLACES.findIndex(x => words.includes(x)) + 1; assert.ok(at, words)
    rings.push(await p.locator('.spot').count())
    if (now === 'Tap the thing, then its place') {
      const thing = Object.keys(THINGS).find(k => words.includes(THINGS[k])); puts++
      await p.locator(`.tray [data-thing=${thing}]`).click(); assert.equal(await p.locator('.tray [aria-pressed=true]').getAttribute('data-thing'), thing)
      const shown = await p.locator(`.tray [data-thing=${thing}] svg`).boundingBox(); assert.ok(shown.width > 60, `too small to see: ${shown.width}`)
      if (puts === 6) await p.shot('put-tray'); await place(p, at).click()
    } else if (now === 'Listen, and tap the right place' && !wrong) {
      wrong = true; await place(p, at === 1 ? 2 : 1).click()
      assert.equal(await heading(p), 'Listen, then tap where it is'); assert.equal(await p.locator('.spot.marked').getAttribute('aria-label'), `Place ${at}`); assert.ok((await p.locator('.spot.marked').boundingBox()).width < 60, 'a ring, not the whole board')
    } else await place(p, at).click()
  }
  assert.deepEqual(rings.slice(0, 3), [1, 2, 2], 'two places to begin with'); assert.ok(rings.every((n, i) => !i || n - rings[i - 1] <= 1), `one more at a time: ${rings}`)
  assert.ok(puts >= 8, `${puts}`); assert.equal(await heading(p), 'You found 7 of 8 by ear')
  assert.equal(await p.locator('.spot.taken').count(), 4, 'all four things are somewhere')
  await p.shot('put-end')
  assert.ok(await p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')).finished['put:room']) > 0, 'the board is kept')
})

test('a helper reads the words, sees how it should be, and says how it went', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/put/room'); await p.getByRole('button', { name: 'With a helper' }).click()
  await p.getByText(/^A table, a chair, a box/).waitFor(); await p.getByText('गेंद मेज़ पर है।').waitFor()
  for (let n = 0; n < 2; n++) await p.getByRole('button', { name: 'Next', exact: true }).click()
  await p.getByText('Say this. They point to the place.').waitFor(); assert.equal(await p.locator('.spot').count(), 1); await p.shot('put-helper')
  await p.getByRole('button', { name: 'Not yet' }).click(); await p.getByText('Put it there yourself, and say this.').waitFor()
})

test('the boards have no Latin text in No English mode, and are wide enough for a finger', async t => {
  const p = await person(t, SCREEN); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click()
  await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  await p.goto(U + '/put'); await p.locator('main .card').first().waitFor(); assert.deepEqual(await latin(p), [], '/put')
  for (const id of ['room', 'market', 'town']) {
    await p.goto(U + '/put/' + id); await p.locator('.spot').first().waitFor(); assert.deepEqual(await latin(p), [], id)
    const box = await p.locator('.spot').first().boundingBox(); assert.ok(box.width >= 40 && Math.abs(box.width - box.height) < 1, JSON.stringify(box))
    await p.locator('.chip').nth(1).click(); assert.deepEqual(await latin(p), [], id + ' with a helper')
  }
})
