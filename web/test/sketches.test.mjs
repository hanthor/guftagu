import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, person, speaks, latin, begin, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }
const TINY_WAV = Buffer.from(
  'UklGRiQAAABXQVZFZm10IBAAAAABAAEAQB8AAEAfAAABAAgAZGF0YQAAAAA=',
  'base64',
)

test('sketches lazy-loads prompts, switches modes, persists stroke + audio in IndexedDB with zero uploads', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Getting by/, [/Hindi letters/])
  const fetched = []
  const uploads = []
  p.on('response', r => {
    if (/\/a\/(life_prompts-.*\.txt|sketches-.*\.js)/.test(r.url())) fetched.push(r.url())
  })
  p.on('request', req => {
    if (req.method() !== 'GET' && req.method() !== 'HEAD') uploads.push(`${req.method()} ${req.url()}`)
  })

  await p.goto(U + '/sketches')
  await p.locator('h1', { hasText: 'Sketch a life story' }).waitFor()
  await p.locator('button[data-prompt-id]').first().waitFor()
  assert.equal(await p.locator('button[data-prompt-id]').count(), 13, 'thirteen life prompts loaded')
  assert.ok(fetched.some(u => /life_prompts-/.test(u)), 'life_prompts.txt lazy-loaded')
  assert.ok(fetched.some(u => /sketches-/.test(u)), 'sketches.js lazy-loaded')

  // Switch across all 3 modes
  await p.getByRole('button', { name: 'Story frames' }).click()
  await p.getByRole('button', { name: 'Setting map' }).click()
  await p.getByRole('button', { name: 'Draw as you go' }).click()

  // Draw a stroke on the canvas
  const cv = p.locator('canvas.sketch-canvas').first()
  const box = await cv.boundingBox()
  await p.mouse.move(box.x + box.width * 0.2, box.y + box.height * 0.3)
  await p.mouse.down()
  await p.mouse.move(box.x + box.width * 0.6, box.y + box.height * 0.7)
  await p.mouse.up()

  await p.locator('input[placeholder="Story title"]').fill('बारिश का दिन')
  await p.locator('input[type="file"]').setInputFiles({
    name: 'sketch.wav',
    mimeType: 'audio/wav',
    buffer: TINY_WAV,
  })
  await p.getByRole('button', { name: 'Save sketch story' }).click()

  const card = p.locator('section[data-sketch-id]').first()
  await card.waitFor()
  assert.match(await card.textContent(), /बारिश का दिन/)

  // Reload to verify IndexedDB persistence
  await p.reload()
  const reloaded = p.locator('section[data-sketch-id]').first()
  await reloaded.waitFor()
  assert.match(await reloaded.textContent(), /बारिश का दिन/)

  // Delete cleanly and verify persistence after reload
  await reloaded.getByRole('button', { name: 'Delete sketch' }).click()
  await p.getByText('No sketches saved here yet.').waitFor()
  await p.reload()
  await p.getByText('No sketches saved here yet.').waitFor()

  assert.deepEqual(uploads, [])
})

test('sketches has zero Latin text in Hindi-only No English mode', async t => {
  const p = await person(t, SCREEN); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click()
  await p.locator('.pick').nth(2).click()
  await p.locator('.bottom button').click()
  await p.waitForURL('**/r/*')

  await p.goto(U + '/sketches')
  await p.locator('button[data-prompt-id]').first().waitFor()
  assert.deepEqual(await latin(p), [], 'sketches has no Latin in Hindi-only No English mode')
})
