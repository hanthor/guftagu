// The same story for one person after another, and other people's only when they may be told.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { LAPTOP, SMALL, day, fits, large, latin, person, speaks, U } from './people.mjs'
import { heading, talker } from './talkers.mjs'

const saved = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-passed') || 'null'))
const adds = async (p, text) => { await p.getByLabel("A story you'd like to tell", { exact: true }).fill(text); await p.tap1('Add') }

test('a story is told to one person after another, and Today suggests it again', async t => {
  const p = await talker(t); await day(p, 1); await p.goto(U + '/practise/speaking'); await p.getByRole('link', { name: /^Tell it to many people/ }).click(); await heading(p, 'Tell it to many people'); await adds(p, 'The night bus <b>'); await heading(p, 'The night bus <b>')
  const done = p.locator('.bottom .main'); assert.ok(await done.isDisabled()); await p.getByLabel('Who did you tell?').fill('Nida'); await p.shot('passon-tell', true); await done.click(); await p.locator('[data-heard]').waitFor(); assert.ok(await done.isDisabled())
  await p.getByLabel('Who did you tell?').fill('the tailor'); await p.tap1('Yesterday'); await done.click(); await p.locator('[data-heard="1"]').waitFor(); await p.shot('passon-told', true)
  const [[key, s]] = Object.entries(await saved(p)); assert.match(key, /^tale:/); assert.deepEqual(s.told.map(x => x.who), ['Nida', 'the tailor']); assert.equal(s.told[0].day - s.told[1].day, 1)
  assert.ok(!/Nida|tailor/.test(await p.evaluate(() => localStorage.getItem('guftagu-progress'))), 'not in what a backup takes')
  await day(p, 4); await p.goto(U + '/passon'); await heading(p, 'Tell it to many people'); await p.getByRole('heading', { name: 'Tell this to someone new' }).waitFor(); await p.getByText(/^People who've heard it: 2/).waitFor(); await p.shot('passon-list', true)
  await p.locator('.list a').first().click(); await p.locator('[data-heard="0"] button').click(); await p.locator('[data-heard="1"]').waitFor({ state: 'detached' }); assert.equal((await saved(p))[key].told.length, 1)
  await p.goto(U); await p.getByRole('link', { name: 'Open it' }).waitFor(); await p.shot('passon-today', true); await p.locator('section', { hasText: 'Tell this to someone new' }).getByRole('button', { name: 'Not now' }).click(); await p.reload(); await p.getByRole('link', { name: 'Recordings and stories' }).waitFor(); await p.waitForTimeout(300); assert.equal(await p.getByRole('link', { name: 'Open it' }).count(), 0)
})

test("somebody else's story is suggested only when it may be told, and without their name", async t => {
  const p = await talker(t); await day(p, 1); await p.goto(U + '/asking'); await p.evaluate(async () => { const db = await new Promise((ok, no) => { const r = indexedDB.open('guftagu-private-studio', 1); r.onupgradeneeded = () => r.result.createObjectStore('stories', { keyPath: 'id' }); r.onsuccess = () => ok(r.result); r.onerror = no })
    await new Promise(ok => { const x = db.transaction('stories', 'readwrite'); x.objectStore('stories').put({ id: 'private_1_a', title: "Amina's wedding", speaker: 'Amina', script: 'hi', blob: new Blob(['x'], { type: 'audio/webm' }), seconds: 9, createdAt: 1, clarifications: [] }); x.oncomplete = ok }); db.close() })
  await p.goto(U + '/passon'); await p.getByRole('link', { name: /May you pass this on/ }).click(); await heading(p, "Amina's wedding"); const yes = p.locator('.bottom .main'); assert.ok(await yes.isDisabled())
  await p.getByLabel("What you'll call it, with no names in it").fill('When Amina married'); await p.getByText('Their name is in that').waitFor(); assert.ok(await yes.isDisabled()); await p.shot('passon-may', true)
  await p.goto(U); await p.getByRole('link', { name: 'Recordings and stories' }).waitFor(); await p.waitForTimeout(300); assert.equal(await p.getByText('Tell this to someone new').count(), 0)
  await p.goto(U + '/passon?n=story:private_1_a'); await p.getByLabel("What you'll call it, with no names in it").fill('A wedding in the rain'); await yes.click(); await heading(p, 'A wedding in the rain'); assert.equal(await p.getByText('Amina').count(), 0); await p.getByText('Leave out names and places', { exact: false }).waitFor(); await p.shot('passon-theirs', true)
  await p.goto(U); await p.getByText('A wedding in the rain').waitFor(); assert.equal(await p.getByText('Amina').count(), 0)
  await p.getByRole('link', { name: 'Open it' }).click(); await heading(p, 'A wedding in the rain'); await p.tap1('Keep it private'); await p.getByRole('link', { name: /Private/ }).waitFor(); assert.deepEqual(await saved(p), { 'story:private_1_a': { may: 'private', name: '', told: [] } })
  await p.goto(U + '/studio'); await p.tap1('Delete story'); await p.waitForFunction(() => localStorage.getItem('guftagu-passed') === '{}')
})

test('it fits a laptop, and a small screen with large text and no Latin in No English', async t => {
  const l = await talker(t, LAPTOP); await l.goto(U + '/passon'); await adds(l, 'The night bus'); await heading(l, 'The night bus'); await l.shot('passon-laptop')
  const p = await person(t, SMALL); await speaks(p); await p.goto(U); await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  await p.goto(U + '/passon'); await p.locator('.adding input').fill('रात की बस'); await large(p); await fits(p, 'the list'); assert.deepEqual(await latin(p), []); await p.locator('.adding button').click(); await p.locator('.bottom button').waitFor(); await large(p)
  await p.locator('main input').fill('सलीम'); await p.locator('.bottom button').click(); await p.locator('[data-heard]').waitFor(); await fits(p, 'one'); assert.deepEqual(await latin(p), [])
})
