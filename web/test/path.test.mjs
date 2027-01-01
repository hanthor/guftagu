// The way through each level: what to do in order, what is done, and the check at its end.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { SMALL, person, begin, speaks, latin, large, fits, U } from './people.mjs'
import { talker, heading } from './talkers.mjs'

/** Someone at [phase] who has finished [keys], some of them on more than one day. */
const had = (p, keys, phase, days = 1) => p.evaluate(([keys, phase, days]) => {
  const s = JSON.parse(localStorage.getItem('guftagu-progress')), day = Math.floor((Date.now() - new Date().getTimezoneOffset() * 6e4) / 864e5); s.settings.phase = phase; s.finished = { ...s.finished, ...Object.fromEntries(keys.map(k => [k, day])) }
  for (let i = 0; i < days; i++) s.days = { ...s.days, [day - i]: { r: 0, p: 0, n: 0, s: 0, d: keys } }
  localStorage.setItem('guftagu-progress', JSON.stringify(s))
}, [keys, phase, days])
const steps = p => p.locator('.path .card'), names = p => steps(p).locator('b').allTextContents()

test('a level lists its activities in order, with ticks and what comes next', async t => {
  const p = await talker(t); await had(p, [...Array(12).keys()].map(i => `point:${i}`).concat('do:a', 'do:b'), 1); await p.goto(U); await p.getByRole('link', { name: /Where you are/ }).click(); await heading(p, 'Level 1: Here and now')
  const all = await names(p); assert.equal(all[0], 'First words, one at a time'); assert.ok(all.indexOf('Put it there') < all.indexOf('Everyday situations')); assert.equal(await steps(p).first().getByRole('img', { name: 'Done' }).count(), 1); assert.equal(await p.getByText('Finished: 2 of 4').count(), 1)
  assert.equal(await p.locator('.path .next b').textContent(), 'Put it there'); assert.equal(await p.getByRole('link', { name: 'Take the short check' }).count(), 0); await p.shot('path-1')
  await p.getByRole('link', { name: 'Level 3', exact: true }).click(); await heading(p, /^Level 3/); await steps(p).first().waitFor(); assert.ok((await names(p)).includes('Familiar stories')); assert.equal(await p.locator('.path .next').count(), 0)
  await p.goBack(); await heading(p, 'Level 1: Here and now')
})

test('every activity leads to its page', async t => {
  const p = await talker(t), to = new Map()
  for (let n = 1; n <= 6; n++) { await p.goto(`${U}/path?level=${n}`); await steps(p).first().waitFor(); for (const a of await steps(p).all()) to.set(await a.getAttribute('href'), await a.locator('b').textContent()) }
  assert.ok(to.size > 30); await p.goto(U + '/no-such-page'); const lost = await p.locator('h1').textContent()
  for (const [href, name] of to) { await p.goto(U + href); await p.waitForFunction(() => !['', 'Guftagu'].includes(document.querySelector('h1')?.textContent ?? ''), null, { timeout: 8000 }).catch(() => {}); const h1 = await p.locator('h1').first().textContent(); assert.ok(h1 !== lost && h1 !== 'Guftagu', `${name} (${href}) opened ${h1}`) }
})

test('whoever has no helper finds what stands in for one, and the way back', async t => {
  const p = await talker(t); await p.goto(U + '/path'); await steps(p).first().waitFor(); assert.equal(await p.getByRole('link', { name: /^Learning on your own/ }).count(), 0)
  await p.goto(U + '/alone'); await p.tap1('I have nobody to practise with'); await p.getByRole('link', { name: 'See the activities' }).click(); await p.getByRole('link', { name: /^Learning on your own/ }).click(); await heading(p, 'Learning on your own')
})

test('the end of a level offers the check, and staying is as good', async t => {
  const p = await talker(t); await had(p, ['show:karachi'], 6); await p.goto(U + '/path'); await heading(p, /^Level 6/)
  const sets = ['pronoun_actions', 'who_speaks', 'done_to', 'me_or_you', 'to_from_spatial', 'hello_namaste', 'hello_salaam', 'thanks_sorry', 'which_you', 'polite_offers', 'question_words', 'negation_pairs', 'want_things', 'want_to_do', 'can_cannot', 'must_neednt', 'because_why']
  const many = (kind, n) => [...Array(n).keys()].map(i => `${kind}:${i}`)
  await had(p, [...many('point', 12), ...many('do', 4), ...many('put', 3), ...many('way', 3), ...many('watch', 12), 'book:read', 'book:count', 'book:fire', 'book:tall', ...many('when', 5), ...many('phonemes', 5), ...many('strip', 10), ...sets.map(s => 'si:' + s), 'yesno', ...['buy:ear', 'sell:ear', 'buy:say', 'sell:say'].map(v => 'market:' + v), 'refresh', 'questions', 'youask', 'say'], 1, 3)
  await p.goto(U + '/path'); await p.getByText("You've done what's here to do alone.").waitFor(); assert.equal(await p.locator('.path .next').count(), 0); await p.shot('path-done')
  await p.goto(U); await p.getByText("You're ready for Level 2", { exact: false }).waitFor(); await p.goto(U + '/path')
  await p.getByRole('button', { name: 'Stay here a bit longer' }).click(); await p.getByRole('link', { name: 'Take the short check' }).waitFor({ state: 'detached' }); assert.ok(await steps(p).count() > 10)
  assert.equal(await p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')).settings.phase), 1)
})

test('No English shows no Latin letters, and all of it fits a small phone with large text', async t => {
  const p = await person(t, SMALL); await speaks(p); await p.goto(U); await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  for (let n = 1; n <= 6; n++) { await p.goto(`${U}/path?level=${n}`); await steps(p).first().waitFor(); assert.deepEqual(await latin(p), [], `level ${n}`); await large(p); await fits(p, `level ${n}`) }
})

test('every activity has a page of its own, so a shared link answers and has a preview', async t => {
  const p = await person(t, SMALL); await begin(p, /^Comfortable/, [/Hindi letters/]); const seen = new Set()
  for (let n = 1; n <= 6; n++) { await p.goto(U + '/path?level=' + n); await p.locator('main a[href]').first().waitFor(); for (const a of await p.locator('main a[href^="/"]').evaluateAll(l => l.map(e => e.getAttribute('href').split('?')[0]))) seen.add(a) }
  const lost = []; for (const a of seen) if ((await p.request.get(U + a)).status() !== 200) lost.push(a)
  assert.ok(seen.size > 40, [...seen].join(' ')); assert.deepEqual(lost, [])
})
