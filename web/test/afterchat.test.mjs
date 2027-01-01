// What comes after the small talk from the third level on: a few things to do together, and nothing cut off.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, LAPTOP, SMALL, person, speaks, latin, begin, large, fits, U } from './people.mjs'
import { heading } from './talkers.mjs'

const kept = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')))
const names = p => p.locator('main .list b').allTextContents()
/** Through the date and the weather, and then the small talk. */
async function chat(p) { await p.locator('.calendar').waitFor(); await p.tap1('Next'); await p.locator('textarea').waitFor() }

test('a few minutes of chat, and then something to do together', async t => {
  const p = await person(t); await begin(p, /^Comfortable/, [/Hindi letters/]); await p.goto(U + '/lists?kind=thing'); await p.locator('.adding input').fill('my kettle'); await p.tap1('Add'); await p.getByText('my kettle').waitFor()
  await p.clock.install(); await p.goto(U + '/together'); await p.tap1('Start'); await chat(p); const late = p.getByText("That's five minutes of chat.", { exact: false })
  await p.clock.runFor(200_000); assert.equal(await late.count(), 0); await p.clock.runFor(101_000); await late.waitFor(); await p.shot('afterchat-late'); assert.ok(await p.locator('textarea').isVisible(), 'they can go on all the same')
  await p.tap1('Next'); await p.getByRole('heading', { name: 'What shall we do now?' }).waitFor(); assert.equal((await names(p))[0], 'my kettle'); assert.equal((await names(p)).at(-1), 'Point, do and name'); await p.shot('afterchat', true)
  await p.tap1('Other ideas'); assert.ok(!(await names(p)).includes('my kettle'))
  // Chatting on brings a new question, and then the choice again.
  await p.tap1('Chat a bit longer'); await p.getByText('आपका पसंदीदा रंग कौन सा है?').waitFor(); assert.equal(await p.locator('.calendar').count(), 0); await p.tap1('Next')
  await p.tap1('Open it'); await p.waitForURL('**/events?n=own-*'); assert.equal((await kept(p)).looks.length, 1, 'they sat down together')
  await p.goBack(); await p.getByRole('heading', { name: 'What else shall we do?' }).waitFor(); await p.getByRole('link', { name: 'Look back together' }).waitFor(); await p.shot('afterchat-back')
  await p.getByRole('link', { name: 'Point, do and name' }).click(); await p.getByRole('button', { name: 'Knew it' }).waitFor()
})

test('what was chosen at the start leads, and the first two levels go straight on', async t => {
  const p = await person(t, LAPTOP); await begin(p, /^Comfortable/, [/Hindi letters/]); await p.goto(U + '/together'); await p.getByLabel('Talk about a busy picture').check(); await p.tap1('Start'); await chat(p); await p.tap1('Next')
  await p.getByRole('heading', { name: 'What shall we do now?' }).waitFor(); assert.equal((await names(p))[0], 'Talk about a busy picture'); await p.shot('afterchat-laptop'); await p.tap1('Open it'); await p.getByAltText('A busy picture').waitFor()
  const q = await person(t, IPHONE); await begin(q); await q.goto(U + '/together'); await q.tap1('Start'); await q.locator('textarea').waitFor(); await q.tap1('Next'); await q.getByRole('button', { name: 'Knew it' }).waitFor()
})

test('with no English and large text it fits a small screen, and there is no Latin', async t => {
  const p = await person(t, SMALL); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  await p.goto(U + '/afterchat'); await p.locator('main .list li').nth(3).waitFor(); assert.deepEqual(await latin(p), []); await large(p); await fits(p, 'after the chat')
})
