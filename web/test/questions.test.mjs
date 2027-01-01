import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, LAPTOP, person, speaks, latin, begin, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }
/** What each question word asks for, by its number, as it is heard in Hindi. */
const WORDS = [['कौन', 0], ['कहाँ', 1], ['क्या', 2], ['कितन', 3], ['कब', 4], ['कैसे', 5], ['किस', 6], ['क्यों', 7]]
const heard = p => p.evaluate(() => window.said.at(-1)[1])
const asks = s => WORDS.find(([w]) => s.includes(w))[1]

test('question words are heard, shown and asked, and a miss is put right', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/practise/ear'); await p.getByRole('link', { name: /Who, where, when, why/ }).click(); await p.waitForURL('**/questions')
  const next = p.getByRole('button', { name: 'Next', exact: true }), end = p.getByRole('heading', { name: 'You understood 13 of 14' }); await next.waitFor(); await p.shot('questions-shown')
  let missed = false
  for (let n = 0; !await end.count(); n++) {
    assert.ok(n < 60, 'the round never ended'); if (await next.count()) { await next.click(); continue }
    const right = asks(await heard(p)), all = await p.locator('.which').evaluateAll(l => l.map(e => +e.dataset.ask)); assert.ok(all.includes(right))
    if (missed) { await p.locator(`.which[data-ask="${right}"]`).click(); continue }
    missed = true; await p.locator(`.which[data-ask="${all.find(a => a !== right)}"]`).click(); await p.getByRole('heading', { name: 'Not quite. This is the answer:' }).waitFor()
    assert.equal(+await p.locator('.which.right').getAttribute('data-ask'), right); await p.getByRole('button', { name: 'Show the words' }).click(); await p.locator('main .t').first().waitFor(); await p.shot('questions-miss')
  }
  assert.ok(await p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')).finished.questions) > 0); await p.getByRole('link', { name: 'Now you ask' }).click(); await p.waitForURL('**/youask')
})

test('the learner asks, and the answers find the journey', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/]); await p.goto(U + '/youask')
  const card = n => p.getByRole('button', { name: `Journey ${n}`, exact: true }); await card(1).waitFor(); assert.equal(await card(1).getAttribute('aria-disabled'), 'true'); await p.shot('youask')
  for (let round = 0; round < 4; round++) {
    await p.locator('.asks button').first().click(); await p.waitForFunction(() => window.said.at(-1)[1].endsWith('।')) // The answer comes after the question.
    for (let n = 1; !await p.getByRole('heading', { name: "That's the one!" }).count(); n++) { assert.ok(n <= 6); await card(n).click(); if (round === 0 && n === 2) await p.shot('youask-out') }
    if (!round) { await p.getByRole('button', { name: 'Show the words' }).click(); await p.shot('youask-found') } await p.getByRole('button', { name: 'Next', exact: true }).click()
  }
  await p.getByRole('heading', { name: 'You found all 4 by asking.' }).waitFor(); await p.getByText('Questions it took: 1 · 1 · 1 · 1').waitFor(); await p.shot('youask-done')
  assert.ok(await p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')).finished.youask) > 0)
})

test('a guide answers instead, beside the pictures on a laptop', async t => {
  const p = await person(t, LAPTOP); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/]); await p.goto(U + '/youask'); await p.getByRole('button', { name: 'With a guide' }).click()
  const card = p.getByRole('button', { name: 'Journey 1', exact: true }), ask = p.getByRole('heading', { name: 'Ask your guide' }); await ask.waitFor()
  const pics = await p.locator('.whiches').boundingBox(), words = await ask.boundingBox(); assert.ok(words.x >= pics.x + pics.width); assert.ok(pics.y + pics.height <= LAPTOP.viewport.height); await p.shot('youask-laptop')
  await p.locator('.asks button').first().click(); await p.waitForTimeout(500); assert.match(await heard(p), /\?$/, 'only the question is said')
  await card.click(); await p.getByRole('button', { name: 'No', exact: true }).click(); await p.locator('.which.wrong').waitFor(); await p.getByRole('button', { name: 'Journey 2', exact: true }).click(); await p.getByRole('button', { name: 'Yes', exact: true }).click(); await p.getByRole('heading', { name: "That's the one!" }).waitFor()
})

test('asking has no Latin text in No English mode', async t => {
  const p = await person(t, SCREEN); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  for (const page of ['questions', 'youask']) { await p.goto(`${U}/${page}`); await p.locator('.which').first().waitFor(); assert.deepEqual(await latin(p), []) }
})
