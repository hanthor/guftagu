import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, LAPTOP, SMALL, person, speaks, latin, begin, large, fits, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }
const saved = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-groups') || 'null'))

test('someone finds a group, listens, and then takes on small jobs', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/practise/speaking'); await p.getByRole('link', { name: 'Join a group' }).click()
  await p.getByRole('heading', { name: 'What do you like doing?' }).waitFor(); await p.shot('groups-start', true)
  await p.getByRole('link', { name: 'Cooking and eating' }).click(); await p.tap1('Where some people speak the language')
  await p.getByText('a community kitchen', { exact: false }).waitFor(); await p.getByRole('button', { name: 'Listen' }).first().click(); await p.waitForFunction(() => window.said.some(s => s[1].includes('आपकी रसोई')))
  const keep = p.getByRole('button', { name: 'Keep this group' }); assert.ok(await keep.isDisabled()); await p.getByLabel('What you call it', { exact: false }).fill('Friday <b>kitchen'); await p.shot('groups-find', true); await keep.click()
  await p.getByRole('heading', { name: 'To try next time' }).waitFor(); assert.equal(await p.getByText('You could say').count(), 3); await p.shot('groups-listen', true)
  await p.getByRole('button', { name: 'I tried this' }).first().click(); await p.getByText("You've tried this").waitFor()
  await p.getByLabel('What you heard', { exact: false }).fill('they laughed about the salt'); await p.tap1('I was there'); await p.getByText('they laughed about the salt').waitFor()
  await p.tap1('I was there'); assert.equal(await p.getByText('Is there a small job', { exact: false }).count(), 0); await p.tap1('I was there'); await p.getByText('Is there a small job', { exact: false }).waitFor(); await p.shot('groups-ready', true)
  assert.equal((await saved(p)).groups[0].at, 'listen'); await p.tap1("Yes, I'm ready"); await p.getByText('Ask to chop the vegetables', { exact: false }).waitFor()
  const g = (await saved(p)).groups[0]; assert.equal(g.at, 'jobs'); assert.equal(g.name, 'Friday <b>kitchen'); assert.deepEqual(g.visits.map(v => v.note), ['', '', 'they laughed about the salt']); assert.equal(g.done.length, 1)
  assert.ok(!/kitchen|salt|jobs:/.test(await p.evaluate(() => localStorage.getItem('guftagu-progress'))), 'not in what a backup takes')
  await p.goto(U + '/groups'); await p.getByRole('link', { name: 'Friday <b>kitchen' }).click(); await p.getByText('Ask to chop the vegetables', { exact: false }).waitFor()
  await p.tap1("I don't go there any more"); await p.getByText('Remove this?').waitFor(); await p.getByRole('button', { name: 'Remove', exact: true }).last().click(); await p.getByRole('heading', { name: 'What do you like doing?' }).waitFor(); assert.deepEqual((await saved(p)).groups, [])
})

test('a group fits a laptop, and a small screen with large text and no Latin in No English', async t => {
  const l = await person(t, LAPTOP); await begin(l, /^Just starting/, [/Hindi letters/]); await l.goto(U + '/groups?kind=sport'); await l.tap1('Where most people speak the language'); await l.getByLabel('What you call it', { exact: false }).fill('Park cricket'); await l.tap1('Keep this group'); await l.getByText('You could say').first().waitFor(); await l.shot('groups-laptop')
  const p = await person(t, SMALL); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  await p.goto(U + '/groups'); await p.locator('main .card').first().waitFor(); await large(p); await fits(p, 'groups'); assert.deepEqual(await latin(p), [])
  await p.locator('main .card').first().click(); await p.locator('main .chip').first().click(); await p.locator('textarea').fill('क्रिकेट'); await fits(p, 'find'); assert.deepEqual(await latin(p), [])
  await p.locator('main button.main').click(); await p.locator('main .chip').nth(2).waitFor(); await fits(p, 'group'); assert.deepEqual(await latin(p), [])
})

test('the ideas are fetched only when the page is opened, and again if that failed', async t => {
  const p = await person(t, { ...SCREEN, serviceWorkers: 'block' }); await begin(p, /^Just starting/, [/Hindi letters/]); let asked = 0
  await p.route('**/a/groups-*.txt', r => ++asked === 1 ? r.abort() : r.continue())
  await p.goto(U + '/practise/speaking'); await p.getByRole('link', { name: 'Join a group' }).waitFor(); assert.equal(asked, 0)
  await p.getByRole('link', { name: 'Join a group' }).click(); await p.tap1('Try again'); await p.getByRole('link', { name: 'Tea and talk' }).waitFor(); assert.equal(asked, 2)
})
