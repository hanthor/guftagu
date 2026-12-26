import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, SMALL, person, speaks, latin, begin, large, fits, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }
const TINY_WAV = Buffer.from(
  'UklGRiQAAABXQVZFZm10IBAAAAABAAEAQB8AAEAfAAABAAgAZGF0YQAAAAA=',
  'base64',
)

test('studio persists imported story and W-S-W word clip in IndexedDB with zero uploads', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Getting by/, [/Hindi letters/])
  const fetchedStudio = []
  const uploads = []
  p.on('response', r => { if (/\/a\/studio-.*\.js/.test(r.url())) fetchedStudio.push(r.url()) })
  p.on('request', req => {
    if (req.method() !== 'GET' && req.method() !== 'HEAD') uploads.push(`${req.method()} ${req.url()}`)
  })

  await p.goto(U + '/studio')
  await p.locator('h1', { hasText: 'Private recording studio' }).waitFor()
  await p.locator('input[placeholder="Story title"]').waitFor()
  assert.ok(fetchedStudio.length >= 1, 'studio.js lazy-loaded on /studio')

  await p.locator('input[placeholder="Story title"]').fill('चाय का किस्सा')
  await p.locator('input[placeholder="Speaker"]').fill('नाना')
  await p.locator('textarea[placeholder="Transcript"]').fill('सुबह की चाबी मिल गई।')
  await p.locator('input[type="file"]').first().setInputFiles({
    name: 'story.wav',
    mimeType: 'audio/wav',
    buffer: TINY_WAV,
  })
  await p.getByRole('button', { name: 'Save story' }).click()

  const card = p.locator('section[data-story-id]').first()
  await card.waitFor()
  assert.match(await card.textContent(), /चाय का किस्सा/)
  assert.match(await card.textContent(), /सुबह की चाबी मिल गई।/)

  // Attach a Word-Sentence-Word clarification clip
  await card.locator('details summary').click()
  await card.locator('input[placeholder="Word to clarify"]').fill('चाबी')
  await card.locator('input[type="file"]').setInputFiles({
    name: 'wsw.wav',
    mimeType: 'audio/wav',
    buffer: TINY_WAV,
  })
  await card.getByRole('button', { name: 'Save', exact: true }).click()
  await card.locator('button', { hasText: '● चाबी' }).waitFor()

  // Reload to verify IndexedDB persistence
  await p.reload()
  const reloaded = p.locator('section[data-story-id]').first()
  await reloaded.waitFor()
  assert.match(await reloaded.textContent(), /चाय का किस्सा/)
  assert.match(await reloaded.textContent(), /● चाबी/)
  await p.setViewportSize(SMALL.viewport); await large(p)
  await fits(p, 'studio with a saved story')

  // Delete cleanly and verify persistence after reload
  await reloaded.getByRole('button', { name: 'Delete story' }).click()
  await p.getByText('No stories saved here yet.').waitFor()
  await p.reload()
  await p.getByText('No stories saved here yet.').waitFor()

  assert.deepEqual(uploads, [])
})

test('studio has zero Latin text in Hindi-only No English mode', async t => {
  const p = await person(t, SCREEN); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click()
  await p.locator('.pick').nth(2).click()
  await p.locator('.bottom button').click()
  await p.waitForURL('**/r/*')

  await p.goto(U + '/studio')
  await p.locator('h1').waitFor()
  await p.locator('section').first().waitFor()
  assert.deepEqual(await latin(p), [], 'studio has no Latin in Hindi-only No English mode')
})
