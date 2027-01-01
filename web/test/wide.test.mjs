import { test } from 'node:test'
import assert from 'node:assert/strict'
import { LAPTOP, IPHONE, person, speaks, begin, inSight, large, U } from './people.mjs'

const box = async found => { await found.waitFor(); return found.boundingBox() }
const ACTIVITIES = [['/si/who_speaks', '.whiches'], ['/point/sky', '.whiches'], ['/put/room', '.board'], ['/way/near', '.board'], ['/do/body', '.deeds'], ['/book/goat', '.leaf'], ['/strip/rain', '.leaf'], ['/story/barish', '.front'], ['/talk/chai_shop', '.front'], ['/role/bag', '.leaf'], ['/sketches', '.sketch-canvas']]

test('on a laptop the picture is on one side, whole and large, with the rest beside it', async t => {
  const p = await person(t, LAPTOP); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  for (const [at, what] of ACTIVITIES) {
    await p.goto(U + at); const pic = await box(p.locator('main > ' + what)), next = await box(p.locator(`main > :not(${what})`).first())
    assert.ok(next.x >= pic.x + pic.width, `${at}: the rest is beside the picture`)
    assert.ok(pic.width >= 560, `${at}: the picture is only ${pic.width} wide`)
    const foot = await p.locator('.bottom').count() ? (await p.locator('.bottom').boundingBox()).y : 800
    assert.ok(pic.y + pic.height <= foot + 1, `${at}: the picture ends at ${pic.y + pic.height}, and the screen at ${foot}`)
    await p.shot('wide' + at.replaceAll('/', '-'))
  }
  // The picture stays while the lines go by, and through the whole of a conversation.
  await p.goto(U + '/story/barish'); await p.tap1('Now read it'); await p.locator('.lines .say').last().scrollIntoViewIfNeeded()
  assert.ok(await inSight(p.locator('main > .front img')), 'the picture stays in sight')
  await p.goto(U + '/talk/chai_shop'); await p.tap1("I've said it. Show replies"); await p.locator('main > .front').waitFor()
})

test('a tablet held upright, a phone on its side and very large text keep one column', async t => {
  for (const [how, big] of [[{ ...LAPTOP, viewport: { width: 820, height: 1180 } }], [{ ...IPHONE, viewport: { width: 932, height: 430 } }], [LAPTOP, true]]) {
    const p = await person(t, how); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
    await p.goto(U + '/si/who_speaks'); const pics = p.locator('main > .whiches'); await pics.waitFor(); if (big) await large(p)
    const pic = await box(pics), above = await box(p.locator('main > h2'))
    assert.ok(pic.y >= above.y + above.height, JSON.stringify(how.viewport)); await p.shot(`wide-one-column-${how.viewport.width}${big ? '-large' : ''}`)
    await p.goto(U + '/talk/chai_shop'); if (big) await large(p); await p.tap1("I've said it. Show replies"); await p.locator('main > .front').waitFor({ state: 'attached' }); assert.equal(await p.locator('main > .front').isVisible(), false, 'no second picture')
  }
})

test('recordings and stories have a place of their own, one tap from the first page, with what was saved', async t => {
  const p = await person(t); await begin(p); await p.goto(U)
  await p.getByRole('link', { name: /^Recordings and stories/ }).click(); await p.waitForURL('**/recordings')
  await p.getByRole('link', { name: /^Sketch a life story/ }).waitFor(); await p.shot('recordings', true)
  await p.getByRole('link', { name: /^Record or bring in a story/ }).click(); await p.waitForURL('**/studio')
  await p.getByLabel('Story title').fill('The mango tree'); await p.locator('input[type=file]').first().setInputFiles({ name: 'a.webm', mimeType: 'audio/webm', buffer: Buffer.from('sound') })
  await p.tap1('Save story'); await p.locator('[data-story-id]').waitFor()
  await p.getByRole('link', { name: 'Back', exact: true }).click(); await p.waitForURL('**/recordings')
  await p.getByRole('link', { name: 'The mango tree' }).waitFor()
})
