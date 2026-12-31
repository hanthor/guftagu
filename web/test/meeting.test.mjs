import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, LAPTOP, SMALL, person, speaks, latin, begin, large, fits, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }
const saved = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-people') || 'null'))

test('a few ideas for where the learner lives, and whom they met', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/practise/speaking'); await p.getByRole('link', { name: 'Meet new people' }).click()
  await p.shot('meeting-where'); await p.tap1('Where I know nobody who speaks it')
  await p.getByText('Send a short voice message', { exact: false }).waitFor(); assert.equal(await p.getByText('You could say').count(), 3); assert.equal(await p.getByText('On a train or a bus', { exact: false }).count(), 0)
  await p.getByRole('button', { name: 'Listen' }).first().click(); await p.waitForFunction(() => window.said.some(s => s[1].includes('बहुत दिन')))
  await p.shot('meeting-ideas')
  await p.getByRole('button', { name: 'I tried this' }).first().click(); await p.getByText("You've tried this").waitFor()
  await p.getByRole('link', { name: 'I met someone this way' }).click(); assert.ok(await p.getByRole('button', { name: 'Save it' }).isDisabled())
  await p.getByLabel('Who did you meet?').fill('Asma <b>'); await p.getByLabel('What did you learn about them?').fill('sells flowers'); await p.getByLabel('What will you ask next time?').fill('her village'); await p.shot('meeting-met'); await p.tap1('Save it')
  await p.getByText('You wanted to ask next').waitFor(); await p.getByText('sells flowers').waitFor(); await p.shot('meeting-noted', true)
  const s = await saved(p); assert.equal(s.living, 'far'); assert.deepEqual(s.met.map(m => [m.who, m.note, m.next]), [['Asma <b>', 'sells flowers', 'her village']])
  assert.ok(!(await p.evaluate(() => localStorage.getItem('guftagu-progress'))).includes('Asma'), 'not in what a backup takes')
  await p.tap1('Other ideas'); assert.equal(await p.getByText('Send a short voice message', { exact: false }).count(), 0)
  await p.reload(); await p.getByRole('link', { name: 'Change it' }).click(); assert.equal(await p.getByLabel('Who did you meet?').inputValue(), 'Asma <b>')
  await p.tap1('Remove'); await p.tap1('Tap again to remove it'); await p.getByRole('link', { name: 'Add someone' }).waitFor(); assert.deepEqual((await saved(p)).met, [])
})

test('it fits a laptop, and a small screen with large text and no Latin in No English', async t => {
  const l = await person(t, LAPTOP); await begin(l, /^Just starting/, [/Hindi letters/]); await l.goto(U + '/meeting'); await l.tap1('Where most people speak the language'); await l.getByText('You could say').first().waitFor(); await l.shot('meeting-laptop')
  const p = await person(t, SMALL); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  await p.goto(U + '/meeting'); await p.locator('main .part button').first().waitFor(); await large(p); await fits(p, 'where'); assert.deepEqual(await latin(p), [])
  await p.locator('main .part button').first().click(); await p.locator('section.panel').first().waitFor(); await fits(p, 'ideas'); assert.deepEqual(await latin(p), [])
  await p.goto(U + '/met/0'); await p.locator('textarea').first().waitFor(); await large(p); await fits(p, 'met'); assert.deepEqual(await latin(p), [])
})
