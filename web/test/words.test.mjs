// A word is kept, comes back the next day, and goes along in a backup. Build first, as for web.test.mjs.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { person, day, through, begin, speaks, U } from './people.mjs'

test('a kept word comes back the next day, and a backup carries it', async t => {
  const p = await person(t), saved = () => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress'))); await day(p, 0)
  await begin(p); await p.tap1('Skip ahead'); await through(p)
  await p.locator('.say').first().click(); await p.locator('.say.open .w').first().click()
  await p.locator('dialog').getByRole('button', { name: 'Keep this word' }).click(); await p.getByText('Comes back tomorrow').waitFor(); await p.shot('words-1-kept')
  await p.getByRole('link', { name: 'See my words' }).click(); await p.getByText('The word you kept. It comes back in Recall.').waitFor()
  assert.equal(await p.getByRole('button', { name: 'Recall' }).count(), 0, 'not on the day it was kept'); await p.shot('words-2-list')

  await newADay(p, 1); await day(p, 1); await p.goto(U); await p.getByRole('link', { name: /^My words/ }).click()
  await p.tap1('Recall'); await p.getByRole('button', { name: 'Show meaning' }).waitFor(); await p.shot('words-3-recall')
  await p.tap1('Show meaning'); await p.shot('words-4-meaning'); await p.getByRole('button', { name: /^Good/ }).click()
  await p.getByText(/^Comes back in \d+ days$/).waitFor(); assert.equal(await p.getByRole('button', { name: 'Recall' }).count(), 0)
  const before = await saved(), [card] = Object.keys(before.memory)
  assert.match(card, /^w-.+:W$/); assert.ok(before.memory[card][3] > before.memory[card][2] + 1)

  await p.goto(U + '/you'); const [file] = await Promise.all([p.waitForEvent('download'), p.tap1('Save backup')])
  const backup = readFileSync(await file.path())
  const q = await person(t); await day(q, 1); await q.goto(U + '/you'); await q.getByLabel('Restore').setInputFiles({ name: 'b.json', mimeType: 'application/json', buffer: backup })
  await q.tap1('Replace'); await q.getByText('Backup restored.').waitFor(); await q.goto(U + '/words'); await q.getByText(/^Comes back in \d+ days$/).waitFor()
  await q.getByRole('button', { name: 'Remove this word' }).click(); await q.tap1('Remove'); await q.getByText('No words yet').waitFor()
})

/** How many new cards a day: phrases share Recall with words, so a test about words allows as many as it has words. */
const newADay = async (p, n) => { await p.goto(U + '/you'); await p.getByRole('button', { name: 'Save backup' }).waitFor(); await p.evaluate(n => { const s = JSON.parse(localStorage.getItem('guftagu-progress')); s.settings.new = n; localStorage.setItem('guftagu-progress', JSON.stringify(s)) }, n) }
/** A backup with one word, kept from the first line of a recording on day 0. */
let made
function oneWord(t) {
  return made ??= (async () => {
    const p = await person(t); await day(p, 0); await begin(p); await p.tap1('Skip ahead'); await through(p)
    await p.locator('.say').first().click(); await p.locator('.say.open .w').first().click()
    await p.locator('dialog').getByRole('button', { name: 'Keep this word' }).click(); await p.getByText('Comes back tomorrow').waitFor()
    return p.evaluate(() => localStorage.getItem('guftagu-progress'))
  })()
}
/** Someone who has that word, as [change] makes it, on day [n]. [before] sets the browser up. */
async function having(t, change = () => {}, n = 1, before) {
  const s = JSON.parse(await oneWord(t)), p = await person(t); await before?.(p); await day(p, n)
  const [id] = Object.keys(s.kept); s.settings.new = 1; change(s, s.kept[id], id)
  await p.goto(U + '/you'); await p.getByRole('button', { name: 'Save backup' }).waitFor(); await p.evaluate(x => localStorage.setItem('guftagu-progress', x), JSON.stringify(s)); await p.goto(U + '/words'); await p.locator('h1').waitFor()
  p.saved = () => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress'))); p.id = id
  return p
}
const focused = p => p.evaluate(() => document.activeElement?.tagName)
const shows = (p, name) => p.getByRole('button', { name, exact: true }).waitFor()
/** A line with no recording to play, so that the browser's voice has to read it. */
const unrecorded = (s, k) => { k.clip = ''; k.at = 0 }

test('Again brings the word back in the same session, until it is known', async t => {
  const p = await having(t); await p.tap1('Recall'); await p.tap1('Show meaning'); await p.getByRole('button', { name: /^Again/ }).click()
  await p.tap1('Show meaning'); await p.getByRole('button', { name: /^Good/ }).click(); await p.getByText(/^Comes back/).waitFor()
  const s = await p.saved(), m = s.memory[`${p.id}:W`], today = Object.values(s.days).at(-1)
  assert.equal(m[4], 2, 'both answers count'); assert.equal(m[5], 0); assert.equal(today.r, 2); assert.equal(today.n, 1, 'one new card')
})

test('a grade says what the learner knows of the word, as in the app', async t => {
  const p = await having(t, (s, k) => { k.word = ['گھر', 'घर', 'ghar', '']; s.kept = { 'w-گھر': k }; delete s.words })
  await p.tap1('Recall'); await p.tap1('Show meaning'); await p.getByRole('button', { name: /^Good/ }).click(); await p.getByText(/^Comes back/).waitFor()
  assert.ok((await p.saved()).words?.['گھر'])
})

test('a sentence that was only recorded leaves the line to ask about', async t => {
  const p = await having(t, (s, k) => { k.own = { text: '', voice: true, day: k.day } })
  await p.tap1('Recall'); await shows(p, 'Show meaning'); await p.getByText('Listen to the line you met it in. What does it mean there?').waitFor()
  await p.getByRole('button', { name: 'Play', exact: true }).waitFor(); await p.shot('words-5-voice-only')
  assert.equal(await p.getByText('Your own sentence').count(), 0)
})

test('the line can be heard again once the meaning is shown', async t => {
  for (const own of [null, { text: 'میرا جملہ', voice: false, day: 0 }]) {
    const p = await having(t, (s, k) => { if (own) k.own = own }); await p.tap1('Recall'); await p.tap1('Show meaning'); await shows(p, 'Play')
    await p.tap1('Play'); await shows(p, 'Stop')
  }
})

test('offline, home still leads to My words, and Recall reads what it cannot play', async t => {
  const p = await having(t, () => {}, 1, p => speaks(p)); await p.goto(U); await p.getByRole('link', { name: /^My words/ }).waitFor()
  await p.context().setOffline(true); await p.getByText(/You're offline/).waitFor()
  await p.getByRole('link', { name: /^My words/ }).click(); await p.tap1('Recall'); await shows(p, 'Show meaning')
  await p.tap1('Listen'); await p.waitForFunction(() => window.said.length === 1)
})

test('Back from Recall goes to My words, and each card is where the reader is', async t => {
  const p = await having(t); await p.goto(U); await p.getByRole('link', { name: /^My words/ }).click()
  await p.tap1('Recall'); await shows(p, 'Show meaning'); assert.equal(await focused(p), 'H1', 'the card')
  await p.getByRole('link', { name: 'Back' }).click(); await shows(p, 'Recall'); assert.equal(await focused(p), 'H1', 'back on the list')
  await p.tap1('Recall'); await p.tap1('Show meaning'); await p.getByRole('button', { name: /^Good/ }).waitFor(); assert.equal(await focused(p), 'H1', 'the meaning')
  await p.goBack(); await shows(p, 'Recall'); assert.ok(p.url().endsWith('/words'))
  await p.tap1('Recall'); await p.tap1('Show meaning'); await p.getByRole('button', { name: /^Again/ }).click(); await shows(p, 'Show meaning'); assert.equal(await focused(p), 'H1', 'the next card')
  await p.tap1('Show meaning'); await p.getByRole('button', { name: /^Good/ }).click(); await p.getByText(/^Comes back/).waitFor(); assert.ok(p.url().endsWith('/words')); assert.equal(await focused(p), 'H1', 'the end')
  await p.getByRole('link', { name: 'Back' }).click(); await p.getByRole('link', { name: /^My words/ }).waitFor()
})

test('buttons that make way for something else hand on the focus', async t => {
  const p = await having(t, unrecorded, 1, p => speaks(p))
  await p.tap1('Recall'); await p.tap1('Show the text'); assert.equal(await p.evaluate(() => document.activeElement.className), 't')
  await p.getByRole('link', { name: 'Back' }).click(); await p.tap1('Remove this word'); assert.equal(await focused(p), 'BUTTON')
  await p.tap1('Cancel'); assert.equal(await p.evaluate(() => document.activeElement.textContent), 'Remove this word')
  await p.tap1('Remove this word'); await p.tap1('Remove'); await p.getByText('No words yet').waitFor(); assert.equal(await focused(p), 'H1')
  const q = await person(t); await day(q, 0); await begin(q); await q.tap1('Skip ahead'); await through(q)
  await q.locator('.say').first().click(); await q.locator('.say.open .w').first().click(); await q.tap1('Keep this word')
  assert.equal(await q.evaluate(() => document.activeElement.textContent), 'See my words')
})

test('Recall says when the voice works online', async t => {
  const p = await having(t, unrecorded, 1, p => speaks(p, [['Far', 'hi-IN', false]]))
  await p.tap1('Recall'); await p.getByText(/voice works online/).waitFor(); await p.shot('words-6-online-voice')
  await p.tap1('Show meaning'); await p.getByText(/voice works online/).waitFor()
})

test('time in Recall counts, also when it is left partway', async t => {
  const p = await having(t), seconds = async () => Object.values((await p.saved()).days).at(-1)?.s ?? 0, at = s => p.clock.setFixedTime(new Date(Date.UTC(2026, 11, 2, 9, 0, s)))
  const before = await seconds()
  await p.tap1('Recall'); await p.tap1('Show meaning'); await at(30); await p.getByRole('button', { name: /^Again/ }).click(); await shows(p, 'Show meaning')
  assert.equal(await seconds() - before, 30)
  await at(50); await p.getByRole('link', { name: 'Back' }).click(); await p.getByRole('heading', { name: 'My words' }).waitFor()
  assert.equal(await seconds() - before, 50)
})

test('with new cards turned off, they can be turned on where the words are', async t => {
  const off = s => { s.settings.new = 0 }
  for (const n of [0, 1]) {
    const p = await having(t, off, n); await p.getByText('Waiting: new cards are turned off. You can turn them on in My words.').waitFor(); await p.shot('words-7-off')
    await p.tap1('Turn new cards on'); await (n ? shows(p, 'Recall') : p.getByText('Comes back tomorrow').waitFor()); assert.equal((await p.saved()).settings.new, 8)
  }
})

test('a word forgotten in Recall comes again the same day, and Back goes to the list', async t => {
  const p = await person(t); await day(p, 0); await begin(p); await p.tap1('Skip ahead'); await through(p); await p.locator('.say').first().click()
  for (const n of [0, 1, 2]) { await p.locator('.say.open .w').nth(n).click(); await p.locator('dialog').getByRole('button', { name: 'Keep this word' }).click(); await p.keyboard.press('Escape') }
  await newADay(p, 3); await day(p, 1); await p.goto(U); await p.getByRole('link', { name: /^My words/ }).click()
  await p.tap1('Recall'); await p.getByRole('button', { name: 'Show meaning' }).waitFor(); await p.getByRole('link', { name: 'Back' }).click(); await p.getByText('3 words you kept.', { exact: false }).waitFor()
  await p.tap1('Recall'); const seen = []
  for (const grade of [/^Again/, /^Good/, /^Good/, /^Good/]) { await p.getByRole('button', { name: 'Show meaning' }).waitFor(); seen.push(await p.locator('main .panel .t').first().textContent()); await p.tap1('Show meaning'); await p.getByRole('button', { name: grade }).click() }
  await p.getByText('3 words you kept.', { exact: false }).waitFor(); assert.equal(await p.getByRole('button', { name: 'Recall' }).count(), 0); assert.equal(seen[3], seen[0]); assert.equal(new Set(seen).size, 3)
  await p.getByRole('link', { name: 'Back' }).click(); await p.locator('.home').waitFor()
})
