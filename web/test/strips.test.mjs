import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, SMALL, person, speaks, latin, begin, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }
async function knows(p, level, tick) { await begin(p, level, tick); await p.goto(U) }

test('Everyday situations picture strips load on Everyday scenes and complete all 4 panels + quiz', async t => {
  const p = await person(t, SCREEN)
  await speaks(p)
  await knows(p, /^Comfortable/, [/Hindi letters/])
  await p.getByRole('link', { name: 'Library' }).click()
  await p.getByRole('link', { name: /^Everyday scenes/ }).click()
  await p.waitForURL('**/strips')
  await p.getByRole('heading', { name: 'Everyday scenes' }).waitFor()
  const stripLinks = p.locator('a[href^="/strip/"]')
  await stripLinks.first().waitFor()
  assert.equal(await stripLinks.count(), 12)
  await p.locator('a[href="/strip/chai_stall"]').click()
  await p.waitForURL('**/strip/chai_stall')
  for (let i = 0; i < 3; i++) await p.tap1('Next')
  await p.tap1('Now find the pictures')
  for (let i = 0; i < 4; i++) {
    await p.getByRole('heading', { name: 'Which picture is this about?' }).waitFor()
    await p.locator('button.which').first().click()
    if (i < 3) await p.tap1('Next')
    else await p.tap1('Now see the words')
  }
  await p.getByRole('heading', { name: /You found \d+ of 4 by ear/ }).waitFor()
  await p.tap1('Finish')
  await p.waitForURL('**/strips')
})

test('picture strips in Hindi-only mode on a small phone show zero Latin letters', async t => {
  const p = await person(t, SMALL)
  await speaks(p)
  await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click()
  await p.locator('.pick').nth(1).click()
  await p.locator('.bottom button').click()
  await p.waitForURL('**/r/*')
  await p.goto(U + '/strip/bazaar')
  await p.locator('img.leaf').waitFor()
  assert.deepEqual(await latin(p), [])
})
