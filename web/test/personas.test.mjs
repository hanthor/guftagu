// Multi-persona end-to-end onboarding and live Hindi-Urdu spectrum tests in Chromium.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { person, speaks, latin, day, begin, through, U } from './people.mjs'

const saved = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')))

test('persona: beginner Pure Hindi, Phase 1 listening-only, twin chip opens sheet', async t => {
  const p = await person(t); await day(p, 0)
  await begin(p, /^Just starting/, [/Hindi letters/])
  await p.you()
  await p.locator('button.chip', { hasText: 'Pure Hindi' }).click()
  await p.locator('button.chip', { hasText: 'Level 1: Here and now' }).click()
  await p.getByLabel('Listening-only start').check()
  const s = await saved(p)
  assert.equal(s.settings.spectrum, 0)
  assert.equal(s.settings.phase, 1)
  assert.equal(s.settings.listenOnly, true)

  // Listening-only Phase 1 suppresses Recall card on Home even after finishing a recording.
  await p.goto(U + '/r/order'); await p.locator('.play').first().waitFor(); await p.tap1('Skip ahead'); await through(p)
  await p.goto(U); await p.locator('.home').waitFor()
  assert.equal(await p.locator('a[href="/recall"]').count(), 0, 'Phase 1 listening-only suppresses Recall on Home')

  // Story shadi contains पानी -> twin जल/नीर ordered first with More Hindi band.
  await p.goto(U + '/story/shadi'); await p.locator('.say').first().waitFor()
  const line = p.locator('.say', { hasText: 'पानी' }).first(); await line.click()
  await p.locator('.say.open .w', { hasText: 'पानी' }).first().click()
  const twins = p.locator('dialog .twins .twin')
  await twins.first().waitFor()
  assert.match(await twins.first().innerText(), /More Hindi/)
  assert.match(await twins.first().innerText(), /जल|नीर/)
  await twins.first().click()
  await p.locator('dialog h2, dialog .t.big').first().waitFor()
  assert.match(await p.locator('dialog .t.big').first().innerText(), /जल|नीर/)
})

test('persona: intermediate balanced Hindustani, Phase 3, both scripts Devanagari first', async t => {
  const p = await person(t); await day(p, 0)
  await begin(p, /^Getting by/, [/Hindi letters/, /Urdu letters/])
  await p.you()
  await p.locator('button.chip', { hasText: 'Everyday Hindustani' }).click()
  await p.locator('button.chip', { hasText: 'Level 3: Shared stories & everyday talk' }).click()
  const s = await saved(p)
  assert.equal(s.settings.spectrum, 2)
  assert.equal(s.settings.phase, 3)

  await p.goto(U + '/story/shadi'); await p.locator('.say').first().waitFor()
  const order = await p.locator('.say .t').first().evaluate(el => [...el.querySelectorAll('p[lang]')].map(n => n.lang))
  assert.deepEqual(order.slice(0, 2), ['hi', 'ur'])

  // Finishing a recording opens Recall on Home for Phase 3.
  await p.goto(U + '/r/order'); await p.locator('.play').first().waitFor(); await p.tap1('Skip ahead'); await through(p)
  await p.goto(U); await p.locator('a[href="/recall"]').waitFor()
  await p.goto(U + '/story/shadi'); await p.locator('.say').first().waitFor()
  await p.locator('.say', { hasText: 'पानी' }).first().click()
  await p.locator('.say.open .w', { hasText: 'पानी' }).first().click()
  await p.locator('dialog .twins .twin').first().waitFor()
  assert.ok(await p.locator('dialog .twins .twin').count() >= 2)
})

test('persona: expert Pure Urdu, Phase 5, No English RTL with zero Latin and Urdu twin bands', async t => {
  const p = await person(t); await day(p, 0)
  await p.goto(U)
  await p.tap1('اردو')
  assert.equal(await p.evaluate(() => document.documentElement.dir), 'rtl')
  await p.locator('.pick').nth(3).click()
  await p.locator('.bottom button').click()
  await p.waitForURL('**/r/*'); await p.locator('.play').first().waitFor()
  await p.you()
  await p.tap1('خالص اردو')
  await p.locator('button.chip', { hasText: /مرحلہ 5/ }).click()
  assert.equal(await p.evaluate(() => document.documentElement.dir), 'rtl')
  for (const at of ['/', '/you', '/videos']) {
    await p.goto(U + at)
    await p.locator('main').locator('.card, .panel, .button').first().waitFor()
    assert.deepEqual(await latin(p), [], at)
  }
  await p.goto(U + '/story/shadi'); await p.locator('.say').first().waitFor()
  await p.locator('.say', { hasText: 'پانی' }).first().click()
  await p.locator('.say.open .w', { hasText: 'پانی' }).first().click()
  const firstTwin = p.locator('dialog .twins .twin').first()
  await firstTwin.waitFor()
  assert.match(await firstTwin.innerText(), /زیادہ اردو|روزمرہ|زیادہ ہندی/)
  assert.match(await firstTwin.innerText(), /آب/)
  assert.deepEqual(await latin(p), [], 'urdu word sheet')
})

test('persona: non-reading ear-first learner with live slider twin reordering without reload', async t => {
  const p = await person(t); await speaks(p); await day(p, 0)
  await begin(p, /^Just starting/, [])
  // Neither script read -> roman only, TTS plays when tapping Play the story.
  await p.goto(U + '/story/shadi')
  await p.tap1('Play the story')
  await p.waitForFunction(() => window.said.length >= 1)
  assert.ok(await p.evaluate(() => window.said.length >= 1))

  // Switch to Pure Hindi and check first twin of पानी.
  await p.you(); await p.tap1('Pure Hindi')
  await p.goto(U + '/story/shadi'); await p.tap1('Now read it'); await p.locator('.say').first().waitFor()
  await p.locator('.say', { hasText: 'paani' }).first().click()
  await p.locator('.say.open .w', { hasText: 'paani' }).first().click()
  await p.locator('dialog .twins .twin').first().waitFor()
  const hiFirstText = await p.locator('dialog .twins .twin').first().innerText()
  assert.match(hiFirstText, /More Hindi/)
  assert.match(hiFirstText, /जल|नीर/)
  await p.tap1('Close')

  // Switch slider to Pure Urdu via client-side navigation (no browser reload) and verify live worker reorder.
  await p.evaluate(() => { history.pushState({}, '', '/you'); dispatchEvent(new PopStateEvent('popstate')) })
  await p.locator('#settings > summary').click()
  await p.tap1('Pure Urdu')
  await p.evaluate(() => { history.pushState({}, '', '/story/shadi'); dispatchEvent(new PopStateEvent('popstate')) })
  await p.tap1('Now read it'); await p.locator('.say').first().waitFor()
  await p.locator('.say', { hasText: 'paani' }).first().click()
  await p.locator('.say.open .w', { hasText: 'paani' }).first().click()
  await p.locator('dialog .twins .twin').first().waitFor()
  const urFirstText = await p.locator('dialog .twins .twin').first().innerText()
  assert.match(urFirstText, /More Urdu/)
  assert.match(urFirstText, /आब|آب/)
})
