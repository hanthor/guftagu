import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { IPHONE, person, speaks, latin, begin, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }
/** The number each Hindi word stands for. */
const NUMBERS = new Map(readFileSync(new URL('../../app/src/main/assets/languages/ur/numbers.txt', import.meta.url), 'utf8').split('\n').filter(l => /^\d/.test(l)).map(l => l.split('|').map(c => c.trim())).map(c => [c[2], c[0]]))
/** The number that was just called, by ear. */
const called = async p => { const said = JSON.stringify(await p.evaluate(() => window.said.at(-1))); return [...NUMBERS].filter(([w]) => new RegExp(`(^|[^\\u0900-\\u097f])${w}([^\\u0900-\\u097f]|$)`).test(said)).sort((a, b) => b[0].length - a[0].length)[0]?.[1] }

test('two people play number bingo on one screen, by ear', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/practise/together'); await p.getByRole('link', { name: /Number bingo/ }).click(); await p.waitForURL('**/bingo')
  await p.getByRole('button', { name: '100', exact: true }).click(); await p.getByRole('button', { name: 'Start' }).click()
  const card = n => p.getByRole('region', { name: `Player ${n}` }), won = p.getByRole('heading', { name: 'Player 2 has a full card!' })
  assert.equal(await card(1).getByRole('button').count(), 9); assert.equal(await card(2).getByRole('button').count(), 9)
  assert.equal(await p.evaluate(() => document.documentElement.scrollWidth <= innerWidth), true, 'wider than the screen')
  let marked = 0
  for (let i = 0; i < 30 && !await won.count(); i++) {
    const n = await called(p); assert.ok(n, 'a number is called')
    // A number that wasn't called does nothing.
    if (i === 0) { const other = card(2).getByRole('button').filter({ hasNotText: new RegExp(`^${n}$`) }).first(); await other.click(); assert.equal(await other.getAttribute('aria-pressed'), 'false') }
    const mine = card(2).getByRole('button', { name: n, exact: true })
    if (await mine.count()) { await mine.click(); marked++; if (marked < 9) assert.equal(await card(2).locator('[aria-pressed=true]').count(), marked) }
    if (!await won.count()) await p.getByRole('button', { name: 'Next number' }).click()
  }
  assert.equal(marked, 9); await won.waitFor()
  assert.ok(await p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')).finished.bingo) > 0, 'the game is kept')
})

test('with cards on paper, one of them can call the numbers', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/bingo'); await p.getByRole('button', { name: 'On paper' }).click(); await p.getByRole('button', { name: 'Start' }).click()
  await p.getByRole('heading', { name: 'Everyone writes down 9 of these numbers' }).waitFor()
  assert.equal(await p.locator('.figure').count(), 0, 'the number is heard, not seen'); const n = await called(p)
  await p.getByRole('button', { name: 'Show the number' }).click(); assert.equal(await p.locator('.figure').innerText(), n)
  await p.goto(U + '/bingo'); await p.getByRole('button', { name: 'On paper' }).click(); await p.getByRole('button', { name: 'One of us' }).click(); const before = await p.evaluate(() => (window.said || []).length)
  await p.getByRole('button', { name: 'Start' }).click(); await p.locator('.figure').waitFor(); assert.equal(await p.evaluate(() => (window.said || []).length), before, 'the phone keeps quiet when a person calls')
})

test('number bingo has no Latin text in No English mode', async t => {
  const p = await person(t, SCREEN); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  await p.goto(U + '/bingo'); await p.locator('main .chip').first().waitFor(); assert.deepEqual(await latin(p), [])
  await p.locator('.bottom button').click(); await p.locator('.bingo').waitFor(); assert.deepEqual(await latin(p), [])
})
