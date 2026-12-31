import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, SMALL, person, speaks, latin, begin, large, fits, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }

test('together mode runs with By ear (no reading) TTS and saves completion', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/]); await p.goto(U)
  await p.goto(U + '/practise/together')
  await p.getByRole('link', { name: /Practise with someone/ }).click()
  await p.waitForURL('**/together')
  await p.getByLabel(/By ear \(no reading\)/).check()
  await p.getByLabel(/Starting from zero/).check()
  await p.getByLabel(/Listening-only start/).check()
  await p.getByRole('button', { name: 'Start' }).click()
  await p.getByRole('heading', { name: 'For the helper' }).waitFor()
  await p.waitForFunction(() => window.said.length >= 1)
  assert.equal(await p.getByRole('heading', { name: 'For you' }).count(), 0, 'learner cue hidden in By ear mode')
  await p.getByRole('button', { name: 'Show the words' }).click()
  await p.getByRole('heading', { name: 'For you' }).waitFor()
  while (await p.getByRole('heading', { name: 'Session done' }).count() === 0) {
    const knew = p.getByRole('button', { name: 'Knew it' })
    if (await knew.count()) await knew.click()
    else await p.getByRole('button', { name: 'Next' }).click()
  }
  const done = await p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')).finished.together)
  assert.ok(done > 0, 'together completion saved')
})

test('a busy picture stays in sight while its questions go from where to why', async t => {
  const p = await person(t, SCREEN); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/together'); await p.getByLabel(/Starting from zero/).check()
  await p.getByLabel(/Talk about a busy picture/).check()
  assert.equal(await p.getByLabel(/Starting from zero/).isChecked(), false, 'it asks for a few words')
  await p.getByRole('button', { name: 'Start' }).click()
  await p.getByRole('button', { name: 'Next', exact: true }).click() // Past the small talk.
  for (let n = 0; n < 8; n++) {
    await p.getByText(n < 3 ? /कहाँ/ : n < 6 ? /कौन|क्या/ : /क्यों/).first().waitFor()
    const pic = p.getByRole('img', { name: 'A busy picture' }); await pic.waitFor()
    assert.ok(await pic.evaluate(async i => { await i.decode(); return i.naturalWidth === 960 && Math.abs(i.clientWidth / i.clientHeight - 4 / 3) < .02 }), 'the whole picture is there')
    if (!n) { await p.shot('busy-phone'); await p.setViewportSize({ width: 1280, height: 800 })
      const box = await pic.boundingBox(), words = await p.getByRole('heading', { name: 'For the helper' }).boundingBox(); assert.ok(words.x >= box.x + box.width, 'beside the questions on a wide screen'); await p.shot('busy-wide') }
    await p.getByRole('button', { name: n < 3 ? 'Knew it' : 'Next' }).click()
  }
  await p.getByRole('heading', { name: 'Session done' }).waitFor()
  assert.ok(await p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')).finished['together:busy:market']), 'the next one is another picture')
})

test('together mode has no Latin text in Hindi-only No English mode', async t => {
  const p = await person(t, SCREEN); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click()
  await p.locator('.pick').nth(2).click()
  await p.locator('.bottom button').click()
  await p.waitForURL('**/r/*')
  await p.goto(U + '/together')
  await p.getByRole('button', { name: 'शुरू कीजिए' }).waitFor()
  assert.deepEqual(await latin(p), [], 'together setup screen has no Latin')
  await p.getByRole('button', { name: 'शुरू कीजिए' }).click()
  await p.locator('.bottom button').first().waitFor()
  assert.deepEqual(await latin(p), [], 'together active step has no Latin')
})

test('what was missed comes back in other words, and so does the next session', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  const session = async () => {
    await p.goto(U + '/together'); await p.getByLabel(/Listening-only start/).check(); await p.getByRole('button', { name: 'Start' }).click()
    await p.getByRole('button', { name: 'Next', exact: true }).click() // Past the small talk.
    const helper = p.locator('section.panel.soft'), asked = []
    for (let first = true; ; first = false) {
      await Promise.race([helper.waitFor(), p.getByRole('heading', { name: 'Session done' }).waitFor()])
      if (!await helper.count()) return asked
      asked.push(await helper.innerText())
      await p.getByRole('button', { name: first ? 'Not yet' : 'Knew it' }).click()
    }
  }
  const one = await session(), two = await session()
  assert.equal(one.length, 10, 'nine things, and the first again')
  assert.equal(new Set(one).size, 10, 'the first came back in other words')
  assert.ok(!two.some(x => one.includes(x)), 'nothing is said as it was last time')
})

const byEar = async p => {
  await p.goto(U + '/together')
  await p.getByLabel(/By ear \(no reading\)/).check()
}

test('By ear says that an online voice sends what it reads, and then speaks with it', async t => {
  const p = await person(t, SCREEN); await speaks(p, [['Google हिन्दी', 'hi-IN', false]]); await begin(p, /^Just starting/, [/Hindi letters/])
  await byEar(p)
  await p.getByText(/This browser's voice works online/).waitFor()
  await p.getByRole('button', { name: 'Start' }).click()
  await p.waitForFunction(() => window.said.length >= 1)
})

test('By ear keeps the words on screen in a browser with no voice to say them', async t => {
  const p = await person(t, SCREEN); await begin(p, /^Just starting/, [/Hindi letters/])
  await byEar(p)
  await p.getByText(/no Hindi or Urdu voice/).waitFor()
  await p.getByRole('button', { name: 'Start' }).click()
  await p.getByRole('heading', { name: 'For you' }).waitFor()
})

test('a By ear session fits a small screen with large text, with no Latin in No English', async t => {
  const p = await person(t, SMALL); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click()
  await p.locator('.pick').nth(2).click()
  await p.locator('.bottom button').click()
  await p.waitForURL('**/r/*')
  await p.goto(U + '/together')
  await p.locator('input[type=checkbox]').first().waitFor()
  await large(p)
  for (const box of await p.locator('input[type=checkbox]').all()) await box.check()
  await fits(p, 'together setup'); assert.deepEqual(await latin(p), [])
  await p.locator('main button.main').click()
  for (let step = 0; await p.locator('.bottom button.main').count(); step++) {
    assert.ok(step < 100, 'the session ends')
    await fits(p, 'together step ' + step); assert.deepEqual(await latin(p), [])
    await p.locator('.bottom button.main').click()
  }
  await fits(p, 'together done'); assert.deepEqual(await latin(p), [])
})
