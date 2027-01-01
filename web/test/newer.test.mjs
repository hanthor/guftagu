import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, LAPTOP, SMALL, person, speaks, latin, begin, large, fits, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }
const shares = p => p.addInitScript(() => { window.shared = []; navigator.share = async ({ text }) => { if (window.no) throw new DOMException('', 'AbortError'); window.shared.push(text) } })
const begun = p => p.evaluate(() => Object.keys(JSON.parse(localStorage.getItem('guftagu-progress')).begun || {}).filter(k => k.startsWith('newer:')))

test('someone helps a newer learner with what helped them', async t => {
  const p = await person(t, SCREEN); await speaks(p); await shares(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/practise/speaking'); await p.getByRole('link', { name: "Be someone's guide" }).click(); await p.getByRole('heading', { name: 'Where are they now?' }).waitFor(); await p.shot('newer-start', true)
  await p.getByRole('link', { name: 'Level 1:' }).click(); await p.getByText('Put five things on the table', { exact: false }).waitFor(); assert.equal(await p.getByText('You could say').count(), 3); await p.shot('newer-level', true)
  await p.getByRole('button', { name: 'Listen' }).nth(1).click(); await p.waitForFunction(() => window.said.some(s => s[1].includes('चम्मच')))
  await p.getByRole('button', { name: 'I tried this' }).first().click(); await p.getByText("You've tried this").waitFor(); assert.deepEqual(await begun(p), ['newer:speaker'])
  const send = p.getByRole('button', { name: 'Send them these' }); assert.ok(await send.isDisabled()); await p.tap1('Put it there'); await p.tap1('First words, one at a time')
  await p.evaluate(() => { window.no = true }); await send.click(); assert.deepEqual(await begun(p), ['newer:speaker'], 'nothing went'); await p.evaluate(() => { window.no = false }); await send.click(); await p.waitForFunction(() => window.shared.length === 1)
  assert.deepEqual((await p.evaluate(() => window.shared[0])).split('\n').filter(l => l.startsWith('http')), ['https://guftagu.org/point', 'https://guftagu.org/put'])
  await p.tap1('Show all of them'); for (const a of ['Hear it and do it', 'Yes or no?', 'Train your ear']) await p.tap1(a); assert.ok(await p.getByRole('button', { name: 'Number bingo' }).isDisabled(), 'five are enough')
})

test('a speaker is asked to record, in the script they read', async t => {
  const p = await person(t, SCREEN); await speaks(p); await shares(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/recordings'); await p.getByRole('link', { name: 'Ask a speaker to record' }).click(); await p.getByText('ten things in your kitchen', { exact: false }).waitFor(); await p.shot('newer-ask', true)
  await p.tap1('For me'); await p.tap1('Something from your childhood'); await p.getByText('Only I will hear it', { exact: false }).waitFor(); await p.tap1('Send the message'); await p.waitForFunction(() => window.shared.length === 1)
  await p.tap1('اردو'); await p.tap1('Send the message'); await p.waitForFunction(() => window.shared.length === 2); const [hi, ur] = await p.evaluate(() => window.shared)
  assert.ok(hi.includes('बचपन') && !/[{}]/.test(hi)); assert.ok(ur.includes('بچپن') && !/[\u0900-\u097f]/.test(ur)); assert.deepEqual(await begun(p), ['newer:ask:childhood'])
})

test('every link that can be sent opens its page', async t => {
  const p = await person(t, LAPTOP); await begin(p, /^Just starting/, [/Hindi letters/]); await p.goto(U + '/newer?level=1'); await p.getByText('To try together').waitFor()
  // The core is asked for them through the page, by picking each and sending it.
  await p.evaluate(() => { window.shared = []; navigator.share = async ({ text }) => { window.shared.push(text) } }); const links = new Set()
  for (const n of [1, 2, 3, 4, 5]) { await p.evaluate(n => { history.pushState({}, '', '/newer?level=' + n); dispatchEvent(new PopStateEvent('popstate')) }, n); await p.getByRole('heading', { name: 'Someone at level ' + n }).waitFor(); await p.tap1('Show all of them')
    const box = p.getByRole('group', { name: 'What helped you?' }), all = await box.getByRole('button').count(); assert.ok(all > 8)
    for (let i = 0; i < all; i++) { await box.getByRole('button').nth(i).click(); if (i % 5 === 4 || i === all - 1) { await p.tap1('Send them these'); for (let x = i - i % 5; x <= i; x++) await box.getByRole('button').nth(x).click() } } }
  for (const s of await p.evaluate(() => window.shared)) for (const [l] of s.matchAll(/https:\S+/g)) links.add(l.replace('https://guftagu.org', '')); assert.ok(links.size > 50)
  for (const l of links) { await p.evaluate(l => { document.title = ''; history.pushState({}, '', l); dispatchEvent(new PopStateEvent('popstate')) }, l); await p.waitForFunction(() => document.title); assert.equal(await p.getByText("This page isn't here", { exact: false }).count(), 0, l) }
})

test('it fits a laptop, and a small screen with large text and no Latin in No English', async t => {
  const l = await person(t, LAPTOP); await begin(l, /^Just starting/, [/Hindi letters/]); await l.goto(U + '/newer?ask=1'); await l.getByText('Your message').waitFor(); await l.shot('newer-laptop')
  const p = await person(t, SMALL); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  for (const to of ['/newer', '/newer?level=1', '/newer?ask=1']) { await p.goto(U + to); await p.locator('main h2').first().waitFor(); await large(p); await fits(p, to); assert.deepEqual(await latin(p), [], to) }
})
