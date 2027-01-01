// A short look back at the end of a session with a guide, and the learner's minute, kept to compare.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, LAPTOP, SMALL, person, speaks, latin, begin, large, fits, U } from './people.mjs'
import { heading } from './talkers.mjs'

const kept = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')))
const change = (p, f, arg) => p.evaluate(([f, arg]) => { const s = JSON.parse(localStorage.getItem('guftagu-progress')); new Function('s', 'arg', f)(s, arg); localStorage.setItem('guftagu-progress', JSON.stringify(s)) }, [f, arg])
/** Everything kept so far happened [days] earlier. */
const later = (p, days) => change(p, 's.looks.forEach(l => { l.day -= arg }); (s.told || []).forEach(t => { t.day -= arg }); for (const k in s.finished) s.finished[k] -= arg', days)
const panel = (p, title) => p.locator('section.panel', { has: p.getByRole('heading', { name: title, exact: true }) })
async function record(p, name = 'Record your minute') { await p.tap1(name); await p.locator('.clock', { hasText: '0:01' }).waitFor(); assert.ok(await p.getByRole('button', { name: 'Finish' }).isDisabled()); await p.tap1('Stop recording') }

test('a session ends with a look back, and what they wanted to do opens the next', async t => {
  const p = await person(t); await speaks(p); await begin(p); await p.goto(U + '/session/1'); await p.locator('.bottom .main').waitFor()
  await p.goto(U + '/session/1?do=phonemes:retro_dental'); await p.tap1("We've done this"); await p.tap1('Leave the rest and end it here'); await p.getByRole('link', { name: 'Open session 2' }).waitFor(); await p.shot('look-session-over')
  await p.getByRole('link', { name: 'Look back together' }).click(); await heading(p, 'A short look back'); await p.getByText(/^Five minutes at most. Left: 4:5/).waitFor()
  assert.deepEqual(await p.locator('[data-ask] h3').allTextContents(), ['What went well today?', "What did you want to say, and couldn't?", 'What shall we do next time?'])
  // Somebody at the first level isn't asked to talk for a minute.
  assert.equal(await panel(p, 'A minute of you').count(), 0)
  await p.locator('[name=well]').fill('The greetings'); await p.locator('[name=next]').fill('The market game'); await p.shot('look-page', true)
  await p.tap1('Finish'); await heading(p, 'Session 1 of 40'); assert.equal(await p.getByRole('link', { name: 'Look back together' }).count(), 0); assert.ok(await p.locator('.bottom .main', { hasText: 'Open session 2' }).count())
  const s = await kept(p); assert.equal(s.looks.length, 1); assert.deepEqual([s.looks[0].well, s.looks[0].next], ['The greetings', 'The market game'])
  await later(p, 2); await p.goto(U + '/session/2'); await p.getByText('The market game').waitFor(); await p.shot('look-next-time'); await p.goto(U + '/together'); await p.getByText('The market game').waitFor()
})

test('what was noted stays without finishing, and the five minutes come to an end', async t => {
  const p = await person(t); await begin(p); await p.clock.install(); await p.goto(U + '/lookback'); await p.locator('[name=next]').fill('Tea'); await p.clock.runFor(301000); await p.getByText("That's five minutes.", { exact: false }).waitFor()
  await p.goto(U + '/practise/together'); await p.getByRole('link', { name: /A short look back/ }).waitFor(); const s = await kept(p); assert.equal(s.looks[0].next, 'Tea'); assert.ok(!s.finished.lookback)
})

test('a minute is recorded every few sessions, and heard beside the first', async t => {
  const p = await person(t, LAPTOP); await speaks(p); await begin(p, /^Comfortable/, [/Hindi letters/]); await p.goto(U + '/lookback'); await heading(p, 'A short look back'); await panel(p, 'A minute of you').waitFor()
  await record(p); await p.locator('.tape').waitFor(); assert.equal((await kept(p)).told.length, 1)
  // Another try on the same day takes its place.
  await record(p, 'Record again'); await p.locator('.tape').waitFor(); assert.equal((await kept(p)).told.length, 1); await p.shot('look-minute', true); await p.tap1('Finish')
  await later(p, 1); await p.goto(U + '/lookback'); await p.locator('[data-ask]').first().waitFor(); assert.equal(await panel(p, 'A minute of you').count(), 0)
  // Three more sessions and today's make four.
  await change(p, 'const d = s.told[0].day; s.told[0].day = d - 90; s.looks = [d - 90, d - 60, d - 40, d - 20].map(day => ({ day, well: "", next: "" }))')
  await p.goto(U + '/lookback'); await panel(p, 'A minute of you').waitFor(); await record(p); await p.getByRole('link', { name: /A minute of you, over the months/ }).click(); await heading(p, 'A minute of you, over the months')
  await p.getByRole('heading', { name: 'The first time' }).waitFor(); await p.getByRole('heading', { name: 'The latest' }).waitFor(); await p.shot('look-minutes', true)
  await p.goto(U + '/told?n=2'); await heading(p, 'Listen back'); await p.getByRole('heading', { name: 'The first time' }).waitFor(); assert.equal(await p.getByRole('link', { name: 'Tell it again' }).count(), 0)
  await p.goto(U + '/told'); await p.getByRole('link', { name: 'A minute of you, over the months' }).waitFor()
})

test('with no English and large text it fits a small screen, and there is no Latin', async t => {
  const p = await person(t, SMALL); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  for (const to of ['/lookback', '/minutes']) { await p.goto(U + to); await p.locator('main > *').nth(1).waitFor(); assert.deepEqual(await latin(p), [], to); await large(p); await fits(p, to) }
})
