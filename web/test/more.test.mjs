// Phrases, a word looked up, proverbs, things made by hand, lines picked from the recordings, and shows to hear somewhere else.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { LAPTOP, SMALL, person, speaks, latin, large, fits, U } from './people.mjs'
import { talker, heading, talks } from './talkers.mjs'

const main = p => p.locator('.bottom .main'), card = (p, text) => p.locator('a.card', { hasText: text }).first()
/** The tests have one of the published packs, so lines from the others are said here by people who are in the app itself. */
const HERE = ['pahaad', 'cinema', 'mol', 'order', 'machhli', 'salan', 'dar', 'khana', 'chulha', 'sehat', 'shumal', 'dastkari']
async function everyone(p) { let n = 0; await p.context().route('**/a/real-*', async r => { const got = await r.fetch(); await r.fulfill({ response: got, body: (await got.text()).replace(/^= \w+/gm, () => `= ${HERE[n++ % HERE.length]}`) }) }) }
/** Records an answer in the page, and hears that it is there. */
async function answers(p) { await p.getByRole('button', { name: 'Record my answer' }).click(); await p.getByText("Recording. Tap Stop when you've finished.").waitFor(); await p.waitForTimeout(400); await p.locator('.play button', { hasText: 'Stop' }).last().click(); await p.locator('audio').waitFor() }

test('a set of phrases, and a word looked up in three ways', async t => {
  const p = await talker(t); await p.goto(U + '/library'); await card(p, 'Phrases').click(); await heading(p, 'Phrases'); await p.shot('phrases'); await p.locator('.list a').first().click(); await p.locator('.list .panel').nth(3).waitFor(); await p.shot('phrase-set')
  await p.goto(U + '/library'); await p.getByRole('link', { name: 'Look up a word' }).click(); const box = p.getByRole('searchbox'), first = p.locator('.list .pick').first()
  for (const q of ['paani', 'पानी', 'پانی', 'water']) { await box.fill(q); await p.waitForFunction(q => new URLSearchParams(location.search).get('q') === q, q); await p.locator('.list .pick', { hasText: 'पानी' }).first().waitFor() }
  await box.fill('paani'); await p.waitForFunction(() => location.search === '?q=paani'); await first.waitFor(); await p.shot('look'); await p.locator('.list .pick', { hasText: 'पानी' }).first().click(); await p.locator('dialog#word[open]').waitFor(); await p.shot('look-word')
  await p.locator('dialog#word').getByRole('button', { name: 'Close' }).click(); await box.fill('zzzzqqqq'); await p.getByText(/Nothing (found|is spelled)/).waitFor()
})

test('a proverb, and a story of one\'s own to go with it', async t => {
  const p = await talker(t); await p.goto(U + '/practise/speaking'); await card(p, 'A proverb for the moment').click(); const said = await p.locator('.look').textContent(); await p.tap1('What do people say?'); await p.locator('.panel.soft').waitFor(); await answers(p); await p.shot('saying', true)
  await p.tap1('Another moment'); assert.notEqual(await p.locator('.look').textContent(), said); assert.equal(await p.locator('.panel.soft').count(), 0)
})

test('tea is made by ear, said, and then taught', async t => {
  const p = await talker(t); await p.goto(U + '/routines'); await p.waitForFunction(() => { const i = document.querySelector('.list img'); return i?.naturalWidth > 0 }); await p.shot('routines'); await p.locator('.list a').first().click(); await p.getByText("You'll need").waitFor(); const home = p.url()
  for (const n of [0, 1, 2]) {
    await p.locator('.list a').nth(n).click(); await p.getByText(/^1 of /).waitFor(); if (n === 2) await p.shot('teach')
    for (let i = 0; i < 20 && await p.locator('.bottom button').count(); i++) { if (n === 1 && i === 0) await answers(p); await main(p).click() }
    await p.shot('round-over-' + n); await p.getByRole('link', { name: 'Done' }).click(); await p.waitForURL(home); await p.locator('.list a').nth(n).getByText('Finished').waitFor()
  }
  await p.goto(U + '/routines'); await p.locator('.list a').first().getByText('Finished').waitFor()
})

for (const [path, name] of [['/calls', 'Keep the talk going'], ['/acts', 'Sorry, please, would you mind']]) test(`${name}: real lines, then one's own`, async t => {
  const p = await talker(t); await everyone(p); await p.goto(U + '/practise/speaking'); await card(p, name).click(); await heading(p, name); const set = await p.locator('.list a b').first().textContent(); await p.locator('.list a').first().click()
  await p.locator('.page .play').first().waitFor(); assert.equal(await p.locator('.panel.soft').count(), 0, 'heard before it is read'); await p.locator('.page .play button', { hasText: 'Play' }).click(); await p.locator('.panel.soft').waitFor({ timeout: 20000 }); await p.shot(path.slice(1) + '-line', true); await p.tap1('Next')
  for (let i = 0; i < 12 && await p.getByRole('button', { name: 'Skip ahead' }).count(); i++) { await p.tap1('Skip ahead'); await p.tap1('Next') }
  await p.getByText('What they said').waitFor(); await answers(p); await p.shot(path.slice(1) + '-turn', true); await p.tap1('Done'); await p.locator('.list a', { hasText: set }).getByText('Finished').waitFor()
})

test('one form in several people\'s lines, and then a telling that needs it', async t => {
  const p = await talker(t, LAPTOP); await everyone(p); await p.goto(U + '/forms'); await heading(p, 'Ten real lines'); await p.shot('forms-laptop'); await p.locator('.list a').first().click(); await p.tap1('Play them all'); await p.getByText(/^Line 2 of/).waitFor({ timeout: 20000 }); await p.tap1('Stop'); await p.shot('form-hearing-laptop')
  for (let i = 0; i < 12 && !await p.getByRole('button', { name: 'Show me what they share' }).count(); i++) await p.tap1('Skip ahead')
  await p.tap1('Show me what they share'); assert.ok(await p.locator('mark').count() > 1); await p.shot('form-shared-laptop', true); await p.tap1('Tell it yourself'); await heading(p, /./); await talks(p); await heading(p, 'Listen back'); await p.goBack(); await p.goto(U + '/forms'); await p.locator('.list a').getByText('Finished').first().waitFor()
})

test('a show opens in another tab, and is talked about here', async t => {
  const p = await talker(t); await p.goto(U + '/shows'); await p.shot('shows'); await p.locator('.list a[href^="/shows?"]').first().click(); const out = p.getByRole('link', { name: 'Open it' }); assert.match(await out.getAttribute('href'), /^https:/); assert.equal(await out.getAttribute('rel'), 'noopener noreferrer'); await p.shot('show')
  await p.tap1("I've listened. Ask me about it"); await answers(p); await p.shot('show-question'); for (let i = 0; i < 8 && await p.getByRole('button', { name: 'Next', exact: true }).count(); i++) await p.tap1('Next')
  await p.getByText('Tell the whole thing again in one minute').waitFor(); await p.tap1('Finish'); await p.locator('.list a').getByText('Finished').waitFor()
})

test('No English shows no Latin letters, and all of it fits a small phone with large text', async t => {
  const p = await person(t, SMALL); await everyone(p); await speaks(p); await p.goto(U); await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  for (const [path, open] of [['/phrases', 1], ['/look?q=पानी', 0], ['/sayings', 0], ['/routines', 1], ['/calls', 1], ['/acts', 1], ['/forms', 1], ['/shows', 1]]) for (const inside of open ? [0, 1] : [0]) {
    await p.goto(U + path); await p.locator('h1').waitFor(); if (path[1] === 'l') await p.locator('.list .pick').first().waitFor(); if (inside) { const was = p.url(); await p.locator('.page .list a').first().click(); await p.waitForURL(u => String(u) !== was); await p.locator('h1').waitFor() }
    if (path !== '/shows') assert.deepEqual(await latin(p), [], p.url()); await large(p); await fits(p, path)
  }
})
