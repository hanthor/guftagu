// One recording, from hearing it once to telling it back: with a guide, alone, and a long one over several days.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, LAPTOP, person, speaks, latin, begin, fits, U } from './people.mjs'

const main = p => p.locator('.bottom .main')
/** Puts a short recording in this browser that says it lasts [seconds]. */
const story = (p, id, title, seconds = 60) => p.evaluate(async ([id, title, seconds]) => {
  const c = new AudioContext(), to = c.createMediaStreamDestination(), o = c.createOscillator(); o.connect(to); o.start(); const r = new MediaRecorder(to.stream), got = []; r.ondataavailable = e => got.push(e.data); r.start(); await new Promise(ok => setTimeout(ok, 1500)); await new Promise(ok => { r.onstop = ok; r.stop() })
  const db = await new Promise((ok, no) => { const q = indexedDB.open('guftagu-private-studio', 1); q.onupgradeneeded = () => q.result.createObjectStore('stories', { keyPath: 'id' }); q.onsuccess = () => ok(q.result); q.onerror = no })
  await new Promise(ok => { const t = db.transaction('stories', 'readwrite'); t.objectStore('stories').put({ id, title, speaker: 'Dadi', transcript: '', script: 'hi', blob: new Blob(got, { type: r.mimeType }), mimeType: r.mimeType, seconds, createdAt: +id.split('_')[1], clarifications: [] }); t.oncomplete = ok }); db.close()
}, [id, title, seconds])
const step = (p, n) => p.getByText(`Step ${n} of 10`, { exact: false }).waitFor()

test('a guide leads through all ten steps', async t => {
  const p = await person(t, IPHONE); await speaks(p); await begin(p, /^Getting by/, [/Hindi letters/]); await p.goto(U + '/steps'); await p.locator('h2', { hasText: 'Choose a recording' }).waitFor(); await story(p, 'private_1_a', 'The flood')
  await p.reload(); await p.locator('.list a', { hasText: 'The flood' }).waitFor(); await p.shot('steps-list', true); await p.locator('.list a', { hasText: 'The flood' }).click()
  await step(p, 2); assert.ok(await main(p).isDisabled(), 'it is heard first'); await p.shot('steps-listen', true); await p.tap1("I've heard it"); await main(p).click()
  await step(p, 3); await p.getByLabel('What did you understand?').fill('A river came into the house'); await p.shot('steps-say', true)
  // What is said aloud is kept with the other tellings, and the way back leads here.
  await p.locator('a', { hasText: 'Record what you say' }).click(); await p.tap1('Start talking'); await p.waitForTimeout(1200); await p.tap1("I've finished"); await p.getByRole('heading', { name: 'Listen back' }).waitFor(); await p.goto(U + '/steps?n=private_1_a'); await p.getByText('What you said', { exact: true }).waitFor()
  await main(p).click(); await step(p, 4); await p.getByText('A river came into the house').waitFor(); await p.locator('a', { hasText: "Record your guide's answer" }).click()
  await p.tap1('Start recording'); await p.waitForTimeout(1200); await p.tap1('Stop recording'); await p.tap1('Keep this recording'); await p.getByText('What your guide said').waitFor(); await p.shot('steps-answer', true)
  await main(p).click(); await step(p, 5); await p.getByRole('button', { name: 'Play', exact: true }).first().click(); await p.waitForTimeout(700); await p.tap1('Not clear here'); await p.locator('[data-spot]').waitFor(); await p.shot('steps-clear', true); await p.tap1('Clear now')
  await main(p).click(); await step(p, 6); await main(p).click(); await step(p, 7); await p.locator('form input, input[type=text]').last().fill('why they painted the door'); await p.keyboard.press('Enter'); await p.locator('[data-spot]').waitFor()
  await main(p).click(); await step(p, 8); await p.getByText('Still open: 1', { exact: false }).waitFor(); await p.shot('steps-expand', true); await p.tap1('I know now'); await p.getByText('Still open', { exact: false }).waitFor({ state: 'detached' })
  await main(p).click(); await step(p, 9); await p.locator('.list a[href="/behind?n=private_1_a"]').waitFor(); await main(p).click(); await step(p, 10); await p.shot('steps-tell', true); await main(p).click(); await p.getByText('You went all the way through it').waitFor()
  await p.goto(U + '/steps'); await p.locator('h2', { hasText: 'Finished' }).waitFor(); await p.goto(U + '/steps?n=private_1_a'); await p.tap1('Remove these steps'); await p.locator('.panel .danger').click(); await p.locator('h2', { hasText: 'Choose a recording' }).waitFor()
  assert.equal(await p.locator('h2', { hasText: 'Finished' }).count(), 0)
})

test('a long one goes a part a day, and waits on Today', async t => {
  const p = await person(t, LAPTOP); await speaks(p); await begin(p, /^Getting by/, [/Hindi letters/]); await p.goto(U + '/steps'); await story(p, 'private_1_a', 'The wedding', 900)
  await p.goto(U + '/steps?n=private_1_a&begin=1'); await step(p, 2); await p.tap1("I've heard it"); for (let i = 0; i < 3; i++) await main(p).click()
  await p.locator('h2', { hasText: "You've heard all of it" }).waitFor(); await p.shot('steps-rest'); await p.tap1('Go on now'); await p.getByText('Part 1 of 3', { exact: false }).waitFor()
  for (let i = 0; i < 4; i++) await main(p).click(); await p.locator('h2', { hasText: 'That part is done' }).waitFor()
  await p.evaluate(() => { const now = Date.now; Date.now = () => now() + 864e5 }); await p.addInitScript(() => { const D = Date, more = 864e5; window.Date = class extends D { constructor(...a) { a.length ? super(...a) : super(D.now() + more) } static now() { return D.now() + more } } })
  await p.goto(U); await p.locator('.panel', { hasText: 'Go on with this recording' }).locator('a').click(); await p.getByText('Part 2 of 3', { exact: false }).waitFor(); await p.getByText('First, the part before this').waitFor(); await fits(p, 'steps'); await p.shot('steps-part')
})

test('one from the library works alone, with its words to look at, and with no English', async t => {
  const p = await person(t, IPHONE); await speaks(p); await p.goto(U); await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  await p.goto(U + '/steps'); const first = p.locator('.list a[href*="begin=1"]').first(); await first.waitFor(); assert.deepEqual(await latin(p), []); await first.click(); await p.locator('.tape').waitFor(); assert.deepEqual(await latin(p), [])
  await p.locator('.chip, button[aria-pressed]').nth(1).click(); await p.locator('main button', { hasText: 'मैंने सुन लिया' }).click(); await main(p).click(); await main(p).click()
  assert.equal(await p.locator('a[href*="answer=1"]').count(), 0, 'nobody else is needed'); await p.locator('button', { hasText: 'लिखा हुआ दिखाइए' }).click(); assert.deepEqual(await latin(p), []); await p.shot('steps-alone', true)
})
