import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, person, speaks, latin, begin, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }

test('structured input toggles Solo/Helper, plays audio, hides text until tap, and saves completion', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/]); await p.goto(U)
  await p.goto(U + '/practise/ear')
  await p.getByRole('link', { name: /Listen and point/ }).click()
  await p.waitForURL('**/si')
  await p.locator('a.card[href^="/si/"]').first().waitFor()
  assert.equal(await p.locator('a.card[href^="/si/"]').count(), 27, 'twenty-seven structured input sets listed')
  await p.getByRole('link', { name: /Who is doing it\?/ }).click()
  await p.waitForURL('**/si/pronoun_actions')

  // Toggle With a helper on -> shows helper prompt, then back to Solo -> hides text.
  await p.getByRole('button', { name: 'With a helper' }).click()
  await p.getByText('Say this aloud, then let them tap the picture.').waitFor()
  await p.getByRole('button', { name: 'Solo' }).click()
  assert.equal(await p.getByText('Say this aloud, then let them tap the picture.').count(), 0)

  for (let i = 0; i < 8; i++) {
    await p.getByText(`${i + 1} of 8`).waitFor()
    await p.waitForFunction(() => window.said.length >= 1)
    assert.equal(await p.locator('.part[role="status"]').count(), 0, `reveal hidden before answering round ${i + 1}`)
    assert.equal(await p.locator('button.which img[src*="/a/art-"]').count(), 4, 'four si_* vector tiles rendered')
    await p.locator('button.which').first().click()
    await p.locator('.part[role="status"]').waitFor()
    const next = p.getByRole('button', { name: i < 7 ? 'Next' : 'Finish' })
    await next.click()
  }

  await p.getByRole('heading', { name: /You found \d+ of 8 by ear/ }).waitFor()
  const done = await p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')).finished['si:pronoun_actions'])
  assert.ok(done > 0, 'structured input completion saved')
})

test('structured input pages have no Latin text in Hindi-only No English mode', async t => {
  const p = await person(t, SCREEN); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click()
  await p.locator('.pick').nth(2).click()
  await p.locator('.bottom button').click()
  await p.waitForURL('**/r/*')
  await p.goto(U + '/si')
  await p.locator('a.card[href^="/si/"]').first().waitFor()
  assert.deepEqual(await latin(p), [], 'si list has no Latin')
  await p.goto(U + '/si/pronoun_actions')
  await p.locator('button.which').first().waitFor()
  assert.deepEqual(await latin(p), [], 'si prompt has no Latin')
  await p.locator('button.which').first().click()
  await p.locator('.part[role="status"]').waitFor()
  assert.deepEqual(await latin(p), [], 'si reveal has no Latin')
})
