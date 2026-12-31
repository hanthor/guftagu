import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, SMALL, person, speaks, latin, begin, large, fits, U } from './people.mjs'

test('two people play both parts, and neither sees the other card', async t => {
  const p = await person(t, IPHONE); await speaks(p); await begin(p, /^Getting by/, [/Hindi letters/])
  await p.goto(U + '/practise/together'); await p.getByText('Role-plays for two').click()
  await p.locator('a[data-role]').first().waitFor()
  assert.ok(await p.locator('a[data-role]').count() >= 10)
  await p.shot('roles')
  await p.locator('a[data-role="savaari"]').click(); await p.getByText('Who does the learner play first?').waitFor(); await p.shot('role-choose')
  await p.tap1('اردو'); await p.locator('main p[dir=rtl]').waitFor(); await p.tap1('हिन्दी')
  const mine = p.locator('[data-card="learner"]'), theirs = p.locator('[data-card="helper"]')
  await p.tap1('The passenger')
  for (const [learner, helper] of [[/half an hour/, /बंद है/], [/near the old bazaar/, /भारी है/]]) {
    await mine.getByText(learner).waitFor(); assert.equal(await theirs.count(), 0); await p.shot('role-learner')
    await p.tap1('Hide it and pass the phone')
    await p.getByText('Give the phone to your helper.').waitFor(); assert.equal(await mine.count() + await theirs.count(), 0)
    await p.tap1('मेरा कार्ड दिखाइए')
    await theirs.getByText(helper).waitFor(); assert.equal(await mine.count(), 0); await p.shot('role-helper')
    assert.doesNotMatch(await p.locator('#app, body').first().innerText(), /[A-Za-z]/, 'the helper reads no English')
    await p.tap1('छिपाइए और शुरू कीजिए')
    await p.getByText('Now talk').waitFor(); assert.equal(await mine.count() + await theirs.count(), 0); await p.shot('role-talk')
    await p.tap1("The learner's card"); await mine.waitFor(); await p.tap1('मददगार का कार्ड'); await theirs.waitFor(); assert.equal(await mine.count(), 0, 'one card at a time')
    await p.tap1("We've settled it"); await mine.waitFor(); await theirs.waitFor(); await p.shot('role-after', true)
    if (await p.getByRole('button', { name: 'Swap parts', exact: true }).count()) await p.tap1('Swap parts')
  }
  await p.tap1('Finish'); await p.waitForURL('**/roles')
  await p.locator('a[data-role="savaari"]').getByText('Finished').waitFor(); await p.reload(); await p.locator('a[data-role="savaari"]').getByText('Finished').waitFor()
})

test('role-plays fit a small screen with large text', async t => {
  const p = await person(t, SMALL); await speaks(p); await begin(p, /^Getting by/, [/Hindi letters/])
  await p.goto(U + '/role/school'); await p.tap1('اردو'); await large(p); await fits(p, 'choosing')
  await p.tap1('The teacher'); await fits(p, 'learner'); await p.tap1('Hide it and pass the phone'); await fits(p, 'pass')
  await p.tap1('میرا کارڈ دکھائیے'); await fits(p, 'helper'); assert.equal(await p.locator('[data-card="helper"] h2').getAttribute('dir'), 'rtl')
  await p.tap1('چھپائیے اور شروع کیجیے'); await fits(p, 'talk'); await p.tap1("We've settled it"); await fits(p, 'after')
})

test('role-plays have no Latin letters without English', async t => {
  const p = await person(t, IPHONE); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  await p.goto(U + '/roles'); await p.locator('a[data-role]').first().waitFor(); assert.deepEqual(await latin(p), [])
  await p.goto(U + '/role/bag'); await p.locator('main .edge').first().click(); await p.locator('[data-card="learner"]').waitFor(); assert.deepEqual(await latin(p), [])
  for (let i = 0; i < 4; i++) { await p.locator('.bottom button').first().click(); assert.deepEqual(await latin(p), []) }
})
