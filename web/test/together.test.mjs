// One phone between a learner and a helper who speaks the language. Build first: node build.mjs <packs>, or node build.mjs --few.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { SMALL, U, person, speaks, latin, large, begin } from './people.mjs'

const helper = p => p.locator('.helper > h2')
/** Taps through a session to its end, saying "not yet" to the first thing that is checked. */
async function session(p) {
  let missed = false
  for (let n = 0; n < 40 && !await p.locator('.bottom a').count(); n++) {
    if (await p.locator('.among button').count()) { await p.locator('.among button').first().click(); await p.shot('72-together-point') }
    const answers = p.locator('.bottom button')
    if (await answers.count() === 2 && !missed) { missed = true; await answers.first().click() } else await answers.last().click()
  }
}

test('a learner and a helper go through a session on one phone, and the words are remembered', async t => {
  const p = await person(t); await begin(p); await p.goto(U)
  await p.getByRole('link', { name: /^Practise with someone/ }).click(); await p.waitForURL('**/together'); await p.shot('70-together', true)
  await p.tap1('Some words'); await p.tap1('Start'); await helper(p).waitFor(); await p.shot('71-together-step', true)
  await session(p); await p.getByRole('heading', { name: 'Well done, both of you.' }).waitFor(); await p.shot('73-together-end', true)
  await p.getByRole('heading', { name: 'To practise again' }).waitFor(); await p.getByRole('heading', { name: 'You knew these' }).waitFor()
  assert.ok(await p.evaluate(() => 'together' in JSON.parse(localStorage.getItem('guftagu-progress')).finished))
  await p.tap1('Another round'); await helper(p).waitFor()
})

test('by ear, the helper hears what to say and needs to read nothing', async t => {
  const p = await person(t); await speaks(p); await p.goto(U + '/together')
  await p.tap1('By ear (no reading)'); await p.waitForFunction(() => window.said.length === 1)
  await p.tap1('Start'); await helper(p).waitFor()
  const heard = async () => { const line = await helper(p).innerText(); await p.waitForFunction(line => window.said.at(-1)?.[1] === line, line) }
  await heard(); await p.locator('.bottom button').last().click(); await heard()
})

test('No English on a small screen with large text', async t => {
  const p = await person(t, SMALL); await p.goto(U); await p.tap1('اردو'); await p.locator('.pick').nth(0).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*'); await p.locator('.play').first().waitFor()
  await p.goto(U + '/together'); await p.locator('.bottom button').waitFor(); await large(p)
  assert.deepEqual(await latin(p), []); await p.shot('74-together-urdu', true)
  await p.locator('.bottom button').click(); await helper(p).waitFor(); assert.deepEqual(await latin(p), []); await p.shot('75-together-urdu-step', true)
  await session(p); await p.locator('.bottom button').waitFor(); assert.deepEqual(await latin(p), []); await p.shot('76-together-urdu-end', true)
})
