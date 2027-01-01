import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, SMALL, LAPTOP, person, speaks, latin, begin, large, fits, U } from './people.mjs'

/** As if [ids] of pointing packs were finished [ago] days before today. */
const found = (p, ago = 1, ids = ['point:home']) => p.evaluate(([ago, ids]) => { const s = JSON.parse(localStorage.getItem('guftagu-progress')), d = new Date(), today = Math.floor(Date.UTC(d.getFullYear(), d.getMonth(), d.getDate()) / 864e5); for (const id of ids) s.finished[id] = today - ago; localStorage.setItem('guftagu-progress', JSON.stringify(s)) }, [ago, ids])
const packs = async p => { await p.goto(U + '/point'); await p.locator('a.card[href^="/point/"]').first().waitFor(); return p.locator('a.card[href^="/point/"]').evaluateAll(l => l.map(a => 'point:' + a.getAttribute('href').split('/').pop())) }
/** From a click on Record to the recording being played and answered by the speaker. */
const take = async (p, name) => { const said = await p.evaluate(() => window.said.length); await p.tap1(name); await p.getByText(/Tap Stop when/).waitFor(); await p.waitForTimeout(400); await p.tap1('Stop'); await p.getByRole('heading', { name: 'You, and then a speaker' }).waitFor(); await p.waitForFunction(n => window.said.length > n, said) }

test('alone, each try is heard beside a speaker, and the third is the last', async t => {
  const p = await person(t, IPHONE); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  const all = await packs(p)
  await p.goto(U + '/practise/speaking'); await p.getByRole('link', { name: /Say what you know by ear/ }).click(); await p.getByText(/from the next day on/).waitFor()
  await found(p, 0, all.slice(0, 1)); await p.goto(U + '/say'); await p.getByText(/from the next day on/).waitFor()
  await found(p, 1, all.slice(0, 1)); await p.goto(U + '/say'); await p.getByText('Try 1 of 3').waitFor(); await p.shot('say')
  assert.deepEqual(await p.evaluate(() => window.said), [], 'the word is not given away')
  await take(p, 'Record'); await p.getByText('Try 2 of 3').waitFor(); await p.shot('say-heard')
  await take(p, 'Say it again'); await take(p, 'Say it again')
  await p.getByText(/third try/).waitFor(); assert.equal(await p.getByRole('button', { name: 'Say it again' }).count(), 0, 'no fourth try')
  assert.equal(new Set((await p.evaluate(() => window.said)).map(s => s[1])).size, 1)
  await p.tap1('Next'); await p.getByText('Try 1 of 3').waitFor()
  while (await p.getByRole('button', { name: 'Skip this one' }).count()) await p.tap1('Skip this one')
  await p.getByRole('heading', { name: /enough speaking/ }).waitFor()
  assert.ok(await p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')).finished.say))
})

test('a helper says how each try sounded, and has the last word', async t => {
  const p = await person(t, IPHONE); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  const together = async () => { await p.goto(U + '/together'); await p.getByRole('button', { name: 'Start' }).click(); await p.tap1('Next'); for (let n = 0; n < 9; n++) await p.tap1('Knew it') }
  await together(); assert.equal(await p.locator('.rungs').count(), 0, 'nothing met only today is asked for')
  await found(p, 1, await packs(p)); await together(); await p.locator('.rungs').waitFor(); await p.shot('say-helper')
  const rung = name => p.locator('.rungs').getByRole('button', { name }).click()
  await rung(/I understood/); await p.getByText(/They understood you/).waitFor(); await p.shot('say-helper-clearer')
  await rung(/It was clear/); await p.getByText(/That was clear/).waitFor(); await rung(/Not yet/)
  await p.getByText(/enough for today/).waitFor(); assert.equal(await p.locator('.rungs').count(), 0, 'no fourth try')
  await p.tap1('Next'); await p.locator('.rungs').waitFor(); await rung(/Just as we say it/); await p.getByText(/enough for today/).waitFor(); await p.tap1('Next')
  for (let n = 0; n < 3; n++) await rung(/Not yet/)
  await p.tap1('Next'); await p.tap1('Next'); await p.tap1('Next')
  await p.getByRole('heading', { name: 'Session done' }).waitFor(); await p.getByText('Not yet: 1').waitFor()
})

test('it stands beside the picture on a laptop, and fits a small screen with large text in No English', async t => {
  const wide = await person(t, LAPTOP); await speaks(wide); await begin(wide, /^Just starting/, [/Hindi letters/]); await found(wide, 1, await packs(wide)); await wide.goto(U + '/say'); await take(wide, 'Record')
  const pic = await wide.locator('main img.leaf').boundingBox(), text = await wide.getByRole('heading', { name: 'You, and then a speaker' }).boundingBox(); assert.ok(text.x >= pic.x + pic.width); await wide.shot('say-laptop')
  const p = await person(t, SMALL); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  await found(p, 1, await packs(p)); await p.goto(U + '/say'); await p.locator('main img.leaf').waitFor(); await large(p); await fits(p, 'say alone'); assert.deepEqual(await latin(p), [])
  await p.goto(U + '/together'); await p.locator('main button.main').click(); await p.locator('.calendar').waitFor(); for (let n = 0; n < 2; n++) await p.locator('.bottom button.main').click()
  await p.locator('main a[href*="on=round"]').click(); for (let n = 0; n < 9; n++) await p.locator('.bottom button.main').click()
  await p.locator('.rungs').waitFor(); await large(p); await fits(p, 'the rungs'); assert.deepEqual(await latin(p), []); await p.shot('say-small')
})
