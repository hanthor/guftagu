// The forty planned sessions: one laid out on a page, gone through, left, held again and chosen.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, LAPTOP, SMALL, person, speaks, latin, begin, large, fits, U } from './people.mjs'
import { heading } from './talkers.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }
const kept = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')))
const cards = p => p.locator('main ol .card'), ticks = p => p.locator('main ol').getByRole('img', { name: 'Done' })
/** Every picture on the page is there. */
const drawn = async p => assert.deepEqual(await p.evaluate(async () => { const l = [...document.querySelectorAll('main img')]; l.forEach(i => { i.loading = 'eager' }); await Promise.all(l.map(i => i.decode().catch(() => {}))); return l.filter(i => !i.naturalWidth).map(i => i.src) }), [])
/** Goes through what is done on the page with the guide, always understood, and looks at every picture on the way. */
async function through(p) {
  const done = p.getByRole('heading', { name: 'Well done, both of you.' }), any = p.locator('.bottom button').last()
  for (let n = 0; ; n++) { assert.ok(n < 300); await any.waitFor(); if (await done.count()) break; if (n < 8) await drawn(p); await any.click() }
  await p.getByRole('button', { name: 'Back to the session' }).click()
}
const on = p => p.locator('.bottom .main').click()
const met = (p, more = {}) => p.evaluate(more => { const s = JSON.parse(localStorage.getItem('guftagu-progress')); Object.assign(s, more); localStorage.setItem('guftagu-progress', JSON.stringify(s)) }, more)

test('the first session is laid out, gone through and over', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/practise/together'); await p.getByRole('link', { name: /Forty sessions with a guide/ }).click(); await heading(p, 'Session 1 of 40')
  assert.deepEqual(await p.locator('ol small').allTextContents(), ['Say hello', 'New today', 'New today', 'New today', 'Sounds to tell apart', 'An everyday situation', 'From last time']); await drawn(p); await p.shot('session-first', true)
  await on(p); await p.shot('session-hello'); await through(p); await heading(p, 'Session 1 of 40'); assert.equal(await ticks(p).count(), 1)
  await on(p); await p.shot('session-meet'); await through(p); await on(p); await p.shot('session-do'); await through(p); await on(p); await p.shot('session-which'); await through(p); await heading(p, 'Session 1 of 40'); assert.equal(await ticks(p).count(), 4); await p.shot('session-going', true)
  let s = await kept(p); assert.ok(s.finished['point:people'] && s.finished['do:body'])
  // The sounds have their own page, with a way back. What isn't finished there can be ticked off by hand.
  await on(p); await p.shot('session-sounds'); await p.getByRole('button', { name: 'Open it' }).click(); await p.waitForURL('**/phonemes/retro_dental'); await p.getByRole('link', { name: 'Back to session 1' }).click(); await heading(p, 'Session 1 of 40'); assert.equal(await ticks(p).count(), 4)
  await on(p); await p.getByRole('button', { name: 'Open it' }).click(); await p.waitForURL('**/phonemes/retro_dental'); await p.getByRole('link', { name: 'Back to session 1' }).waitFor()
  s = await kept(p); s.finished['phonemes:retro_dental'] = s.sessions[1].day; await met(p, { finished: s.finished }); await p.goto(U + '/session/1'); await heading(p, 'Session 1 of 40'); assert.equal(await ticks(p).count(), 5)
  await on(p); await p.shot('session-strip'); await through(p); await on(p); await through(p)
  await p.getByRole('heading', { name: 'Well done, both of you.' }).waitFor(); assert.ok((await kept(p)).finished['session:1']); await p.shot('session-over', true); await p.getByRole('link', { name: 'Open session 2' }).click(); await heading(p, 'Session 2 of 40')
  await p.goto(U); await p.getByRole('link', { name: /Next: session 2 of 40/ }).waitFor()
})

test('a session can be left and held again, and any other opened', async t => {
  const p = await person(t, LAPTOP); await begin(p, /^Just starting/, [/Hindi letters/]); await p.goto(U + '/session/3'); await on(p); await through(p); await p.getByRole('button', { name: 'Leave the rest and end it here' }).click()
  await p.getByText("What you left out isn't missed.", { exact: false }).waitFor(); await p.getByRole('link', { name: 'Open session 4' }).waitFor(); await p.getByRole('button', { name: 'Hold this session again' }).click(); await p.getByRole('link', { name: 'Begin' }).waitFor(); assert.equal(await ticks(p).count(), 0)
  await p.getByRole('link', { name: 'All forty sessions' }).click(); await heading(p, 'All forty sessions'); assert.equal(await cards(p).count(), 40); assert.match(await p.locator('main .card.next').innerText(), /^Session 4/); await p.shot('session-all'); await p.goto(U + '/session/41'); await heading(p, "This page isn't here")
})

test('from the thirty-sixth on the pair chooses', async t => {
  const p = await person(t, SCREEN); await begin(p, /^Just starting/, [/Hindi letters/]); await p.goto(U + '/session/35'); await cards(p).first().waitFor(); assert.equal(await p.getByRole('link', { name: 'Choose what goes in' }).count(), 0)
  await p.goto(U + '/session/36'); await p.getByRole('link', { name: 'Choose what goes in' }).click(); await p.getByRole('button', { name: 'People' }).click(); await p.getByRole('button', { name: 'People', pressed: true }).waitFor(); await drawn(p); await p.shot('session-choose')
  await p.getByRole('button', { name: 'Back to the session' }).click(); await heading(p, 'Session 36 of 40'); await p.getByRole('link', { name: /People/ }).waitFor()
})

test('later sessions open with the day, and talk about a picture', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/]); await met(p, { finished: { 'when:days': 9 }, pictures: ['cup', 'plate', 'tea', 'egg', 'bread', 'rice'] })
  await p.goto(U + '/session/18'); await on(p); await p.locator('.calendar').waitFor(); await on(p); await p.getByRole('textbox').waitFor(); await on(p); await heading(p, 'Session 18 of 40'); assert.equal(await ticks(p).count(), 1)
  await p.getByRole('link', { name: /From last time/ }).click(); await p.getByRole('heading', { name: 'For the guide' }).waitFor(); await p.shot('session-back'); await p.goto(U + '/session/18?do=busy:kitchen'); await p.getByRole('img', { name: 'A busy picture' }).waitFor()
})

test('with no English and large text it fits a small screen, and there is no Latin', async t => {
  const p = await person(t, SMALL); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  for (const to of ['/sessions', '/sessions/all', '/session/36', '/session/36?choose=1', '/session/2?do=point:table', '/session/2?do=phonemes:voiceless_asp', '/session/33?do=strip:parcel']) { await p.goto(U + to); await p.locator('main > *').first().waitFor(); await p.locator('.bottom').or(p.locator('ol .card')).first().waitFor(); assert.deepEqual(await latin(p), [], to); await large(p); await fits(p, to) }
})
