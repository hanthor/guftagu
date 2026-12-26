// Goes through the four-picture "Everyday situations" as learners would. See web.test.mjs.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { SMALL, person, speaks, latin, large, begin, U } from './people.mjs'

const saved = p => p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')))
const next = p => p.locator('.bottom button.main').click()
/** Listens to the four pictures, finds each again (missing the first [miss] times) and finishes. [see] looks at each kind of screen. */
async function strip(p, miss = 0, see = async () => {}) {
  for (let i = 0; i < 4; i++) { await p.locator(`img.leaf[src$="-0${i + 1}.jpg"]`).waitFor(); if (!i) await see('listen'); await next(p) }
  for (let j = 0; j < 4; j++) {
    await p.locator('.which').nth(3).waitFor(); assert.ok(await p.locator('.bottom button.main').isDisabled())
    const right = p.locator(`.which:has(img[src$="-0${j + 1}.jpg"])`), wrong = p.locator(`.which:not(:has(img[src$="-0${j + 1}.jpg"]))`).first()
    await (j < miss ? wrong : right).click(); assert.equal(await p.locator('.which.right').count(), 1); assert.equal(await p.locator('.which.wrong').count(), j < miss ? 1 : 0); if (!j) await see('match'); await next(p)
  }
  await p.locator('.say').nth(3).waitFor(); assert.equal(await p.locator('.say img').count(), 4); await see('whole'); await next(p); await p.waitForURL('**/strips')
}

test('a situation is heard, matched by ear, read and kept as finished', async t => {
  const p = await person(t); await speaks(p); await begin(p, /^Comfortable/, [/Hindi letters/]); await p.goto(U)
  await p.getByRole('link', { name: /^Everyday situations/ }).click(); await p.waitForURL('**/strips'); await p.locator('.tile').nth(11).waitFor(); assert.equal(await p.locator('.tile').count(), 12)
  await p.getByRole('link', { name: /Welcoming a guest/ }).click(); await p.waitForURL('**/strip/guest')
  await p.waitForFunction(() => window.said.length === 1); assert.equal(await p.locator('.t').count(), 0, 'the words wait'); await p.tap1('Show the words'); await p.locator('.t [lang=hi]').waitFor()
  await strip(p, 1, async at => { if (at === 'whole') await p.getByText('You matched 3 of 4 by ear').waitFor(); await p.shot(`300-strip-${at}`, true) })
  await p.locator('.tile', { hasText: 'Welcoming a guest' }).getByText('Finished').waitFor()
  assert.ok((await saved(p)).finished['strip:guest'] > 0, 'as the Android app keeps it')
})

test('all twelve work without a voice, at both ends of the Hindi–Urdu spectrum', async t => {
  const p = await person(t); await begin(p, /^Comfortable/, [/Hindi letters/, /Urdu letters/])
  await p.goto(U + '/strips'); await p.locator('.tile').nth(11).waitFor(); const all = await p.locator('.tile').evaluateAll(a => a.map(x => x.getAttribute('href')))
  assert.equal(all.length, 12)
  for (const [n, at] of all.entries()) {
    if (n % 6 === 0) { await p.goto(U + '/you'); await p.locator('.panel', { hasText: 'spectrum' }).locator('.chip').nth(n ? 4 : 0).click() }
    await p.goto(U + at); await strip(p, 0, async kind => { await p.locator('.t').first().waitFor() })
  }
  assert.equal(Object.keys((await saved(p)).finished).filter(x => x.startsWith('strip:')).length, 12)
})

for (const [script, lang, tick] of [['Devanagari', 'hi', /Hindi letters/], ['Nastaliq', 'ur', /Urdu letters/]]) {
  test(`with No English, ${script}, large text and a small phone`, async t => {
    const p = await person(t, SMALL); await speaks(p); await begin(p, /^Comfortable/, [tick]); await p.goto(U + '/you'); await p.getByLabel('No English').click(); await p.waitForFunction(l => document.documentElement.lang === l, lang)
    const clean = async name => { await large(p); assert.deepEqual(await latin(p), [], name); await p.shot(`301-strip-${name}-${lang}`, true) }
    await p.goto(U + '/strips'); await p.locator('.tile').nth(11).waitFor(); await clean('list')
    await p.goto(U + '/strip/chai_stall'); await strip(p, 1, clean)
  })
}
