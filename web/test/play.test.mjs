// Listening without stopping, and the short checks that say which level suits.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { LAPTOP, SMALL, person, speaks, latin, large, fits, U } from './people.mjs'
import { talker, heading } from './talkers.mjs'

const main = p => p.locator('.bottom .main'), saved = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')))
/** Someone who has finished these before, at this level. */
async function had(p, keys, phase) {
  await p.evaluate(([keys, phase]) => { const s = JSON.parse(localStorage.getItem('guftagu-progress')), day = Math.floor((Date.now() - new Date().getTimezoneOffset() * 6e4) / 864e5); s.finished = { ...s.finished, ...Object.fromEntries(keys.map(k => [k, day - 1])) }; if (phase) s.settings.phase = phase; localStorage.setItem('guftagu-progress', JSON.stringify(s)) }, [keys, phase]); await p.reload(); await p.locator('h1').waitFor()
}
const now = p => p.locator('.look h2').textContent()

test('the shelf plays what was finished, one after another, recordings and stories alike', async t => {
  const p = await talker(t); await p.goto(U + '/library'); assert.equal(await p.getByRole('link', { name: /Your listening shelf/ }).count(), 0)
  await had(p, ['clip:pahaad', 'clip:order', 'clip:machhli', 'do:body', 'book:goat']); await p.goto(U + '/library'); await p.shot('library-shelf'); await p.getByRole('link', { name: /Your listening shelf/ }).click(); await heading(p, 'Your listening shelf'); await p.shot('shelf', true)
  const names = await p.locator('.list .pick').evaluateAll(l => l.map(b => b.firstChild.data)); assert.ok(names.length >= 4)
  await p.tap1('Start listening'); await p.getByText('1 of ' + names.length, { exact: true }).waitFor(); assert.equal(await now(p), names[0]); await p.shot('shelf-playing')
  await p.tap1('Pause'); await p.getByRole('button', { name: 'Carry on' }).waitFor(); await p.tap1('Carry on'); await p.getByRole('button', { name: 'Pause' }).waitFor(); await p.tap1('Skip'); await p.getByText('2 of ' + names.length, { exact: true }).waitFor(); await p.tap1('Go back'); await p.getByText('1 of ' + names.length, { exact: true }).waitFor()
  // The one of seven seconds ends by itself, and the next begins.
  const at = names.indexOf('Up the cliff'); await p.locator('.list .pick').nth(at).click(); await p.getByText(`${at + 1} of ${names.length}`, { exact: true }).waitFor()
  if (at < names.length - 1) await p.getByText(`${at + 2} of ${names.length}`, { exact: true }).waitFor({ timeout: 15000 }); else await p.getByText("That's the whole mix.").waitFor({ timeout: 15000 })
  assert.ok((await saved(p)).listened >= 5); await p.locator('.list .pick').last().click(); await p.tap1('Skip'); await p.getByText("That's the whole mix.").waitFor(); await p.getByRole('button', { name: 'Play them again' }).waitFor()
})

test('new recordings follow one another until they are stopped', async t => {
  const p = await talker(t, LAPTOP); await had(p, [], 3); await p.goto(U + '/library'); await p.getByRole('link', { name: /^Keep listening/ }).click(); await heading(p, 'Keep listening'); await p.getByText(/recordings are waiting/).waitFor()
  await p.tap1('Start listening'); await p.locator('.look h2').waitFor(); const one = await now(p); await p.shot('listen-laptop'); await p.tap1('Skip'); await p.waitForFunction(w => document.querySelector('.look h2')?.textContent !== w, one); await p.getByRole('button', { name: 'Pause' }).waitFor()
  await p.waitForTimeout(1500); await p.goto(U + '/library'); assert.ok((await saved(p)).listened >= 1)
})

/** Answers the pictures of one check, right or wrong as asked. */
async function points(p, n, right) {
  for (let i = 0; i < n; i++) { const tiles = p.locator('.whiches .which'); await tiles.first().waitFor(); await tiles.first().click(); const ok = await p.locator('.which.wrong').count() === 0; right?.push(ok); await main(p).click(); await p.waitForTimeout(50) }
}
test('a newcomer finds a level by ear', async t => {
  const p = await talker(t); await had(p, [], 2); await p.goto(U + '/you'); await p.getByRole('link', { name: 'Check by ear' }).click(); await heading(p, 'Check by ear'); await p.locator('.whiches img').nth(3).waitFor(); await p.shot('placement'); const got = []; await points(p, 5, got)
  if (got.filter(Boolean).length >= 4) return // One guesses four in five now and then, and is asked more.
  await p.getByText("Here's a good starting place for you.").waitFor(); await p.shot('placed'); await p.tap1('Start at Level 1'); await p.waitForURL(U + '/'); const s = await saved(p); assert.equal(s.settings.phase, 1); assert.deepEqual(Object.keys(s.heard), [])
})

const RIGHT = { chulha: ['The pots turn black', 'When trotters are cooked'], chadhna: ['Scared, but enjoying it', 'His friends'] }
test('a story followed and told back leads to the next level', async t => {
  const p = await talker(t); await p.addInitScript(() => { const { play } = HTMLMediaElement.prototype; HTMLMediaElement.prototype.play = function () { const r = play.call(this); this.playbackRate = 8; return r } }) // A minute of story, twice, is long for a test.
  await had(p, [], 3); await p.goto(U + '/you'); await p.shot('you-level'); await p.getByRole('link', { name: 'Take the short check' }).click(); await heading(p, 'Level check'); assert.ok(await main(p).isDisabled())
  const listen = async () => { await p.locator('.page .play button', { hasText: 'Play' }).first().click(); await p.locator('.page .play button', { hasText: 'Stop' }).first().waitFor() }
  await listen(); await p.locator('.bottom .main:not(:disabled)').waitFor({ timeout: 30000 }); await p.shot('check-hear'); await p.tap1('Go over it'); await p.getByRole('button', { name: 'Show me the words' }).first().click(); await p.locator('.panel .t').first().waitFor(); await p.shot('check-lines'); await p.tap1('Hear it all again')
  await listen(); await p.locator('.bottom .main:not(:disabled)').waitFor({ timeout: 30000 }); await p.tap1('Answer the questions'); await p.locator('.page .panel').first().waitFor(); await p.shot('check-questions', true)
  const id = (await p.evaluate(() => Object.keys(JSON.parse(localStorage.getItem('guftagu-progress')).passed).find(k => k.startsWith('checked:')))).slice(8), right = RIGHT[id]
  for (const b of await p.locator('.page .choice').all()) if (right.includes(await b.textContent())) await b.click()
  await p.tap1('Next'); await p.getByText('Now tell it back, out loud, in your own words.').waitFor(); await p.tap1("I've told it"); for (const c of await p.locator('.tick input').all()) await c.check(); await p.shot('check-told', true); await p.tap1('Next'); await p.getByText("You're ready for Level 4").waitFor(); await p.shot('check-passed'); await p.tap1('Move up'); await p.waitForURL(U + '/'); assert.equal((await saved(p)).settings.phase, 4)
})

test('No English shows no Latin letters, and all of it fits a small phone with large text', async t => {
  const p = await person(t, SMALL); await speaks(p); await p.goto(U); await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*'); await had(p, ['clip:pahaad', 'clip:order', 'do:body', 'book:goat'], 3)
  const look = async name => { assert.deepEqual(await latin(p), [], name); await large(p); await fits(p, name) }
  for (const path of ['/shelf', '/listen']) { await p.goto(U + path); await main(p).waitFor(); await look(path); await main(p).click(); await p.locator('.look h2').waitFor(); await look(path + ' playing') }
  for (const path of ['/check', '/placement', '/you']) { await p.goto(U + path); await p.locator('h1').waitFor(); if (path !== '/you') await main(p).or(p.locator('.whiches')).first().waitFor(); await look(path) }
})
