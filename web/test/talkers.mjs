// What the tests of recorded talk share: somebody who talks, and somebody who is recorded.
import assert from 'node:assert/strict'
import { IPHONE, begin, person, speaks } from './people.mjs'

/** Someone at the right level, whose browser sends nothing. */
export async function talker(t, how = IPHONE) {
  const p = await person(t, how), sent = []; p.on('request', r => { if (!['GET', 'HEAD'].includes(r.method())) sent.push(`${r.method()} ${r.url()}`) })
  t.after(() => assert.deepEqual(sent, [])); await speaks(p); await begin(p, /^Comfortable/, [/Hindi letters/]); return p
}
export const heading = (p, text) => p.locator('h1', { hasText: text }).waitFor()
/** Talks for a little over a second. */
export async function talks(p, start = 'Start talking') { await p.tap1(start); await p.locator('.clock', { hasText: '0:01' }).waitFor(); await p.tap1("I've finished") }
/** Plays what is in [box] until it has got somewhere. */
export async function plays(box) { await box.getByRole('button', { name: 'Play', exact: true }).first().click(); await box.locator('time', { hasText: /^0:01/ }).first().waitFor() }
/** Records somebody for a little over a second. */
export async function records(p, name = 'Start recording') { await p.tap1(name); await p.locator('.clock', { hasText: '0:01' }).waitFor() }
