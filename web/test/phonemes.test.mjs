import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, person, speaks, latin, begin, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }

test('phonemic acuity session plays audio, hides words until answer, and saves completion', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/]); await p.goto(U)
  await p.goto(U + '/practise/ear')
  await p.getByRole('link', { name: /Train your ear/ }).click()
  await p.waitForURL('**/phonemes')
  await p.getByRole('link', { name: /Retroflex vs\. dental/ }).click()
  await p.waitForURL('**/phonemes/retro_dental')

  for (let i = 0; i < 12; i++) {
    await p.getByText(`${i + 1} of 12`).waitFor()
    await p.waitForFunction(() => window.said.length >= 1)
    if (i < 8) {
      assert.equal(await p.locator('.part[role="status"]').count(), 0, `reveal hidden before answering step ${i + 1}`)
    }
    await p.locator('.choice').first().click()
    await p.locator('.part[role="status"]').waitFor()
    assert.equal(await p.locator('.part[role="status"] button').count(), 2, 'replay reveal shows both pair words')
    const next = p.getByRole('button', { name: i < 11 ? 'Next' : 'Finish' })
    await next.click()
  }

  await p.getByRole('heading', { name: 'Ear training complete' }).waitFor()
  const done = await p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')).finished['phonemes:retro_dental'])
  assert.ok(done > 0, 'phoneme pack completion saved')
})

test('phonemes pages have no Latin text in Hindi-only No English mode', async t => {
  const p = await person(t, SCREEN); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click()
  await p.locator('.pick').nth(2).click()
  await p.locator('.bottom button').click()
  await p.waitForURL('**/r/*')
  await p.goto(U + '/phonemes')
  await p.locator('ul.list a.card').first().waitFor()
  assert.deepEqual(await latin(p), [], 'phonemes list has no Latin')
  await p.goto(U + '/phonemes/retro_dental')
  await p.locator('.choice').first().waitFor()
  assert.deepEqual(await latin(p), [], 'phoneme session prompt has no Latin')
  await p.locator('.choice').first().click()
  await p.locator('.part[role="status"]').waitFor()
  assert.deepEqual(await latin(p), [], 'phoneme session reveal has no Latin')
})
