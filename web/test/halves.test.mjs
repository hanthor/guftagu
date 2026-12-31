import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, LAPTOP, person, speaks, latin, begin, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }
const at = (game, role, seed = 4242) => `${U}/partner#g=${game}&s=${seed}&r=${role}&l=hi&e=0&n=0`
const done = (p, game) => p.evaluate(g => JSON.parse(localStorage.getItem('guftagu-progress')).finished['barrier:' + g], game)
async function player(t, game, role) { const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Getting by/, [/Hindi letters/]); await p.goto(at(game, role)); await p.locator('.board svg').first().waitFor(); return p }
const facts = p => p.locator('section.soft .panel .t').allInnerTexts()

test('a helper sees where things go, and the learner puts them there', async t => {
  const helper = await person(t, SCREEN); await speaks(helper); await helper.goto(at('place', 'helper')); await helper.locator('.board svg').waitFor()
  assert.deepEqual(await latin(helper), [], 'nothing in English for a helper'); assert.equal(await helper.locator('.spot').count(), 0)
  const says = await helper.locator('section.panel .t.big').allInnerTexts(); assert.equal(says.length, 5, 'what to do, and four things'); await helper.shot('halves-place-helper')
  const p = await player(t, 'place', 'learner'); assert.equal(await p.locator('.tray button').count(), 4); assert.equal(await facts(p).then(f => f.length), 0, 'the learner has nothing to read')
  const check = p.getByRole('button', { name: 'Check together' }); assert.ok(await check.isDisabled())
  // The first thing goes to one place, and is then moved to another.
  await p.locator('.tray button').first().click(); await p.locator('.spot').first().click(); assert.equal(await p.locator('.spot.taken').count(), 1)
  await p.locator('.spot').first().click(); await p.locator('.spot').nth(1).click(); assert.equal(await p.locator('.spot.taken').count(), 1); assert.ok(await p.locator('.spot').nth(1).evaluate(e => e.classList.contains('taken')))
  for (const n of [1, 2, 3]) { await p.locator('.tray button').nth(n).click(); await p.locator('.spot:not(.taken)').first().click() }
  await p.shot('halves-place'); await check.click(); await p.getByText(/You matched \d of 4/).waitFor(); assert.equal(await p.locator('.spot.marked, .spot.amiss').count(), 4); assert.ok(await done(p, 'place') > 0)
  await p.getByRole('button', { name: 'Next card' }).click(); await p.waitForFunction(() => location.hash.endsWith('n=1')); assert.equal(await p.locator('.spot.taken').count(), 0)
})

test('two people find by talking where their pictures differ', async t => {
  const [a, b] = [await player(t, 'differ', 'peerA'), await player(t, 'differ', 'peerB')], [x, y] = [await facts(a), await facts(b)]
  const places = x.map((l, i) => l === y[i] ? -1 : i).filter(i => i >= 0); assert.equal(places.length, 3, `${x}\n${y}`)
  assert.notEqual(await a.locator('.board').first().innerHTML(), await b.locator('.board').first().innerHTML())
  // A place marked by mistake can be let go. A fourth can't be marked.
  const same = x.findIndex((l, i) => l === y[i]); for (const n of [same, places[2], places[0]]) await a.locator('.spot').nth(n).click()
  await a.locator('.spot').nth(places[1]).click(); assert.equal(await a.locator('.spot.marked').count(), 3); { const r = await a.locator('.spot.marked').first().boundingBox(); assert.ok(r.width < 60, `a ring, not the whole board: ${r.width}`) } await a.locator('.spot').nth(same).click(); await a.locator('.spot').nth(places[1]).click(); await a.shot('halves-differ')
  await a.getByRole('button', { name: 'Check together' }).click(); await a.getByText('You matched 3 of 3').waitFor(); assert.equal(await a.locator('.board').count(), 2); assert.ok(await done(a, 'differ') > 0); await a.shot('halves-differ-end')
})

test('one draws what the other describes, changes it, and compares', async t => {
  const p = await player(t, 'draw', 'learner'), box = async () => { await p.locator('canvas').first().scrollIntoViewIfNeeded(); return p.locator('canvas').first().boundingBox() }
  const ink = () => p.locator('canvas').first().evaluate(c => c.getContext('2d').getImageData(0, 0, c.width, c.height).data.reduce((n, v, i) => n + (i % 4 === 3 && v ? 1 : 0), 0))
  const line = async (x, y, x2, y2) => { const r = await box(); await p.mouse.move(r.x + r.width * x, r.y + r.height * y); await p.mouse.down(); await p.mouse.move(r.x + r.width * x2, r.y + r.height * y2, { steps: 5 }); await p.mouse.up() }
  await p.waitForTimeout(300); assert.equal(await ink(), 0); await line(.1, .2, .3, .4); const one = await ink(); assert.ok(one > 0); await line(.6, .2, .8, .4); assert.ok(await ink() > one)
  await p.getByRole('button', { name: 'Undo' }).click(); assert.equal(await ink(), one); await p.shot('halves-draw')
  // Across the table, the one who describes it sees what has been drawn so far.
  await p.locator('summary').click(); await p.getByRole('button', { name: "Helper's half" }).click(); await p.getByText("Your partner's drawing so far").waitFor(); assert.equal((await facts(p)).length, 4); assert.equal(await p.locator('.board').count(), 2); await p.shot('halves-draw-helper')
  await p.locator('summary').click(); await p.getByRole('button', { name: "Learner's half" }).click(); await p.waitForTimeout(200); assert.equal(await ink(), one, 'the drawing is still there')
  await p.getByRole('button', { name: 'Check together' }).click(); await p.getByText('You matched 0 of 4').waitFor(); await p.locator('main .row > .chip[lang=hi]').last().click(); await p.getByText('You matched 1 of 4').waitFor(); await p.shot('halves-draw-end')
  assert.ok(await done(p, 'draw') > 0)
})

test('on a laptop the picture stays beside what is said about it', async t => {
  const p = await person(t, LAPTOP); await speaks(p); await begin(p, /^Getting by/, [/Hindi letters/])
  for (const [game, role] of [['differ', 'peerA'], ['place', 'learner'], ['draw', 'peerA']]) {
    await p.goto(U + '/'); await p.goto(at(game, role)); const b = p.locator('main > .board'); await b.locator('svg').waitFor(); await p.locator('.split').waitFor(); await p.shot(`halves-${game}-laptop`)
    await p.evaluate(() => scrollTo(0, 1e6)); const r = await b.boundingBox(); assert.ok(r.y >= 0 && r.y + r.height <= 800, `${game} ${JSON.stringify(r)}`)
  }
})

test('the three games are chosen like the others, with no Latin text in No English mode', async t => {
  const p = await person(t, SCREEN); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  await p.goto(U + '/partner'); await p.locator('.barrier-badge').waitFor()
  for (const name of ['कौन-सी चीज़ कहाँ', 'जो सुनें, वह बनाइए', 'तीन फ़र्क़ ढूँढिए']) {
    await p.getByRole('button', { name, exact: true }).click(); await p.locator('.board svg').first().waitFor(); assert.deepEqual(await latin(p), [], name)
    if (await p.locator('.spot').count()) { const box = await p.locator('.spot').first().boundingBox(); assert.ok(box.width >= 40, JSON.stringify(box)) }
  }
})
