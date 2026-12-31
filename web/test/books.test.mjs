// Goes through a picture book and the videos for beginners as a beginner would. See web.test.mjs.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { SMALL, person, latin, begin, tube, TUBE, U } from './people.mjs'

const saved = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')).finished)
test('a picture book: look and listen, find the pictures by ear, then read', async t => {
  const p = await person(t); await begin(p); await p.goto(U + '/books'); assert.match(await p.locator('h1').innerText(), /Picture books/); await p.shot('200-books')
  await p.getByRole('link', { name: /^I like to read/ }).click(); await p.waitForURL('**/book/read'); await p.getByRole('button', { name: 'Stop' }).waitFor()
  assert.equal(await p.locator('.panel .t').count(), 0, 'no words yet'); await p.waitForFunction(() => document.querySelector('.leaf').naturalWidth > 0); await p.shot('201-book-first')
  await p.tap1('Next page'); await p.tap1('Show the words'); await p.getByText('I like to read.').waitFor(); await p.shot('202-book-words'); await p.tap1('Hide the words'); await p.tap1('Back'); assert.equal(await p.getByRole('button', { name: 'Back', exact: true }).count(), 0)
  while (!await p.getByRole('button', { name: 'Now find the pictures' }).count()) await p.tap1('Next page')
  await p.tap1('Now find the pictures'); let n = 0
  while (await p.locator('.which').count()) {
    assert.ok(await p.locator('.bottom button').isDisabled()); assert.equal(await p.locator('.panel .t').count(), 0); if (!n) { await p.waitForFunction(() => [...document.querySelectorAll('.leaf')].every(i => i.naturalWidth > 0)); await p.shot('203-book-which') }
    await p.locator('.which').first().click(); assert.equal(await p.locator('.which.right').count(), 1); assert.equal(await p.locator('.panel .t').count(), 1); if (!n++) await p.shot('204-book-picked'); await p.locator('.bottom button').click()
  }
  assert.ok(n >= 3); await p.getByText(new RegExp(`You found \\d of ${n} by ear`)).waitFor(); await p.shot('205-book-text', true); assert.match(await p.locator('main').innerText(), /Written by Letta Machoga.*CC BY 3\.0.*Samrina Sana.*Changed for this app/s)
  // The words light up as they're read.
  await p.tap1('Hear the whole book'); await p.waitForFunction(() => document.querySelector('.say.now .w.said')); await p.tap1('Stop')
  assert.equal((await saved(p))['book:read'], undefined); await p.tap1('Finish'); await p.waitForURL('**/books'); await p.locator('.tile', { hasText: 'I like to read' }).getByText('Finished').waitFor(); assert.ok((await saved(p))['book:read'] > 0)
})

// A book plays by itself when it opens, so its button is pressed only once the sound has moved: pressed sooner, it stops it at 0.
test('every book opens, small and in no English', async t => {
  const p = await person(t, SMALL); await begin(p, /^Just starting/, [/Hindi letters/]); await p.you(); await p.getByLabel('No English').click(); await p.waitForFunction(() => document.documentElement.lang !== 'en'); await p.goto(U + '/books'); await p.locator('.tile').first().waitFor(); const all = await p.locator('a[href^="/book/"]').evaluateAll(l => l.map(a => a.getAttribute('href'))); assert.equal(all.length, 11); await p.shot('210-books-hi')
  for (const [i, b] of all.entries()) { await p.goto(U + b); await p.locator('.leaf').waitFor(); await p.waitForFunction(() => document.querySelector('.leaf').naturalWidth > 0); await p.waitForFunction(() => [...document.querySelectorAll('progress')].some(x => x.value > 0 && x.value < 1)); await p.locator('.play .tonal, button.tonal').first().click(); assert.deepEqual(await latin(p), []); if (!i) await p.shot('211-book-hi') }
  await p.goto(U + '/watching'); await p.shot('212-watching-hi'); await p.goto(U + '/book/none'); await p.locator('.top h1').waitFor()
})

test('videos for beginners: nothing from YouTube before a tap, and what is watched is ticked', async t => {
  const p = await person(t); await tube(p); await begin(p); await p.goto(U + '/watching'); await p.shot('220-watching'); await p.locator('.list a').first().click(); await p.getByText('YouTube will see your visit').waitFor(); assert.equal(p.tube.length, 0); await p.shot('221-watch')
  await p.getByRole('button', { name: /Watch it here/ }).click(); await p.locator('.tube iframe').waitFor(); assert.ok(p.tube.length <= 1)
  await p.tap1("I've watched it"); await p.waitForURL('**/watching'); await p.locator('.card', { hasText: 'First words, with pictures' }).getByText('Finished').waitFor(); assert.match(await p.locator('.list').first().innerText(), /More first words/)
})
