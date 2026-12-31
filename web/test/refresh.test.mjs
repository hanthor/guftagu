import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { IPHONE, LAPTOP, person, speaks, latin, begin, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }
/** The Hindi name or sentence of each picture. */
const NAMES = readFileSync(new URL('../../app/src/main/assets/languages/ur/pointing.txt', import.meta.url), 'utf8').split('\n').filter(l => l.startsWith('= ') && !l.includes('@')).map(l => l.slice(2).split('|').map(c => c.trim())).map(c => [c[0], c[2]])
const know = (p, day, ...packs) => p.evaluate(([day, packs]) => { const s = JSON.parse(localStorage.getItem('guftagu-progress')); for (const x of packs) s.finished['point:' + x] = day; localStorage.setItem('guftagu-progress', JSON.stringify(s)) }, [day, packs])
/** The tile in [where] that fits what was just said, as a person would find it by ear: the one with the longest name in it. */
async function heard(p, where) {
  const said = ` ${(await p.evaluate(() => window.said.at(-1)[1])).replace(/[।?,]/g, '')} `, tiles = where.locator('.which'), srcs = await tiles.locator('img').evaluateAll(l => l.map(i => i.getAttribute('src')))
  const at = srcs.map((s, n) => [n, NAMES.filter(([pic, hi]) => new RegExp(`/art-${pic}-[^_]*$`).test(s) && said.includes(` ${hi} `)).map(([, hi]) => hi.length)[0] ?? 0]).sort((a, b) => b[1] - a[1])
  assert.ok(at[0][1] > 0, `none of ${srcs} is ${said}`); return { right: tiles.nth(at[0][0]), wrong: tiles.nth(at[1][0]) }
}
const kept = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')))

test('everything met comes back, the longest unheard first, and it can be left at any time', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/practise/ear'); await p.getByRole('link', { name: /The big review/ }).click(); await p.waitForURL('**/refresh'); await p.getByText('This is about pictures you already know. Learn a few first.').waitFor()
  await know(p, 9, 'animals', 'fruit'); await know(p, 5, 'kitchen', 'clothes'); await p.reload()
  const all = p.locator('.whiches'), which = p.getByRole('heading', { name: 'Which one is it?' }); await which.waitFor(); await p.shot('refresh-phone')
  await (await heard(p, all)).wrong.click(); await p.getByRole('heading', { name: 'Listen, then tap this picture' }).waitFor(); assert.equal(await all.locator('.right').count(), 1); await p.shot('refresh-miss'); await all.locator('.right').click()
  for (let n = 0; n < 9; n++) { await which.waitFor(); await (await heard(p, all)).right.click() }
  await p.getByRole('button', { name: 'Enough for now' }).click(); await p.getByRole('heading', { name: /^You found \d+ of \d+ by ear$/ }).waitFor(); await p.getByText(/^Still to come: \d+\./).waitFor(); await p.shot('refresh-end', true)
  const s = await kept(p), named = Object.values(s.named).flat(); assert.ok(s.finished.refresh > 0); assert.ok(named.length >= 9)
  const old = new Set(NAMES.map(([pic]) => pic)); assert.ok(named.every(x => old.has(x)))
  await p.getByRole('button', { name: 'Go on with the review' }).click(); await which.waitFor()
})

test('two people race for the same pictures on one screen', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/]); await know(p, 5, 'animals', 'fruit', 'kitchen')
  await p.goto(U + '/practise/together'); await p.getByRole('link', { name: /Who finds it first/ }).click(); await p.waitForURL('**/race')
  const side = n => p.getByRole('region', { name: `Player ${n}` }), next = p.getByRole('button', { name: 'Next', exact: true }); await side(2).waitFor(); await p.shot('race-phone')
  assert.ok(await side(2).locator('.which').last().evaluate(e => e.getBoundingClientRect().bottom < document.querySelector('.bottom').getBoundingClientRect().top), 'both sides fit on a phone')
  // One wrong tap, and it's up to the other.
  const first = await heard(p, side(1)), said = await p.evaluate(() => window.said.length); await first.wrong.click(); await p.locator('.waits').waitFor(); await p.shot('race-wrong'); assert.equal(await p.evaluate(() => window.said.length), said, 'it is not said again')
  await (await heard(p, side(2))).right.click(); await p.getByRole('heading', { name: 'Player 2 found it' }).waitFor(); await p.shot('race-found'); await next.click()
  for (let n = 0; n < 9; n++) { await p.getByRole('heading', { name: 'Which one is it?' }).waitFor(); await (await heard(p, side(2))).right.click(); await next.click() }
  await p.getByRole('heading', { name: 'Player 2 wins!' }).waitFor(); await p.getByText('Player 2: 10').waitFor(); await p.shot('race-end'); assert.ok((await kept(p)).finished['refresh:two'] > 0)
  await p.getByRole('button', { name: 'Another game' }).click(); await p.getByText('Player 2: 0').waitFor()
})

test('on a laptop the pictures are beside the rest, for one and for two', async t => {
  const p = await person(t, LAPTOP); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/]); await know(p, 5, 'animals', 'fruit')
  for (const [at, what] of [['/refresh', '.whiches'], ['/race', '.sides']]) {
    await p.goto(U + at); const words = p.getByRole('heading', { name: 'Which one is it?' }); await words.waitFor(); await p.shot(at.slice(1) + '-laptop')
    const pics = await p.locator('main > ' + what).boundingBox(), said = await words.boundingBox(); assert.ok(said.x >= pics.x + pics.width); assert.ok(pics.y + pics.height <= 800 && pics.width >= 480, JSON.stringify(pics))
  }
  await p.goto(U + '/refresh'); await p.getByRole('button', { name: 'With a helper' }).click(); await p.getByText('Say this aloud, then let them tap the picture.').waitFor()
})

test('the big review has no Latin text in No English mode', async t => {
  const p = await person(t, SCREEN); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  await know(p, 5, 'sky', 'animals'); for (const at of ['/refresh', '/race']) { await p.goto(U + at); await p.locator('.which').first().waitFor(); assert.deepEqual(await latin(p), []) }
  await p.goto(U + '/refresh'); await p.locator('.bottom button').nth(1).click(); await p.locator('.which.right').waitFor(); await p.locator('.bottom button').first().click(); await p.locator('main .which').first().waitFor(); assert.deepEqual(await latin(p), [])
})
