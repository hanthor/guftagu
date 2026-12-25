// A word is kept, comes back the next day, and goes along in a backup. Build first, as for web.test.mjs.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { person, day, through, begin, U } from './people.mjs'

test('a kept word comes back the next day, and a backup carries it', async t => {
  const p = await person(t), saved = () => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress'))); await day(p, 0)
  await begin(p); await p.tap1('Skip ahead'); await through(p)
  await p.locator('.say').first().click(); await p.locator('.say.open .w').first().click()
  await p.locator('dialog').getByRole('button', { name: 'Keep this word' }).click(); await p.getByText('Comes back tomorrow').waitFor(); await p.shot('words-1-kept')
  await p.getByRole('link', { name: 'See my words' }).click(); await p.getByText('The word you kept. It comes back in Recall.').waitFor()
  assert.equal(await p.getByRole('button', { name: 'Recall' }).count(), 0, 'not on the day it was kept'); await p.shot('words-2-list')

  await day(p, 1); await p.goto(U); await p.getByRole('link', { name: /^My words/ }).click()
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

test('a word forgotten in Recall comes again the same day, and Back goes to the list', async t => {
  const p = await person(t); await day(p, 0); await begin(p); await p.tap1('Skip ahead'); await through(p); await p.locator('.say').first().click()
  for (const n of [0, 1, 2]) { await p.locator('.say.open .w').nth(n).click(); await p.locator('dialog').getByRole('button', { name: 'Keep this word' }).click(); await p.keyboard.press('Escape') }
  await day(p, 1); await p.goto(U); await p.getByRole('link', { name: /^My words/ }).click()
  await p.tap1('Recall'); await p.getByRole('button', { name: 'Show meaning' }).waitFor(); await p.getByRole('link', { name: 'Back' }).click(); await p.getByText('3 words you kept.', { exact: false }).waitFor()
  await p.tap1('Recall'); const seen = []
  for (const grade of [/^Again/, /^Good/, /^Good/, /^Good/]) { await p.getByRole('button', { name: 'Show meaning' }).waitFor(); seen.push(await p.locator('main .panel .t').first().textContent()); await p.tap1('Show meaning'); await p.getByRole('button', { name: grade }).click() }
  await p.getByText('3 words you kept.', { exact: false }).waitFor(); assert.equal(await p.getByRole('button', { name: 'Recall' }).count(), 0); assert.equal(seen[3], seen[0]); assert.equal(new Set(seen).size, 3)
  await p.getByRole('link', { name: 'Back' }).click(); await p.locator('.home').waitFor()
})
