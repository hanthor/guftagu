// Goes through the stories and conversations as learners would. See web.test.mjs.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, SMALL, packs, person, speaks, dumb, inSight, latin, begin, U, large, early, announced, share } from './people.mjs'
import { talker } from './talkers.mjs'

async function knows(p, level, tick) { await begin(p, level, tick); await p.goto(U) }
const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }

test('a story is heard, read along, asked about and finished', async t => {
  const p = await person(t, SCREEN); await speaks(p); await knows(p, /^Comfortable/, [/Hindi letters/, /Urdu letters/]); await p.shot('100-home', true)
  await p.getByRole('link', { name: 'Library' }).click(); await p.getByRole('link', { name: /^Stories/ }).click(); await p.waitForURL('**/stories'); await p.locator('.tile.cover').first().waitFor()
  assert.equal(await p.locator('.tile').count(), 59); await p.evaluate(() => document.querySelectorAll('img').forEach(i => { i.loading = 'eager' })); await p.waitForFunction(() => [...document.images].every(i => i.complete && i.naturalWidth)); await p.shot('101-stories', true)
  await p.getByRole('link', { name: /After you/ }).click(); await p.waitForURL('**/story/nawab'); await p.shot('102-story-listen', true); assert.equal(await p.locator('.say').count(), 0, 'the text waits')
  await p.tap1('Play the story'); await p.getByText('Sentence 2 of 7').waitFor(); await p.tap1('Now read it'); await p.locator('.say').first().waitFor()
  assert.equal(await p.evaluate(() => speechSynthesis.speaking), false, 'it stops on the way out'); assert.equal(await p.locator('.say .en').count(), 0, 'English waits until asked for')
  // Reading along marks the word in both scripts.
  await p.evaluate(() => { window.pace = 250 }); await p.tap1('Read along'); await p.waitForFunction(() => [...document.querySelectorAll('.say.now .w.said')].length >= 2)
  const both = await p.evaluate(() => [...document.querySelectorAll('.say.now .w.said')].map(w => w.dataset.s)); assert.ok(both.includes('ur') && both.includes('hi'), String(both)); await p.shot('103-story-along'); await p.tap1('Stop'); assert.equal(await p.locator('.w.said').count(), 0)
  // One line, then one of its words.
  await p.evaluate(() => { window.pace = 5; window.said.length = 0 }); await p.locator('.say').nth(1).click(); await p.waitForFunction(() => window.said.length === 1 && !speechSynthesis.speaking); await p.locator('.say.open .w[data-s=hi]').nth(0).click(); await p.locator('dialog').getByText('carriage').waitFor(); await (packs ? p.locator('dialog mark').first() : p.locator('dialog').getByText('Nobody says this')).waitFor(); await p.shot('104-story-word'); await p.tap1('Close')
  await p.getByRole('button', { name: 'English', exact: true }).click(); assert.equal(await p.locator('.say .en').count(), 7); await p.shot('105-story-text', true)
  await p.tap1('Check my understanding'); while (await p.locator('.choice').count()) { await p.locator('.choice').first().click(); assert.equal(await p.locator('.choice.right').count(), 1); await p.shot('106-story-question'); await p.locator('.bottom button').click() }
  await p.getByText('Another one?').waitFor(); await p.shot('107-story-end', true); await p.getByRole('link', { name: 'All the stories' }).click(); await p.locator('.tile', { hasText: 'After you' }).getByText('Finished').waitFor()
  assert.ok(JSON.parse(await p.evaluate(() => localStorage.getItem('guftagu-progress'))).finished['story:nawab'] > 0, 'as the Android app keeps it')
})

test('an old tale has its drawing whole, and thanks whoever drew it', async t => {
  const p = await person(t, SCREEN); await speaks(p); await knows(p, /^Comfortable/, [/Hindi letters/]); await p.goto(U + '/stories'); await p.getByRole('heading', { name: 'Old tales, the easiest first' }).waitFor(); await p.getByRole('link', { name: /The lion in the well/ }).click(); await p.waitForURL('**/story/kuan')
  await p.waitForFunction(() => document.querySelector('.front.whole img')?.naturalWidth); const [is, own] = await p.locator('.front.whole img').evaluate(i => [i.clientWidth / i.clientHeight, i.naturalWidth / i.naturalHeight]); assert.ok(Math.abs(is - own) < .02, `${is} ${own}`); await p.shot('108-old-tale', true)
  const credit = p.locator('p', { hasText: 'E. Boyd Smith' }); assert.match(await credit.innerText(), /told in our own words.*out of copyright/s); assert.match(await credit.getByRole('link').getAttribute('href'), /archive\.org\/details\/tortoise/); assert.equal(await p.getByText('Pratham').count(), 0)
  await p.tap1('Now read it'); await p.locator('.say').first().waitFor(); await p.tap1('Check my understanding'); while (await p.locator('.choice').count()) { await p.locator('.choice').first().click(); await p.locator('.bottom button').click() }; await p.getByText('Another one?').waitFor(); assert.match(await p.locator('.tiles').innerText(), /tortoise|monkey|crane|crow|sparrows|camel|frog/)
})

test('a longer story opens from its link, with whose it is, and without a voice it is there to read', async t => {
  const p = await person(t, SMALL); await p.goto(U + '/story/haircut'); await p.locator('.say').first().waitFor(); await p.getByText("This browser has no Hindi or Urdu voice").waitFor()
  assert.equal(await p.getByRole('button', { name: 'Read along' }).count(), 0); assert.equal(await p.getByRole('button', { name: /^Play line/ }).count(), 0)
  const credit = p.locator('p', { hasText: 'Rohini Nilekani' }); assert.match(await credit.innerText(), /By Rohini Nilekani.*Hindi by Ritu Singh.*Pratham Books.*CC BY 4\.0.*Changed for this app.*Cover picture by Angie & Upesh/s); assert.match(await credit.getByRole('link', { name: 'StoryWeaver' }).getAttribute('href'), /storyweaver\.org\.in\/stories\/284/)
  await p.shot('110-tale', true); await p.locator('.say').first().click(); await p.locator('.say.open .w').first().click(); await p.locator('dialog').waitFor(); await p.tap1('Close'); await p.goto(U + '/story/nothing'); await p.getByText("This page isn't here").waitFor()
})

test('a conversation: hear, answer, compare, and once more as a woman', async t => {
  const p = await person(t, SCREEN); await speaks(p); await knows(p, /^Comfortable/, [/Hindi letters/]); await p.getByRole('link', { name: 'Practise', exact: true }).click(); await p.getByRole('link', { name: /^Conversations/ }).click(); await p.waitForURL('**/talks'); await p.locator('a.card[href="/talk/mehmaan"]').waitFor(); assert.equal(await p.locator('.tile').count(), 15); await p.shot('120-talks', true)
  await p.getByRole('link', { name: /unexpected guest/ }).click(); await p.waitForURL('**/talk/mehmaan'); await p.waitForFunction(() => window.said.length === 1)
  assert.equal(await p.evaluate(() => window.said[0][2]), 0.75, 'Rizvi sahab is a man, and the voice is a woman\'s'); assert.equal(await p.locator('.panel .t').count(), 0, 'the words wait'); await p.shot('121-talk-hear', true)
  await p.tap1('Show the text'); await p.tap1("I've said it. Show replies"); await p.locator('button.reply').nth(2).waitFor(); assert.equal(await p.locator('button.reply').count(), 3); await p.shot('122-talk-replies', true)
  // One that misses can be put right, but the first pick counts.
  await p.locator('button.reply', { hasText: 'आ जाओ' }).click(); await p.getByText('Misses the mark (your pick)').waitFor(); assert.ok(await p.locator('.bottom button').isDisabled()); await p.shot('123-talk-miss', true)
  await p.locator('button.reply', { hasText: 'तशरीफ़' }).click(); await p.getByText('Compare them all').waitFor(); await p.shot('124-talk-compared', true); await p.tap1('Continue')
  let turns = 1; for (;;) { turns++; await p.tap1("I've said it. Show replies"); while (await p.locator('.bottom button').isDisabled()) await p.locator('button.reply').first().click(); const last = await p.locator('.bottom button').innerText(); await p.locator('.bottom button').click(); if (last === 'End the conversation') break }
  assert.match(await p.locator('h2').first().innerText(), new RegExp(`^\\d+ of ${turns} replies in full Lucknow style$`)); assert.equal(await p.locator('.say').count(), 2 * turns); await p.shot('125-talk-end', true)
  await p.tap1('Hear the whole conversation'); await p.locator('.say.now').waitFor(); await p.tap1('Play it again'); await p.getByRole('button', { name: 'karti hoon' }).click(); await p.you(); assert.equal(await p.getByRole('button', { name: 'karti hoon' }).getAttribute('aria-pressed'), 'true'); await p.shot('126-settings', true)
})

for (const [who, tick, lang] of [['Hindi', /Hindi letters|हिन्दी के/, 'hi'], ['Urdu', /Urdu letters|اردو کے/, 'ur']]) test(`stories and conversations with ${who} only have no English anywhere`, async t => {
  const p = await person(t, SMALL); await speaks(p); await p.goto(U); await p.getByRole('button', { name: lang === 'hi' ? 'हिन्दी' : 'اردو', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  const clean = async name => { assert.deepEqual(await latin(p), [], name); await p.shot(`${name}-${lang}`, true) }
  await p.goto(U + '/stories'); await p.locator('.tile.cover').first().waitFor(); await clean('130-stories')
  for (const id of ['nawab', 'haircut']) { await p.goto(U + '/story/' + id); await p.locator('.play').waitFor(); await clean('131-listen-' + id); await p.locator('.bottom button').click(); await p.locator('.say').first().waitFor(); await clean('132-read-' + id)
    await p.locator('.bottom button').click(); while (await p.locator('.choice').count()) { await p.locator('.choice').first().click(); await clean('133-question-' + id); await p.locator('.bottom button').click() } await clean('134-end-' + id) }
  await p.goto(U + '/talks'); await p.locator('.tile').first().waitFor(); await clean('135-talks'); await p.goto(U + '/talk/doctor'); await p.locator('.panel .tonal').first().waitFor(); await clean('136-talk'); await p.locator('.bottom button').click(); await p.locator('button.reply').first().waitFor()
  while (await p.locator('.bottom button').isDisabled()) await p.locator('button.reply').first().click(); await clean('137-replies')
})

test('a voice that never speaks gives way to another, and one that works online says so', async t => {
  const p = await person(t); await speaks(p, [['Dumb', 'hi-IN', true, true], ['Far', 'hi-IN', false]]); await p.goto(U + '/story/nawab'); await p.tap1('Play the story'); await p.getByText("The voice didn't play. You can read it instead.").waitFor()
  // Nothing goes to the one that works online before the page has said so.
  await p.locator('main').getByText(/voice works online/).waitFor(); assert.ok(!(await p.evaluate(() => window.said.map(s => s[0]))).includes('Far')); await p.shot('110-voice-online')
  await p.tap1('Play the story'); await p.getByText('Sentence 1 of 7').waitFor(); assert.equal(await p.evaluate(() => window.said.at(-1)[0]), 'Far')
  await p.tap1('Now read it'); await p.locator('main').getByText(/voice works online/).waitFor()
  const q = await person(t); await speaks(q, [['Dumb', 'hi-IN', true, true]]); await q.goto(U + '/story/nawab'); await q.tap1('Play the story'); await q.getByText("The voice didn't play. You can read it instead.").waitFor(); await q.tap1('Now read it'); await q.locator('.say').first().waitFor()
})

test('a voice that goes quiet partway is given up, and can be tried again', async t => {
  const p = await person(t); await p.clock.install(); await speaks(p, [['Dies', 'hi-IN', true, 'stalls'], ['Lekha', 'hi-IN', true]]); await p.goto(U + '/story/nawab'); await p.tap1('Play the story'); await p.getByText('Sentence 1 of 7').waitFor()
  await p.clock.runFor(120_000); assert.deepEqual(await p.evaluate(() => window.said.slice(0, 2).map(s => s[0])), ['Dies', 'Lekha'])
  const q = await person(t); await q.clock.install(); await speaks(q, [['Dies', 'hi-IN', true, 'stalls']]); await q.goto(U + '/story/nawab'); await q.tap1('Play the story'); await q.getByText('Sentence 1 of 7').waitFor()
  await q.clock.runFor(120_000); await q.getByText("The voice didn't play. You can read it instead.").waitFor(); await q.tap1('Play the story'); await q.getByText('Sentence 1 of 7').waitFor()
})

test('a slow voice that tells of no words is not cut off in a long line', async t => {
  const p = await person(t); await p.clock.install(); await speaks(p, [['Slow', 'hi-IN', true, 'plain'], ['Lekha', 'hi-IN', true]]); await p.goto(U + '/story/nawab'); await p.tap1('Slower'); await p.getByText('Sentence 1 of 7').waitFor()
  const [, text, , rate] = await p.evaluate(() => window.said[0]), takes = text.length * 200 / rate; assert.ok(takes > 8000, 'longer than the wait for a voice to start')
  await p.clock.runFor(takes + 1000); await p.getByText('Sentence 2 of 7').waitFor(); assert.deepEqual(await p.evaluate(() => window.said.map(s => s[0])), ['Slow', 'Slow'])
})

test('each speaker gets the Urdu voice that suits them', async t => {
  const uzma = 'Microsoft Uzma Online (Natural) - Urdu (Pakistan)', asad = 'Microsoft Asad Online (Natural) - Urdu (Pakistan)', salman = 'Microsoft Salman Online (Natural) - Urdu (India)'
  for (const [voices, want] of [[[uzma, asad], [[asad, 1], [uzma, 1]]], [[uzma, salman], [[salman, 1], [uzma, 1]]], [[salman], [[salman, 1], [salman, 1.25]]]]) {
    const p = await person(t, SCREEN); await speaks(p, voices.map(n => [n, 'ur-PK', true])); await knows(p, /^Comfortable/, [/Hindi letters/]); await p.you(); await p.getByRole('button', { name: 'karti hoon' }).click()
    await p.goto(U + '/talk/mehmaan'); await p.waitForFunction(() => window.said.length === 1); await p.tap1("I've said it. Show replies"); await p.locator('button.reply').first().click(); await p.waitForFunction(() => window.said.length === 2)
    assert.deepEqual(await p.evaluate(() => window.said.map(s => [s[0], s[2]])), want, voices.join())
  }
})

test('the search finds stories and conversations too', { skip: !packs }, async t => {
  const p = await person(t, SCREEN); await knows(p, /^Comfortable/, [/Hindi letters/]); await p.goto(U + '/all'); await p.locator('input[type=search]').fill('nawab'); await p.locator('.card.pic').first().waitFor(); await p.shot('140-search'); await p.locator('.card.pic').first().click(); await p.waitForURL('**/story/nawab')
})

test('stories read before are there without the internet', async t => {
  const p = await person(t, SCREEN); await speaks(p); await knows(p, /^Comfortable/, [/Hindi letters/]); await p.evaluate(() => navigator.serviceWorker.ready); await p.waitForFunction(async () => { for (const k of await caches.keys()) if ((await (await caches.open(k)).keys()).some(r => r.url.includes('/a/tales-'))) return true; return false })
  await p.reload(); await p.context().setOffline(true); await p.goto(U + '/story/haircut'); await p.tap1('Play the story'); await p.getByText(/^Sentence 1 of/).waitFor(); await p.tap1('Now read it'); await p.locator('.say').first().waitFor(); await p.shot('150-story-offline')
})

test('stories and conversations in the dark, with large text, on a small phone', async t => {
  const p = await person(t, { ...SMALL, colorScheme: 'dark', reducedMotion: 'reduce' }); await speaks(p); await p.addInitScript(() => addEventListener('DOMContentLoaded', () => { document.documentElement.style.fontSize = '200%' }))
  await knows(p, /^Comfortable/, [/Hindi letters/, /Urdu letters/]); await p.goto(U + '/stories'); await p.locator('.tile.cover').first().waitFor(); await p.shot('160-dark-stories', true); await p.goto(U + '/story/nawab'); await p.tap1('Now read it'); await p.locator('.say').first().waitFor(); await p.shot('161-dark-read', true)
  await p.goto(U + '/talk/mehmaan'); await p.locator('.bottom button').click(); await p.locator('button.reply').first().click(); await p.locator('.choice.wrong, .choice.right').first().waitFor(); await p.shot('162-dark-replies', true)
})

test('the simpler words for a word can be heard, too', async t => {
  const p = await person(t); await speaks(p); await begin(p, /^Comfortable/, [/Hindi letters/]); await p.you(); await p.getByLabel('No English').click(); await p.waitForFunction(() => document.documentElement.lang === 'hi')
  await p.goto(U + '/story/nawab'); await p.locator('.bottom button').click(); await p.locator('.say').first().waitFor(); const list = p.locator('main > .panel'); assert.ok(await list.count() > 2); await p.evaluate(() => { window.said.length = 0 })
  const simple = await list.first().locator('.t').nth(1).innerText(); await list.first().getByRole('button', { name: 'सुनिए' }).click(); await p.waitForFunction(() => window.said.length === 1); assert.equal(await p.evaluate(() => window.said[0][1]), simple)
  // And on a word's own page.
  const w = p.locator('.say', { hasText: 'क़िबला' }).first(); await w.click(); await p.locator('.say.open .w', { hasText: 'क़िबला' }).first().click(); const box = p.locator('dialog .panel', { hasText: 'आसान शब्दों में' }); await box.waitFor(); const line = await box.locator('.t').first().innerText(); await p.evaluate(() => { window.said.length = 0 })
  await box.getByRole('button', { name: 'सुनिए' }).first().click(); await p.waitForFunction(() => window.said.length === 1); assert.equal(await p.evaluate(() => window.said[0][1]), line); await p.shot('108-simpler')
})

/** A story read by someone with No English, whose browser has a voice on the device and one that works online. */
async function onlineLeft(t, far, how) {
  const p = await person(t, how); await speaks(p, [['Lekha', 'hi-IN', true], ['Far', 'hi-IN', false, far]]); await begin(p, /^Comfortable/, [/Hindi letters/]); await p.you(); await p.getByLabel('No English').click(); await p.waitForFunction(() => document.documentElement.lang === 'hi')
  await p.goto(U + '/story/nawab'); await p.locator('.bottom button').click(); await p.locator('.say').first().waitFor(); return p
}
/** Taps [listen], sees that nothing goes out before the note about it is in sight, and that the next tap plays. */
async function toldThenPlays(p, listen) {
  const far = () => p.evaluate(() => window.said.filter(s => s[0] === 'Far').length), note = p.getByText(/इंटरनेट से चलती/)
  await listen.click(); await note.waitFor(); assert.equal(await far(), 0, 'nothing is sent before that is said')
  assert.ok(await inSight(note), 'nothing covers it')
  await listen.click(); await p.waitForFunction(() => window.said.some(s => s[0] === 'Far'))
}

test('a Listen button outside a lesson says when only an online voice is left, and the next tap uses it', async t => {
  const p = await onlineLeft(t); await dumb(p); await toldThenPlays(p, p.locator('main > .panel').first().getByRole('button', { name: 'सुनिए' }))
})

test("on a word's own page, too, that is said where it can be seen", async t => {
  const p = await onlineLeft(t)
  await p.locator('.say', { hasText: 'क़िबला' }).first().click(); await p.locator('.say.open .w', { hasText: 'क़िबला' }).first().click()
  await dumb(p); await toldThenPlays(p, p.locator('dialog .panel', { hasText: 'आसान शब्दों में' }).getByRole('button', { name: 'सुनिए' }).first())
})

test("an online voice that goes quiet on a word's page is not announced twice", async t => {
  const p = await onlineLeft(t, 'stalls'); await p.clock.install()
  await p.locator('.say', { hasText: 'क़िबला' }).first().click(); await p.locator('.say.open .w', { hasText: 'क़िबला' }).first().click()
  const listen = p.locator('dialog .panel', { hasText: 'आसान शब्दों में' }).getByRole('button', { name: 'सुनिए' }).first(), note = p.getByText(/इंटरनेट से चलती/)
  await dumb(p); await listen.click(); await p.clock.runFor(100); await note.waitFor()
  await listen.click(); await p.waitForFunction(() => window.said.some(s => s[0] === 'Far')); await p.clock.runFor(120000); assert.equal(await note.count(), 1)
})

test("on a word's page with large text, the note is read out and leaves room to tap Listen again", async t => {
  const p = await onlineLeft(t, false, SMALL)
  await p.locator('.say', { hasText: 'क़िबला' }).first().click(); await p.locator('.say.open .w', { hasText: 'क़िबला' }).first().click()
  const listen = p.locator('dialog .panel', { hasText: 'आसान शब्दों में' }).getByRole('button', { name: 'सुनिए' }).first(); await listen.waitFor()
  await large(p); await dumb(p); await early(p); await listen.click(); await announced(p, /इंटरनेट से चलती/)
  assert.ok(await share(p.locator('dialog .foot'), 'dialog') < 0.6); await listen.click({ timeout: 5000 }); await p.waitForFunction(() => window.said.some(s => s[0] === 'Far'))
})

test('under a Play button, too, the note about the online voice is read out', async t => {
  const p = await onlineLeft(t); await dumb(p); await early(p); await p.locator('main > .play button.tonal').first().click(); await announced(p, /इंटरनेट से चलती/)
})

test('a Play button that failed without the internet says, once back online, that only an online voice is left', async t => {
  const p = await person(t); await speaks(p, [['Lekha', 'hi-IN', true], ['Far', 'hi-IN', false]]); await p.goto(U + '/story/nawab'); await p.getByRole('button', { name: 'Play the story' }).waitFor()
  const far = () => p.evaluate(() => window.said.filter(s => s[0] === 'Far').length), note = p.getByText(/voice works online/)
  await p.context().setOffline(true); await dumb(p); await p.tap1('Play the story'); await p.getByText("The voice didn't play. You can read it instead.").waitFor()
  await p.context().setOffline(false); await p.tap1('Play the story'); await note.waitFor(); assert.equal(await far(), 0, 'nothing is sent before that is said')
  await p.tap1('Play the story'); await p.waitForFunction(() => window.said.some(s => s[0] === 'Far'))
})

test('the stories page leads straight to the familiar stories a guide can tell', async t => {
  const p = await talker(t); await p.goto(U + '/stories'); const card = p.getByRole('link', { name: /^Your guide tells one of the twenty familiar stories/ }); await card.waitFor()
  await card.click(); await p.waitForURL('**/lists?kind=plot'); await p.getByText('Stories known the world over', { exact: true }).waitFor(); await p.locator('.chip', { hasText: 'The Tortoise and the Hare' }).waitFor()
})
