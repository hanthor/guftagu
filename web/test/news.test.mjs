// Following one story in the news for several days.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { IPHONE, LAPTOP, SMALL, person, speaks, latin, begin, large, fits, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }
const DAY = 864e5
const saved = p => p.evaluate(() => Object.values(JSON.parse(localStorage.getItem('guftagu-progress')).news ?? {}))

test('someone follows a story for three days, and then talks it over', async t => {
  const p = await person(t, SCREEN); await speaks(p); await p.clock.install({ time: new Date('2027-01-04T10:00:00') }); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/practise/speaking'); await p.getByRole('link', { name: 'Follow a news story' }).click()
  await p.getByRole('heading', { name: 'What kind of story?' }).waitFor(); await p.shot('news-start', true); const follow = p.getByRole('button', { name: 'Follow this story' }); assert.ok(await follow.isDisabled())
  const links = await p.locator('[data-source]').evaluateAll(all => all.map(a => [a.href, a.target, a.rel])); assert.ok(links.length >= 10); assert.ok(links.every(([to, where, rel]) => to.startsWith('https://') && where === '_blank' && rel.includes('noopener') && rel.includes('noreferrer')))
  await p.locator('main .chip').nth(1).click(); await p.getByLabel('What the story is about', { exact: false }).fill('The <b>flood'); await follow.click()
  await p.getByRole('heading', { name: 'The <b>flood' }).waitFor(); await p.getByRole('heading', { name: 'Day 1: Meet the story' }).waitFor(); await p.getByRole('heading', { name: 'Words you may hear' }).waitFor(); await p.shot('news-day', true)
  await p.getByRole('button', { name: 'Listen' }).first().click(); await p.waitForFunction(() => window.said.length > 0)
  const shown = await p.locator('[data-source]').count(); await p.tap1('Show more'); assert.ok(await p.locator('[data-source]').count() > shown)
  // The site itself isn't opened here.
  await p.evaluate(() => addEventListener('click', e => e.target.closest('[data-source]') && e.preventDefault())); const first = p.locator('[data-source]').first(), id = await first.getAttribute('data-source'); await first.click()
  await p.getByLabel('What was new', { exact: false }).fill('paani'); await p.tap1('I followed it today'); await p.getByText("That's enough for today", { exact: false }).waitFor(); await p.locator('pre', { hasText: 'paani' }).waitFor(); await p.shot('news-rests', true)
  const one = (await saved(p))[0]; assert.equal(JSON.stringify(one).includes(id), true); assert.ok(await p.getByRole('button', { name: 'Add this to today' }).isDisabled())
  for (const [n, label] of [[2, "What's new?"], [3, 'Somebody else tells it']]) { await p.clock.fastForward(DAY); await p.goto(U + '/news'); await p.getByRole('link', { name: 'The <b>flood' }).click(); await p.getByRole('heading', { name: `Day ${n}: ${label}` }).waitFor(); await p.tap1('I followed it today') }
  await p.getByText("You've followed it for 3 days", { exact: false }).waitFor(); await p.shot('news-followed', true)
  await p.tap1('Talk about this story together'); await p.getByRole('heading', { name: 'The <b>flood' }).first().waitFor(); await p.goBack()
  await p.tap1("I've finished with this story"); await p.getByText("You've finished with this story.").waitFor(); await p.tap1('Remove'); await p.getByText('Remove this?').waitFor(); await p.locator('.panel .danger').click(); await p.getByRole('heading', { name: 'What kind of story?' }).waitFor(); assert.deepEqual(await saved(p), [])
})

test('a story fits a laptop, and a small screen with large text and no Latin in No English', async t => {
  const l = await person(t, LAPTOP); await begin(l, /^Just starting/, [/Hindi letters/]); await l.goto(U + '/news'); await l.locator('main .chip').first().click(); await l.shot('news-laptop-start'); await l.getByLabel('What the story is about', { exact: false }).fill('Cup final'); await l.tap1('Follow this story'); await l.getByText('You could say').first().waitFor(); await fits(l, 'laptop'); await l.shot('news-laptop')
  const p = await person(t, SMALL); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  await p.goto(U + '/news'); await p.locator('[data-source]').first().waitFor(); await large(p); await fits(p, 'news'); assert.deepEqual(await latin(p), [])
  await p.locator('main .chip').nth(2).click(); await p.locator('main textarea, main input[type=text]').first().fill('चुनाव'); await p.locator('main button.main').click(); await p.locator('main .panel').nth(4).waitFor(); await fits(p, 'story'); assert.deepEqual(await latin(p), [])
})

test('the steps are fetched only when the page is opened, and again if that failed', async t => {
  const p = await person(t, { ...SCREEN, serviceWorkers: 'block' }); await begin(p, /^Just starting/, [/Hindi letters/]); let asked = 0
  await p.route('**/a/news-*.txt', r => ++asked === 1 ? r.abort() : r.continue())
  await p.goto(U + '/practise/speaking'); await p.getByRole('link', { name: 'Follow a news story' }).waitFor(); assert.equal(asked, 0)
  await p.getByRole('link', { name: 'Follow a news story' }).click(); await p.tap1('Try again'); await p.getByRole('heading', { name: 'Where the news is' }).waitFor(); assert.equal(asked, 2)
})
