import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { IPHONE, SMALL, LAPTOP, person, speaks, latin, begin, large, fits, U } from './people.mjs'

const NUMBERS = new Map(readFileSync(new URL('../../app/src/main/assets/languages/ur/numbers.txt', import.meta.url), 'utf8').split('\n').filter(l => /^\d/.test(l)).map(l => l.split('|').map(c => c.trim())).map(c => [+c[0], c[2]]))
/** How a sum is said, as Market.number has it. */
const word = n => NUMBERS.get(n) ?? (n % 100 === 50 ? `साढ़े ${NUMBERS.get(Math.floor(n / 100))} सौ` : `${NUMBERS.get(Math.floor(n / 100))} सौ${n % 100 ? ' ' + NUMBERS.get(n % 100) : ''}`)
const PIECES = [500, 100, 50, 20, 10, 5], sums = t => (t.match(/\d+/g) || []).map(Number)
const done = (p, id) => p.evaluate(id => id in JSON.parse(localStorage.getItem('guftagu-progress')).finished, `market:${id}`)
const heading = p => p.locator('main h2').first().innerText(), piece = (p, n) => p.locator('.money button', { has: p.locator(`img[alt="${n}"]`) })
async function count(p, sum) { for (const n of PIECES) while (sum >= n) { await piece(p, n).first().click(); sum -= n } }
/** Pays at least [price] out of a purse, with nothing that isn't needed. */
async function pay(p, price) {
  const purse = await p.locator('.money button img').evaluateAll(all => all.map(i => +i.alt)); let down = purse.map((_, i) => i); const come = d => d.reduce((a, i) => a + purse[i], 0)
  for (const i of purse.keys()) { const less = down.filter(x => x !== i); if (come(less) >= price) down = less }
  for (const i of down) await p.locator('.money button').nth(i).click()
}
/** Every drawing on the page is there, not only its place. */
const drawn = p => p.waitForFunction(() => [...document.querySelectorAll('main img')].every(i => i.complete && i.naturalWidth > 0))
/** Goes through one visit without looking at the words. */
async function visit(p, id, shots = false) {
  await p.goto(U + `/market?n=${id}`); await p.locator('main h2').first().waitFor(); const seen = new Set()
  for (let i = 0; i < 60; i++) {
    const h = await heading(p); if (/^You understood/.test(h)) break
    await drawn(p); if (shots && !seen.has(h)) await p.shot('market-' + id.replace(':', '-') + '-' + seen.size); seen.add(h)
    if (h === 'Your turn to speak') { assert.equal(await p.getByRole('button', { name: 'Listen' }).count(), 0, "the words aren't given away"); await p.tap1("I've said it"); await p.locator('main .t').first().waitFor(); await p.tap1('Next') }
    else if (h === "It wasn't enough") await p.tap1('Next')
    else if (h === 'What do they want?') for (const n of [1, 2, 3, 4]) { if (await heading(p) === h) await p.tap1(`Picture ${n}`) }
    else if (h === 'Pay for it') { await pay(p, sums(await p.locator('main h3').first().innerText())[0]); await p.tap1('Hand it over') }
    else if (h === 'Give them their change') { const [given, price] = sums(await p.locator('main h3').first().innerText()); await count(p, given - price); await p.tap1('Hand it over') }
    else if (h === 'Is your change right?') { const [given, price] = sums(await p.locator('main h3').first().innerText()), back = await p.locator('.money img').evaluateAll(all => all.reduce((a, i) => a + +i.alt, 0)); await p.tap1(back === given - price ? 'Yes' : 'No'); assert.equal(await p.getByText('So it was right.').count(), 0) }
    else { // By ear: whichever of the four was said last.
      const prices = (await p.locator('.prices button').allInnerTexts()).map(Number); assert.equal(prices.length, 4); let right
      await assert.doesNotReject(p.waitForFunction(() => !document.querySelector('[aria-busy]') && !speechSynthesis.speaking)); await p.waitForTimeout(500); await p.waitForFunction(() => !speechSynthesis.speaking)
      for (const [, text] of (await p.evaluate(() => window.said)).reverse()) { right = prices.filter(n => text.includes(word(n))).sort((a, b) => word(b).length - word(a).length)[0]; if (right) break }
      await p.tap1(`${right}`)
    }
  }
  assert.match(await heading(p), /^You understood/); if (shots) await p.shot(`market-${id.replace(':', '-')}-end`); assert.ok(await done(p, id)); return seen
}

test('someone alone buys and sells by ear', async t => {
  const p = await person(t, IPHONE); await speaks(p, undefined, 1); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/practise/ear'); await p.getByRole('link', { name: /At the market/ }).click(); await p.locator('.bottom a', { hasText: 'Buy, by ear' }).waitFor(); await p.shot('market')
  const buy = await visit(p, 'buy:ear', true); for (const h of ['How much is it?', 'What is the price now?', 'Pay for it', 'Is your change right?']) assert.ok(buy.has(h), h)
  const sell = await visit(p, 'sell:ear', true); for (const h of ['What do they want?', 'How much do they offer?', 'Give them their change']) assert.ok(sell.has(h), h)
  await p.goto(U + '/market'); await p.locator('.bottom a', { hasText: 'Buy, aloud' }).waitFor()
})

test('then they say it themselves, on either side', async t => {
  const p = await person(t, LAPTOP); await speaks(p, undefined, 1); await begin(p, /^Just starting/, [/Hindi letters/])
  assert.ok((await visit(p, 'buy:say', true)).has('Your turn to speak')); assert.ok((await visit(p, 'sell:say', true)).has('Your turn to speak'))
})

test('two people bargain with a card each, and then swap', async t => {
  const p = await person(t, IPHONE); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.goto(U + '/market?n=two'); await p.tap1('The customer'); const mine = p.locator('[data-card=learner]'), theirs = p.locator('[data-card=helper]')
  for (const time of [0, 1]) {
    await mine.getByText(time ? /The large sum is your price/ : /Don't pay more than \d+ rupees/).waitFor(); assert.equal(await theirs.count(), 0); await drawn(p); await p.shot(`market-card-${time}`)
    await p.tap1('Hide it and pass the phone'); assert.equal(await mine.count(), 0); await p.tap1('मेरा कार्ड दिखाइए'); await theirs.waitFor(); await drawn(p); await p.shot(`market-guide-${time}`)
    assert.doesNotMatch(await p.locator('#app, body').first().innerText(), /[A-Za-z]/, 'the guide reads no English'); await p.tap1('छिपाइए और शुरू कीजिए')
    // These two needn't be the ones on the customer's card, so the second goes for the lowest price: the purse might not hold more.
    for (const k of [1, 2]) {
      await p.getByText('गाहक क्या ले रहे हैं?').waitFor(); await p.tap1(`Picture ${k}`); const prices = await p.locator('.prices button').allInnerTexts(), price = prices[k === 1 ? prices.length >> 1 : 0]; if (k === 1) await drawn(p), await p.shot(`market-price-${time}`); await p.tap1(price)
      await pay(p, +price); if (k === 1) await drawn(p), await p.shot(`market-pay-${time}`); await p.tap1('Hand it over')
      const back = p.locator('main h3', { hasText: 'They give you' }); if (await back.count()) { const [given, due] = sums(await back.innerText()); await count(p, given - due); if (k === 1) await drawn(p), await p.shot(`market-change-${time}`); await p.tap1('Hand it over') }
      assert.ok(await p.getByRole('button', { name: `Picture ${k}`, exact: true }).isDisabled())
    }
    await p.tap1("We've finished shopping"); await p.getByText(`Sold for`).first().waitFor(); await drawn(p); await p.shot(`market-after-${time}`); assert.equal(await done(p, 'two'), false); if (!time) await p.tap1('Swap parts')
  }
  await p.tap1('Finish'); await p.waitForURL('**/market'); assert.ok(await done(p, 'two'))
})

test('a price the customer cannot pay is faded, and the page says why', async t => {
  const p = await person(t, IPHONE); await speaks(p); await begin(p, /^Just starting/, [/Hindi letters/])
  await p.addInitScript(() => { Math.random = () => 7.5 / 2 ** 31 }) // A table where this happens (MarketTest finds many).
  await p.goto(U + '/market?n=two'); for (const b of ['The customer', 'Hide it and pass the phone', 'मेरा कार्ड दिखाइए', 'छिपाइए और शुरू कीजिए']) await p.tap1(b)
  const why = p.getByText("The customer doesn't have enough left for the faded prices."); let k = 1
  for (; k <= 4; k++) {
    await p.tap1(`Picture ${k}`); await p.locator('.prices').waitFor(); if (await why.count()) break
    const price = (await p.locator('.prices button').allInnerTexts()).at(-1); await p.tap1(price); await pay(p, +price); await p.tap1('Hand it over')
    const back = p.locator('main h3', { hasText: 'They give you' }); if (await back.count()) { const [given, due] = sums(await back.innerText()); await count(p, given - due); await p.tap1('Hand it over') }
  }
  assert.equal(await why.count(), 1); assert.equal(await p.getByText('जो दाम धुँधले हैं, उतने पैसे गाहक के पास नहीं बचे।').count(), 1)
  const able = await p.locator('.prices button').evaluateAll(all => all.map(b => !b.disabled)); assert.ok(able.includes(false)); assert.ok(!able.slice(able.indexOf(false)).includes(true), 'only the highest are out of reach')
  await drawn(p); await p.shot('market-short'); await p.tap1('Not this one after all'); await p.getByText('गाहक क्या ले रहे हैं?').waitFor()
})

test('the market fits a small screen with large text, and has no Latin letters without English', async t => {
  const p = await person(t, SMALL); await speaks(p, undefined, 1); await p.goto(U)
  await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  for (const n of ['', '?n=buy:ear', '?n=sell:ear', '?n=sell:say', '?n=two']) { await p.goto(U + '/market' + n); await p.locator('main h2').first().waitFor(); assert.deepEqual(await latin(p), [], n); await large(p); await fits(p, 'market' + n) }
  await p.locator('main .edge').first().click(); await p.locator('[data-card=learner]').waitFor(); assert.deepEqual(await latin(p), []); await large(p); await fits(p, 'card')
})
