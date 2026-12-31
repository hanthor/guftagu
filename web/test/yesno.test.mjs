import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { IPHONE, LAPTOP, person, speaks, latin, begin, U } from './people.mjs'

const SCREEN = { ...IPHONE, viewport: { width: 390, height: 844 } }
/** The Hindi name or sentence of each picture. */
const NAMES = new Map(readFileSync(new URL('../../app/src/main/assets/languages/ur/pointing.txt', import.meta.url), 'utf8').split('\n').filter(l => l.startsWith('= ') && !l.includes('@')).map(l => l.slice(2).split('|').map(c => c.trim())).map(c => [c[0], c[2]]))
const picture = p => p.locator('main > img.leaf').getAttribute('src').then(s => [...NAMES.keys()].filter(n => s.includes(`/art-${n}-`)).sort((a, b) => b.length - a.length)[0])
const heard = p => p.evaluate(() => window.said.at(-1)[1])
/** Whether what was just said fits the picture, as it would by ear. */
const fitsPicture = async p => { const name = NAMES.get(await picture(p)); return (await heard(p)).replace(/[।?,]/g, '').split(' ').join(' ').includes(name) }
const know = (p, ...packs) => p.evaluate(packs => { const s = JSON.parse(localStorage.getItem('guftagu-progress')); for (const x of packs) s.finished['point:' + x] = 1; localStorage.setItem('guftagu-progress', JSON.stringify(s)) }, packs)

test('sentences about known pictures are true or not, and a miss is put right', async t => {
  const p = await person(t, SCREEN); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/practise/ear'); await p.getByRole('link', { name: /Yes or no/ }).click(); await p.waitForURL('**/yesno')
  await p.getByText('This is about pictures you already know. Learn a few first.').waitFor()
  await know(p, 'sky', 'animals', 'eating'); await p.reload()
  const no = p.getByRole('button', { name: 'No', exact: true }), yes = p.getByRole('button', { name: 'Yes', exact: true }), end = p.getByRole('heading', { name: 'You understood 9 of 10' })
  await yes.waitFor(); await p.shot('yesno-phone'); const kinds = new Set()
  for (let n = 0; !await end.count(); n++) {
    assert.ok(n < 20, 'the round never ended')
    const true_ = await fitsPicture(p); kinds.add(true_)
    if (n) { await (true_ ? yes : no).click(); continue }
    await (true_ ? no : yes).click(); await p.getByRole('heading', { name: 'Not quite. This is how it is:' }).waitFor()
    assert.ok(await fitsPicture(p), 'then it is told as it is'); assert.match(await heard(p), true_ ? /^हाँ/ : /^नहीं/)
    await p.getByRole('button', { name: 'Show the words' }).click(); await p.locator('main .t').waitFor(); await p.shot('yesno-miss'); await p.getByRole('button', { name: 'Next', exact: true }).click()
  }
  assert.equal(kinds.size, 2); await p.shot('yesno-done')
  assert.ok(await p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')).finished.yesno) > 0, 'the round is kept')
  await p.getByRole('button', { name: 'Another round' }).click(); await yes.waitFor()
})

test('a helper says it aloud instead, beside the picture on a laptop', async t => {
  const p = await person(t, LAPTOP); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/]); await know(p, 'colours', 'wearing', 'sizes'); await p.goto(U + '/yesno')
  await p.getByRole('button', { name: 'With a helper' }).click(); const words = p.getByText('Say this aloud. They answer, and you tap what they said.'); await words.waitFor()
  const pic = await p.locator('main > img.leaf').boundingBox(), said = await words.boundingBox(); assert.ok(said.x >= pic.x + pic.width && pic.width >= 560); await p.shot('yesno-laptop')
})

test('yes or no has no Latin text in No English mode', async t => {
  const p = await person(t, SCREEN); await speaks(p); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  await p.goto(U + '/yesno'); await p.locator('main .button').waitFor(); assert.deepEqual(await latin(p), [])
  await know(p, 'sky', 'animals'); await p.reload(); await p.locator('.either button').first().waitFor(); assert.deepEqual(await latin(p), [])
})
