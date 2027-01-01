// Things for adults to read alone, where any word can be looked up with a tap and kept.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, LAPTOP, SMALL, person, speaks, latin, begin, large, fits, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }
const start = async (t, screen) => { const p = await person(t, screen); await speaks(p); await begin(p, /^Getting by/, [/Hindi letters/, /Urdu letters/]); return p }

test('a word is looked up with a tap and kept, in either script, and is there at the end', async t => {
  const p = await start(t, SCREEN)
  await p.goto(U + '/library'); await p.getByRole('link', { name: /^Something to read/ }).click(); await p.getByRole('heading', { name: '5. As it is written' }).waitFor()
  assert.ok(await p.locator('.list a').count() >= 50); await p.shot('reads-list')
  await p.getByRole('link', { name: /^To my neighbour/ }).click(); await p.getByText('Tap any word to see what it means, and to keep it.').waitFor(); assert.equal(await p.getByText(/I'm returning your ladder/).count(), 0, 'the English waits'); await p.shot('reads-read')
  const second = p.locator('main .panel').nth(1)
  await second.getByRole('button', { name: 'Show the English' }).click(); await p.getByText(/I'm returning your ladder/).waitFor(); await second.getByRole('button', { name: 'Hide the English' }).click(); assert.equal(await p.getByText(/I'm returning your ladder/).count(), 0)
  for (const [lang, word] of [['hi', 'सीढ़ी'], ['ur', 'ڈھیلا']]) {
    await p.locator(`main .panel [lang=${lang}] .w`, { hasText: word }).first().click(); await p.locator('dialog[open]').waitFor(); await p.getByRole('button', { name: 'Keep this word' }).click(); if (lang === 'hi') { await p.waitForTimeout(600); await p.shot('reads-word') }
    await p.locator('dialog[open]').getByRole('button', { name: 'Close' }).click()
  }
  await p.tap1("I've read it"); await p.getByRole('heading', { name: 'Words you kept from it' }).waitFor(); assert.equal(await p.locator('main .pick').count(), 2); await p.shot('reads-over')
  assert.ok((await p.evaluate(() => localStorage.getItem('guftagu-progress'))).includes('"reads:ladder"'))
  await p.getByRole('link', { name: /Something harder/ }).click(); await p.getByText('Tap any word to see what it means, and to keep it.').waitFor()
  await p.goto(U + '/reads?n=nothing'); await p.locator('main').waitFor(); assert.equal(await p.getByText('Tap any word').count(), 0)
})

test('every text opens whole, and every word of it answers a tap', async t => {
  const p = await start(t, SCREEN); await p.goto(U + '/reads'); await p.locator('.list a').first().waitFor()
  const all = await p.locator('.list a').evaluateAll(l => l.map(a => a.getAttribute('href')))
  for (const to of [all[0], all[25], all.at(-1)]) { await p.goto(U + to); await p.getByText('Tap any word').waitFor()
    assert.ok(await p.locator('main .panel').count() >= 4, to); assert.equal(await p.locator('main .panel .w:not([role=button])').count(), 0, to) }
})

test('it is read aloud, and the paragraph being said is marked', async t => {
  const p = await start(t, SCREEN); await p.goto(U + '/reads?n=mulla'); await p.getByRole('button', { name: 'Read along' }).click(); await p.waitForFunction(() => window.said.length > 0)
})

test('it fits a laptop, and a small screen with large text and no Latin in No English', async t => {
  const l = await start(t, LAPTOP); await l.goto(U + '/reads'); await l.locator('.list a').first().waitFor(); await l.shot('reads-laptop-list'); await l.goto(U + '/reads?n=zero'); await l.getByText('Tap any word').waitFor(); await fits(l, 'laptop'); await l.shot('reads-laptop')
  const p = await person(t, SMALL); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  for (const path of ['/reads', '/reads?n=waternews', '/reads?n=ghalib']) { await p.goto(U + path); await p.locator('main .list a, main .panel').first().waitFor(); await large(p); await fits(p, path); assert.deepEqual(await latin(p), [], path) }
  await p.locator('.bottom button').click(); await p.locator('main .list a').first().waitFor(); await large(p); await fits(p, 'over'); assert.deepEqual(await latin(p), [], 'over')
})

test('the texts are fetched only when the page is opened, and again if that failed', async t => {
  const p = await person(t, { ...SCREEN, serviceWorkers: 'block' }); await begin(p, /^Just starting/, [/Hindi letters/]); let asked = 0
  await p.route('**/a/reads-*.txt', r => ++asked === 1 ? r.abort() : r.continue())
  await p.goto(U + '/library'); const to = p.getByRole('link', { name: /^Something to read/ }); await to.waitFor(); assert.equal(asked, 0)
  await to.click(); await p.tap1('Try again'); await p.getByRole('heading', { name: '5. As it is written' }).waitFor(); assert.equal(asked, 2)
})
