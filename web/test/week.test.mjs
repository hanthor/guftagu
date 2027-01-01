import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, LAPTOP, SMALL, person, speaks, latin, begin, large, fits, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }
const saved = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-week') || 'null'))

test('someone looks at their week and chooses what to try', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/practise/speaking'); await p.getByRole('link', { name: 'Your week in the language' }).click()
  await p.getByRole('heading', { name: 'Not looked at yet' }).waitFor(); assert.equal(await p.getByRole('heading', { name: 'Could be in the language' }).count(), 0); await p.shot('week-start', true)
  await p.getByRole('link', { name: 'At home' }).click(); await p.tap1('Where I know nobody who speaks it')
  await p.getByRole('heading', { name: 'Small changes to try' }).waitFor(); assert.equal(await p.getByText('You could say').count(), 3); assert.equal(await p.getByText('the guard or the vegetable seller', { exact: false }).count(), 0)
  await p.getByRole('button', { name: 'Listen' }).first().click(); await p.waitForFunction(() => window.said.some(s => s[1].includes('खाना तैयार')))
  await p.getByRole('button', { name: "I'll try this", exact: true }).first().click(); await p.getByText("You've chosen this").waitFor(); await p.shot('week-home', true)
  await p.getByLabel("What you'd like to do in the language").fill('sing to the baby <b>'); await p.tap1("I'll try my own idea"); await p.getByRole('link', { name: 'sing to the baby' }).waitFor()
  await p.getByRole('button', { name: "I'll try this", exact: true }).first().click(); await p.getByText('Three at a time is plenty', { exact: false }).waitFor(); assert.ok(await p.getByRole('button', { name: "I'll try this", exact: true }).first().isDisabled())
  await p.tap1('Other ideas'); await p.getByText('Keep the shopping list', { exact: false }).or(p.getByText('Ring a speaker while', { exact: false })).first().waitFor()
  await p.goto(U + '/week'); await p.getByRole('heading', { name: 'Could be in the language' }).waitFor(); await p.getByRole('link', { name: 'sing to the baby' }).click()
  await p.getByLabel('What was easy', { exact: false }).fill('she laughed'); await p.shot('week-change'); await p.tap1("It's part of my week now")
  await p.getByRole('heading', { name: 'Part of your week now' }).waitFor(); await p.getByText('she laughed').waitFor(); await p.getByRole('heading', { name: 'Already in the language' }).waitFor(); await p.shot('week-kept', true)
  const s = await saved(p); assert.equal(s.how.home, 'lived'); assert.deepEqual(s.changes.filter(c => c.kept).map(c => [c.own, c.note]), [['sing to the baby <b>', 'she laughed']])
  const progress = await p.evaluate(() => localStorage.getItem('guftagu-progress')); assert.ok(!/baby|laughed|home-meal/.test(progress), 'not in what a backup takes')
  await p.reload(); await p.getByRole('link', { name: 'Choose one meal a day', exact: false }).click(); await p.tap1('Let it go'); await p.getByRole('heading', { name: "What you're trying" }).waitFor(); assert.equal((await saved(p)).changes.length, 2)
  await p.getByRole('link', { name: 'Faith and festivals' }).click(); await p.tap1('Leave this part as it is'); await p.getByText('You can change your mind', { exact: false }).waitFor(); assert.equal(await p.getByRole('heading', { name: 'Small changes to try' }).count(), 0)
  await p.goto(U + '/week'); await p.getByRole('heading', { name: 'Left as it is' }).waitFor()
})

test('it fits a laptop, and a small screen with large text and no Latin in No English', async t => {
  const l = await person(t, LAPTOP); await begin(l, /^Just starting/, [/Hindi letters/]); await l.goto(U + '/week?part=friends'); await l.tap1('Where most people speak the language'); await l.getByRole('link', { name: 'Meet new people' }).waitFor(); await l.shot('week-laptop')
  const p = await person(t, SMALL); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  await p.goto(U + '/week'); await p.locator('main .card').first().waitFor(); await large(p); await fits(p, 'week'); assert.deepEqual(await latin(p), [])
  await p.locator('main .card').first().click(); await p.locator('main .chip').nth(3).click(); await p.locator('section.panel').first().waitFor(); await fits(p, 'part'); assert.deepEqual(await latin(p), [])
  await p.locator('section.panel > button.edge').first().click(); await p.goto(U + '/week?n=1'); await p.locator('textarea').waitFor(); await large(p); await fits(p, 'change'); assert.deepEqual(await latin(p), [])
})

test('the changes are fetched only when the page is opened, and again if that failed', async t => {
  const p = await person(t, { ...SCREEN, serviceWorkers: 'block' }); await begin(p, /^Just starting/, [/Hindi letters/]); let asked = 0
  await p.route('**/a/week-*.txt', r => ++asked === 1 ? r.abort() : r.continue())
  await p.goto(U + '/practise/speaking'); await p.getByRole('link', { name: 'Your week in the language' }).waitFor(); assert.equal(asked, 0)
  await p.getByRole('link', { name: 'Your week in the language' }).click(); await p.tap1('Try again'); await p.getByRole('link', { name: 'At home' }).waitFor(); assert.equal(asked, 2)
})

test('a family makes room in its week, one idea at a time', async t => {
  const p = await person(t, SCREEN); await begin(p, /^Just starting/, [/Hindi letters/]); const idea = p.locator('main section.panel > b')
  await p.goto(U + '/week'); await p.getByRole('link', { name: 'Making room in the week' }).click(); await p.getByRole('heading', { name: 'Whose week is it?' }).waitFor(); assert.equal(await idea.count(), 0)
  await p.tap1('My family'); await p.tap1('Where I know nobody who speaks it'); await p.getByRole('heading', { name: 'The first step' }).waitFor(); assert.equal(await idea.count(), 1); assert.equal(await p.getByRole('button', { name: 'Send feedback' }).count(), 0, 'a private page'); await p.shot('room', true)
  const first = await idea.innerText(); await p.tap1('Another idea'); const second = await idea.innerText(); assert.notEqual(second, first)
  await p.getByRole('button', { name: 'Study', exact: true }).click(); await p.getByText('Learn together, grown-ups and children', { exact: false }).waitFor(); await p.tap1("I'll try this"); await p.getByText("You've chosen this").waitFor(); await p.shot('room-chosen', true)
  await p.tap1('Another idea'); await p.getByText('find a teacher who speaks the language', { exact: false }).waitFor()
  const s = await saved(p); assert.equal(s.whose, 'family'); assert.deepEqual(s.changes.map(c => [c.idea, c.part]), [['family-learn', 'work']]); assert.ok(!/family-/.test(await p.evaluate(() => localStorage.getItem('guftagu-progress'))), 'not in what a backup takes')
  await p.reload(); await p.getByRole('link', { name: 'Learn together', exact: false }).click(); await p.getByRole('heading', { name: 'The first step' }).waitFor(); await p.tap1("It's part of my week now"); await p.getByRole('heading', { name: 'Part of your week now' }).waitFor()
})

test('making room fits a laptop, and a small screen with large text and no Latin in No English', async t => {
  const l = await person(t, LAPTOP); await begin(l, /^Just starting/, [/Hindi letters/]); await l.goto(U + '/room'); await l.tap1('My team'); await l.tap1('Where most people speak the language'); await l.getByRole('heading', { name: 'The first step' }).waitFor(); await l.shot('room-laptop')
  const p = await person(t, SMALL); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  await p.goto(U + '/room'); await p.locator('main .chip').nth(2).click(); await p.locator('main .chip').nth(4).click(); await p.locator('section.panel').first().waitFor(); await large(p); await fits(p, 'room'); assert.deepEqual(await latin(p), [])
})
