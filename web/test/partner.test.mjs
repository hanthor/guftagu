import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, person, speaks, latin, begin, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }

test('partner helper link renders zero-English Devanagari card, unlocks audio, and advances rounds', async t => {
  const p = await person(t, SCREEN); await speaks(p)
  await p.goto(U + '/partner#g=bazaar&s=12345&r=helper&l=hi&e=1&n=0')
  await p.locator('.barrier-badge').waitFor()
  const badge1 = await p.locator('.barrier-badge').innerText()
  assert.match(badge1, /^1 · /, 'round 1 check badge rendered')
  assert.deepEqual(await latin(p), [], 'helper view has zero Latin characters')

  await p.evaluate(() => { window.said.length = 0 })
  await p.getByRole('button', { name: '▶ सुनिए' }).first().click()
  await p.waitForFunction(() => window.said.length >= 1)

  await p.getByRole('button', { name: 'अगला कार्ड' }).click()
  await p.waitForFunction(() => location.hash.includes('n=1'))
  const badge2 = await p.locator('.barrier-badge').innerText()
  assert.match(badge2, /^2 · /, 'round 2 check badge rendered after advance')
  assert.deepEqual(await latin(p), [], 'helper round 2 still has zero Latin characters')
})

test('two-way peerA and peerB share matching badge, split complementary slots, and advance together', async t => {
  const a = await person(t, SCREEN); await speaks(a); await begin(a, /^Getting by/, [/Hindi letters/])
  const b = await person(t, SCREEN); await speaks(b); await begin(b, /^Getting by/, [/Hindi letters/])

  await a.goto(U + '/partner#g=bazaar&s=54321&r=peerA&l=hi&e=0&n=0')
  await b.goto(U + '/partner#g=bazaar&s=54321&r=peerB&l=hi&e=0&n=0')
  await a.locator('.barrier-badge').waitFor()
  await b.locator('.barrier-badge').waitFor()

  const badgeA = await a.locator('.barrier-badge b').innerText()
  const badgeB = await b.locator('.barrier-badge b').innerText()
  assert.equal(badgeA, badgeB, 'both peers share the exact same round-check badge')

  // Each peer sees 2 known slots in "Your half to share" and 2 asked slots in "Ask your partner".
  const knownA = await a.locator('section.soft', { hasText: 'Your half to share' }).locator('div.panel').count()
  const knownB = await b.locator('section.soft', { hasText: 'Your half to share' }).locator('div.panel').count()
  assert.equal(knownA, 2)
  assert.equal(knownB, 2)
  const askedA = await a.locator('section.part', { hasText: 'Ask your partner' }).locator('div.panel').count()
  const askedB = await b.locator('section.part', { hasText: 'Ask your partner' }).locator('div.panel').count()
  assert.equal(askedA, 2)
  assert.equal(askedB, 2)

  // Peer A answers both asked slots and checks together -> saves barrier:bazaar.
  const panelsA = a.locator('section.part', { hasText: 'Ask your partner' }).locator('div.panel')
  await panelsA.nth(0).locator('button.chip').first().click()
  await panelsA.nth(1).locator('button.chip').first().click()
  await a.getByRole('button', { name: 'Check together' }).click()
  await a.getByText(/You matched \d+ of 2/).waitFor()
  const done = await a.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')).finished['barrier:bazaar'])
  assert.ok(done > 0, 'barrier:bazaar completion saved')

  // Peer B answers its 2 complementary slots and checks together too.
  const panelsB = b.locator('section.part', { hasText: 'Ask your partner' }).locator('div.panel')
  await panelsB.nth(0).locator('button.chip').first().click()
  await panelsB.nth(1).locator('button.chip').first().click()
  await b.getByRole('button', { name: 'Check together' }).click()
  await b.getByText(/You matched \d+ of 2/).waitFor()

  await a.getByRole('button', { name: 'Next card' }).click()
  await b.getByRole('button', { name: 'Next card' }).click()
  await a.waitForFunction(() => location.hash.includes('n=1'))
  await b.waitForFunction(() => location.hash.includes('n=1'))
  assert.equal(await a.locator('.barrier-badge b').innerText(), await b.locator('.barrier-badge b').innerText())
})

test('speaking lazy-loads rounds.txt and builds zero-network feedback prompt with focus lens', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Getting by/, [/Hindi letters/]); await p.goto(U)
  const fetchedRounds = []
  p.on('response', r => { if (/\/a\/rounds-.*\.txt/.test(r.url())) fetchedRounds.push(r.url()) })
  await p.goto(U + '/practise/speaking')
  await p.getByRole('link', { name: /One question, several voices/ }).click()
  await p.waitForURL('**/speaking')
  await p.getByRole('heading', { name: 'One question, several voices' }).waitFor()
  await p.waitForFunction(() => document.querySelector('a.card[href^="/speaking?q="]') || document.body.innerText.includes("aren't enough answers"))
  assert.ok(fetchedRounds.length >= 1, 'rounds.txt was lazy-loaded on /speaking')
  if (await p.locator('a.card[href^="/speaking?q="]').count() === 0) return

  await p.locator('a.card[href^="/speaking?q="]').first().click()
  await p.waitForURL('**/speaking?q=*')

  await p.getByRole('button', { name: /Listen to the first/ }).click()
  while (await p.getByRole('button', { name: /Next voice|That's everyone/ }).count()) {
    await p.getByRole('button', { name: /Next voice|That's everyone/ }).click()
  }
  await p.getByRole('heading', { name: 'What would you say?' }).waitFor()
  await p.locator('details summary', { hasText: 'Get feedback from an AI assistant' }).click()
  await p.getByLabel('Write what you said').fill('कल मैंने बाज़ार से सब्ज़ी खरीदी।')
  await p.getByRole('button', { name: "Past 'ne' and verb agreement" }).click()
  await p.getByRole('button', { name: 'Copy feedback prompt' }).click()
  const out = await p.getByLabel('Feedback prompt').inputValue()
  assert.match(out, /breaks the meaning|fix that first/i, 'meaning-breaking override included')
  assert.match(out, /'ne'/i, 'chosen lens instruction included')
})
