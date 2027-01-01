// A journal written to somebody the learner knows, with room for their answer.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, LAPTOP, SMALL, person, speaks, latin, begin, large, fits, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }
const saved = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-journal') || 'null'))
const TEXT = "What you'd like to tell them", heading = (p, name) => p.getByRole('heading', { name, exact: true }).first().waitFor()

test('a page is written to somebody, shown to them and answered', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/practise/speaking'); await p.getByRole('link', { name: 'Write to someone' }).click(); await p.getByText('Nobody sees a page unless', { exact: false }).waitFor(); await p.shot('writing-empty', true); await p.getByRole('link', { name: 'Write a page' }).click()
  const done = p.getByRole('button', { name: 'Keep this page' }), text = p.getByLabel(TEXT); await p.getByText('Tell them one small thing', { exact: false }).waitFor(); assert.ok(await done.isDisabled()); await p.shot('writing-new', true)
  await p.getByLabel('Who is it for?').fill('Nida <b>'); await p.tap1('Begin with this'); assert.equal(await text.inputValue(), 'आज एक छोटी-सी बात हुई। '); assert.equal(await p.getByText('Tell them one small thing', { exact: false }).count(), 0)
  await text.pressSequentially('मैंने gaya'); await p.getByRole('button', { name: 'गया', exact: true }).click(); assert.equal(await text.inputValue(), 'आज एक छोटी-सी बात हुई। मैंने गया '); await p.tap1('Add this question'); assert.ok((await text.inputValue()).endsWith('आपका दिन कैसा रहा? ')); await p.shot('writing-written', true)
  // Leaving loses nothing.
  await p.goto(U + '/writing'); await p.getByRole('link', { name: 'Carry on writing' }).click(); await done.click(); await heading(p, 'To Nida <b>'); assert.equal((await saved(p)).pages[0].shown, undefined); await p.shot('writing-page', true)
  await p.getByRole('link', { name: 'Change it' }).click(); await text.fill('मैं बाज़ार गया।\nआप कैसी हैं?'); await done.click(); await p.getByText('आप कैसी हैं?').waitFor()
  await p.tap1('Show it to them'); await p.getByText('मैंने आपके लिए कुछ लिखा है।', { exact: false }).waitFor(); await p.getByText('मैं बाज़ार गया।').waitFor(); await p.shot('writing-reader', true)
  await p.tap1('اردو'); await p.getByText('میں بازار گیا۔').waitFor(); await p.getByText('a word may be spelled wrong', { exact: false }).waitFor(); await p.getByLabel('آپ کا جواب').waitFor(); await p.shot('writing-reader-urdu', true); await p.tap1('हिन्दी'); await p.getByText('मैं बाज़ार गया।').waitFor()
  await p.getByLabel('आपका जवाब').fill('अच्छा! क्या ख़रीदा?'); await p.getByLabel('आप इसे कैसे लिखते?').fill('मैं बाज़ार गया था।'); await p.getByRole('link', { name: 'Done' }).click(); await heading(p, "How they'd write it"); assert.equal(await p.getByRole('link', { name: 'Change it' }).count(), 0); await p.shot('writing-answered', true)
  await p.getByRole('button', { name: 'Look at it word by word' }).first().click(); await p.getByText('Tap any word to see', { exact: false }).waitFor(); await p.locator('main .w', { hasText: 'बाज़ार' }).first().click(); await p.getByText('market', { exact: false }).first().waitFor()
  const j = await saved(p); assert.equal(j.pages[0].to, 'Nida <b>'); assert.equal(j.pages[0].answer, 'अच्छा! क्या ख़रीदा?'); assert.ok(j.pages[0].shown > 0)
  assert.ok(!/Nida|बाज़ार/.test(await p.evaluate(() => localStorage.getItem('guftagu-progress'))), 'not in what a backup takes')
  await p.goto(U + '/writing'); await p.getByText("They've answered").waitFor(); await p.shot('writing-list', true); await p.getByRole('link', { name: /To Nida/ }).click(); await p.tap1('Write back to them'); assert.equal(await p.getByLabel('Who is it for?').inputValue(), 'Nida <b>'); await p.getByText('Write about something you ate', { exact: false }).waitFor()
  await p.goto(U + '/writing?n=1'); await p.tap1('Remove this page'); await p.tap1('Remove'); await p.getByText('Write a little to somebody', { exact: false }).waitFor(); assert.deepEqual((await saved(p)).pages, [])
})

test('it fits a laptop, and a small screen with large text and no Latin in No English', async t => {
  const l = await person(t, LAPTOP); await begin(l, /^Just starting/, [/Hindi letters/]); await l.goto(U + '/writing?new'); await l.getByLabel('Who is it for?').fill('Salim'); await l.tap1('اردو'); await l.getByLabel(TEXT).pressSequentially('main'); await l.getByRole('button', { name: 'میں', exact: true }).click(); assert.equal(await l.getByLabel(TEXT).inputValue(), 'میں '); await l.shot('writing-laptop')
  await l.getByRole('button', { name: 'Keep this page' }).click(); await l.getByLabel('What they answered').fill('اچھا'); await l.tap1('Keep their answer'); await l.getByText('اچھا').waitFor(); await l.tap1('Change their answer'); await l.getByLabel('What they answered').fill(''); await l.tap1('Keep their answer'); await l.getByRole('button', { name: 'Show it to them' }).waitFor()
  const p = await person(t, SMALL); await speaks(p); await p.goto(U); await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  await p.goto(U + '/writing'); await p.locator('.bottom a').waitFor(); await large(p); await fits(p, 'journal'); assert.deepEqual(await latin(p), []); await p.locator('.bottom a').click(); await p.locator('main textarea').waitFor(); await fits(p, 'new'); assert.deepEqual(await latin(p), [])
  await p.locator('main input').fill('सलीम'); await p.locator('main textarea').fill('आज बारिश हुई।'); await fits(p, 'writing'); assert.deepEqual(await latin(p), []); await p.locator('.bottom button').click(); await p.waitForURL('**/writing?n=1'); await fits(p, 'page'); assert.deepEqual(await latin(p), [])
  await p.locator('.bottom button').click(); await p.waitForURL('**&read'); await p.locator('main textarea').first().fill('यहाँ भी!'); await fits(p, 'reader'); assert.deepEqual(await latin(p), []); await p.locator('.bottom a').click(); await p.getByText('यहाँ भी!').waitFor(); await fits(p, 'answered'); assert.deepEqual(await latin(p), [])
})

test('the ideas are fetched only when the page is opened, and again if that failed', async t => {
  const p = await person(t, { ...SCREEN, serviceWorkers: 'block' }); await begin(p, /^Just starting/, [/Hindi letters/]); let asked = 0
  await p.route('**/a/writing-*.txt', r => ++asked === 1 ? r.abort() : r.continue())
  await p.goto(U + '/practise/speaking'); await p.getByRole('link', { name: 'Write to someone' }).waitFor(); assert.equal(asked, 0)
  await p.getByRole('link', { name: 'Write to someone' }).click(); await p.tap1('Try again'); await p.getByRole('link', { name: 'Write a page' }).waitFor(); assert.equal(asked, 2)
})
