// "Remember when we…": a day a learner and a guide shared, with the learner's own photos, from doing it to telling it back.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { mkdtempSync, readFileSync, rmSync, utimesSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'
import { tmpdir } from 'node:os'
import { LAPTOP, SMALL, TOP, person, speaks, latin, large, fits, U } from './people.mjs'
import { talker, heading, talks, records } from './talkers.mjs'

const SECRET = 'GPS 26.8467N 80.9462E'
/** Photos as a phone makes them, each with a note of where it was taken, the last of [names] taken first. */
function taken(t, names = ['wedding', 'market', 'kitchen']) {
  const dir = mkdtempSync(join(tmpdir(), 'photos-')); t.after(() => rmSync(dir, { recursive: true }))
  return names.map((n, i) => {
    const jpg = readFileSync(join(TOP, `app/src/main/assets/languages/ur/busy/${n}.jpg`)), note = Buffer.from('Exif\0\0' + SECRET), head = Buffer.from([0xff, 0xe1, 0, note.length + 2])
    const f = join(dir, n + '.jpg'); writeFileSync(f, Buffer.concat([jpg.subarray(0, 2), head, note, jpg.subarray(2)])); utimesSync(f, 1e9 - i * 60, 1e9 - i * 60); return f
  })
}
/** With one more that is no photo at all. */
const broken = all => { const f = all[0].replace(/[^/]+$/, 'broken.jpg'); writeFileSync(f, 'not a photo'); return [...all, f] }
const saved = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-photos') || '{}'))
/** What the browser holds of each photo: its name and its bytes as text. */
const kept = p => p.evaluate(() => new Promise(ok => { const o = indexedDB.open('guftagu-photos', 1); o.onsuccess = () => { const r = o.result.transaction('photos').objectStore('photos').getAll(); r.onsuccess = async () => { const all = await Promise.all(r.result.map(async x => [x.name, new TextDecoder('latin1').decode(await x.blob.arrayBuffer())])); o.result.close(); ok(all) } } }))
const drawn = (p, n) => p.waitForFunction(n => { const all = [...document.querySelectorAll('main img[src^="blob:"]')]; return all.length === n && all.every(i => i.complete && i.naturalWidth > 0) }, n)
const adds = async (p, text) => { await p.locator('.adding input').fill(text); await p.tap1('Add') }

test('a day is lived, remembered with its photos, recorded with them, and told back', async t => {
  const p = await talker(t), on = p.locator('.bottom .main'); await p.goto(U + '/practise/together'); await p.getByRole('link', { name: /^Remember when we/ }).click(); await heading(p, 'Remember when we…'); await p.getByRole('link', { name: /old photo/ }).waitFor(); await p.shot('remember-start', true)
  await p.tap1('A picnic in the park'); await heading(p, 'A picnic in the park'); await p.getByText('What shall we do now?').waitFor(); assert.ok(await p.locator('[data-step=LIST]').isDisabled(), 'nothing to remember yet'); await p.shot('remember-before', true); await p.tap1("We've done it"); await p.locator('[data-step=LIST]:enabled').waitFor()

  await p.getByRole('link', { name: 'Add photos of the day' }).click(); await heading(p, 'Photos of the day'); await p.locator('input[type=file]').setInputFiles(taken(t)); await drawn(p, 3)
  const [id, order] = Object.entries(await saved(p))[0], photos = await kept(p); assert.equal(order.length, 3); assert.deepEqual(photos.map(x => x[0]).sort(), [...order].sort())
  for (const [, bytes] of photos) { assert.ok(bytes.length > 5000); assert.ok(!bytes.includes('GPS') && !bytes.includes('Exif'), 'where it was taken is gone') }
  await p.shot('remember-photos', true); await p.tap1('Move photo 3 earlier'); await p.waitForFunction(was => JSON.parse(localStorage.getItem('guftagu-photos'))[Object.keys(JSON.parse(localStorage.getItem('guftagu-photos')))[0]][1] === was, order[2]); await p.waitForFunction(() => document.activeElement.getAttribute('aria-label') === 'Move photo 2 earlier')
  await p.getByRole('link', { name: "They're in order" }).click(); await drawn(p, 3); await p.shot('remember-day', true)

  await p.locator('.bottom button', { hasText: 'Say what happened' }).click(); await p.getByText('What is happening here?').waitFor(); for (const x of ['बस', 'समोसा', 'बारिश']) await adds(p, x); await p.getByRole('button', { name: 'Photo 2' }).click(); assert.equal(await p.locator('.cue').count(), 3); await p.shot('remember-list', true); await on.click()
  await p.tap1('Fill in the gaps'); await drawn(p, 4); await on.click(); await p.tap1('Record it'); await drawn(p, 1); await records(p); await p.getByText('Photo 1 of 3').waitFor(); await p.locator('.clock', { hasText: '0:02' }).waitFor(); await p.tap1('Next photo'); await p.getByText('Photo 2 of 3').waitFor(); await p.shot('remember-recording'); await p.locator('.clock', { hasText: '0:04' }).waitFor(); await p.tap1('Stop recording'); await p.tap1('Keep this recording')
  await p.tap1('Clear it up'); await drawn(p, 2); assert.equal(await p.locator('.pieces button').count(), 2); await p.shot('remember-clearing', true); await on.click()
  await p.getByRole('link', { name: /^Hear it with the photos/ }).click(); await drawn(p, 4); const now = n => p.waitForFunction(n => document.querySelector('.strip [aria-current] img')?.alt === n, n)
  await now('Photo 1'); assert.ok(await p.getByRole('button', { name: 'Photo 3' }).isDisabled(), 'the guide never came to it'); await p.getByRole('button', { name: 'Photo 2' }).click(); await now('Photo 2'); await p.shot('remember-hear', true)

  await p.goBack(); await p.tap1('Keep the new words'); await on.click(); await p.getByRole('link', { name: /^Hear it with the photos/ }).click(); await p.getByRole('link', { name: 'Now tell it yourself' }).click(); await drawn(p, 3); await p.shot('remember-tell', true); await talks(p); await heading(p, 'Listen back')
  await p.goto(U + '/remember'); await p.locator('.list a', { hasText: 'Finished' }).waitFor(); assert.ok(!(await p.evaluate(() => localStorage.getItem('guftagu-progress'))).includes('mine/'), 'no photo in what a backup takes'); assert.ok(id.startsWith('own-'))
})

test('photos go with their day, one at a time, or once nothing is left of it', async t => {
  const p = await talker(t, LAPTOP); await p.goto(U + '/remember'); await adds(p, 'मेला'); await p.tap1("We've done it"); await p.getByRole('link', { name: 'Add photos of the day' }).click(); await p.locator('input[type=file]').setInputFiles(broken(taken(t))); await drawn(p, 3); await p.getByText("Some of the photos couldn't be read.").waitFor(); await p.shot('remember-photos-laptop')
  await p.tap1('Take out photo 1'); await drawn(p, 2); await p.waitForFunction(() => new Promise(ok => { const o = indexedDB.open('guftagu-photos', 1); o.onsuccess = () => { const r = o.result.transaction('photos').objectStore('photos').count(); r.onsuccess = () => { o.result.close(); ok(r.result === 2) } } }))
  await p.goto(U + '/lists?kind=day'); await p.getByRole('button', { name: 'Remove' }).click(); await p.getByText('Its photos go from Guftagu.', { exact: false }).waitFor(); await p.getByRole('button', { name: 'Remove' }).click(); await p.waitForFunction(() => !document.querySelector('[data-idea]')); assert.deepEqual(await saved(p), {}); assert.deepEqual(await kept(p), [])
  await p.goto(U + '/remember'); await adds(p, 'मेला'); await p.tap1("We've done it"); await p.getByRole('link', { name: 'Add photos of the day' }).click(); await p.locator('input[type=file]').setInputFiles(taken(t, ['park'])); await drawn(p, 1)
  await p.evaluate(() => { const s = JSON.parse(localStorage.getItem('guftagu-photos')); localStorage.setItem('guftagu-photos', JSON.stringify({ 'own-1': Object.values(s)[0] })) }); await p.goto(U + '/remember'); await p.getByText("Photos of days that aren't on your list any more: 1").waitFor(); await p.tap1('Delete these photos'); await p.waitForFunction(() => !document.body.textContent.includes('any more: 1')); assert.deepEqual(await saved(p), {}); assert.deepEqual(await kept(p), [])
})

test('no Latin letters in No English, and a shared day fits a small phone with large text', async t => {
  const p = await person(t, SMALL); await speaks(p); await p.goto(U); await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  const look = async name => { await p.locator('h1:not(.mark h1)').first().waitFor(); await p.locator('main > *:visible').nth(1).waitFor(); assert.deepEqual(await latin(p), [], name); await large(p); await fits(p, name) }
  await p.goto(U + '/remember'); await look('start'); await p.locator('main .chip').nth(3).click(); await p.locator('[data-step]').first().waitFor(); await look('before'); const day = p.url(); await p.locator('.bottom button').click(); await p.locator('main a[href^="/photos"]').click(); await p.locator('input[type=file]').waitFor({ state: 'attached' }); await look('no photos')
  await p.locator('input[type=file]').setInputFiles(taken(t, ['park', 'rain'])); await drawn(p, 2); await look('photos'); await p.goto(day); await drawn(p, 2); await look('day'); await p.locator('.bottom button').click(); await drawn(p, 3); await look('list')
})
