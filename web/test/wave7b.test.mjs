import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, SMALL, person, speaks, latin, begin, large, fits, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }

test('interviews lazy-loads guides, marks morning_routine finished with note, and persists', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Getting by/, [/Hindi letters/])
  const fetched = []
  p.on('response', r => {
    if (/\/a\/interviews-.*\.txt/.test(r.url())) fetched.push(r.url())
  })

  await p.goto(U + '/interviews')
  await p.locator('h1', { hasText: 'Interviews & walk-of-life tours' }).waitFor()
  await p.locator('a[data-interview-id]').first().waitFor()
  assert.equal(await p.locator('a[data-interview-id]').count(), 64, 'every guide loaded, everyday events included')
  assert.ok(fetched.some(u => /interviews-/.test(u)), 'interviews.txt lazy-loaded')

  await p.locator('a[data-interview-id="morning_routine"]').click()
  await p.waitForURL('**/interview/morning_routine')
  await p.locator('h2', { hasText: 'Questions to ask' }).waitFor()
  await p.getByLabel("I've done this myself").check()
  await p.getByLabel('What stood out? (optional)').fill('breakfast chai phrase')
  await p.getByRole('button', { name: 'Mark finished' }).click()
  await p.waitForURL('**/interviews')

  const doneCard = p.locator('a[data-interview-id="morning_routine"]')
  await doneCard.getByText('Finished').waitFor()
  await doneCard.getByText("You've done this yourself").waitFor()
  await p.reload()
  await p.locator('a[data-interview-id="morning_routine"]').getByText('Finished').waitFor()
})

test("a day in someone's work goes from the whole day to its parts", async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Getting by/, [/Hindi letters/])
  await p.goto(U + '/interviews')
  await p.locator('h2', { hasText: "A day in someone's work" }).waitFor()
  await p.locator('a[data-interview-id="work_nurse"]').click()
  await p.locator('h2', { hasText: 'Before you begin' }).waitFor()
  assert.deepEqual(await p.locator('h2[data-ask]').evaluateAll(l => l.map(e => e.dataset.ask)), ['wide', 'part', 'day', 'round', 'memory'])
  await p.getByRole('button', { name: 'Mark finished' }).click()
  await p.locator('a[data-interview-id="work_nurse"]').getByText('Finished').waitFor()
})

test('sprints rates domain, tracks Stage A/B, finishes sprint, logs check-in, persists, and fits small screen', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Getting by/, [/Hindi letters/])
  await p.goto(U + '/sprints')
  await p.locator('h1', { hasText: 'Focus sprints & lifestyle' }).waitFor()

  // Expand Humor domain and give it max priority (5 + 5 - 1 = 9)
  const humor = p.locator('section[data-domain-id="humor"]')
  await humor.getByRole('button', { name: 'Rate' }).click()
  await humor.getByRole('group', { name: 'Frequency' }).getByRole('button', { name: '5' }).click()
  await humor.getByRole('group', { name: 'Importance' }).getByRole('button', { name: '5' }).click()
  await humor.getByRole('group', { name: 'Current comfort' }).getByRole('button', { name: '1' }).click()
  await humor.getByRole('button', { name: 'Focus on this domain' }).click()

  assert.equal(await p.locator('section[data-domain-id]').first().getAttribute('data-domain-id'), 'humor')
  assert.match(await p.locator('section[data-domain-id="humor"]').textContent(), /Priority score: 9/)

  // Check Stage A/B boxes and log notes
  await p.getByLabel('Hear a real recording or show in this domain').check()
  await p.getByLabel('Record a retell and review what was hard').check()
  await p.getByLabel('Recurring gaps to work on').fill('wordplay verbs')
  await p.getByLabel('Everyday habit in Hindi or Urdu').fill('morning podcast')

  await p.reload()
  await p.locator('section[data-active-domain="humor"]').waitFor()
  assert.equal(await p.getByLabel('Hear a real recording or show in this domain').isChecked(), true)
  assert.equal(await p.getByLabel('Recurring gaps to work on').inputValue(), 'wordplay verbs')
  assert.equal(await p.getByLabel('Everyday habit in Hindi or Urdu').inputValue(), 'morning podcast')

  // Fit check on small screen with large text
  await p.setViewportSize(SMALL.viewport); await large(p)
  await fits(p, 'sprints page')

  // Complete sprint and log 90-day check-in
  await p.getByRole('button', { name: 'Finish sprint' }).click()
  await p.getByText('Sprints finished: 1').waitFor()
  await p.getByRole('button', { name: 'Log 90-day check-in' }).click()
  await p.getByText(/Last check-in: 0 days ago/).waitFor()
})

test('interviews and sprints have zero Latin text in Hindi-only No English mode', async t => {
  const p = await person(t, SCREEN); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click()
  await p.locator('.pick').nth(2).click()
  await p.locator('.bottom button').click()
  await p.waitForURL('**/r/*')

  await p.goto(U + '/interviews')
  await p.locator('a[data-interview-id]').first().waitFor()
  assert.deepEqual(await latin(p), [], 'interviews list has no Latin')

  await p.locator('a[data-interview-id="morning_routine"]').click()
  await p.waitForURL('**/interview/morning_routine')
  await p.locator('h2').first().waitFor()
  assert.deepEqual(await latin(p), [], 'interview detail has no Latin')
  await p.goto(U + '/interview/work_nurse')
  await p.locator('h2[data-ask]').first().waitFor()
  assert.deepEqual(await latin(p), [], 'a day of work has no Latin')

  await p.goto(U + '/sprints')
  await p.locator('section[data-domain-id]').first().waitFor()
  assert.deepEqual(await latin(p), [], 'sprints page has no Latin')
})
