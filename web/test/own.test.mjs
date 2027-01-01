// The learner's own talking, and stories from other people's lives. None of what is recorded may leave the browser.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { LAPTOP, SMALL, person, speaks, latin, large, fits, inSight, U } from './people.mjs'
import { talker, heading, talks, plays, records } from './talkers.mjs'

test('someone tells about their day, listens back, mends one thing and tells it again', async t => {
  const p = await talker(t); await p.goto(U + '/practise/speaking'); await p.getByRole('link', { name: /^Tell me about your day/ }).click(); await heading(p, 'Tell me about your day')
  await p.shot('tell'); await talks(p); await heading(p, 'Listen back'); assert.match(p.url(), /\/told\?n=1$/)
  const stuck = p.getByRole('button', { name: 'I got stuck' }); assert.ok(await stuck.isDisabled(), 'nothing heard yet, nothing to mark')
  await plays(p.locator('.look')); await stuck.click(); await p.getByRole('button', { name: /^0:01 · I got stuck/ }).waitFor()
  await p.getByLabel("How I'd say it now").fill('मैं बाज़ार गई थी'); await p.tap1('Save it'); await p.getByRole('link', { name: 'Tell it again' }).waitFor(); await p.shot('told', true)
  await p.getByRole('link', { name: 'Tell it again' }).click(); await p.getByText('This time, say it like this').waitFor(); await p.getByText('मैं बाज़ार गई थी').waitFor()
  await talks(p); await p.getByText('The first time', { exact: true }).waitFor(); assert.equal(await p.locator('.tape').count(), 2, 'both can be heard')
  // Written down, it makes a report that goes nowhere by itself.
  await p.tap1('Write down what I said'); assert.ok(await p.getByRole('button', { name: 'Make a report' }).isDisabled()); await p.locator('textarea').fill('मैं बाज़ार गई थी और सब्ज़ी ली।'); await p.tap1('Make a report')
  assert.match(await p.locator('pre').textContent(), /और सब्ज़ी ली/)
  await p.goto(U + '/told'); await p.getByText('told again').waitFor(); assert.equal(await p.locator('.list li').count(), 2)
  await p.locator('.list a').first().click(); await p.tap1('Delete this recording'); await p.tap1('Delete'); await heading(p, 'Recordings of you'); await p.waitForFunction(() => document.querySelectorAll('.list li').length === 1)
  assert.deepEqual(await p.evaluate(() => new Promise(ok => { const o = indexedDB.open('guftagu-own-voice'); o.onsuccess = () => { const r = o.result.transaction('takes').objectStore('takes').getAllKeys(); r.onsuccess = () => ok(r.result) } })), ['day/1'], 'its sound is gone too')
  await p.goto(U + '/recordings'); await p.getByRole('link', { name: /^Recordings of you/ }).waitFor()
})

test('a topic is told three times, and one of the three stories is kept for months', async t => {
  const p = await talker(t); await p.goto(U + '/topics'); await heading(p, 'Things to talk about'); await p.shot('topics', true)
  await p.locator('.list a').first().click(); await heading(p, 'Speak at length'); await p.tap1('Against the clock'); await p.locator('.clock', { hasText: '2:00' }).waitFor(); await p.getByRole('button', { name: /Against the clock/ }).click()
  await talks(p, 'Start round 1'); await p.getByText('Listen to yourself').waitFor(); await plays(p.locator('.look')); await p.getByLabel("How I'd say it now").fill('बहुत अच्छा लगा'); await p.tap1('Save it'); await p.tap1('Tell it again')
  await p.getByText('बहुत अच्छा लगा').waitFor(); await talks(p, 'Start round 2'); await talks(p, 'Start round 3'); await p.getByText('You told it three times').waitFor(); assert.equal(await p.locator('.tape').count(), 3)
  await p.tap1('Finish'); await p.locator('.list li').first().getByText('Finished').waitFor()
  await p.goto(U + '/life'); await p.locator('.list li').first().waitFor(); assert.equal(await p.getByText('Not told yet').count(), 3); await p.locator('.list a').first().click(); await talks(p); await p.getByText('In three months you can tell it again, and hear both.').waitFor()
  await p.goto(U + '/life'); await p.getByText('Tell it again in 90 days').waitFor(); await p.locator('.list a').first().click(); await heading(p, 'Listen back')
})

test('one person\'s story, from the first question to telling it back', async t => {
  const p = await talker(t); await p.goto(U + '/asking'); await p.shot('asking', true); await p.locator('.list a').nth(2).click(); await p.tap1('Go step by step'); await heading(p, 'Ask, listen and record')
  const next = p.getByRole('button', { name: 'Next step' }); assert.ok(await next.isDisabled()); await p.getByLabel(/Who is telling it/).fill('नाना'); await records(p)
  assert.equal(await p.locator('.listen:visible').count(), 0, 'no voice to end up in the recording'); await p.shot('story-recording'); await p.tap1('Stop recording'); await p.getByText('The recording', { exact: true }).waitFor(); await next.click()
  await heading(p, 'Listen to it on your own'); assert.ok(await next.isDisabled(), 'to be heard first'); await plays(p.locator('.look')); await p.tap1('Not clear here'); await p.locator('[data-spot]').waitFor()
  await p.locator('[data-spot] input').fill('गली का नाम'); await p.getByLabel("Something that wasn't clear").fill('कौन सा साल?'); await p.tap1('Add it'); assert.equal(await p.locator('[data-spot]').count(), 2)
  await p.waitForFunction(() => ![...document.querySelectorAll('.bottom button')].at(-1).disabled); await p.shot('story-listening', true); await next.click()
  await heading(p, 'Clear it up together'); await p.getByText('Still to clear up: 2').waitFor(); assert.equal(await p.locator('[data-spot] input').first().inputValue(), 'गली का नाम'); await p.getByRole('button', { name: 'Clear now' }).first().click(); await p.getByText('Still to clear up: 1').waitFor()
  await p.getByRole('link', { name: 'Keep the new words' }).click(); await p.locator('section[data-story-id] details[open]').waitFor(); await p.goBack(); await heading(p, 'Clear it up together'); await next.click()
  await heading(p, 'Find what to ask more about'); await p.getByLabel('Something they mentioned').fill('पुराना पुल'); await p.tap1('Add it'); await next.click()
  // Reloading, or coming back another day, goes on from the same step.
  await heading(p, 'Record more about one thing'); await p.reload(); await heading(p, 'Record more about one thing'); assert.ok(await next.isDisabled()); await records(p); await p.tap1('Stop recording'); await next.click()
  await heading(p, 'Listen to it all again'); assert.equal(await p.locator('.tape').count(), 2); await p.getByRole('heading', { name: 'पुराना पुल' }).waitFor(); await next.click()
  await heading(p, 'Tell them what you understood'); assert.ok(await p.getByRole('button', { name: 'Finish' }).isDisabled()); await p.locator('textarea').fill('उनकी गली नदी के पास थी।'); await p.tap1('Finish'); await heading(p, 'Finished')
  await p.getByRole('link', { name: 'Close' }).click(); await p.getByText("Stories you've been told").waitFor(); await p.getByText('What you learned').waitFor()
  // Both recordings are in the studio, where they can be deleted.
  await p.goto(U + '/studio'); await p.locator('section[data-story-id]').first().waitFor(); assert.equal(await p.locator('section[data-story-id]').count(), 2)
})

test('leaving the page keeps what somebody was telling', async t => {
  const p = await talker(t); await p.goto(U + '/asking?q=day'); await p.tap1('Go step by step'); await records(p); await p.getByRole('link', { name: 'Back' }).click(); await p.waitForURL('**/asking?q=day')
  await p.waitForFunction(() => new Promise(ok => { const o = indexedDB.open('guftagu-private-studio'); o.onsuccess = () => { const r = o.result.transaction('stories').objectStore('stories').count(); r.onsuccess = () => { o.result.close(); ok(r.result === 1) } } }))
  await p.goto(U + '/asking'); await p.getByRole('link', { name: /Step 1 of 7/ }).click(); await p.getByText('The recording', { exact: true }).waitFor()
})

test('a file somebody sent is taken in, and their question can be passed on', async t => {
  const p = await talker(t); await p.addInitScript(() => { navigator.share = async d => { window.shared = d.text } }); await p.goto(U + '/asking?q=food'); await p.tap1('Go step by step'); await p.tap1("They're far away")
  await p.tap1('Send them the question'); assert.match(await p.evaluate(() => window.shared), /घर में सबसे अच्छी[^]*रिकॉर्ड करके/)
  await p.getByLabel('Import a recording').setInputFiles({ name: 'voice.wav', mimeType: 'audio/wav', buffer: wav(2) }); await p.getByText('The recording', { exact: true }).waitFor(); await p.locator('time', { hasText: '/ 0:02' }).waitFor(); await p.tap1('Next step'); await heading(p, 'Listen to it on your own')
})
/** [seconds] of silence. */
function wav(seconds) { const n = 8000 * seconds, b = Buffer.alloc(44 + n, 128); b.write('RIFF', 0); b.writeUInt32LE(36 + n, 4); b.write('WAVEfmt ', 8); b.writeUInt32LE(16, 16); b.writeUInt16LE(1, 20); b.writeUInt16LE(1, 22); b.writeUInt32LE(8000, 24); b.writeUInt32LE(8000, 28); b.writeUInt16LE(1, 32); b.writeUInt16LE(8, 34); b.write('data', 36); b.writeUInt32LE(n, 40); return b }

test('on a laptop the recording stands beside its marks, and stays in sight', async t => {
  const p = await talker(t, LAPTOP); await p.goto(U + '/tell'); await heading(p, 'Tell me about your day'); await p.shot('tell-laptop'); await talks(p); await heading(p, 'Listen back'); await p.shot('told-laptop')
  const [a, b] = await Promise.all(['.look', '.panel >> text=Say one thing better'].map(x => p.locator(x).first().boundingBox())); assert.ok(a.x + a.width <= b.x, 'side by side')
  await p.goto(U + '/asking?q=day'); await p.tap1('Go step by step'); await p.shot('story-laptop'); await records(p); await p.shot('story-recording-laptop'); await p.tap1('Stop recording'); await p.tap1('Next step'); await plays(p.locator('.look'))
  for (const w of ['एक', 'दो', 'तीन', 'चार', 'पाँच', 'छह']) { await p.getByLabel("Something that wasn't clear").fill(w); await p.tap1('Add it') }
  await p.shot('story-listening-laptop'); await p.evaluate(() => scrollTo(0, 1e6)); assert.ok(await inSight(p.getByRole('button', { name: 'Not clear here' })), 'the button to mark with is still there')
})

test('no Latin letters in No English, and everything fits a small phone with large text', async t => {
  const p = await person(t, SMALL); await speaks(p); await p.goto(U); await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  const look = async (path, name) => { if (path) await p.goto(U + path); await p.locator('h1').first().waitFor(); await p.locator('main > *').first().waitFor(); assert.deepEqual(await latin(p), [], name); await large(p); await fits(p, name) }
  for (const [path, name] of [['/tell', 'tell'], ['/topics', 'topics'], ['/topics?n=0', 'topic'], ['/life', 'life'], ['/told', 'told'], ['/asking', 'asking'], ['/asking?q=life', 'ask'], ['/askmore', 'askmore']]) await look(path, name)
  await p.goto(U + '/tell'); await p.locator('.bottom button').click(); await p.locator('.clock', { hasText: '0:01' }).waitFor(); await p.locator('.bottom button').click(); await p.waitForURL('**/told?n=1'); await look('', 'told one')
  await look('/sentences', 'recordings to go through'); await look('/sentences?n=1', 'sentence by sentence'); await p.locator('.bottom button').click(); await p.waitForFunction(() => document.querySelectorAll('.bottom button').length === 2); await look('', 'a sentence'); await p.locator('.bottom .edge').click(); await p.locator('textarea').first().waitFor(); await look('', 'another way')
  await p.goto(U + '/asking?q=life'); await p.locator('.panel.soft .tonal').last().click(); await p.waitForURL('**/asking?story=1'); await look('', 'story')
  await p.locator('[data-recorder] > button').last().click(); await p.locator('.bottom .main').click()
  for (const step of ['listen', 'clear', 'find']) { await look('', step); await p.locator('.bottom .main').click() }
})

test('a place tapped in a story goes on the list, and its answer opens more', async t => {
  const p = await talker(t); await p.goto(U + '/askmore'); await p.getByText(/^Nothing here yet/).waitFor()
  await p.goto(U + '/asking?q=day'); await p.tap1('Go step by step'); await records(p); await p.tap1('Stop recording'); await p.getByText('The recording', { exact: true }).waitFor()
  // Straight from the studio's own player.
  await p.goto(U + '/studio'); const add = p.getByRole('button', { name: 'Ask more about this' }); await add.waitFor(); assert.ok(await add.isDisabled(), 'nothing heard yet')
  await p.locator('audio').evaluate(a => { a.muted = true; return a.play() }); await p.waitForFunction(() => document.querySelector('audio').currentTime > .4); await add.click(); await p.getByText('On your list from this recording: 1').waitFor()
  await p.goto(U + '/recordings'); await p.getByRole('link', { name: /^What to ask more about/ }).click(); await heading(p, 'What to ask more about'); await p.getByText('Do this next').waitFor(); await p.shot('askmore'); await p.locator('.list a').click()
  await heading(p, 'Ask more about this'); await p.locator('[data-spot] input').fill('पुराना पुल'); await p.shot('ask-line', true); await records(p); await p.tap1('Stop recording')
  const clear = p.getByRole('button', { name: "It's all clear now" }); await clear.waitFor(); await plays(p.locator('.look')); await p.tap1('Not clear here'); await p.getByText('Still to clear up: 1').waitFor(); assert.ok(await clear.isDisabled()); await p.shot('ask-clear', true)
  await p.getByRole('button', { name: 'Clear now', exact: true }).click(); await clear.click(); await p.tap1("That's all of them"); await p.reload()
  await p.getByLabel('Something they mentioned').fill('नाव'); await p.tap1('Add it'); await p.tap1("I've looked all through it"); assert.equal(await p.locator('.tape').count(), 2, 'both to hear again'); await p.getByText('What this one opened').waitFor()
  await p.tap1('Step before'); await p.tap1("I've looked all through it"); await p.tap1("I've heard it again"); await p.getByRole('link', { name: 'Close' }).click()
  await p.getByRole('heading', { name: 'Finished' }).waitFor(); assert.deepEqual(await p.locator('.list b[dir]').allTextContents(), ['नाव', 'पुराना पुल']); await p.getByText('From: पुराना पुल').waitFor(); await p.shot('askmore-two', true)
  // The recording says where it came from, and a line can be taken off.
  await p.goto(U + '/studio'); await p.getByRole('link', { name: /^This came from another story/ }).waitFor()
  await p.goto(U + '/askmore'); await p.locator('.list a').first().click(); await p.tap1('Take it off the list'); await p.tap1('Remove'); await heading(p, 'What to ask more about'); await p.waitForFunction(() => document.querySelectorAll('.list a').length === 1)
})
