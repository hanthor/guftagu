import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { IPHONE, LAPTOP, SMALL, person, speaks, latin, begin, large, fits, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }
/** The Hindi names of the days, from Monday. */
const DAYS = readFileSync(new URL('../../core/src/texts/when.txt', import.meta.url), 'utf8').split('# days\n')[1].split('\n').slice(0, 7).map(l => { const c = l.split('|').map(x => x.trim()); return c[5] || c[1] })
/** Thursday 31 December 2026 at a quarter past seven in the evening, wherever the test runs. */
const at = p => p.clock.setFixedTime(new Date(2026, 11, 31, 19, 15))
const last = p => p.evaluate(() => window.said.at(-1)[1]), kept = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')))
const finish = (p, id) => p.evaluate(id => { const s = JSON.parse(localStorage.getItem('guftagu-progress')); s.finished['when:' + id] = 9; localStorage.setItem('guftagu-progress', JSON.stringify(s)) }, id)

test('the days of the week are found on a calendar by ear, two at first', async t => {
  const p = await person(t, SCREEN); await speaks(p); await at(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/practise/ear'); await p.getByRole('link', { name: /Days, the clock and the weather/ }).click(); await p.waitForURL('**/when'); await p.shot('when-list', true)
  await p.getByRole('link', { name: /The days of the week/ }).click(); const open = p.locator('.calendar button'), which = p.getByRole('heading', { name: 'Which one is it?' }), end = p.getByRole('heading', { name: 'You found 7 of 7 by ear' })
  await open.first().waitFor(); const first = await open.count(); assert.ok(first <= 2, `${first} at first`)
  for (let n = 0; n < 90 && !await end.count(); n++) {
    if (n === 6) await p.shot('when-days')
    const said = await last(p), day = DAYS.findIndex(d => said.includes(d)); assert.ok(day >= 0, said); await p.locator(`.calendar [data-id=day_${day}]`).click()
  }
  await end.waitFor(); await p.shot('when-days-end'); await p.locator('.calendar [data-id=day_3]').click(); assert.ok((await last(p)).includes(DAYS[3]))
  assert.ok((await kept(p)).finished['when:days'] > 0); await p.getByRole('link', { name: 'Finish' }).click(); await p.waitForURL('**/when'); await p.getByText('Finished').waitFor()
})

test('clocks, a year, a month and today fit a phone and a laptop', async t => {
  for (const [name, how] of [['phone', SCREEN], ['laptop', LAPTOP]]) {
    const p = await person(t, how); await speaks(p); await at(p); await begin(p, /^Just starting/, [/Hindi letters/])
    for (const id of ['halves', 'months', 'dates', 'near', 'weather']) {
      await p.goto(`${U}/when/${id}`); const right = p.locator('.page .right'); await right.waitFor(); await right.click(); await right.waitFor(); await p.shot(`when-${id}-${name}`) }
    await p.goto(U + '/when/today'); await p.locator('.today').waitFor(); assert.equal(await p.locator('.today').innerText(), '31'); await p.getByRole('img', { name: '19:15' }).waitFor()
    await p.waitForFunction(() => window.said.length >= 2); assert.match((await p.evaluate(() => window.said.map(s => s[1]))).join(' '), /गुरुवार.*शाम के सवा सात/)
    await p.getByRole('button', { name: 'It’s raining' }).or(p.locator('.skies [data-id=rain]')).first().click(); assert.match(await last(p), /बारिश/); assert.equal(await p.locator('.skies [aria-pressed=true]').count(), 1); await p.shot(`when-today-${name}`, true)
  }
})

test('a session opens with today once some of this is known, and small talk follows', async t => {
  const p = await person(t, SCREEN); await speaks(p); await at(p); await begin(p, /^Just starting/, [/Hindi letters/])
  const start = async () => { await p.goto(U + '/together'); await p.getByRole('button', { name: 'Start' }).click() }
  await start(); await p.getByRole('textbox').waitFor()
  await finish(p, 'days'); await start(); await p.getByText(/आज गुरुवार है, इकतीस दिसंबर/).waitFor(); assert.equal(await p.getByRole('textbox').count(), 0)
  await p.locator('.skies [data-id=wx_fog]').click(); await p.getByText(/धुंध छाई हुई है/).waitFor(); await p.shot('when-opening', true)
  await p.getByRole('button', { name: 'Next', exact: true }).click(); await p.getByRole('textbox').waitFor()
})

test('with no English and large text it fits a small screen, and there is no Latin', async t => {
  const p = await person(t, SMALL); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*'); await finish(p, 'days')
  for (const to of ['/when', '/when/months', '/when/dates', '/when/near', '/when/today']) { await p.goto(U + to); await p.locator('main :is(.card, .calendar)').first().waitFor(); assert.deepEqual(await latin(p), [], to); await large(p); await fits(p, to) }
  await p.goto(U + '/together'); await p.locator('main button.main').click(); await p.locator('.calendar').waitFor(); assert.deepEqual(await latin(p), []); await large(p); await fits(p, 'opening')
})
