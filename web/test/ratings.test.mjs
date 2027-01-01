// Votes on the activities, with a stand-in for the service. See web.test.mjs.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, LAPTOP, SMALL, person, begin, day, large, fits, U } from './people.mjs'

const LEVEL = [/^Comfortable/, [/Hindi letters/]], AT = 'https://guftagu-votes.trogdor30001.workers.dev/', YESNO = 'P1-10:yesno'
/** What the service was sent, and what it says. Nothing really leaves: [person] would fail the test for asking elsewhere, so the page's fetch is stood in for. */
async function service(p, totals = {}) {
  const got = []; await p.exposeFunction('serviceGot', (path, body) => { got.push([path, body]) })
  await p.addInitScript(([AT, totals]) => { const real = window.fetch; window.fetch = async (u, o = {}) => { if (!String(u).startsWith(AT)) return real(u, o); if (window.serviceDown) throw new TypeError('down')
    if (o.method === 'POST') await window.serviceGot(String(u).slice(AT.length), JSON.parse(o.body)); return new Response(JSON.stringify(o.method === 'POST' ? { saved: 1 } : { format: 1, enough: 5, activities: totals })) } }, [AT, totals])
  return got
}
const of = (p, id) => p.locator(`[data-id="${id}"]`), until = async f => { for (let n = 0; n < 80 && !f(); n++) await new Promise(ok => setTimeout(ok, 100)); assert.ok(f()) }

test('someone votes from the list, gives a reason, and takes it back', async t => {
  const p = await person(t, IPHONE), got = await service(p); await begin(p, ...LEVEL); await p.goto(U + '/path?level=1'); await p.getByRole('link', { name: /Vote on the activities/ }).click(); await p.waitForURL('**/rate'); await p.tap1('Level 1')
  const a = of(p, YESNO), press = async name => { await a.getByRole('button', { name }).click() }
  await press('Improve it'); await press('Takes too long'); assert.equal(await a.getByRole('button', { name: 'Improve it' }).getAttribute('aria-pressed'), 'true'); await a.scrollIntoViewIfNeeded(); await p.shot('rate')
  await until(() => got.length); assert.equal(got.length, 1, 'taps close together go as one'); assert.equal(got[0][0], 'activities'); assert.match(got[0][1].phone, /^[0-9a-f]{32}$/); assert.deepEqual(got[0][1].activities, [{ id: YESNO, vote: 'improve', why: ['too_long'], done: 0 }])
  await p.reload(); await p.tap1('Level 1'); assert.equal(await a.getByRole('button', { name: 'Takes too long' }).getAttribute('aria-pressed'), 'true', 'it is remembered')
  await press('Improve it'); assert.equal(await a.getByText("What's wrong with it?").count(), 0); await until(() => got.length === 2); assert.deepEqual(got[1][1].activities, [{ id: YESNO }])
  await press('Keep it'); await p.you(); await p.tap1('Delete what I sent'); await p.getByText('What you sent has been deleted.').waitFor(); assert.ok(got.some(([path]) => path === 'delete')); assert.equal(await p.evaluate(() => localStorage.getItem('guftagu-activity-votes')), null)
})

test('a vote waits while the service cannot be reached', async t => {
  const p = await person(t, IPHONE), got = await service(p); await begin(p, ...LEVEL); await p.goto(U + '/rate?level=1'); await p.evaluate(() => { window.serviceDown = true })
  await of(p, YESNO).getByRole('button', { name: 'Keep it' }).click(); await p.waitForTimeout(3300); assert.equal(got.length, 0)
  await p.goto(U); await until(() => got.length); assert.deepEqual(got[0][1].activities, [{ id: YESNO, vote: 'keep', done: 0 }])
})

test('the first page asks about what was done twice, and the activity itself has the vote beside its feedback', async t => {
  const p = await person(t, IPHONE), got = await service(p); await begin(p, ...LEVEL); await p.goto(U); assert.equal(await p.locator('#ask-rating').count(), 0)
  await p.evaluate(() => { const s = JSON.parse(localStorage.getItem('guftagu-progress')), d = Math.floor(Date.now() / 864e5); s.finished['do:stand'] = d; s.finished['do:kitchen'] = d; localStorage.setItem('guftagu-progress', JSON.stringify(s)) })
  await p.goto(U); const box = p.locator('#ask-rating'); await box.getByText('Hear it and do it').waitFor(); await box.scrollIntoViewIfNeeded(); await p.shot('rate-ask'); await box.getByRole('button', { name: 'Not now' }).click(); assert.equal(await box.count(), 0); await p.reload(); await p.getByRole('heading', { name: 'Use it' }).waitFor(); assert.equal(await box.count(), 0)
  await p.goto(U + '/yesno'); await p.getByRole('button', { name: 'Send feedback' }).click(); const d = p.locator('#feedback'); await d.getByRole('button', { name: 'Drop it' }).click(); assert.equal(await d.getByText("What's wrong with it?").count(), 0, 'the box has reasons of its own'); await p.shot('rate-feedback')
  await until(() => got.length); assert.deepEqual(got[0][1].activities, [{ id: YESNO, vote: 'drop', done: 0 }])
})

test('everyone can see the totals, with what most want changed first', async t => {
  const totals = { 'P1-02:point': { keep: 9, improve: 1, drop: 0, tried: 10, why: { too_easy: 1 }, advice: 'keep' }, [YESNO]: { keep: 1, improve: 2, drop: 5, tried: 7, why: { dull: 4, too_long: 2 }, advice: 'drop' }, 'P5-10:reads': { keep: 0, improve: 1, drop: 0, tried: 1, why: {}, advice: null }, 'P3-08:tales:turns': { keep: 2, improve: 4, drop: 1, tried: 6, why: { confusing: 4 }, advice: 'improve' }, 'P1-99:nothing': { keep: 0, improve: 0, drop: 9, tried: 0, why: {}, advice: 'drop' } }
  const p = await person(t, IPHONE); await service(p, totals); await begin(p, ...LEVEL); await p.goto(U + '/rated'); await of(p, YESNO).getByText('Suggested: drop it').waitFor()
  assert.deepEqual(await p.locator('main [data-id]').evaluateAll(l => l.map(e => e.dataset.id)), [YESNO, 'P3-08:tales:turns', 'P5-10:reads', 'P1-02:point'], 'and nothing that is no activity'); assert.match(await of(p, YESNO).innerText(), /Keep: 1 · Improve: 2 · Drop: 5[\s\S]*Not interesting \(4\) · Takes too long \(2\)/); await p.shot('rated', true)
  const q = await person(t, SMALL); await service(q, totals); await begin(q, ...LEVEL); for (const to of ['/rated', '/rate?level=3']) { assert.equal((await q.goto(U + to)).status(), 200, to + ' has a page of its own'); await q.locator('main [data-id]').first().waitFor(); await large(q); await fits(q, to) }
  const l = await person(t, LAPTOP); await service(l); await begin(l, ...LEVEL); await l.goto(U + '/rated'); await l.getByText('Nobody has voted yet.').waitFor(); await l.goto(U + '/rate?level=2'); await l.locator('main [data-id]').first().waitFor(); await l.shot('rate-laptop')
})
