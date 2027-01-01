import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, person, speaks, latin, begin, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }
const heading = p => p.locator('main h2').first()
const shots = p => p.locator('.deeds img').evaluateAll(l => l.map(i => /art-(do_[a-z_]+)/.exec(i.getAttribute('src'))[1]))
const said = p => p.evaluate(() => window.said.map(s => s[1]))
const tap = (p, name) => p.getByRole('button', { name, exact: true }).click()

/** Taps through a routine. Says what was asked at each step, and whether its picture came with it. */
async function through(p, title) {
  const steps = []
  for (let n = 0; n < 200; n++) {
    const now = await heading(p).innerText()
    if (now.startsWith('You did')) return steps
    steps.push([(await said(p)).at(-1), now === title])
    await tap(p, 'Next')
  }
  assert.fail('the routine never ended')
}

test('commands are done alone: the voice, time to move, and then the picture', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/practise/ear')
  await p.getByRole('link', { name: /Hear it and do it/ }).click(); await p.waitForURL('**/do')
  await p.clock.install()
  await p.getByRole('link', { name: /Up, down and around/ }).click(); await p.waitForURL('**/do/body')
  await p.getByText('A chair, and room for a few steps').waitFor()
  assert.deepEqual(await said(p), [], 'nothing is said before they are ready')
  const showing = 'Listen, watch, and do the same'
  await tap(p, 'Start'); assert.equal(await heading(p).innerText(), showing); assert.deepEqual(await shots(p), ['do_stand'])
  // Nobody touches it: the second comes by itself, and then one is asked for without a picture.
  await p.clock.runFor(4000); assert.deepEqual(await said(p), ['उठिए'], 'too soon to have stood up')
  await p.clock.runFor(2500); assert.deepEqual(await said(p), ['उठिए', 'बैठिए']); assert.deepEqual(await shots(p), ['do_sit'])
  await p.clock.runFor(6000); assert.equal(await heading(p).innerText(), 'Listen, and do it.'); assert.deepEqual(await shots(p), [])
  assert.equal(await p.getByText('उठिए').count(), 0, 'no words, since there is a voice')
  await p.clock.runFor(5000); assert.equal(await heading(p).innerText(), 'This is what it was'); assert.deepEqual(await shots(p), ['do_stand'])
  // One they didn't know is shown again.
  await tap(p, 'Not yet'); assert.equal(await heading(p).innerText(), showing); assert.deepEqual(await shots(p), ['do_stand'])
  await tap(p, 'Pause'); const count = (await said(p)).length
  await p.clock.runFor(60000); assert.equal((await said(p)).length, count, 'nothing goes on while it is paused')
  await tap(p, 'Carry on'); assert.equal((await said(p)).length, count + 1)
  const steps = await through(p, showing)
  assert.equal(steps.filter(([, shown]) => shown).length, 7, 'the one missed, and six that joined one at a time')
  await p.getByRole('heading', { name: 'You did 7 of 8 by ear' }).waitFor()
  assert.ok(await p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')).finished['do:body']) > 0, 'the routine is kept')
  await tap(p, 'Show the words'); await p.getByText('ताली बजाइए').first().waitFor()
})

test('what is not to be done has a cross over it, and pictures come in the order of doing', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/do/dont'); await tap(p, 'Start')
  assert.deepEqual(await shots(p), ['do_stand', 'do_walk']); assert.equal(await p.locator('.deeds .not').count(), 1)
  await p.getByRole('img', { name: 'Picture 2: not this' }).waitFor()
})

test('without a voice the words are there to read', async t => {
  const p = await person(t, SCREEN); await speaks(p, []); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/do/body'); await tap(p, 'Start'); await p.getByText('उठिए').first().waitFor()
})

test('commands have no Latin text in No English mode', async t => {
  const p = await person(t, SCREEN); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click()
  await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  await p.goto(U + '/do'); await p.locator('main .card').first().waitFor(); assert.deepEqual(await latin(p), [], '/do')
  for (const id of ['body', 'room', 'dont']) {
    await p.goto(U + '/do/' + id); await p.locator('.bottom button').waitFor(); assert.deepEqual(await latin(p), [], id)
    await p.locator('.bottom button').click(); await p.locator('.deeds').waitFor(); assert.deepEqual(await latin(p), [], id + ' begun')
  }
})
