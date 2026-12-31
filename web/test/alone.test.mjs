import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, LAPTOP, SMALL, person, speaks, latin, begin, large, fits, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }
const progress = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')))
/** Sets the level, as the page of settings does. */
const level = async (p, n) => { await p.goto(U + '/you'); await p.locator('#settings > summary').click(); await p.getByRole('button', { name: new RegExp(`Level ${n}:`) }).click() }

test('someone with nobody to practise with says so, and sees what stands in for a helper', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/together'); await p.tap1('I have nobody to practise with'); await p.getByText("You're through this level when").waitFor()
  assert.equal((await progress(p)).settings.alone, true); await p.getByText('A voice names an everyday thing', { exact: false }).waitFor(); await p.shot('alone-level1', true)
  await p.goto(U + '/'); await p.getByRole('link', { name: 'Learning on your own' }).waitFor(); assert.equal(await p.getByRole('link', { name: 'Practise with someone' }).count(), 0); assert.equal(await p.getByText('Find people to talk to').count(), 0, 'not at the first level')
  // Every one of them leads somewhere, at every level.
  for (let n = 1; n <= 6; n++) {
    await level(p, n); await p.goto(U + '/alone'); await p.getByText('In place of a helper').waitFor()
    for (const to of await p.locator('main ul a').evaluateAll(a => a.map(x => x.getAttribute('href')))) { await p.goto(U + to); await p.locator('main h1, .top h1').first().waitFor(); assert.equal(await p.getByText("This page isn't here").count(), 0, to) }
  }
  await p.goto(U + '/alone'); await p.tap1("I've found someone to practise with"); await p.waitForURL('**/together'); assert.ok(!(await progress(p)).settings.alone)
})

test('from level three Today has an idea for finding people, about once a week', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/]); await level(p, 3)
  await p.goto(U + '/'); await p.getByText('Find people to talk to').waitFor(); await p.shot('alone-where', true); await p.tap1('Where some people speak the language')
  await p.getByText('You could say').waitFor(); assert.equal(await p.getByText('You could say').count(), 1); await p.shot('alone-idea', true)
  await p.getByRole('button', { name: 'I tried this' }).click(); await p.getByRole('link', { name: 'I met someone this way' }).waitFor()
  await p.reload(); await p.getByRole('link', { name: 'Recordings and stories' }).waitFor(); assert.equal(await p.getByText('Find people to talk to').count(), 0, 'quiet for a week')
  await p.evaluate(() => { const s = JSON.parse(localStorage.getItem('guftagu-progress')); for (const k in s.passed) if (k.startsWith('meet:')) s.passed[k] -= 7; localStorage.setItem('guftagu-progress', JSON.stringify(s)) })
  await p.reload(); await p.getByText('Find people to talk to').waitFor(); await p.getByRole('button', { name: 'Not now' }).first().click(); assert.equal(await p.getByText('Find people to talk to').count(), 0)
})

test('it fits a laptop, and a small screen with large text and no Latin in No English', async t => {
  const l = await person(t, LAPTOP); await begin(l, /^Just starting/, [/Hindi letters/]); await l.goto(U + '/alone'); await l.getByText('In place of a helper').waitFor(); await l.shot('alone-laptop')
  const p = await person(t, SMALL); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  await p.goto(U + '/alone'); await p.locator('main ul a').first().waitFor(); await large(p); await fits(p, 'alone'); assert.deepEqual(await latin(p), [])
})
