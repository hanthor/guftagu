// A story made up by turns: a sentence each, the guide's telling of the whole, and the learner's.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { U } from './people.mjs'
import { talker, heading, talks, plays, records } from './talkers.mjs'

const FEW = 'A few words to remember it by, if you like', END = 'That was the end of the story'
const say = async (p, words, whose) => { const n = await p.locator('[data-turn]').count(); if (words) await p.getByLabel(FEW).fill(words); await p.tap1('Said it'); await p.locator(`[data-turn="${n + 1}"]`).waitFor(); await p.getByRole('heading', { name: whose, exact: true }).waitFor() }

test('two people make up a story, and the guide tells all of it', async t => {
  const p = await talker(t); await p.goto(U + '/tales'); await p.getByRole('link', { name: /^Make up a story by turns/ }).click(); await heading(p, 'Make up a story by turns'); await p.shot('turns-choose', true); await p.tap1('An old key'); await heading(p, 'An old key'); await p.tap1('Make it up')
  await p.getByText('It begins like this').waitFor(); await p.getByRole('heading', { name: 'Your turn', exact: true }).waitFor(); const idea = () => p.locator('.panel', { hasText: 'You could begin with this:' }).textContent(), was = await idea(); await p.tap1('Another idea'); assert.notEqual(await idea(), was); await p.shot('turns-first', true)
  await say(p, 'एक डिब्बा', "Your guide's turn"); assert.equal(await p.getByText('You could begin with this:').count(), 0); await say(p, '', 'Your turn'); await p.tap1('Take back the last sentence'); await p.getByRole('heading', { name: "Your guide's turn", exact: true }).waitFor(); assert.equal(await p.locator('[data-turn]').count(), 1); await p.shot('turns-guide', true)
  await p.goto(U + '/tales'); await p.getByRole('link', { name: /^An old key/ }).click(); await p.tap1('Make it up'); await p.getByText('एक डिब्बा').waitFor()
  await say(p, 'बंद था', 'Your turn'); await say(p, '', "Your guide's turn"); await say(p, 'दादी हँसीं', 'Your turn'); await say(p, '', "Your guide's turn"); assert.equal(await p.getByRole('button', { name: END }).count(), 0); await say(p, 'पुराना ख़त', 'Your turn'); await p.shot('turns-going', true); await p.getByLabel(FEW).fill('सब ख़ुश'); await p.tap1(END)
  await p.tap1('Your guide tells it'); await records(p); for (let i = 0; i < 5; i++) { await p.waitForTimeout(1150); await p.tap1('Next step') } await p.shot('turns-recording', true); await p.waitForTimeout(1300); await p.tap1('Stop recording'); await p.tap1('Keep this recording')
  await p.tap1('Clear it up'); await plays(p.locator('.look')); assert.equal(await p.locator('.pieces button').count(), 6); await p.shot('turns-clear', true); await p.tap1("It's all clear now"); await p.shot('turns-done', true)
  await p.getByRole('link', { name: 'Tell all of it yourself' }).click(); await talks(p); await heading(p, 'Listen back'); await p.getByText(/^An old key: now tell the whole story yourself/).waitFor()
  await p.goto(U + '/tales'); await p.goto(U + '/tales?kind=turns'); await p.getByRole('link', { name: /^An old key/ }).click(); await p.getByRole('link', { name: /^Now tell it to someone else/ }).click(); await p.reload(); await p.getByText('An old key').first().waitFor()
  await p.goto(U + '/path?level=3'); await p.getByRole('link', { name: /^Make up a story by turns/ }).click(); await heading(p, 'Make up a story by turns')
})
