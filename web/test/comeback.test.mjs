import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, LAPTOP, SMALL, U, begin, fits, large, latin, person, speaks } from './people.mjs'
import { heading, talker } from './talkers.mjs'

const progress = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')))
/** Eight days of practice that ended sixty days ago, and nothing since. */
const away = async p => { await p.evaluate(() => { const s = JSON.parse(localStorage.getItem('guftagu-progress')), now = new Date(), day = Math.floor((now - now.getTimezoneOffset() * 60000) / 864e5)
  s.days = Object.fromEntries([...Array(8)].map((_, i) => [day - 60 - i, { r: 3, p: 3, n: 0, s: 60, d: ['clip:old'] }])); s.finished = { 'clip:old': day - 60 }; localStorage.setItem('guftagu-progress', JSON.stringify(s)) }); await p.goto(U + '/') }
const level = async p => { const s = (await progress(p)).settings; return s.phase || s.level }
const press = async (p, name) => { await p.getByRole('button', { name }).first().click() }

test('somebody back after a long break is asked what they can still follow, and gets going again', async t => {
  const p = await talker(t); await p.goto(U + '/'); await p.getByRole('link', { name: 'Recordings and stories' }).waitFor(); assert.equal(await p.getByText("It's been a while").count(), 0, 'not before a break'); const was = await level(p)
  await away(p); await p.getByText("It's been a while. What can you still follow?").waitFor(); await p.shot('comeback-today'); await p.getByRole('link', { name: "Let's see" }).click(); await heading(p, 'Coming back after a break')
  const check = p.getByRole('button', { name: 'Check by ear' }); assert.ok(await check.isDisabled()); await p.locator('.pick').nth(1).click(); assert.equal(await p.locator('.pick[aria-pressed=true]').count(), 1); await p.shot('comeback-still', true)
  // The check can be left, and nothing has changed by then.
  await check.click(); await press(p, 'Stop the check'); await p.getByText('Welcome back.').waitFor(); assert.equal(await level(p), was)
  await p.locator('.pick').nth(1).click(); await press(p, 'Go on without the check'); await p.getByText('Sounding fluent can hide a small vocabulary').waitFor(); await p.getByText('nothing you did is lost', { exact: false }).waitFor(); await p.getByRole('button', { name: /^Start at Level \d, where I was$/ }).waitFor(); await p.shot('comeback-start', true)
  assert.equal(await level(p), was); await p.tap1('Start at Level 2'); await p.getByText('This is session 1 of 6', { exact: false }).waitFor(); assert.equal(await level(p), 2); assert.ok((await progress(p)).finished['clip:old']); await p.shot('comeback-session', true)
  assert.deepEqual(await p.locator('main ol small').allTextContents(), ['Remember', 'Take in', 'Use it'])
  // What is opened from here and finished is ticked on the way back. What leaves no mark is ticked by hand.
  await p.tap1('Begin'); await p.waitForURL('**/point*'); await p.evaluate(() => { const s = JSON.parse(localStorage.getItem('guftagu-progress')), now = new Date(); s.finished['point:people'] = Math.floor((now - now.getTimezoneOffset() * 60000) / 864e5); localStorage.setItem('guftagu-progress', JSON.stringify(s)) })
  await p.goto(U + '/comeback'); await p.locator('main ol .fit').waitFor(); assert.equal(await p.locator('main ol .fit').count(), 1); await p.shot('comeback-one-done', true)
  for (let i = 0; i < 2; i++) await press(p, /^I've done this/); await p.getByText('Session 1 is done.', { exact: false }).waitFor(); await p.getByText('This is session 2 of 6', { exact: false }).waitFor()
  await p.goto(U + '/'); await p.getByText('Finished: 1 of 6').waitFor(); assert.equal(await p.getByText("It's been a while").count(), 0); await p.shot('comeback-going'); await p.getByRole('link', { name: 'Getting going again' }).click()
  for (let i = 2; i <= 6; i++) { await p.getByText(`This is session ${i} of 6`, { exact: false }).waitFor(); await press(p, /^I've done this/); await p.tap1('Leave the rest and end it here') }
  await p.getByText("You're going again.", { exact: false }).waitFor(); await p.shot('comeback-over', true); await p.goto(U + '/'); await p.getByRole('link', { name: 'Recordings and stories' }).waitFor(); assert.equal(await p.getByText('Getting going again').count(), 0)
})

test('the check finds the level, and every part of every session opens', async t => {
  const p = await talker(t); await p.goto(U + '/comeback'); await p.locator('.pick').nth(0).click(); await press(p, 'Check by ear')
  await p.getByRole('button', { name: 'Stop the check' }).waitFor(); await p.shot('comeback-check', true); let right = 0
  for (let i = 0; i < 5; i++) { const tiles = p.locator('.whiches .which'); await tiles.first().waitFor(); await tiles.first().click(); if (!await p.locator('.which.wrong').count()) right++; await p.locator('.bottom .main').click(); await p.waitForTimeout(50) }
  // One guesses four in five now and then, and is asked more.
  if (right < 4) { await p.getByText("Here's a good starting place for you.").waitFor(); await p.shot('comeback-found', true); await p.tap1('Start at Level 1'); await p.getByText('This is session 1 of 6', { exact: false }).waitFor(); assert.equal(await level(p), 1) }
  for (let n = 1; n <= 6; n++) {
    await p.goto(U + '/comeback'); const again = p.getByRole('button', { name: 'Check again what I can follow' }); await p.locator('.pick').first().or(again).first().waitFor(); if (await again.count()) await again.click()
    await p.locator('.pick').nth(n - 1).click(); await press(p, 'Go on without the check'); await p.getByRole('button', { name: new RegExp(`^Start at Level ${n}$`) }).click(); const all = new Set()
    for (let i = 1; i <= 6; i++) { await p.getByText(`This is session ${i} of 6`, { exact: false }).waitFor(); for (const a of await p.locator('main ol a').evaluateAll(a => a.map(x => x.getAttribute('href')))) all.add(a); await press(p, /^I've done this/); await p.tap1('Leave the rest and end it here') }
    assert.ok(all.size >= 7, `${n}: ${[...all]}`); for (const to of all) { await p.goto(U + to); await p.locator('main h1, .top h1').first().waitFor(); assert.equal(await p.getByText("This page isn't here").count(), 0, to) }
  }
})

test('somebody who would rather go on is left alone, and the page stays under You', async t => {
  const p = await person(t, LAPTOP); await begin(p, /^Comfortable/, [/Hindi letters/]); await away(p); await p.getByText("It's been a while").waitFor(); await p.shot('comeback-today-laptop'); await p.locator('section', { hasText: "It's been a while" }).getByRole('button', { name: 'Not now' }).click()
  await p.getByText("It's been a while").waitFor({ state: 'detached' }); await p.reload(); await p.getByRole('link', { name: 'Recordings and stories' }).waitFor(); assert.equal(await p.getByText("It's been a while").count(), 0)
  await p.goto(U + '/you'); await p.getByRole('link', { name: 'Coming back after a break' }).click(); await p.locator('.pick').nth(5).waitFor(); await p.shot('comeback-still-laptop')
})

test('it fits a small screen with large text, with no Latin in No English', async t => {
  const p = await person(t, SMALL); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  await away(p); const look = async name => { await large(p); await fits(p, name); assert.deepEqual(await latin(p), [], name) }
  await p.locator('a[href="/comeback"]').waitFor(); await look('today'); await p.goto(U + '/comeback'); await p.locator('.pick').nth(5).waitFor(); await look('still')
  await p.locator('.pick').nth(0).click(); await p.locator('.bottom button').first().click(); await p.locator('main .panel h3').last().waitFor(); await look('start'); await p.locator('.bottom button').last().click(); await p.locator('main ol a').nth(2).waitFor(); await look('session')
  for (let i = 0; i < 6; i++) { await p.locator('main button.edge').first().click(); await p.locator('.bottom button.edge').click() } await p.locator('.bottom a[href="/"]').waitFor(); await look('over')
})
