import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, LAPTOP, person, speaks, latin, begin, inSight, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }
const board = p => p.locator('.whiches button.which')
const heading = p => p.locator('main h2').first().innerText()

/** Taps the marked picture while one is being named, and otherwise tries pictures one after another. Says how many pictures were on the page at each step. */
async function through(p, end) {
  const sizes = []
  for (let n = 0; n < 200; n++) {
    if (await end.count()) return sizes
    sizes.push(await board(p).count())
    const marked = p.locator('.whiches button.right')
    if (await marked.count()) { await marked.click(); continue }
    // What was just said tells which one is right, as it would by ear.
    const said = await p.evaluate(() => window.said.at(-1))
    const pics = await board(p).locator('img').evaluateAll(l => l.map(i => i.getAttribute('src')))
    const at = pics.findIndex(s => Object.entries(NAMES).some(([pic, name]) => s.includes(`art-${pic}`) && JSON.stringify(said).includes(name)))
    assert.ok(at >= 0, `no picture for ${JSON.stringify(said)}`)
    await board(p).nth(at).click()
  }
  assert.fail('the session never ended')
}
const NAMES = { cat: 'बिल्ली', cow: 'गाय', bird: 'चिड़िया', fish: 'मछली', sun: 'सूरज', moon: 'चाँद' }

test('first words begin with two pictures, add one at a time, and join the picture words', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/practise/ear')
  await p.getByRole('link', { name: /First words, one at a time/ }).click(); await p.waitForURL('**/point')
  await p.getByRole('link', { name: /Animals and the sky/ }).click(); await p.waitForURL('**/point/sky')
  await board(p).first().waitFor()
  assert.equal(await heading(p), 'Listen, then tap this picture')
  const done = p.getByRole('heading', { name: 'You found 6 of 6 by ear' })
  const sizes = await through(p, done)
  assert.deepEqual(sizes.slice(0, 3), [1, 2, 2], 'one is named, then the other, and then one of the two is asked for')
  assert.ok(sizes.every((n, i) => i === 0 || n - sizes[i - 1] <= 1), `never more than one new picture at a time: ${sizes}`)
  assert.equal(Math.max(...sizes), 6)
  const finished = await p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')).finished['point:sky'])
  assert.ok(finished > 0, 'the session is kept')

  await p.goto(U + '/pointed'); await board(p).first().waitFor()
  assert.equal(await board(p).count(), 6)
  const shape = await board(p).first().locator('img').evaluate(i => i.clientWidth / i.clientHeight)
  assert.ok(Math.abs(shape - 1.5) < .02, `a drawing's sides are cut off: ${shape}`)
  assert.equal(await p.getByText('बिल्ली').count(), 0, 'no words until asked for')
  await p.getByRole('button', { name: 'Show the words' }).click()
  await p.getByText('बिल्ली').first().waitFor()
})

const met = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')).pictures || [])

test('a pack left halfway and a helper session broken off both join the picture words, in order', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/pointed'); await p.getByText('Every picture you meet will be here').waitFor()
  await p.goto(U + '/point/sky'); await p.locator('.whiches button.right').click(); await p.locator('.whiches button.right').waitFor(); await p.waitForFunction(() => window.said.length > 1)
  assert.deepEqual(await met(p), ['cat', 'cow'])
  await p.goto(U + '/together'); await p.getByText('Starting from zero').click(); await p.getByRole('button', { name: 'Start', exact: true }).click()
  for (let n = 0; n < 3; n++) await p.getByRole('button', { name: 'Next', exact: true }).click()
  const all = await met(p); assert.deepEqual(all.slice(0, 2), ['cat', 'cow']); assert.ok(all.length >= 4, `${all}`)
  await p.goto(U + '/do/body'); await p.getByRole('button', { name: 'Start', exact: true }).click(); await p.waitForFunction(() => (JSON.parse(localStorage.getItem('guftagu-progress')).pictures || []).includes('do_stand'))
  await p.goto(U + '/put/room'); await p.locator('.spot').first().waitFor()
  const now = await met(p); assert.equal(now.length, all.length + 2, `${now}`)
  await p.goto(U + '/practise/ear'); await p.getByRole('link', { name: /Your picture words/ }).click(); await board(p).first().waitFor()
  assert.equal(await board(p).count(), now.length); assert.equal(await p.locator('.which .number').last().innerText(), `${now.length}`)
})

for (const [name, how] of [['phone', SCREEN], ['laptop', LAPTOP]]) test(`the voice goes through the picture words and the page keeps up, on a ${name}`, async t => {
  const p = await person(t, how); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  // Packs finished before each picture was kept by itself are all there.
  await p.evaluate(() => { const o = JSON.parse(localStorage.getItem('guftagu-progress')); o.finished = { 'point:animals': 3, 'point:sky': 2, 'point:people': 1, 'do:body': 4 }; delete o.pictures; localStorage.setItem('guftagu-progress', JSON.stringify(o)) })
  await p.goto(U + '/pointed'); await board(p).first().waitFor(); assert.equal(await board(p).count(), 8 + 6 + 12 + 8)
  assert.equal(await p.locator('.whiches .t').count(), 0, 'no words until asked for'); await p.shot('picture-words-' + name)
  await p.evaluate(() => { window.pace = 1 }); await p.tap1('Play all'); await p.getByRole('button', { name: 'Stop', exact: true }).waitFor()
  await p.waitForFunction(() => document.querySelectorAll('.whiches button')[7]?.classList.contains('right')); await p.waitForTimeout(400)
  assert.ok(await inSight(p.locator('.whiches button').nth(7).locator('img')) || await inSight(p.locator('.whiches button').nth(8).locator('img')), 'the page keeps up'); await p.shot('picture-words-playing-' + name)
  await p.tap1('Stop'); const go = p.getByRole('button', { name: /Go on from picture/ }), n = +(await go.innerText()).match(/\d+/)[0]; assert.ok(n >= 8)
  await p.evaluate(() => { window.said = [] }); await board(p).nth(8).click(); assert.equal((await p.evaluate(() => window.said))[0][1], 'यह बिल्ली है।')
  await p.getByRole('button', { name: 'Go on from picture 9' }).click(); await p.waitForFunction(() => window.said.some(s => s[1].includes('गाय')))
})

test('without a voice a tap shows that one word', async t => {
  const p = await person(t, SCREEN); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.evaluate(() => { const o = JSON.parse(localStorage.getItem('guftagu-progress')); o.pictures = ['cat', 'cow']; localStorage.setItem('guftagu-progress', JSON.stringify(o)) })
  await p.goto(U + '/pointed'); await board(p).first().waitFor(); assert.equal(await p.getByText('बिल्ली').count(), 0); await board(p).first().click(); await p.getByText('बिल्ली').first().waitFor(); assert.equal(await p.getByText('गाय').count(), 0)
})

test('first words have no Latin text in No English mode', async t => {
  const p = await person(t, SCREEN); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click()
  await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  for (const at of ['/point', '/pointed', '/point/sky']) {
    await p.goto(U + at); await p.locator(at === '/point/sky' ? 'button.which' : 'main .card, main .button').first().waitFor()
    assert.deepEqual(await latin(p), [], at)
  }
})
