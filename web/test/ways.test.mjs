// The same thing said to a child, a friend, an elder and an official, and recordings by where they were made.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, LAPTOP, SMALL, person, speaks, latin, begin, large, fits, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }
const PEOPLE = ['A child', 'A close friend', 'An elder', 'An official']
const start = async (t, screen) => { const p = await person(t, screen); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/]); return p }

test('one thing is heard four times, compared, and said', async t => {
  const p = await start(t, SCREEN)
  await p.goto(U + '/practise/speaking'); await p.getByRole('link', { name: 'One thing, four ways' }).click(); await p.getByRole('heading', { name: 'Recordings by setting' }).waitFor(); await p.shot('ways-list', true)
  await p.getByRole('link', { name: 'You need their pen.', exact: true }).click(); await p.getByRole('heading', { name: 'Who are they talking to?' }).waitFor()
  for (let n = 1; n <= 4; n++) {
    await p.getByText(`${n} of 4`, { exact: true }).waitFor(); await p.waitForFunction(n => window.said.length >= n, n)
    assert.equal(await p.getByRole('button', { name: 'Next' }).count(), 0); if (n === 1) { assert.equal(await p.getByText(/पेन दे ना/).count(), 0, 'heard before it is read'); await p.shot('ways-hear') }
    await p.getByRole('button', { name: 'A child' }).click(); assert.equal(await p.locator('.choice.right').count(), 1); if (n === 2) await p.shot('ways-answer', true)
    await p.tap1('Next')
  }
  await p.getByRole('heading', { name: 'What changed?' }).waitFor(); for (const who of PEOPLE) await p.getByText(who, { exact: true }).waitFor()
  assert.equal(new Set(await p.locator('.four .t [lang=hi]').allTextContents()).size, 4); await p.shot('ways-compare', true)
  await p.tap1('Now you say it'); await p.getByRole('button', { name: 'An official' }).click(); assert.equal(await p.getByText(/मिल सकता है/).count(), 0); await p.getByRole('button', { name: 'Show me one way to say it' }).click(); await p.getByText(/मिल सकता है/).waitFor(); await p.shot('ways-say')
  await p.tap1('Done'); await p.getByRole('heading', { name: 'Recordings by setting' }).waitFor(); assert.ok((await p.evaluate(() => localStorage.getItem('guftagu-progress'))).includes('"fourways:pen"'))
  await p.goto(U + '/ways?n=nothing'); await p.locator('main').waitFor(); assert.equal(await p.getByRole('heading', { name: 'Who are they talking to?' }).count(), 0)
})

test('recordings are marked by setting, and the settings are one tap apart', async t => {
  const p = await start(t, SCREEN); await p.goto(U + '/ways'); await p.getByRole('link', { name: /^At a shop, or asking for a service/ }).click()
  await p.getByRole('heading', { name: 'What to listen for' }).waitFor(); await p.shot('ways-setting', true); const shop = await p.locator('.list a').first().getAttribute('href')
  await p.getByRole('link', { name: "At the doctor's" }).click(); await p.getByRole('heading', { name: "At the doctor's" }).waitFor(); assert.notEqual(await p.locator('.list a').first().getAttribute('href'), shop)
  await p.goto(U + shop); await p.tap1('Skip ahead'); await p.getByRole('link', { name: 'Setting: At a shop, or asking for a service' }).click(); await p.getByRole('heading', { name: 'What to listen for' }).waitFor()
})

test('it fits a laptop, and a small screen with large text and no Latin in No English', async t => {
  const l = await start(t, LAPTOP); await l.goto(U + '/ways?n=sit'); for (let n = 0; n < 4; n++) { await l.getByRole('button', { name: 'An elder' }).click(); await l.tap1('Next') }
  await l.getByRole('heading', { name: 'What changed?' }).waitFor(); const [a, b] = await Promise.all([0, 1].map(i => l.locator('.four > *').nth(i).boundingBox())); assert.ok(b.x > a.x + 100, 'side by side'); await l.shot('ways-laptop', true)
  const p = await person(t, SMALL); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  const look = async where => { await large(p); await fits(p, where); assert.deepEqual(await latin(p), [], where) }
  for (const path of ['/ways', '/ways?s=shop', '/ways?s=clinic']) { await p.goto(U + path); await p.locator('main .list a').first().waitFor(); await look(path) }
  await p.goto(U + '/ways?n=late'); await p.locator('.choice').first().waitFor(); await look('hear')
  for (let n = 0; n < 4; n++) { await p.locator('.choice').first().click(); await look(`answer ${n}`); await p.locator('.bottom button').click() }
  await p.locator('.four').waitFor(); await look('compare'); await p.locator('.bottom button').click(); await look('say')
})

test('the texts are fetched only when the page is opened, and again if that failed', async t => {
  const p = await person(t, { ...SCREEN, serviceWorkers: 'block' }); await begin(p, /^Just starting/, [/Hindi letters/]); let asked = 0
  await p.goto(U + '/practise/speaking'); await p.getByRole('link', { name: 'One thing, four ways' }).waitFor()
  await p.route('**/a/ways-*.txt', r => ++asked === 1 ? r.abort() : r.continue())
  await p.reload(); await p.getByRole('link', { name: 'One thing, four ways' }).waitFor(); assert.equal(asked, 0)
  await p.getByRole('link', { name: 'One thing, four ways' }).click(); await p.tap1('Try again'); await p.getByRole('heading', { name: 'Recordings by setting' }).waitFor(); assert.equal(asked, 2)
})
