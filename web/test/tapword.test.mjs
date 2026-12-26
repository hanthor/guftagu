import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, person, begin, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }

test('single-tapping a word on a closed line seeks audio past segment start, and tapping again opens the word sheet', async t => {
  const p = await person(t, SCREEN)
  await p.addInitScript(() => {
    window.__seeks = []
    const desc = Object.getOwnPropertyDescriptor(HTMLMediaElement.prototype, 'currentTime')
    Object.defineProperty(HTMLMediaElement.prototype, 'currentTime', {
      configurable: true,
      get() { return desc.get.call(this) },
      set(v) { window.__seeks.push(v); return desc.set.call(this, v) },
    })
  })
  await begin(p, /^Getting by/, [/Hindi letters/, /Urdu letters/])
  await p.goto(U + '/r/order')
  await p.tap1('Show me the words')
  await p.locator('.say .w').nth(5).waitFor()
  await p.evaluate(() => { window.__seeks = [] })

  // Click a later word on the closed first line (both Devanagari and Nastaliq visible).
  const firstLine = p.locator('.say').first()
  const hiWords = firstLine.locator('p[lang="hi"] .w')
  const count = await hiWords.count()
  assert.ok(count >= 6, `expected >= 6 Hindi words in /r/order line 0, got ${count}`)
  await hiWords.nth(count - 2).click()
  await p.waitForFunction(() => window.__seeks.length > 0)
  const firstSeek = await p.evaluate(() => window.__seeks.at(-1))
  assert.ok(firstSeek > 0.5, `expected single-tap seek past line start (> 0.5s), got ${firstSeek}`)
  assert.equal(await p.locator('dialog[open]').count(), 0, 'closed-line tap should seek instead of opening dialog')
  await p.locator('.say.open').first().waitFor()

  // Clicking a word on the now-open line opens the word dictionary sheet.
  await hiWords.nth(2).click()
  await p.locator('dialog[open]').waitFor()
})
