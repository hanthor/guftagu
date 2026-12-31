// The learner's own recording gone through with a helper. Neither voice may leave the browser.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { LAPTOP, U } from './people.mjs'
import { talker, heading, talks, records, plays } from './talkers.mjs'

const kept = p => p.evaluate(() => new Promise(ok => { const o = indexedDB.open('guftagu-own-voice'); o.onsuccess = () => { const r = o.result.transaction('takes').objectStore('takes').getAllKeys(); r.onsuccess = () => { o.result.close(); ok(r.result) } } }))
/** Tells something for about [seconds]. */
async function tells(p, seconds) { await p.goto(U + '/tell'); await p.tap1('Start talking'); await p.locator('.clock', { hasText: `0:0${seconds}` }).waitFor(); await p.tap1("I've finished"); await heading(p, 'Listen back') }
/** Listens until a sentence can end, and ends it there. */
async function stops(p, start) { await p.tap1(start); const b = p.getByRole('button', { name: 'The sentence ends here' }); await b.waitFor(); await p.waitForFunction(() => !document.querySelector('.bottom button').disabled); await b.click(); await p.getByText('Do people here say it like that?').waitFor() }

test('a helper says a sentence another way, and it is there when the learner tells it again', async t => {
  const p = await talker(t); await p.goto(U + '/sentences'); await p.getByText('First record yourself telling something.').waitFor()
  await tells(p, 3); await p.getByRole('link', { name: 'Go through it' }).click(); await heading(p, 'Sentence by sentence'); await p.shot('sentences'); await stops(p, 'Listen from the start'); await p.shot('sentences-ask')
  await p.tap1("They'd say it another way"); const keep = p.getByRole('button', { name: 'Keep it' }); assert.ok(await keep.isDisabled(), 'nothing to keep yet')
  await records(p, 'Record your helper'); await p.tap1('Stop recording'); await p.getByLabel('How they say it', { exact: true }).fill('मैं बाज़ार गई थी'); await p.shot('sentences-version', true); await keep.click()
  await p.locator('[data-sentence]').waitFor(); await p.shot('sentences-pair', true); assert.deepEqual(await kept(p), ['day/1', 'day/1-1']); assert.equal(await p.getByRole('button', { name: 'Say it like this next time' }).getAttribute('aria-pressed'), 'true')
  // Another visit goes on from the same place, to the end.
  await p.reload(); await p.tap1('Go on listening'); await p.getByText('Do people here say it like that?').waitFor({ timeout: 15000 }); await p.tap1('Yes, just like that'); await p.getByText("That's the whole recording.").waitFor(); await plays(p.locator('[data-sentence]'))
  await p.getByRole('link', { name: 'Tell it again' }).click(); await p.getByText('मैं बाज़ार गई थी').waitFor(); await p.locator('.tape').waitFor(); await talks(p); await p.getByText('What you meant to say better').waitFor()
  // The list of tellings keeps the helper's voice too, and deleting the telling takes both.
  await p.goto(U + '/told'); await p.locator('.list a').nth(1).waitFor(); assert.equal((await kept(p)).length, 3); await p.goto(U + '/told?n=1'); await p.tap1('Delete this recording'); await p.tap1('Delete'); await heading(p, 'Recordings of you'); await p.waitForFunction(() => document.querySelectorAll('.list li').length === 1); assert.deepEqual(await kept(p), ['day/2'])
})

test('a sentence can be changed, taken away, or left as it is', async t => {
  const p = await talker(t, LAPTOP); await tells(p, 2); await p.goto(U + '/sentences'); await p.locator('.list a').click(); await stops(p, 'Listen from the start'); await p.shot('sentences-laptop'); await p.tap1("They'd say it another way"); await p.tap1('Cancel'); await p.tap1("They'd say it another way")
  await p.getByLabel('How they say it', { exact: true }).fill('घर गया'); await p.tap1('Keep it'); await p.shot('sentences-pair-laptop'); await p.tap1('Write it down'); await p.getByLabel('What I said', { exact: true }).fill('घर को गया'); await p.tap1('Keep it'); await p.getByText('घर को गया').waitFor()
  await p.tap1('Remove'); await p.waitForFunction(() => !document.querySelector('[data-sentence]')); assert.deepEqual(await kept(p), ['day/1'])
})
