// Talking over what was really going on in a recording, and what is kept to ask a friend.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, LAPTOP, SMALL, person, speaks, latin, begin, large, fits, U } from './people.mjs'

const change = (p, f) => p.evaluate(f => { const s = JSON.parse(localStorage.getItem('guftagu-progress')); new Function('s', f)(s); localStorage.setItem('guftagu-progress', JSON.stringify(s)) }, f)
const saved = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')).toAsk ?? [])
const heard = async (p, phase = 5) => { await change(p, `s.finished = { ...s.finished, 'clip:mol': 20000 }; s.settings.phase = ${phase}`); await p.reload(); await p.locator('h1').waitFor() }
/** As if what was kept had been kept the day before. */
const nextDay = async p => { await change(p, 's.toAsk.forEach(a => { a.day--; a.next-- })'); await p.reload() }
const chips = p => p.locator('main section .chip')

test('a conversation is talked over, and a friend explains the rest another day', async t => {
  const p = await person(t, IPHONE); await speaks(p); await begin(p, /^Comfortable/, [/Hindi letters/]); await heard(p, 3)
  await p.goto(U + '/r/mol'); await p.tap1('Go to the text'); await p.locator('.lines').waitFor(); assert.equal(await p.getByRole('link', { name: 'What was really going on?' }).count(), 0, 'not before the fourth level')
  await heard(p); await p.tap1('Go to the text'); await p.getByRole('link', { name: 'What was really going on?' }).click(); await p.getByRole('heading', { name: 'Who are they?' }).waitFor(); await p.shot('behind-talk', true)
  assert.equal(await p.getByRole('button', { name: 'A conversation' }).getAttribute('aria-pressed'), 'true', 'two people talk in it'); await p.getByRole('button', { name: 'A speech' }).click(); await p.getByText('Who is speaking? How do people know them?').first().waitFor(); assert.ok(await p.getByRole('button', { name: 'A speech' }).evaluate(e => e === document.activeElement)); await p.getByRole('button', { name: 'A conversation' }).click()
  const place = p.getByRole('button', { name: 'Ask a friend about this place' }); assert.ok(await place.isDisabled())
  await p.getByRole('button', { name: 'Play', exact: true }).click(); await p.waitForFunction(() => +document.querySelector('main progress:not([aria-label])')?.value > .005 || [...document.querySelectorAll('main progress')].some(e => e.value > .005)); await place.click(); await p.getByText('On your list. It comes up again another day.').waitFor()
  await chips(p).first().click(); assert.equal(await chips(p).first().getAttribute('aria-pressed'), 'true'); await chips(p).nth(1).click(); await chips(p).nth(1).click(); assert.equal((await saved(p)).length, 2)
  for (const side of ['Why do they say it like that?', 'Was it right?', 'And you?']) { await p.tap1('Next'); await p.getByRole('heading', { name: side }).waitFor() }
  await p.getByLabel('Something else that only a person can explain').fill('why <b>laugh'); await p.tap1('Add it'); await p.getByText('On your list from this recording: 3').waitFor(); await p.shot('behind-last', true)
  await p.tap1("We've talked it over"); await p.locator('.list a', { hasText: 'Haggling for fish' }).getByText('Finished').waitFor(); await p.shot('behind-start', true)

  // Today says nothing on the same day, and brings it up on the next.
  await p.goto(U); await p.locator('h1').waitFor(); await p.waitForTimeout(300); assert.equal(await p.getByRole('heading', { name: 'Ask a friend' }).count(), 0)
  await nextDay(p); const card = p.locator('.panel', { has: p.getByRole('heading', { name: 'Ask a friend' }) }); await card.getByText('From: Haggling for fish').waitFor(); await card.scrollIntoViewIfNeeded(); await p.shot('behind-today')
  await card.getByRole('link', { name: 'Open it' }).click(); await p.getByText('Play them this place').waitFor(); await p.getByText('Something they said at 0:', { exact: false }).waitFor(); await p.shot('behind-one', true)
  await p.getByLabel('What they said, in a few words').fill('They <i>tease him'); await p.tap1('Add it'); await p.locator('pre', { hasText: 'They <i>tease him' }).waitFor(); await p.getByText('Somebody has explained it', { exact: false }).waitFor()
  await p.tap1("It's clear now"); assert.equal(await p.getByRole('heading', { name: 'Ways to ask' }).count(), 0)
  await p.goto(U + '/askfriend'); await p.getByText('why <b>laugh').waitFor(); assert.ok((await p.locator('.list a b').allTextContents()).at(-1).startsWith('Something they said'), 'what is clear comes last'); await p.shot('behind-list', true)
  await p.locator('.list a').last().click(); await p.tap1('Remove'); await p.locator('.panel .danger').click(); await p.waitForURL('**/askfriend'); assert.equal((await saved(p)).length, 2)
  await p.goto(U); await card.waitFor(); await card.getByRole('button', { name: 'Not now' }).click(); await p.reload(); await card.getByText('From: Haggling for fish').waitFor(); assert.ok((await saved(p)).some(a => a.next > a.day + 2), 'the one put off rests, and the other comes')
})

test('an own recording, and a film known only by its name', async t => {
  const p = await person(t, LAPTOP); await speaks(p); await begin(p, /^Comfortable/, [/Hindi letters/]); await heard(p)
  await p.goto(U + '/studio'); await p.locator('h1').waitFor(); await p.evaluate(async () => {
    const c = new AudioContext(), to = c.createMediaStreamDestination(), o = c.createOscillator(); o.connect(to); o.start(); const r = new MediaRecorder(to.stream), got = []; r.ondataavailable = e => got.push(e.data); r.start(); await new Promise(ok => setTimeout(ok, 1500)); await new Promise(ok => { r.onstop = ok; r.stop() })
    const db = await new Promise((ok, no) => { const q = indexedDB.open('guftagu-private-studio', 1); q.onupgradeneeded = () => q.result.createObjectStore('stories', { keyPath: 'id' }); q.onsuccess = () => ok(q.result); q.onerror = no })
    await new Promise(ok => { const t = db.transaction('stories', 'readwrite'); t.objectStore('stories').put({ id: 'private_1_a', title: 'The flood', speaker: 'Dadi', transcript: '', script: 'hi', blob: new Blob(got, { type: r.mimeType }), mimeType: r.mimeType, seconds: 2, createdAt: 1, clarifications: [] }); t.oncomplete = ok }); db.close() })
  await change(p, "s.finished['clip:private_1_a'] = 20001"); await p.goto(U + '/behind'); await p.locator('.list a', { hasText: 'The flood' }).click(); await p.getByText('Who is telling this, and to whom?').waitFor()
  await p.getByRole('button', { name: 'Play', exact: true }).click(); await p.locator('.tape time', { hasText: /^0:01/ }).waitFor(); await p.getByRole('button', { name: 'Ask a friend about this place' }).click(); await p.getByText('On your list. It comes up', { exact: false }).waitFor(); await fits(p, 'laptop'); await p.shot('behind-laptop')
  await p.goto(U + '/askfriend?n=1'); await p.getByText('From: The flood', { exact: false }).waitFor(); await p.locator('.tape').waitFor(); await p.getByRole('button', { name: 'Listen' }).nth(0).click(); await p.locator('.tape').getByRole('button', { name: 'Stop' }).waitFor()
  await p.goto(U + '/behind?n=story'); await p.getByLabel('What did you hear, and where?').fill('Piku'); await chips(p).first().click(); await p.getByLabel('What did you hear, and where?').fill('Masaan'); assert.equal(await chips(p).first().getAttribute('aria-pressed'), 'false', 'another film is asked about by itself')
  await p.goto(U + '/askfriend?n=2'); await p.getByText('From: Piku', { exact: false }).waitFor()
  for (const gone of ['/askfriend?n=9', '/behind?n=nothing']) { await p.goto(U + gone); await p.locator('h1').waitFor(); assert.equal(await p.getByRole('heading', { name: 'Who are they?' }).count(), 0) }
})

test('it fits a small screen with large text, with no Latin in No English', async t => {
  const p = await person(t, SMALL); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*'); await heard(p)
  for (const path of ['/behind', '/behind?n=mol', '/behind?n=speech']) { await p.goto(U + path); await p.locator('main h2').first().waitFor(); await large(p); await fits(p, path); assert.deepEqual(await latin(p), [], path) }
  await chips(p).first().click(); for (const path of ['/askfriend', '/askfriend?n=1']) { await p.goto(U + path); await p.locator('main .card, main h2').first().waitFor(); await large(p); await fits(p, path); assert.deepEqual(await latin(p), [], path) }
  await nextDay(p); await p.goto(U); await p.locator('a[href="/askfriend?n=1"]').waitFor(); await large(p); await fits(p, 'today'); assert.deepEqual(await latin(p), [])
})

test('the questions are fetched only when they are wanted, and again if that failed', async t => {
  const p = await person(t, { ...IPHONE, serviceWorkers: 'block' }); await begin(p, /^Just starting/, [/Hindi letters/]); let asked = 0
  await p.route('**/a/behind-*.txt', r => ++asked === 1 ? r.abort() : r.continue())
  await p.goto(U + '/practise/speaking'); await p.getByRole('link', { name: 'What was really going on?' }).waitFor(); assert.equal(asked, 0)
  await p.getByRole('link', { name: 'What was really going on?' }).click(); await p.tap1('Try again'); await p.getByRole('heading', { name: 'Something you heard elsewhere' }).waitFor(); assert.equal(asked, 2)
})
