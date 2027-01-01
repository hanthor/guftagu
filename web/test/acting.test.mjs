import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, LAPTOP, person, speaks, latin, begin, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }
const tap = (p, name) => p.getByRole('button', { name, exact: true }).click()
const heading = (p, name) => p.getByRole('heading', { name }).waitFor()
/** Every drawing on the page has loaded. */
const drawn = p => p.waitForFunction(() => [...document.querySelectorAll('main img')].every(i => i.complete && i.naturalWidth > 0))

test('one acts from a secret card, the other says what is happening, and they take turns', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/practise/together'); await p.getByRole('link', { name: /Act it out/ }).click(); await p.waitForURL('**/acting')
  await p.getByRole('link', { name: /How does it feel/ }).waitFor(); await tap(p, 'A woman'); await drawn(p); await p.shot('acting-start'); await tap(p, 'Start')
  for (let n = 0; n < 10; n++) {
    const learner = n % 2 === 1
    await heading(p, learner ? 'Your turn to act' : /^Your guide acts/); await tap(p, learner ? 'Show my card' : 'कार्ड दिखाइए')
    await p.locator('main .leaf').waitFor(); await drawn(p); const before = await p.evaluate(() => window.said.length)
    // The guide's card has no English, and no card is read aloud.
    if (!learner) assert.doesNotMatch(await p.locator('main .leaf').innerText(), /[a-z]/i); else await p.getByRole('heading', { name: /^I'm / }).waitFor()
    if (n < 2) await p.shot(learner ? 'acting-card-learner' : 'acting-card-guide')
    await tap(p, learner ? 'Hide it and act' : 'छिपाइए और नाटक कीजिए'); assert.equal(await p.evaluate(() => window.said.length), before)
    await heading(p, learner ? /^Act it out\. Your guide/ : /^Watch, and say/); assert.equal(await p.locator('main .leaf').count(), 0); if (n < 1) await p.shot('acting-watch')
    await tap(p, n === 0 ? 'Guessed, with a thing to help' : n === 1 ? 'Not guessed' : 'Guessed')
    await heading(p, learner ? 'Your guide says:' : 'You can say:'); await p.getByText(/^You're /).waitFor(); await p.getByText(/^I'm /).waitFor()
    if (n === 0) { await p.getByRole('button', { name: 'Listen' }).first().click(); await p.waitForFunction(() => /^आप/.test(window.said.at(-1)?.[1] ?? '')); await p.shot('acting-after') }
    await tap(p, 'Next')
  }
  await heading(p, 'Together: 17 of 20 points'); await heading(p, 'Hear these once more'); await p.shot('acting-done')
  assert.ok(await p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')).finished.acting) > 0); await tap(p, 'Another game'); await heading(p, /^Your guide acts/)
})

test('the picture stands beside the words on a laptop', async t => {
  const p = await person(t, LAPTOP); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/]); await p.goto(U + '/acting'); await tap(p, 'Start')
  for (const name of ['कार्ड दिखाइए', 'छिपाइए और नाटक कीजिए', 'Guessed']) await tap(p, name)
  const pic = await p.locator('main .leaf').boundingBox(), said = await p.getByRole('heading', { name: 'You can say:' }).boundingBox(); assert.ok(said.x >= pic.x + pic.width); await p.shot('acting-laptop')
})

test('the charades have no Latin text in No English mode', async t => {
  const p = await person(t, SCREEN); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  await p.goto(U + '/acting'); const main = p.locator('.bottom button').first(), none = async () => assert.deepEqual(await latin(p), [])
  await main.waitFor(); await none()
  // Two cards, the guide's and the learner's: at each step the first button goes on.
  for (let n = 0; n < 9; n++) { await main.click(); await none() }
})
