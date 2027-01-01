// Lists of how life is divided up: begun from a recording, filled in with several people, and named.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { LAPTOP, SMALL, day, fits, large, latin, person, speaks, U } from './people.mjs'
import { heading, talker } from './talkers.mjs'

const lists = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')).lifeLists ?? [])
const adds = async (p, name, text) => { await p.locator(`[data-add=${name}] input`).fill(text); await p.locator(`[data-add=${name}] button`).click() }

test('something heard becomes a list, several people add to it, and it gets its name', async t => {
  const p = await talker(t); await day(p, 1); await p.goto(U + '/asking'); await p.evaluate(async () => { const rate = 8000, n = rate * 20, b = new DataView(new ArrayBuffer(44 + n)), s = (at, x) => [...x].forEach((c, i) => b.setUint8(at + i, c.charCodeAt(0)))
    s(0, 'RIFF'); b.setUint32(4, 36 + n, true); s(8, 'WAVEfmt '); b.setUint32(16, 16, true); b.setUint16(20, 1, true); b.setUint16(22, 1, true); b.setUint32(24, rate, true); b.setUint32(28, rate, true); b.setUint16(32, 1, true); b.setUint16(34, 8, true); s(36, 'data'); b.setUint32(40, n, true); for (let i = 0; i < n; i++) b.setUint8(44 + i, 128)
    const db = await new Promise((ok, no) => { const r = indexedDB.open('guftagu-private-studio', 1); r.onupgradeneeded = () => r.result.createObjectStore('stories', { keyPath: 'id' }); r.onsuccess = () => ok(r.result); r.onerror = no })
    await new Promise(ok => { const x = db.transaction('stories', 'readwrite'); x.objectStore('stories').put({ id: 'private_1_a', title: 'Evenings at home', speaker: 'Amina', script: 'hi', blob: new Blob([b], { type: 'audio/wav' }), seconds: 20, createdAt: 1, clarifications: [] }); x.oncomplete = ok }); db.close() })
  await p.goto(U + '/studio'); const from = p.getByRole('button', { name: 'Start a list from this' }); await from.waitFor(); assert.ok(await from.isDisabled()); await p.locator('[data-story-id] audio').evaluate(a => new Promise(ok => { a.addEventListener('timeupdate', () => a.currentTime > 9 && ok()); const go = () => { a.currentTime = 10 }; a.readyState ? go() : a.addEventListener('loadedmetadata', go) })); await from.click()
  await heading(p, 'Lists of life'); await p.getByText('Evenings at home').waitFor(); const start = p.getByRole('button', { name: 'Start this list' }); assert.ok(await start.isDisabled()); await p.getByLabel('What is it a list of?').fill('After supper <b>'); await p.shot('lifelists-start', true); await start.click()
  await p.getByRole('heading', { name: 'After supper <b>' }).waitFor(); await p.getByText('Next: Ask what else there is').waitFor(); await p.getByText('You just mentioned these.', { exact: false }).waitFor(); assert.equal(await p.getByRole('heading', { name: 'What is all of it called?' }).count(), 0)
  await p.tap1('Play this part'); await p.locator('.tape time', { hasText: /^0:0[5-9]/ }).waitFor()
  for (const x of ['they read', 'the radio', 'cards']) await adds(p, 'item', x); await adds(p, 'who', 'a neighbour'); await p.getByText('Read them the list first.', { exact: false }).waitFor(); await adds(p, 'item', 'a walk'); await p.getByText('Next: Ask other people').waitFor(); await p.shot('lifelists-people', true)
  let [l] = await lists(p); assert.deepEqual([l.story, l.at, l.tie, l.asked], ['private_1_a', 10, 'kind', ['a neighbour']]); assert.deepEqual(l.items, [['they read', 0], ['the radio', 0], ['cards', 0], ['a walk', 1]])
  await adds(p, 'who', 'the tailor'); await p.getByText("Next: Ask what it's called").waitFor(); await adds(p, 'name', 'timepass'); await adds(p, 'name', 'fursat'); await p.tap1('fursat'); await p.getByRole('heading', { name: 'fursat' }).waitFor(); await p.getByText('You began it as: After supper').waitFor(); assert.equal(await p.locator('.next').count(), 0); await p.shot('lifelists-named', true)
  await p.goto(U + '/practise/speaking'); await p.getByRole('link', { name: /^Lists of life/ }).click(); await p.getByText('On the list: 4 · People asked: 3').waitFor(); await p.shot('lifelists-list', true)
  await p.getByRole('link', { name: /^fursat/ }).click(); await p.tap1('Delete this list'); await p.tap1('Delete'); await p.getByRole('heading', { name: 'Questions to begin with' }).waitFor(); assert.deepEqual(await lists(p), [])
})

test('steps can be put in order, and a line to ask more about can become a list', async t => {
  const p = await talker(t); await p.goto(U + '/interviews'); await p.getByRole('link', { name: /^Lists of life/ }).click(); await heading(p, 'Lists of life'); await p.tap1('Steps, one after another'); await p.getByText('First this, then that', { exact: false }).waitFor(); await p.getByLabel('What is it a list of?').fill('Making bread'); await p.tap1('Start this list')
  await adds(p, 'item', 'bake'); await adds(p, 'who', 'a baker'); await adds(p, 'item', 'knead'); await p.getByRole('button', { name: 'Move knead earlier' }).click(); assert.match(await p.locator('[data-item="0"]').innerText(), /knead/); await p.tap1("I didn't ask them"); await p.getByRole('button', { name: 'Remove: bake' }).click(); await p.locator('[data-item="1"]').waitFor({ state: 'detached' })
  await p.tap1('Change'); await p.tap1('Parts of something'); await p.getByText('What else is there in it?').waitFor(); const [l] = await lists(p); assert.deepEqual([l.tie, l.items, l.asked], ['part', [['knead', 0]], []])
  await p.evaluate(() => { const s = JSON.parse(localStorage.getItem('guftagu-progress')); s.lives = [{ id: 1, day: 1, ask: '', step: 'FIND', story: 'elsewhere', far: false, unclear: [], more: [{ n: 1, at: -1, note: 'what they do after supper', done: false, story: '' }], pick: 0, sum: '', talk: 0 }]; localStorage.setItem('guftagu-progress', JSON.stringify(s)) })
  await p.goto(U + '/askmore?n=1:1'); await p.getByRole('link', { name: 'Start a list from this' }).click(); await p.waitForURL('**/lifelists?from=*'); assert.equal(await p.getByLabel('What is it a list of?').inputValue(), 'what they do after supper'); await p.goto(U + '/lifelists?n=7'); await heading(p, "This page isn't here")
})

test('it fits a laptop, and a small screen with large text and no Latin in No English', async t => {
  const l = await talker(t, LAPTOP); await l.goto(U + '/lifelists'); await l.getByLabel('What is it a list of?').fill('After supper'); await l.shot('lifelists-laptop-start'); await l.tap1('Start this list'); for (const x of ['they read', 'the radio', 'cards', 'a walk']) await adds(l, 'item', x); await l.shot('lifelists-laptop')
  const p = await person(t, SMALL); await speaks(p); await p.goto(U); await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  await p.goto(U + '/lifelists'); await p.locator('main label input').fill('रात के खाने के बाद'); await large(p); await fits(p, 'the start'); assert.deepEqual(await latin(p), []); await p.locator('main button.main').click(); await p.locator('[data-add=item]').waitFor()
  for (const x of ['ताश', 'रेडियो', 'सैर', 'किताब']) await adds(p, 'item', x); await adds(p, 'who', 'पड़ोसी'); await adds(p, 'name', 'फ़ुरसत'); await adds(p, 'name', 'शाम'); await large(p); await fits(p, 'one list'); assert.deepEqual(await latin(p), [])
  await p.goto(U + '/lifelists'); await p.locator('main .card').first().waitFor(); await large(p); await fits(p, 'the lists'); assert.deepEqual(await latin(p), [])
})
