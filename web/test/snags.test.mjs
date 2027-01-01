import { test } from 'node:test'
import assert from 'node:assert/strict'
import { LAPTOP, person, speaks, latin, begin, fits, U } from './people.mjs'

const progress = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')))
/** What a learner is stuck on, missed twice some days ago. */
const stuck = (p, keys, ago = 2) => p.evaluate(([keys, ago]) => {
  const all = JSON.parse(localStorage.getItem('guftagu-progress')), day = Math.floor((Date.now() - new Date().getTimezoneOffset() * 60000) / 864e5)
  all.snags = Object.fromEntries(keys.map(k => [k, [2, 0, day - ago]])); localStorage.setItem('guftagu-progress', JSON.stringify(all))
}, [keys, ago])
const answered = p => p.locator('.part[role="status"]').waitFor()
/** Answers in turn until something of [what] was missed, and gives how many answers that took. */
async function miss(p, what) {
  for (let n = 1; n < 12; n++) { await p.locator(what).first().click(); await answered(p); if (await p.locator(what + '.wrong').count()) return n; await p.getByRole('button', { name: 'Next' }).click(); await p.locator('.part[role="status"]').waitFor({ state: 'detached' }) }
  assert.fail('nothing was missed')
}

test('what is missed in a game is kept, though the game is left halfway', async t => {
  const p = await person(t); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/phonemes/retro_dental'); await miss(p, '.choice')
  await p.goto(U + '/si/pronoun_actions'); await miss(p, 'button.which')
  const keys = Object.keys((await progress(p)).snags)
  assert.ok(keys.some(k => k.startsWith('phonemes:retro_dental:')) && keys.some(k => k.startsWith('si:pronoun_actions:')), keys.join())
  // Nothing is due on the same day, so nothing asks for it yet.
  await p.goto(U); await p.locator('#app h1, #app h2').first().waitFor(); assert.equal(await p.locator('a.card[href="/snags"]').count(), 0)
})

test('what was missed comes back in a game of its own, in the next set and on the first page', async t => {
  const p = await person(t); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/phonemes/retro_dental'); await miss(p, '.choice'); const sound = Object.keys((await progress(p)).snags).find(k => k.startsWith('phonemes:'))
  const keys = [sound, 'form:can:0', 'form:can:1']
  await p.goto(U + '/si/pronoun_actions'); await miss(p, 'button.which'); keys.push(Object.keys((await progress(p)).snags).find(k => k.startsWith('si:')))
  await stuck(p, keys)
  await p.goto(U); const card = p.locator('a.card[href="/snags"]').first(); await card.waitFor(); assert.match(await card.innerText(), /What you missed comes back/)
  await card.click(); await p.waitForURL('**/snags')
  await p.getByText('A few at a time, mixed together.').waitFor()
  let kinds = new Set()
  for (let n = 0; n < 40; n++) {
    await p.locator('.choice, button.which').first().waitFor()
    await p.waitForFunction(() => window.said.length >= 1)
    kinds.add(await p.locator('button.which').count() ? 'scene' : await p.getByText(/sound|Which word/).count() ? 'sound' : 'form')
    await p.shot('snags-' + n); await p.locator('.choice, button.which').first().click(); await answered(p); await p.shot('snags-' + n + '-answer')
    await p.getByRole('button', { name: 'Next' }).click()
    await p.locator('.part[role="status"]').waitFor({ state: 'detached' })
    if (await p.getByRole('link', { name: 'Finish' }).count()) break
  }
  await p.getByRole('heading', { name: /You found \d+ of \d+ by ear/ }).waitFor(); await p.shot('snags-end')
  assert.deepEqual([...kinds].sort(), ['form', 'scene', 'sound'])
  const after = await progress(p); assert.ok(after.finished.snags > 0, 'the game is done'); const day = after.snags[sound][2]
  assert.ok(keys.every(k => after.snags[k][2] === day), 'every answer counts from today')
  // A set about something else brings a missed sentence back.
  const si = keys.at(-1); await stuck(p, [si]); await p.goto(U + '/si/can_cannot'); let came = false
  for (let n = 0; n < 12 && !came; n++) {
    await p.locator('button.which').first().click(); await answered(p); came = (await progress(p)).snags[si]?.[2] === day
    if (!came) { const next = p.locator('.bottom button.main'); if (await next.innerText() === 'Finish') break; await next.click(); await p.locator('.part[role="status"]').waitFor({ state: 'detached' }) }
  }
  assert.ok(came, 'the missed sentence came back in another set')
})

test('with nothing missed there is a way to the games', async t => {
  const p = await person(t); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/practise/ear'); await p.getByRole('link', { name: /What you missed comes back/ }).click(); await p.waitForURL('**/snags')
  await p.getByText('Nothing has to come back yet.').waitFor(); await p.shot('snags-none'); await p.getByRole('link', { name: 'Train your ear' }).click(); await p.waitForURL('**/phonemes')
})

test('the game has no Latin letters without English, and fits a laptop', async t => {
  const p = await person(t, LAPTOP); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  await p.goto(U + '/snags'); await p.locator('.bottom a, #app a.main').first().waitFor(); assert.deepEqual(await latin(p), [], 'nothing missed')
  await stuck(p, ['form:can:0', 'form:can:1', 'form:can:2']); await p.goto(U + '/snags')
  for (let n = 0; n < 20; n++) {
    await p.locator('.choice, button.which').first().waitFor(); assert.deepEqual(await latin(p), [], 'asked'); await fits(p, 'snags')
    await p.locator('.choice, button.which').first().click(); await answered(p); assert.deepEqual(await latin(p), [], 'answered'); if (!n) await p.shot('snags-laptop')
    await p.locator('.bottom button.main').click(); await p.locator('.part[role="status"]').waitFor({ state: 'detached' }); if (await p.locator('.bottom a.main').count()) break
  }
  assert.deepEqual(await latin(p), [], 'the end')
})
