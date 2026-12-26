// Goes through a first reading lesson as someone who reads neither script. See web.test.mjs.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { SMALL, person, speaks, dumb, inSight, large, early, announced, share, latin, begin, TOP, U } from './people.mjs'

const saved = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')))

for (const [script, name] of [['deva', 'देवनागरी'], ['script', 'نستعلیق']]) test(`a first ${script} lesson, on a small phone, goes into the backup`, async t => {
  const p = await person(t, SMALL); await begin(p); await p.goto(U); await p.getByRole('link', { name: /^Reading/ }).click(); await p.waitForURL('**/reading')
  await p.getByRole('button', { name }).click(); await p.getByRole('link', { name: /^1\. / }).click(); await p.waitForURL(`**/reading/${script}-0`); await p.getByRole('button', { name: 'Start reading' }).waitFor(); await p.shot(`200-${script}-letters`, true)
  // Picking the first answer every time misses many, and each missed one comes back until it's right.
  await start(p); let asked = 0
  while (await p.locator('.choice, .letter').count()) {
    if (await p.locator('.letter').count()) await spell(p)
    else { await p.locator('.choice').first().click(); assert.equal(await p.locator('.choice.right').count(), 1); if (!asked++) await p.shot(`201-${script}-answered`, true) }
    assert.ok(asked++ < 500); await p.locator('.bottom button').click()
  }
  await p.getByText(/^Finished, with \d+ to look at again$/).waitFor(); await p.shot(`202-${script}-end`, true)
  const s = await saved(p); assert.ok(s.finished[`${script}:0`] > 0, 'as the Android app keeps it'); assert.ok(Object.keys(s.misses).length > 0); assert.ok(Object.keys(s.memory).some(k => k.endsWith(':R')))
  await p.getByRole('link', { name: 'Finish' }).click(); await p.waitForURL('**/reading'); await p.getByRole('button', { name }).click(); await p.getByRole('link', { name: /^1\. .*Done/ }).waitFor()
})

/** Starts the reading, and leaves out the writing of new letters if the lesson opens with it. */
async function start(p) {
  await p.locator('.bottom button.main').click(); await p.locator('.pad, .choice, .letter').first().waitFor()
  if (await p.locator('.pad').count()) await p.locator('.bottom .skip').click()
}
/** Spells the word asked for by trying the tiles, wrong ones and all. It remembers what went in, so that a word which comes back is spelt right. */
async function spell(p) {
  const next = p.locator('.bottom button.main'), tiles = p.locator('.letter'), word = await p.locator('.panel .plain').innerText(), known = (p.spelt ??= {})[word] ??= []
  for (let at = 0, i = 0, n = 0; await next.isDisabled(); n++) {
    assert.ok(n < 100); const texts = await tiles.allInnerTexts(), tile = at < known.length ? texts.indexOf(known[at]) : i
    await tiles.nth(tile).click(); if (await tiles.count() < texts.length) { known[at++] = texts[tile]; i = 0 } else i++
  }
}
/** Answers until a word is to be spelt. */
async function spelling(p) { await start(p); for (let n = 0; !await p.locator('.letter').count(); n++) { assert.ok(n < 300); await p.locator('.choice').first().click(); await p.locator('.bottom button').click() } }

for (const [script, file] of [['deva', 'devanagari'], ['script', 'script']]) test(`a ${script} word is spelt from its letters, on a small phone, and the answer is kept`, async t => {
  // The first lesson's words, by what they sound like.
  const words = readFileSync(join(TOP, `app/src/main/assets/languages/ur/${file}.txt`), 'utf8').split(/^# /m)[1].trim().split('\n').at(-1).split('|').map(w => w.trim().split(','))
  const by = Object.fromEntries(words.map(w => [w[2], w.find(x => (script === 'deva' ? /[\u0900-\u097F]/ : /[\u0600-\u06FF]/).test(x))]))
  const p = await person(t, SMALL); await begin(p); await p.goto(`${U}/reading/${script}-0`); await spelling(p)
  const tiles = p.locator('.letter'), next = p.locator('.bottom button.main'), built = p.locator('.built'), word = async () => by[await p.locator('.panel .plain').innerText()]
  const texts = async () => (await tiles.allInnerTexts()).map(x => x.replace('◌', ''))
  /** The tile that goes on from what is built. */
  const right = async target => { const rest = target.slice((await built.innerText()).replace('…', '').length), all = await texts(); return tiles.nth(all.indexOf(all.filter(x => rest.startsWith(x)).sort((a, b) => b.length - a.length)[0])) }
  const misses = async w => (await saved(p)).misses[w] ?? 0
  // A wrong tile stays, and a slip counts against the word.
  const first = await word(), before = await misses(first), count = await tiles.count(); assert.ok(first && count > 2); assert.equal(await next.isDisabled(), true)
  await tiles.nth((await texts()).findIndex(x => !first.startsWith(x))).click(); await p.getByText('Not that one yet. Listen for the next sound.').waitFor(); assert.equal(await tiles.count(), count); assert.equal(await built.innerText(), '…')
  while (await next.isDisabled()) await (await right(first)).click()
  assert.equal(await built.innerText(), first); assert.equal(await misses(first), before + 2); await p.locator('.part .panel').waitFor(); await p.shot(`203-${script}-spelt`, true)
  /** Goes on to the next word to be spelt, answering what's asked in between. */
  const onward = async () => { await next.click(); for (let n = 0; ; n++) { assert.ok(n < 100); await p.locator('.choice:not([aria-disabled]), .letter:enabled').first().waitFor(); if (await tiles.count()) return; await p.locator('.choice').first().click(); await next.click() } }
  // The one with a slip comes back, before the next word or after it.
  let back = false; await onward()
  while (await word() === first) { back = true; await spell(p); await onward() }
  // Without a slip, a word counts for itself.
  const second = await word(), was = await misses(second)
  while (await next.isDisabled()) await (await right(second)).click()
  assert.equal(await misses(second), Math.max(was - 1, 0)); assert.equal(await p.locator('.part .panel').count(), 0); assert.ok((await saved(p)).memory[`${second}:R`])
  for (let n = 0; !back; n++) { assert.ok(n < 8, 'it is spelt again'); await onward(); if (await word() === first) back = true; else await spell(p) }
})

test('the lessons after the street ones open and their words are spelt, on a small phone', async t => {
  const p = await person(t, SMALL); await begin(p)
  for (const [lesson, title] of [[12, 'The silent a inside a word'], [13, 'Ah that sounds like eh'], [14, 'Signs across India']]) {
    await p.goto(`${U}/reading/deva-${lesson}`); await p.getByRole('button', { name: 'Start reading' }).waitFor(); await p.getByText(title).first().waitFor()
    await spelling(p); await spell(p); assert.equal(await p.locator('.bottom button.main').isDisabled(), false)
  }
})

/** Chance that comes out the same each time for one [seed], so that a lesson can be opened again just as it was. */
const seeded = (p, seed) => p.addInitScript(seed => { let a = seed; Math.random = () => (a = a * 48271 % 2147483647) / 2147483647 }, seed)

for (const [script, lesson, word, sound, letter] of [['deva', 11, 'टिकट घर', 'tikat ghar', 'ट'], ['script', 10, 'بڑا امام باڑہ', 'bada imaambaada', 'ا']]) test(`either of two ${script} tiles that look the same is right`, async t => {
  /** Opens the lesson and answers until the word is to be spelt, or says that this [seed] doesn't ask for it. */
  async function open(seed) {
    const p = await person(t, SMALL); await seeded(p, seed); await begin(p); await p.goto(`${U}/reading/${script}-${lesson}`); await start(p)
    for (let n = 0; n < 300; n++) {
      await p.locator('.choice:not([aria-disabled]), .letter:enabled, .bottom a').first().waitFor()
      if (await p.locator('.letter').count()) { if (await p.locator('.panel .plain').innerText() === sound) return p; await spell(p) }
      else if (await p.locator('.choice').count()) await p.locator('.choice').first().click()
      else return null
      await p.locator('.bottom button').click()
    }
  }
  let seed = 1, p; while (!(p = await open(seed))) assert.ok(++seed < 40, 'the word is asked for')
  // One of the letters that stands before the space, and also elsewhere.
  for (let which = 0, twins = 2; which < twins; which++) {
    if (which) p = await open(seed)
    const tiles = p.locator('.letter'), built = p.locator('.built'), next = p.locator('.bottom button.main'); let tried = false
    const misses = async () => (await saved(p)).misses[word] ?? 0, before = await misses()
    while (await next.isDisabled()) {
      const done = (await built.textContent()).replace('…', ''), rest = word.slice(done.length).trimStart(), faces = (await tiles.allInnerTexts()).map(x => x.replace('◌', ''))
      const face = faces.filter(x => rest.startsWith(x)).sort((a, b) => b.length - a.length)[0], same = faces.flatMap((x, i) => x === face ? [i] : [])
      const test = !tried && face === letter && same.length > 1
      if (test) { tried = true; twins = same.length }
      await tiles.nth(same[test ? which : 0]).click(); assert.equal(await tiles.count(), faces.length - 1, `tile ${same[test ? which : 0]} of ${faces.join(' ')} goes on from "${done}"`)
    }
    assert.ok(tried); assert.equal(await built.textContent(), word); assert.equal(await misses(), Math.max(before - 1, 0))
  }
})

for (const [script, name, own, other] of [['deva', 'देवनागरी', /[\u0900-\u097F]/, 'hi'], ['script', 'نستعلیق', /[\u0600-\u06FF]/, 'ur']]) test(`whole ${script} lines are read three times, on a small phone, and finishing is saved`, async t => {
  const p = await person(t, SMALL); await p.clock.install(); await speaks(p); await begin(p); await p.goto(U + '/reading'); await p.getByRole('button', { name }).click()
  const card = p.getByRole('link', { name: /^Read whole lines/ }); await card.getByText("Four short lines. After more lessons they'll use only letters you've met.").waitFor()
  await card.click(); await p.waitForURL(`**/reading/lines-${script}`)
  const line = p.locator('.panel .line'), checks = p.locator('.checks'), times = p.locator('.times'), next = () => p.tap1('Next line')
  await line.waitFor(); assert.match(await line.innerText(), own); assert.equal(await line.getAttribute('lang'), other); assert.equal(await checks.count(), 0); await p.shot(`204-${script}-line`, true)
  await p.clock.fastForward(5000); await p.tap1('Check'); assert.equal(await times.innerText(), '0:05')
  // What checks it is in the other letters: here, those of someone who reads neither.
  assert.match(await checks.innerText(), /[a-z]/); assert.doesNotMatch(await checks.innerText(), own); await p.getByRole('button', { name: 'Listen' }).click()
  await p.waitForFunction(() => window.said.length > 1); await p.shot(`205-${script}-checked`, true)
  await p.tap1('Read it again'); await p.tap1("I've read it"); await p.tap1('Read it again'); await p.clock.fastForward(2000); await p.tap1("I've read it")
  assert.match(await times.innerText(), /^0:05 → 0:0\d → 0:02$/); assert.equal(await p.getByRole('button', { name: 'Read it again' }).count(), 0); await next()
  // A line left before the third reading isn't compared.
  await p.clock.fastForward(30000); await p.tap1('Check'); await next()
  for (let n = 2; n < 4; n++) { await p.tap1('Check'); await next() }
  await p.getByText('Lines read: 4').waitFor(); await p.getByText('First reading 0:05, last reading 0:02').waitFor(); await p.shot(`206-${script}-lines-end`, true)
  const s = await saved(p); assert.ok(s.finished[`lines:${script}`] > 0, 'as the Android app keeps it'); assert.ok(Object.values(s.days).some(d => d.s >= 37), 'the time counts')
  await p.getByRole('link', { name: 'Finish' }).click(); await p.waitForURL('**/reading'); await p.getByRole('button', { name }).click(); await p.getByRole('link', { name: /^Read whole lines.*Done/ }).waitFor()
  // Once the letters are met, the lines are made only of those.
  await p.evaluate(script => { const s = JSON.parse(localStorage.getItem('guftagu-progress')); for (let i = 0; i < 30; i++) s.finished[`${script}:${i}`] = 1; localStorage.setItem('guftagu-progress', JSON.stringify(s)) }, script)
  await p.reload(); await p.getByRole('button', { name }).click(); await p.getByText("Four lines made only of letters you've met").waitFor()
})

test('whole lines can be read by keyboard, with no voice', async t => {
  const p = await person(t, SMALL); await begin(p); await p.goto(U + '/reading/lines-deva'); await p.getByRole('button', { name: 'Check' }).focus()
  const at = () => p.evaluate(() => document.activeElement.matches('.bottom button.main') ? document.activeElement.textContent : document.activeElement.tagName)
  await p.keyboard.press('Enter'); assert.equal(await at(), 'Read it again'); assert.equal(await p.getByRole('button', { name: 'Listen' }).count(), 0); await p.locator('.panel .line').waitFor(); await p.locator('.checks').waitFor()
  await p.keyboard.press('Enter'); assert.equal(await at(), 'H1')
  await p.getByRole('button', { name: "I've read it" }).focus(); await p.keyboard.press('Enter'); assert.equal(await at(), 'Read it again')
})

test('a word can be spelt by keyboard', async t => {
  const p = await person(t, SMALL); await begin(p); await p.goto(U + '/reading/deva-0'); await spelling(p)
  await p.locator('.letter').first().focus()
  for (let n = 0; await p.locator('.bottom button.main').isDisabled(); n++) { assert.ok(n < 100); if (!await p.evaluate(() => document.activeElement.matches('.letter'))) await p.locator('.letter').first().focus(); const before = await p.locator('.letter').count(); await p.keyboard.press('Enter')
    if (await p.locator('.letter').count() === before) await p.keyboard.press('Tab'); else assert.ok(await p.evaluate(() => document.activeElement.matches('.letter, .bottom button.main')), 'focus stays in the question') }
})

test('a reading lesson has no Latin letters for someone who wants no English', async t => {
  const p = await person(t, SMALL); await p.goto(U); await p.tap1('हिन्दी'); await p.locator('.pick').first().click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*'); await p.locator('.play').first().waitFor()
  for (const script of ['deva', 'script']) {
    await p.goto(`${U}/reading/${script}-0`); const main = p.locator('.bottom button.main'); await main.waitFor(); assert.deepEqual(await latin(p), []); await main.click()
    for (let stage = 0; stage < 2; stage++) { await p.locator('.pad canvas').waitFor(); assert.deepEqual(await latin(p), []); await draw(p); assert.deepEqual(await latin(p), []); await main.click() }
    assert.deepEqual(await latin(p), [])
  }
  await p.locator('.bottom button.main').click(); await p.locator('.bottom .skip').click(); await p.locator('.choice').first().click(); assert.deepEqual(await latin(p), [])
  await p.locator('.bottom button').click(); while (!await p.locator('.letter').count()) { await p.locator('.choice').first().click(); await p.locator('.bottom button').click() }
  assert.deepEqual(await latin(p), []); await spell(p); assert.deepEqual(await latin(p), [])
  for (const script of ['deva', 'script']) {
    await p.goto(`${U}/reading/lines-${script}`); const main = p.locator('.bottom button.main'); await main.waitFor(); assert.deepEqual(await latin(p), [])
    await main.click(); await p.locator('.checks').waitFor(); assert.deepEqual(await latin(p), [])
    for (let n = 0; !await p.locator('.bottom a').count(); n++) { assert.ok(n < 30); await main.click() }
    assert.deepEqual(await latin(p), [])
  }
})

/** Scrolls to where nothing lies over it. */
const centred = found => found.evaluate(e => e.scrollIntoView({ block: 'center' }))
/** Draws a line across the writing pad with the mouse, between places given as parts of its width and height. */
async function draw(p, from = [0.3, 0.3], to = [0.7, 0.7]) {
  const pad = p.locator('.pad canvas'); await centred(pad); const r = await pad.boundingBox(), at = ([x, y]) => [r.x + x * r.width, r.y + y * r.height]
  await p.mouse.move(...at(from)); await p.mouse.down(); await p.mouse.move(...at(to), { steps: 5 }); await p.mouse.up()
}
/** Whether there is ink at a place on the pad, given from its middle and its top. With no place, whether there is any. */
const inked = (p, x, y) => p.locator('.pad canvas').evaluate((c, [x, y]) => {
  const g = c.getContext('2d'), k = c.width / c.clientWidth
  if (x == null) return g.getImageData(0, 0, c.width, c.height).data.some((v, i) => i % 4 === 3 && v > 0)
  return g.getImageData(Math.round((c.clientWidth / 2 + x) * k), Math.round(y * k), 1, 1).data[3] > 0
}, [x, y])
/** A finger on the pad at [points], given from its middle and its top. */
async function finger(p, points) {
  const r = await p.locator('.pad canvas').boundingBox(), cdp = await p.context().newCDPSession(p)
  const touch = (type, xy) => cdp.send('Input.dispatchTouchEvent', { type, touchPoints: xy ? [{ x: r.x + r.width / 2 + xy[0], y: r.y + xy[1] }] : [] })
  await touch('touchStart', points[0]); for (const xy of points.slice(1)) await touch('touchMove', xy); await touch('touchEnd'); await cdp.detach()
}

for (const [script, urdu, hint] of [['deva', false, 'Write from left to right, and draw the line on top last.'], ['script', true, 'Write from right to left, and add the dots last.']]) test(`a new ${script} letter is written by hand, on a small phone`, async t => {
  const p = await person(t, SMALL); await begin(p); await p.goto(`${U}/reading/${script}-0`); await p.getByRole('button', { name: 'Start reading' }).waitFor(); const letters = await p.locator('.page > .panel > .face:not(.small)').allInnerTexts(); await p.tap1('Start reading')
  const pad = p.getByRole('img', { name: 'Writing area' }), model = p.locator('.pad .model'), main = p.locator('.bottom button.main'), clear = p.getByRole('button', { name: 'Clear' }), skip = p.getByRole('button', { name: 'Skip writing' }), again = p.getByRole('button', { name: 'Write it again' })
  const progress = () => p.locator('progress').getAttribute('value').then(Number), focused = () => p.evaluate(() => document.activeElement.getAttribute('aria-label') || document.activeElement.textContent)
  // Traced over the model, which is all inside the pad.
  await p.getByText('Trace it with your finger, saying its sound').waitFor(); await p.getByText(hint).waitFor(); await pad.waitFor(); assert.equal(await model.innerText(), letters[0]); assert.equal(await model.getAttribute('lang'), urdu ? 'ur' : 'hi')
  const inside = await model.evaluate(e => { const a = e.getBoundingClientRect(), b = e.parentElement.getBoundingClientRect(); return a.top >= b.top && a.bottom <= b.bottom && a.left >= b.left && a.right <= b.right }); assert.ok(inside)
  assert.equal(await main.innerText(), 'Now from memory'); assert.equal(await main.isDisabled(), true); assert.equal(await clear.count(), 0); assert.equal(await again.count(), 0)
  // A tap leaves a dot, and a finger that moves draws where it goes without scrolling the page.
  await centred(pad); await finger(p, [[-60, 60]]); assert.ok(await inked(p, -60, 60)); assert.equal(await inked(p, 40, 200), false); assert.equal(await main.isDisabled(), false)
  const y = await p.evaluate(() => scrollY); await finger(p, [[40, 250], [40, 200], [40, 150], [40, 100]]); assert.ok(await inked(p, 40, 175)); assert.equal(await p.evaluate(() => scrollY), y); await p.shot(`207-${script}-trace`, true)
  const tall = (await pad.boundingBox()).height
  // Turned on its side, the writing keeps its place over the letter, and new strokes are still under the finger.
  await p.setViewportSize({ width: 568, height: 320 }); await p.waitForFunction(() => { const c = document.querySelector('.pad canvas'); return c.width === c.clientWidth * devicePixelRatio })
  const turned = await pad.boundingBox(), smaller = turned.height / tall; assert.ok(smaller < 1, 'the pad leaves room on a low screen'); assert.ok(await inked(p, 40 * smaller, 175 * smaller)); await draw(p, [0.9, 0.5], [0.9, 0.6]); assert.ok(await inked(p, 0.4 * turned.width, 0.55 * turned.height)); await p.setViewportSize(SMALL.viewport)
  await clear.focus(); await p.keyboard.press('Enter'); assert.equal(await inked(p), false); assert.equal(await main.isDisabled(), true); assert.equal(await clear.count(), 0); assert.equal(await focused(), 'Writing area')
  // From memory, with no model.
  await draw(p); await main.click(); await p.getByText('Write it from memory').waitFor(); assert.equal(await model.count(), 0); assert.equal(await inked(p), false); assert.equal(await main.innerText(), 'Compare'); assert.equal(await main.isDisabled(), true); assert.equal(await focused(), 'Writing area')
  await draw(p); await main.click(); await p.getByText('How close is it?').waitFor(); assert.equal(await model.innerText(), letters[0]); assert.ok(await inked(p)); assert.equal(await main.innerText(), 'Next'); assert.equal(await focused(), 'Next'); assert.equal(await clear.count(), 0); assert.equal(await skip.count(), 0); await p.shot(`208-${script}-compare`, true)
  await draw(p, [0.1, 0.1], [0.2, 0.1]); assert.equal(await inked(p, -0.35 * (await pad.boundingBox()).width, 30), false, 'nothing more is drawn')
  await again.click(); await p.getByText('Trace it with your finger, saying its sound').waitFor(); assert.equal(await inked(p), false); assert.equal(await main.isDisabled(), true)
  // On to the next letter, and then past the rest.
  for (let stage = 0; stage < 2; stage++) { await draw(p); await main.click() }
  const before = await progress(); await main.click(); await p.getByText('Trace it with your finger, saying its sound').waitFor(); assert.equal(await model.innerText(), letters[1]); assert.ok(await progress() > before)
  await skip.focus(); await p.keyboard.press('Enter'); await p.locator('.choice').first().waitFor()
  assert.deepEqual(await saved(p).then(s => [s?.misses ?? {}, s?.memory ?? {}]), [{}, {}], 'writing is not marked')
  for (let n = 0; !await p.locator('.bottom a').count(); n++) { assert.ok(n < 300); if (await p.locator('.letter').count()) await spell(p); else await p.locator('.choice').first().click(); await p.locator('.bottom button').click(); assert.equal(await p.locator('.pad').count(), 0) }
})

const ONLINE = /voice works online/, SILENT = "The voice didn't play. You can read it instead."
/** Opens the first lesson with stand-in [voices], on a clock that can be wound on. */
async function lesson(t, voices) { const p = await person(t, SMALL); await p.clock.install(); await speaks(p, voices); await begin(p); await p.goto(U + '/reading/deva-0'); await p.getByRole('button', { name: 'Start reading' }).waitFor(); return p }
/** Answers until the lesson asks which word was heard. */
async function listening(p) { await start(p); for (let n = 0; !await p.getByText('Which one did you hear?').count(); n++) { assert.ok(n < 300); await p.locator('.choice').first().click(); await p.locator('.bottom button').click() } }

test('a lesson read by a voice that works online says so', async t => {
  const p = await lesson(t, [['Far', 'hi-IN', false]]); await p.getByText(ONLINE).waitFor(); await start(p); await p.locator('.choice').first().waitFor(); await p.getByText(ONLINE).waitFor()
  const q = await lesson(t, [['Lekha', 'hi-IN', true]]); assert.equal(await q.getByText(ONLINE).isVisible(), false)
  // A voice on the device that fails gives way to the online one, and the lesson says so then.
  const r = await lesson(t, [['Dumb', 'hi-IN', true, true], ['Far', 'hi-IN', false]]); assert.equal(await r.getByText(ONLINE).isVisible(), false); await r.getByRole('button', { name: 'Listen' }).first().click(); await r.getByText(ONLINE).waitFor()
})

test('a listening question whose voice never starts shows the sound instead', async t => {
  const p = await lesson(t, [['Mute', 'hi-IN', true, 'mute']]); await listening(p); const choices = await p.locator('.choice').allInnerTexts()
  await p.clock.runFor(9000); await p.getByText('Which one is this?').waitFor(); await p.getByText(SILENT).waitFor(); assert.equal(await p.getByRole('button', { name: 'Listen' }).count(), 0); assert.equal(await p.locator('.panel .face').count(), 1)
  assert.deepEqual(await p.locator('.choice').allInnerTexts(), choices, 'the answers stay where they were')
})

test('a Listen button whose voice never starts gives way to a note', async t => {
  const p = await lesson(t, [['Mute', 'hi-IN', true, 'mute']]); await p.getByRole('button', { name: 'Listen' }).first().click(); await p.clock.runFor(9000); await p.locator('.bottom').getByText(SILENT).waitFor(); assert.equal(await p.getByRole('button', { name: 'Listen' }).count(), 0)
})

/** Answers questions, with the first choice each time, until [done]. */
async function answer(p, done) { for (let n = 0; ; n++) { assert.ok(n < 300); await p.locator('.choice').first().click(); if (await done()) return; await p.locator('.bottom button').click() } }
const said = (p, voice) => p.evaluate(v => window.said.filter(s => !v || s[0] === v).length, voice)
/** Sees that the note about the online voice can be seen before anything is sent to it, and that a tap on [listen] then does. */
async function toldThenPlays(p, listen) {
  const note = p.getByText(ONLINE); await note.waitFor(); assert.ok(await inSight(note), 'the note is in sight'); assert.equal(await said(p, 'Far'), 0, 'nothing is sent before that is said')
  assert.ok(await inSight(p.getByText(SILENT)), 'so is that the voice did not play')
  await listen.click(); await p.waitForFunction(() => window.said.some(s => s[0] === 'Far'))
}
const BOTH = [['Lekha', 'hi-IN', true], ['Far', 'hi-IN', false]]

test('a voice that fails after an answer, on a question that is not for the ear, breaks nothing', async t => {
  const p = await lesson(t, [['Dumb', 'hi-IN', true, true]]); await start(p); await answer(p, async () => await said(p) > 0)
  await p.getByText(SILENT).waitFor(); assert.ok(await inSight(p.getByText(SILENT))); await p.locator('.bottom button').click(); await p.locator('.choice:not([aria-disabled])').first().waitFor()
})

test('at the foot of a long first page, that only an online voice is left is said where it can be seen', async t => {
  const p = await lesson(t, [['Dumb', 'hi-IN', true, true], ['Far', 'hi-IN', false]]), listen = p.getByRole('button', { name: 'Listen' }).last()
  await listen.click(); await toldThenPlays(p, listen)
})

test('under a wrong answer, too, that is said where it can be seen', async t => {
  const p = await lesson(t, BOTH), listen = p.locator('.part').getByRole('button', { name: 'Listen' }); await start(p); await answer(p, async () => await listen.count() > 0)
  await dumb(p); await listen.click(); await toldThenPlays(p, listen)
})

test('a listening question keeps its Listen button while an online voice can still play it', async t => {
  const p = await lesson(t, BOTH); await listening(p); await dumb(p); const listen = p.locator('.panel .listen'); await listen.click()
  await p.getByText(ONLINE).waitFor(); assert.equal(await p.getByText('Which one did you hear?').count(), 1); assert.equal(await p.locator('.panel .face').count(), 0); await toldThenPlays(p, listen)
})

test('back online after the voice on the device failed, a lesson still says so before it sends anything', async t => {
  const p = await lesson(t, [['Dumb', 'hi-IN', true, true], ['Far', 'hi-IN', false]]); await p.context().setOffline(true); await start(p)
  await answer(p, async () => await said(p) > 0); await p.getByText(SILENT).waitFor(); await p.locator('.bottom button').click(); await p.context().setOffline(false)
  await p.locator('.choice').first().click(); await p.clock.runFor(1000)
  // Only a question with a word to read says anything. After one without, the next opens with the note, before an answer there can send anything.
  if (!await p.getByText(ONLINE).isVisible()) { await p.locator('.bottom button').click(); await p.getByText(ONLINE).waitFor() }
  assert.equal(await said(p, 'Far'), 0); assert.ok(await inSight(p.getByText(ONLINE)))
})

test('that the voice failed, and that only an online one is left, is read out in a lesson', async t => {
  const p = await lesson(t, [['Dumb', 'hi-IN', true, true], ['Far', 'hi-IN', false]]); await early(p)
  await p.getByRole('button', { name: 'Listen' }).first().click(); await announced(p, ONLINE); await announced(p, SILENT)
})

test('with large text, the notes leave room to tap Listen again, at the start and at a question', async t => {
  const p = await lesson(t, BOTH), listen = p.getByRole('button', { name: 'Listen' }).first(); await large(p); await dumb(p)
  await listen.click(); await p.getByText(ONLINE).waitFor(); assert.ok(await share(p.locator('.bottom')) < 0.65)
  assert.equal(await said(p, 'Far'), 0); await listen.click({ timeout: 5000 }); await p.waitForFunction(() => window.said.some(s => s[0] === 'Far'))
  const q = await lesson(t, BOTH); await large(q); await listening(q); await dumb(q); const again = q.locator('.panel .listen')
  await again.click(); await q.getByText(ONLINE).waitFor(); assert.ok(await share(q.locator('.bottom')) < 0.65)
  await again.click({ timeout: 5000 }); await q.waitForFunction(() => window.said.some(s => s[0] === 'Far')); await q.locator('.choice').first().click({ timeout: 5000 })
})

test('with large text, that the last voice failed is in sight when the Listen buttons go', async t => {
  const p = await lesson(t, [['Dumb', 'hi-IN', true, true], ['Far', 'hi-IN', false, true]]), listen = p.getByRole('button', { name: 'Listen' })
  await large(p); await listen.first().click(); await p.getByText(ONLINE).waitFor(); await listen.first().click()
  await p.waitForFunction(() => !document.querySelector('.listen')); assert.ok(await inSight(p.getByText(SILENT)))
})
