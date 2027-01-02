// Goes through the web version as learners would, in Chromium. Build it first: node build.mjs <packs>, or node build.mjs --few.
// SHOTS=folder keeps a picture of every screen. PACKS=1 insists that the packs' recordings are there too.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync, readdirSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'
import { IPHONE, SMALL, LAPTOP, TOP, PUBLIC, packs, person, tube, latin, day, through, begin, U } from './people.mjs'

test('a beginner with English goes from the link to reading along, and comes back the next day', async t => {
  const p = await person(t); await day(p, 0)
  await p.goto(U); await p.shot('01-welcome'); await p.getByRole('button', { name: /^Just starting/ }).click(); await p.shot('02-scripts')
  await p.tap1('Start listening'); await p.waitForURL('**/r/*'); await p.locator('.play').first().waitFor(); await p.shot('03-listen')
  assert.equal(await p.locator('.lines').count(), 0, 'no text before listening'); assert.equal(await p.getByRole('button', { name: 'Answer the questions' }).count(), 0)
  // It really plays to its end, and only then come the questions.
  await p.clock.resume?.(); await p.tap1('Play'); await p.getByRole('button', { name: 'Stop' }).waitFor(); await p.shot('04-playing')
  await p.getByRole('button', { name: 'Answer the questions' }).waitFor({ timeout: 40000 }); await p.tap1('Answer the questions')
  await p.locator('.choice').first().click(); await p.shot('05-question'); await p.locator('.bottom button').click()
  while (await p.locator('.choice').count()) { await p.locator('.choice').first().click(); await p.locator('.bottom button').click() }
  await p.shot('06-felt'); await p.tap1('Just right'); await p.shot('07-text')
  await p.tap1('Read along'); await p.locator('.say.now').first().waitFor(); await p.shot('08-read-along')
  assert.equal(await p.locator('.say p[lang=ur], .say p[lang=hi]').count(), 0, 'only roman and English for someone who reads neither')
  await p.locator('.say .icon').first().click(); await p.locator('.say.open').waitFor()
  await p.locator('.say.open .w').nth(2).click(); await p.locator('dialog mark').first().waitFor({ timeout: 8000 }); await p.locator('dialog .panel', { hasText: /Pronoun|Noun|Verb|Small word/ }).first().waitFor(); await p.shot('09-word')
  await p.locator('dialog').getByRole('button', { name: 'Play' }).first().click(); await p.locator('dialog').getByRole('button', { name: 'Stop' }).waitFor(); await p.tap1('Close')
  const first = p.url(); await p.tap1('Next recording'); await p.waitForFunction(u => location.href !== u, first); await p.locator('.play').first().waitFor()
  await p.goto(U); await p.getByText("You've done today's. One more?").waitFor(); await p.shot('10-home', true)
  await day(p, 1); await p.goto(U); await p.getByText("Today's recording").waitFor(); await p.getByText('1 heard · 1 day in a row').waitFor(); await p.shot('11-next-day')
  assert.notEqual(new URL(await p.getByRole('link', { name: 'Listen', exact: true }).evaluate(a => a.href)).pathname, new URL(first).pathname, 'something new')
})

for (const [who, app, dir, letters, level] of [['Hindi', 'हिन्दी', 'ltr', 'hi', 1], ['Urdu', 'اردو', 'rtl', 'ur', 2]]) test(`someone who reads only ${who} never meets a Latin letter`, async t => {
  const p = await person(t, SMALL), n = who.toLowerCase(), clean = async name => { assert.deepEqual(await latin(p), [], name); await p.shot(name, true) }
  await p.goto(U); await p.tap1(app); assert.equal(await p.evaluate(() => document.documentElement.dir), dir)
  // The first screen alone names all three languages.
  assert.deepEqual((await latin(p)).filter(x => !/^English$|^Language/.test(x)), []); await p.shot(`20-${n}-welcome`)
  await p.locator('.pick').nth(level).click(); await clean(`21-${n}-scripts`); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*'); await p.locator('.play').first().waitFor(); await clean(`22-${n}-listen`)
  await p.locator('.bottom button').click(); await p.locator('.bottom button.main').click()
  if (await p.locator('.choice').count()) { await p.locator('.choice').first().click(); await clean(`23-${n}-question`); await p.locator('.bottom button').click() }
  while (await p.locator('.choice').count()) { await p.locator('.choice').first().click(); await p.locator('.bottom button').click() }
  await clean(`24-${n}-felt`); await p.locator('main button.edge').nth(1).click(); await p.locator('.lines .say').first().waitFor(); await clean(`25-${n}-text`)
  assert.equal(await p.locator(`.say p:not([lang=${letters}])`).filter({ hasNot: p.locator('.none') }).evaluateAll((l, x) => l.filter(e => e.lang && e.lang !== x).length, letters), 0)
  assert.equal(await p.locator('.say p[lang]').first().getAttribute('dir'), dir)
  await p.locator('.say .icon').first().click(); await p.locator('.say.open .w').nth(1).click(); await p.locator('dialog mark').first().waitFor({ timeout: 8000 }); await p.locator('dialog p', { hasText: '…' }).waitFor({ state: 'detached' }); await clean(`26-${n}-word`); await p.locator('dialog .foot button').last().click()
  for (const [at, name] of [['/', 'home'], ['/theme/food', 'theme'], ['/all', 'all'], ['/you', 'settings'], ['/r/nothing', 'lost']]) { await p.goto(U + at); await p.locator('main').locator('.card, .panel, .button').first().waitFor(); await clean(`27-${n}-${name}`) }
})

test('the first screen turns to Hindi or Urdu at once, without waiting for the rest of the texts', async t => {
  const p = await person(t); let let_go; const held = new Promise(ok => { let_go = ok }); await p.context().route('**/a/urdu-*', async r => { await held; await r.continue() })
  await p.goto(U); await p.waitForFunction(() => performance.getEntriesByType('resource').some(e => /titles-/.test(e.name) && e.responseEnd)); await p.waitForTimeout(500)
  for (const [app, script] of [['हिन्दी', /[\u0900-\u097f]/], ['اردو', /[\u0600-\u06ff]/]]) { await p.tap1(app); assert.match(await p.locator('h1').innerText(), script); assert.deepEqual((await latin(p)).filter(x => !/^English$|^Language/.test(x)), []) }
  await p.locator('.pick').first().click(); assert.deepEqual(await latin(p), []); let_go(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*'); await p.locator('.play').first().waitFor(); assert.deepEqual(await latin(p), [])
})

test('themes, and searching in any script', async t => {
  const p = await person(t); await begin(p); await p.goto(U + '/all'); await p.getByText('Choose a theme').click()
  await p.locator('a[href="/theme/food"]').click(); await p.locator('main li').first().waitFor(); await p.shot('30-theme', true)
  // All of them at once, the shortest first.
  const many = async () => parseInt(await p.locator('[role=status]').first().textContent()), whole = await many(); assert.equal(await p.locator('main li').count(), whole); if (packs) assert.ok(whole > 100, `${whole}`)
  const secs = await p.locator('main li .card > .quiet').evaluateAll(l => l.map(e => e.textContent.split(' · ')[0].split(':')).map(([m, s]) => m * 60 + +s)); assert.deepEqual(secs, [...secs].sort((a, b) => a - b))
  if (packs) { await p.tap1('Over 90 s'); const long = await many(); assert.ok(long > 0 && long < whole); assert.equal(await p.locator('main h2').count(), 1); await p.shot('31-theme-long'); await p.getByRole('button', { name: /Over 90 s$/ }).click(); assert.equal(await many(), whole)
    // Back from one far down the list, to where it was.
    const far = p.locator('main li a').nth(80); await far.scrollIntoViewIfNeeded(); await p.waitForTimeout(300); const id = await far.getAttribute('href'), y = await p.evaluate(() => scrollY); await far.click(); await p.waitForURL('**' + id); await p.getByRole('link', { name: 'Back', exact: true }).click(); await p.waitForURL('**/theme/food'); await p.waitForTimeout(300); assert.ok(Math.abs(await p.evaluate(() => scrollY) - y) < 400, 'back to the same place') }
  const got = {}
  for (const q of ['paani', 'पानी', 'پانی']) {
    await p.goto(U + '/all'); await p.locator('main li').first().waitFor(); const all = await p.locator('[role=status]').first().textContent(); await p.getByRole('searchbox').fill(q); await p.waitForURL('**q=*'); await p.waitForFunction(all => { const n = document.querySelector('[role=status]')?.textContent; return n && n !== all }, all); await p.locator('main li').first().waitFor()
    got[q] = await p.locator('[role=status]').first().textContent(); if (q === 'paani') await p.shot('32-search')
  }
  if (packs) for (const q in got) assert.ok(parseInt(got[q]) > 20, `${q}: ${got[q]}`)
  assert.equal(got['पानी'], got['پانی'])
  // Tapping the search box is enough to fetch the text. After that the list goes from one result to the next without "One moment…" between them.
  await p.goto(U + '/all'); const text = p.waitForResponse(r => /\/a\/all-/.test(r.url())); await p.getByRole('searchbox').click(); await text
  await p.getByRole('searchbox').fill('paani'); await p.waitForFunction(n => document.querySelector('[role=status]')?.textContent === n, got.paani)
  await p.evaluate(() => { window.blinks = 0; new MutationObserver(() => { if (!document.querySelector('main [role=status]')) window.blinks++ }).observe(document.querySelector('main'), { childList: true, subtree: true }) })
  await p.getByRole('searchbox').fill('ghar'); await p.waitForFunction(n => { const now = document.querySelector('[role=status]')?.textContent; return now && now !== n }, got.paani); assert.equal(await p.evaluate(() => window.blinks), 0)
  // By title, and back to the same list afterwards.
  await p.getByRole('searchbox').fill('restaurant'); await p.getByText('Calling a restaurant').first().waitFor(); await p.getByText('Calling a restaurant').first().click(); await p.waitForURL('**/r/order')
  await p.getByRole('link', { name: 'Back', exact: true }).click(); await p.waitForURL('**/all?q=restaurant'); await p.getByText('Calling a restaurant').first().waitFor()
})

test('a shared link opens its recording for someone new', async t => {
  const p = await person(t); await p.goto(U + '/r/order'); await p.locator('h1', { hasText: 'Calling a restaurant' }).waitFor(); await p.shot('33-shared-link')
  const page = await (await fetch(U + '/r/order')).text()
  assert.match(page, /<title>Calling a restaurant · Guftagu<\/title>/); assert.match(page, /og:title" content="Calling a restaurant/); assert.match(page, /og:image" content="https:\/\/[^"]+\/a\/preview.png"/); assert.match(page, /og:url" content="https:\/\/[^"]+\/r\/order"/)
  await p.tap1('Skip ahead'); await through(p); await p.tap1('Next recording'); await p.getByRole('button', { name: /^Just starting/ }).waitFor()
  assert.equal((await fetch(U + '/r/nothing')).status, 404)
})

test('the words can be seen on the first listen, and then the answers do not count', async t => {
  const p = await person(t); await p.goto(U + '/r/dar'); await p.locator('.play').first().waitFor(); assert.equal(await p.locator('.say').count(), 0)
  await p.tap1('Show me the words'); await p.locator('.say').first().waitFor(); await p.shot('34-words-first', true); await p.tap1('Hide the words'); assert.equal(await p.locator('.say').count(), 0)
  await p.tap1('Skip ahead'); await through(p); await p.locator('.say').first().waitFor()
  const { right, asked } = await p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')).heard.dar); assert.deepEqual([right, asked], [0, 0])
})

test('what is kept plays without the internet', async t => {
  const p = await person(t), c = p.context(); await begin(p); const id = p.url().split('/').pop()
  await looked(p); await p.getByRole('button', { name: /^Keep for offline/ }).click(); await p.getByText('Kept. They play without the internet.').waitFor(); await p.shot('40-kept')
  await c.setOffline(true); await p.goto(U); await p.getByText("You're offline. These are the recordings you kept.").waitFor(); await p.shot('41-offline-home', true)
  await p.locator(`a[href="/r/${id}"]`).first().click(); await p.tap1('Play'); await p.getByRole('button', { name: 'Stop' }).waitFor(); await p.tap1('Skip ahead'); await through(p)
  await p.locator('.say .icon').first().click(); await p.locator('.say.open .w').nth(1).click(); await p.locator('dialog mark, dialog .quiet:has-text("Nobody")').first().waitFor(); await p.tap1('Close')
  await p.goto(U + '/all?q=paani'); await p.locator('main li').first().waitFor()
  const other = id === 'dar' ? 'order' : 'dar'
  await p.goto(U + '/r/' + other); await p.tap1('Play'); await p.getByText("You're offline, and this one isn't kept in this browser.").waitFor(); await p.shot('42-offline-not-kept')
  await c.setOffline(false); await p.you(); await p.getByText(/^1 recording · /).waitFor(); await p.tap1('Remove them all'); await p.getByText('Keep a recording, or a whole theme').waitFor()
})

test('the short ones of a theme can be kept together', { skip: !packs }, async t => {
  const p = await person(t); await begin(p); await p.goto(U + '/theme/nature'); await p.tap1('Under 20 s'); const b = p.getByRole('button', { name: /^Keep these \d+ for offline · \d/ }); await b.waitFor(); await b.click()
  await p.getByText('All of these are kept offline').waitFor(); await p.shot('43-theme-kept', true); await p.context().setOffline(true); await p.goto(U + '/theme/nature')
  await p.locator('main li a').first().click(); await p.tap1('Play'); await p.getByRole('button', { name: 'Stop' }).waitFor()
})

test("the Android app's backup goes in and comes out whole", async t => {
  const p = await person(t); const android = join(TOP, 'core/src/commonTest/data/backup-1.10.json'); await begin(p); await p.you(); await p.getByText('Backup', { exact: true }).waitFor(); await p.shot('50-settings', true)
  const put = async f => { await p.locator('input[type=file]').setInputFiles(f); await p.shot('51-replace'); await p.tap1('Replace') }
  const take = async () => { const [d] = await Promise.all([p.waitForEvent('download'), p.tap1('Save backup')]); assert.equal(d.suggestedFilename(), 'guftagu-backup.json'); return readFileSync(await d.path(), 'utf8') }
  const mine = await take(); await put({ name: 'x.json', mimeType: 'application/json', buffer: Buffer.from('{"hello":1}') }); await p.getByText("That file isn't a Guftagu backup. Nothing was changed.").waitFor(); assert.deepEqual(JSON.parse(await take()), JSON.parse(mine))
  await put(android); await p.getByText('Backup restored.').waitFor(); const back = await take()
  // Words looked up and clips from videos came later than this backup, so none are added.
  assert.deepEqual(JSON.parse(back), { looked: [], scenes: [], ...JSON.parse(readFileSync(android, 'utf8')) })
  // Its very text is what core's SharedTest loads, on the phones' side.
  if (process.env.WRITE) writeFileSync(join(TOP, 'core/src/commonTest/data/backup-web.json'), back)
  assert.equal(back, readFileSync(join(TOP, 'core/src/commonTest/data/backup-web.json'), 'utf8'), 'WRITE=1 writes it anew')
  await p.goto(U); await p.getByText('4 heard').waitFor(); await p.shot('52-home-after-backup')
})
test('a clip from a video is marked, kept, played and removed', async t => {
  const p = await person(t); await tube(p); await begin(p); await p.goto(U + '/library/videos'); await p.getByText('Clips from YouTube').click()
  await p.getByLabel('Link to a video').fill('https://example.com/x'); await p.tap1('Go to this video'); await p.getByText("That isn't a link to one video on YouTube.").waitFor(); await p.shot('60-videos', true)
  await p.getByLabel('Link to a video').fill('https://youtu.be/abcdefghijk?t=40'); await p.tap1('Go to this video'); await p.getByText('Nothing comes from YouTube until you tap.').waitFor(); await p.shot('61-video', true)
  assert.deepEqual(p.tube, [], 'nothing is asked of YouTube before the tap')
  await p.tap1('Watch it here. YouTube will see your visit'); await p.getByRole('button', { name: 'Start here' }).and(p.locator(':enabled')).click()
  assert.equal(p.tube.length, 1); assert.match(p.tube[0][0], /\/embed\/abcdefghijk\?.*start=40/); assert.equal(p.tube[0][1], U + '/')
  const size = await p.locator('.tube iframe').boundingBox(); assert.ok(size.width >= 356 && size.height >= 200 && Math.abs(size.width / size.height - 16 / 9) < .1, JSON.stringify(size))
  await p.getByRole('button', { name: 'Stop here' }).and(p.locator(':enabled')).click(); await p.tap1('The end, one second later'); await p.tap1('Play just this clip')
  await p.getByLabel('A name for this video').fill('Tea <b>shop</b>'); await p.getByLabel('What was said').fill('वे चाय बेचते हैं।'); await p.shot('62-marked', true)
  // The player stays in sight and clear while the page scrolls.
  await p.evaluate(() => scrollTo(0, 9999)); const on = await p.locator('.tube iframe').evaluate(f => { const b = f.getBoundingClientRect(); return [[.1, .1], [.5, .5], [.9, .95]].every(([x, y]) => document.elementFromPoint(b.x + b.width * x, b.y + b.height * y) === f) }); assert.ok(on)
  await p.tap1('Keep this clip'); await p.getByText('Kept in this browser.').waitFor(); await p.getByText('वे चाय बेचते हैं।').waitFor(); await p.shot('63-kept', true)
  await p.goto(U + '/videos'); await p.getByText('Tea <b>shop</b>').click(); await p.getByText('वे चाय बेचते हैं।').waitFor()
  const [c] = await p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')).scenes); assert.equal(c.video, 'abcdefghijk'); assert.ok(c.from >= 40 && c.to - c.from >= 1.9)
  await p.tap1('Remove this clip'); await p.tap1('Remove'); assert.equal(await p.getByText('वे चाय बेचते हैं।').count(), 0)
  assert.deepEqual(await p.evaluate(() => JSON.parse(localStorage.getItem('guftagu-progress')).scenes), [])
})
test('each show on the video page says how hard it likely is and which way it leans', async t => {
  const p = await person(t); await tube(p); await begin(p); await p.goto(U + '/videos')
  await p.getByText('How hard each one is, is our guess from what it is. Nobody here has listened to judge.').waitFor()
  await p.locator('.list a', { hasText: 'A tale from Lucknow' }).getByText('Likely middling: a story told or read aloud · Leans Urdu').waitFor()
  await p.locator('.list a', { hasText: 'Small home, big dreams' }).getByText('Likely harder: people talking at their own speed · Leans Hindi').waitFor(); await p.shot('59-shows', true)
  await p.locator('.list a', { hasText: 'A tale from Lucknow' }).click(); await p.getByText('Likely middling: a story told or read aloud · Leans Urdu').waitFor()
})
test("a video that can't be played here says so, in Urdu too, on a small phone", async t => {
  const p = await person(t, SMALL); await tube(p, 150); await begin(p); await p.you(); await p.getByLabel('No English').click(); await p.waitForFunction(() => document.documentElement.lang !== 'en'); await p.goto(U + '/videos'); await p.locator('.list a').first().waitFor(); await p.shot('64-videos-no-english', true); assert.deepEqual(await latin(p), [])
  await p.locator('.list a').first().click(); await p.locator('.panel .main').click(); await p.locator('[role=alert] b').waitFor(); await p.shot('65-no-video', true); assert.deepEqual(await latin(p), [])
  assert.equal(await p.locator('iframe').count(), 0); assert.match(await p.locator('.panel a').first().getAttribute('href'), /^https:\/\/www\.youtube\.com\/watch\?v=/)
})
test('no English shows while a page loads, for those who chose none', async t => {
  const p = await person(t); await begin(p); await p.you(); await p.getByLabel('No English').click(); await p.waitForFunction(() => document.documentElement.lang !== 'en')
  // The core comes only when let go, as on a slow connection. Nothing may answer in its place.
  await p.evaluate(async () => { for (const r of await navigator.serviceWorker.getRegistrations()) await r.unregister(); for (const k of await caches.keys()) await caches.delete(k) })
  let go; const held = new Promise(r => { go = r }); await p.context().route(/\/a\/core-/, async r => { await held; await r.continue() })
  await p.goto(U + '/videos', { waitUntil: 'commit' }); await p.waitForFunction(() => document.documentElement.lang !== 'en'); assert.deepEqual(await latin(p), []); assert.equal(await p.locator('.list a').count(), 0); await p.shot('66-one-moment')
  go(); await p.locator('.list a').first().waitFor(); assert.deepEqual(await latin(p), [])
})
test('it can be used with a keyboard alone, on a laptop', async t => {
  const p = await person(t, LAPTOP); await p.goto(U); const on = () => p.evaluate(() => document.activeElement.textContent)
  const to = async (text, key = 'Enter') => { for (let i = 0; i < 40; i++) { await p.keyboard.press('Tab'); if ((await on()).startsWith(text)) return p.keyboard.press(key) } assert.fail(`no way to ${text} by Tab`) }
  await p.shot('60-laptop-welcome'); await to('Getting by'); await to('Start listening'); await p.waitForURL('**/r/*'); await p.locator('.play').first().waitFor(); await to('Skip ahead'); await to('Answer the questions')
  while (await p.locator('.choice').count()) { const c = await p.locator('.choice').first().textContent(); await to(c); await to((await p.locator('.bottom button').textContent())) }
  await to('Just right'); await p.locator('.say .icon').first().focus(); await p.keyboard.press('Enter'); await p.keyboard.press('Tab'); assert.equal(await p.evaluate(() => document.activeElement.className), 'w'); await p.shot('61-laptop-text'); await p.keyboard.press('Enter')
  await p.locator('dialog mark').first().waitFor({ timeout: 8000 }); /* Whichever word comes first, it is explained in English. */ await p.waitForFunction(() => [...document.querySelectorAll('dialog .panel')].some(x => /[a-z]{2,}/.test(x.textContent)), null, { timeout: 8000 }); await p.shot('62-laptop-word'); await p.keyboard.press('Escape'); await p.locator('dialog').waitFor({ state: 'detached' })
})

// ---- The word being said. What is marked is compared with the files of times, read here on their own.
const ASSETS = join(TOP, 'app/src/main/assets/languages/ur'), voices = readFileSync(join(ASSETS, 'voices.txt'), 'utf8')
/** The lines of a recording from [text], each with when its Devanagari words are said, or null if only the line is timed. */
function timed(id, text, times) {
  const block = (t, start) => t.split(/^(?=#)/m).find(b => start(b.slice(1).split('\n')[0]))?.split('\n').slice(1) || [], rows = block(times, h => h === id)
  return block(text, h => h.split('|')[0].trim() === id).filter(l => l[0] === '=').map((l, i) => {
    const [from, to, , hi] = l.slice(1).split('|').map(x => x.trim()), words = hi.replace(/^[A-Z]: /, '').split(/\s+/); let at = +from; const said = []
    for (const c of rows[i] || '') { at += (c.charCodeAt(0) - 48) * .02; if (c !== '~') said.push(at) }
    return { from: +from, to: +to, words, said: said.length ? said : null }
  })
}
const own = id => timed(id, voices, readFileSync(join(ASSETS, 'times.txt'), 'utf8'))
/** Keeps hold of the page's sound, so that a test can move it, and of each word marked with the time it was. */
/** Waits until the offline worker looks after this page. A page still loading as the worker takes over can be left out until its next load, so loads it once more. If that fails too, says how far the worker had come. */
const looked = async p => {
  const has = timeout => p.waitForFunction(() => navigator.serviceWorker.controller, null, { timeout })
  await has(5000).catch(async () => { await p.reload(); await has(15000) }).catch(async e => {
    const far = await p.evaluate(async () => { const r = await navigator.serviceWorker.getRegistration(); return JSON.stringify({ registered: !!r, installing: r?.installing?.state, waiting: r?.waiting?.state, active: r?.active?.state, kept: await caches.keys() }) })
    throw new Error(`The offline worker never took over: ${far}`, { cause: e })
  })
}
const listen = p => p.addInitScript(() => {
  const Sound = window.Audio; window.Audio = function (...a) { return window.sounding = new Sound(...a) }
  window.marks = lang => [...document.querySelectorAll(`.say.now p[lang=${lang}] .said`)].map(w => w.textContent).join(' ')
  window.seen = (secs, lang = 'hi') => new Promise(ok => { const l = [], end = performance.now() + secs * 1000; const look = () => { l.push([sounding.currentTime, marks(lang), document.querySelectorAll('.say.now').length]); performance.now() < end ? requestAnimationFrame(look) : ok(l) }; look() })
})
/** Goes to the text of a recording, with every script on. */
async function text(p, id) {
  await p.goto(U + '/r/' + id); await p.tap1('Skip ahead'); await through(p); await p.locator('.say').first().waitFor()
  for (const x of ['देवनागरी', 'نستعلیق', 'Roman']) { const b = p.locator('.chip', { hasText: x }); if (await b.getAttribute('aria-pressed') === 'false') await b.click() }
}
/** Each word was marked while it was being said, give or take a tenth of a second, and none outside. */
function right(lines, seen) {
  const at = t => { const l = lines.findLast(l => t >= l.from && t <= l.to), i = l?.said?.findLastIndex(s => s <= t) ?? -1; return i < 0 ? '' : l.words[i] }
  const wrong = seen.filter(([t, w]) => ![t - .1, t - .05, t, t + .05, t + .1].some(x => at(x) === w))
  assert.ok(seen.length > 5, `${seen.length} looks`); assert.deepEqual(wrong, [])
}

test('the word being said is marked in every script, also after a jump, slowly and once more', async t => {
  const p = await person(t), lines = own('khana'); await listen(p); await text(p, 'khana')
  await p.evaluate(() => { window.changes = 0; new MutationObserver(l => { changes += l.length }).observe(document.querySelector('.lines'), { attributes: true, childList: true, characterData: true, subtree: true }) })
  await p.tap1('Read along'); await p.locator('.say.now .said').first().waitFor()
  const seen = await p.evaluate(() => seen(4)); right(lines, seen); const words = new Set(seen.map(x => x[1])).size; assert.ok(words > 4, `${words} words`)
  // The page is touched only when the word changes, in each of three scripts, and not at every look.
  const changes = await p.evaluate(() => changes); assert.ok(changes < words * 12 + 30, `${changes} changes for ${words} words`)
  for (const x of ['ur', 'hi-Latn']) assert.ok((await p.evaluate(x => seen(1.5, x), x)).filter(m => m[1]).length > 5, x)
  assert.equal(await p.locator('.lines[aria-live], .lines [aria-live], .lines [role=status]').count(), 0, 'nothing reads the words out one by one')
  // To a word further on, and back again.
  const far = lines.findLast(l => l.said?.length > 6); assert.ok(far !== lines[0])
  for (const l of [far, lines[0]]) { await p.evaluate(at => { sounding.currentTime = at }, l.said[2] + .02); await p.waitForFunction(w => marks('hi') === w, l.words[2], { polling: 'raf' }); right(lines, await p.evaluate(() => seen(.6))) }
  // Turning a script off and on in the middle keeps the mark.
  await p.locator('.chip', { hasText: 'Roman' }).click(); await p.locator('.say.now p[lang=hi] .said').first().waitFor(); right(lines, await p.evaluate(() => seen(.4)))
  // Stopped by the learner or by a phone call, nothing is being said.
  await p.evaluate(() => sounding.pause()); await p.locator('.said').first().waitFor({ state: 'detached' }); assert.equal(await p.locator('.say.now').count(), 0); await p.locator('.chip', { hasText: 'Roman' }).click()
  await p.tap1('Slower'); await p.locator('.said').first().waitFor(); assert.equal(await p.evaluate(() => sounding.playbackRate), .75); right(lines, await p.evaluate(() => seen(2.5))); await p.shot('80-word'); await p.tap1('Stop')
  // One line, twice.
  const n = lines.indexOf(far); for (const _ of [1, 2]) { await p.locator('.say .icon').nth(n).click(); await p.waitForFunction(w => marks('hi') === w, far.words[1], { polling: 'raf' }); right(lines, await p.evaluate(() => seen(.5)))
    // It shows in every script, in the open line too, whose Urdu words have a line of their own under them.
    const look = await p.locator('.say.open .said').evaluateAll(l => l.map(e => [e.dataset.s, getComputedStyle(e).backgroundColor])); assert.deepEqual([...new Set(look.map(x => x[0]))].sort(), ['hi', 'ro', 'ur']); assert.ok(look.every(x => x[1].startsWith('rgba(233, 180, 76')), JSON.stringify(look)) }
  await p.locator('.say.now').waitFor({ state: 'detached' }); assert.equal(await p.locator('.said').count(), 0)
})

test('a line whose words have no times lights up whole', async t => {
  const id = [...voices.matchAll(/^# (\w+) \|/gm)].map(m => m[1]).find(i => own(i).some(l => !l.said) && own(i).some(l => l.said)), lines = own(id), n = lines.findIndex(l => !l.said)
  const p = await person(t); await listen(p); await text(p, id); await p.locator('.say .icon').nth(n).click(); await p.locator('.say').nth(n).and(p.locator('.now')).waitFor()
  assert.ok((await p.evaluate(() => seen(1))).every(m => !m[1])); assert.equal(await p.locator('.say').nth(n).locator('.said').count(), 0)
})

test('the word is marked where other people say it, too', async t => {
  const p = await person(t); await listen(p); await text(p, 'order'); await p.locator('.say .icon').first().click(); await p.locator('.say.open .w').nth(1).click(); await p.locator('dialog mark').first().waitFor()
  await p.locator('dialog').getByRole('button', { name: 'Play', exact: true }).first().click(); await p.locator('dialog .said').first().waitFor(); await p.shot('81-word-of-others')
  await p.tap1('Stop'); await p.locator('dialog .said').first().waitFor({ state: 'detached' }); assert.ok(await p.locator('dialog mark').count(), 'and the word asked about is marked again')
})

test("a downloaded recording's word times come with its text, are kept with it and go with it", { skip: !readdirSync(join(PUBLIC, 't')).length }, async t => {
  const files = readdirSync(join(ASSETS, 'times')), at = readdirSync(join(PUBLIC, 't')).map(f => [f.slice(0, -4), readFileSync(join(PUBLIC, 't', f), 'utf8')])
  const [id, , lines] = at.map(([id, text]) => { const own = text.split('\n#')[0]; return own.includes('\n~') ? [id, own, timed(id, own, `#${id}\n` + own.split('\n').filter(l => l[0] === '~').map(l => l.slice(1)).join('\n'))] : null }).find(x => x && x[2].length < 12 && x[2][0].said?.length > 8 && x[2][0].to - x[2][0].from > 4)
  assert.ok(files.some(f => readFileSync(join(ASSETS, 'times', f), 'utf8').includes(`#${id}\n`)))
  const p = await person(t), c = p.context(); await listen(p); await begin(p)
  // Wait here before going on: a page opened while the worker is still installing may never be taken over.
  await looked(p); await p.goto(U + '/r/' + id); await looked(p)
  await p.getByRole('button', { name: /^Keep for offline/ }).click(); await p.getByText('Kept. They play without the internet.').waitFor(); await c.setOffline(true)
  await text(p, id); await p.locator('.say .icon').first().click(); await p.locator('.say.now .said').first().waitFor(); right(lines, await p.evaluate(() => seen(2))); await p.shot('82-word-offline')
  await c.setOffline(false); await p.you(); await p.tap1('Remove them all'); await p.getByText('Keep a recording, or a whole theme').waitFor()
  assert.deepEqual(await p.evaluate(async () => (await (await caches.open('kept')).keys()).map(r => r.url)), [])
})

test('dark, with large text, on a small phone', async t => {
  const p = await person(t, { ...SMALL, colorScheme: 'dark', reducedMotion: 'reduce' }); await p.addInitScript(() => addEventListener('DOMContentLoaded', () => { document.documentElement.style.fontSize = '200%' }))
  await p.goto(U); await p.shot('70-dark-welcome', true); await p.getByRole('button', { name: /^Comfortable/ }).click(); await p.getByLabel(/Hindi letters/).check(); await p.getByLabel(/Urdu letters/).check(); await p.shot('71-dark-scripts', true); await p.tap1('Start listening'); await p.waitForURL('**/r/*'); await p.locator('.play').first().waitFor(); await p.shot('72-dark-listen', true)
  await p.tap1('Skip ahead'); await p.locator('.bottom button.main').click(); await p.shot('73-dark-question', true); while (await p.locator('.choice').count()) { await p.locator('.choice').first().click(); await p.locator('.bottom button').click() } await p.tap1('Just right'); await p.shot('74-dark-text', true)
  // Holding a word asks about it, with no need to open its line.
  const w = await p.locator('.say .w').nth(2).boundingBox(); await p.locator('.say .w').nth(2).dispatchEvent('pointerdown', { button: 0, clientX: w.x + 5, clientY: w.y + 5 }); await p.locator('dialog').waitFor(); await p.locator('dialog mark').first().waitFor({ timeout: 8000 }); await p.shot('75-dark-word')
  await p.goto(U); await p.shot('76-dark-home', true)
})

test('the ones marked "!" are never suggested', async t => {
  const p = await person(t); await begin(p); const held = readFileSync(join(TOP, 'library/titles.txt'), 'utf8').split('\n').filter(l => l[0] !== '#' && l.split('|')[1]?.includes('!')).map(l => l.split('|')[0].trim()); assert.ok(held.length > 0)
  const seen = await p.evaluate(async core => {
    const { Web } = await import(core), get = async x => (await fetch(document.querySelector(`link[href*="/a/${x}-"]`).href)).text(), content = JSON.parse(await get('content')), index = await get('index'), titles = await get('titles'), seen = []
    for (let level = 1; level <= 4; level++) { let day = 20000; const w = new Web(n => content[n] || '', index, titles, null, () => day, () => {}); w.level(level); w.reads(false, false, false); w.welcomed()
      for (let i = 0; i < 60; i++) { const n = w.next(); seen.push(n.today.id, ...n.ahead.map(r => r.id)); w.finish(n.today.id, 'RIGHT', 1, 1, 1); if (i % 2) day++ }
    }
    return [...new Set(seen)]
  }, (await p.locator('link[rel=modulepreload]').first().getAttribute('href')))
  assert.ok(seen.length > (packs ? 150 : 5)); assert.deepEqual(seen.filter(i => held.includes(i)), [])
})

test('the first visit is small, and quick on a slow phone line', async t => {
  const p = await person(t, { ...IPHONE, serviceWorkers: 'block' }), cdp = await p.context().newCDPSession(p); let bytes = 0, sound = 0; const parts = []
  const kinds = new Map(); await cdp.send('Network.enable'); cdp.on('Network.responseReceived', e => kinds.set(e.requestId, e.response.url)); cdp.on('Network.loadingFinished', e => { const u = kinds.get(e.requestId) || ''; if (u.includes('/audio/')) sound += e.encodedDataLength; else if (u.startsWith(U)) { bytes += e.encodedDataLength; parts.push([u.slice(U.length), Math.round(e.encodedDataLength / 1e3)]) } })
  // The same slow 4G and slow processor as Lighthouse's phone test.
  await cdp.send('Network.emulateNetworkConditions', { offline: false, latency: 150, downloadThroughput: 1.6e6 / 8, uploadThroughput: 750e3 / 8 }); await cdp.send('Emulation.setCPUThrottlingRate', { rate: 4 })
  const start = Date.now(); await p.goto(U, { waitUntil: 'commit' }); await p.getByRole('button', { name: /^Just starting/ }).click(); const asked = Date.now() - start; await p.tap1('Start listening'); await p.getByRole('button', { name: 'Play', exact: true }).waitFor(); const ready = Date.now() - start
  const toHear = Date.now(); await p.tap1('Play'); await p.getByRole('button', { name: 'Stop' }).waitFor(); const heard = Date.now() - toHear; await p.waitForTimeout(3000)
  t.diagnostic(`${Math.round(bytes / 1e3)} KB without sound, ${Math.round(sound / 1e3)} KB of sound; first question after ${asked} ms, first recording open after ${ready} ms, playing ${heard} ms after Play`); t.diagnostic(parts.map(x => x.join(' ')).join(', '))
  assert.ok(bytes < 1e6, `${bytes} bytes`); assert.ok(asked < 6000, `${asked} ms`)
})

test('a learner hears several people answer a question, records an answer and hears it back, and it goes nowhere', async t => {
  const p = await person(t, { ...IPHONE, serviceWorkers: 'block' }), asked = []
  // CI's one small pack has no question that several people answer, so three more are added here, who share the sound and the text of its one monologue.
  const ask = readFileSync(join(ASSETS, 'rounds.txt'), 'utf8').split('\n').find(l => l.startsWith('@ ')).slice(2), real = 'x1801274861'
  const more = [['round1', 'Woman, 18-30'], ['round2', 'Man, 18-30'], ['round3', 'Woman, 30-45']]
  const edit = (url, change) => p.context().route(url, async r => { const id = new URL(r.request().url()).pathname.match(/round\d/)?.[0], got = await r.fetch(id && { url: r.request().url().replace(id, real) }); await r.fulfill(change ? { response: got, body: change(await got.text(), id) } : { response: got }) })
  await edit('**/a/index-*.txt', x => x + '%test|Test|urdu\n' + more.map(([id, who]) => `#${id}|1|1|Booking a cab|Lucknow|${who}|19.8\n?${id}|${ask}\n`).join(''))
  await edit('**/t/round*.txt', (x, id) => x.replaceAll(real, id).replace('Woman, 18-30', new Map(more).get(id)).replace(/^#.*$/m, `$&\n@ ${ask} | ${ask}`))
  await edit('**/audio/round*.ogg')
  await begin(p, /^Very comfortable/)
  await p.practise('speaking'); await p.getByRole('link', { name: /^One question, several voices/ }).click(); await p.shot('90-speaking')
  await p.locator('main a.card').first().click(); await p.shot('91-question'); await p.tap1('Listen to the first')
  let voices = 1
  for (; ; voices++) {
    await p.locator('.play button', { hasText: 'Play' }).waitFor(); assert.equal(await p.locator('.lines').count(), 0, 'no text before listening')
    if (voices === 1) { await p.tap1('Show me the words'); await p.locator('.lines .say').first().waitFor(); await p.shot('92-voice') }
    if (!await p.getByRole('button', { name: 'Next voice' }).count()) break
    await p.tap1('Next voice')
  }
  assert.ok(voices >= 3 && voices <= 5, `${voices} voices`); await p.tap1("That's everyone")
  const kept = () => p.evaluate(async () => JSON.stringify([Object.keys(localStorage), sessionStorage.length, (await indexedDB.databases()).length]))
  const before = await kept(); p.context().on('request', r => asked.push(r.url()))
  await p.tap1('Record my answer'); await p.getByRole('button', { name: 'Stop', exact: true }).waitFor(); await p.waitForTimeout(1200); await p.tap1('Stop')
  const take = p.locator('audio'); await take.waitFor(); await p.shot('93-answer')
  await take.evaluate(a => new Promise((ok, no) => { a.onended = ok; a.onerror = no; a.play().catch(no) }))
  assert.ok(await take.evaluate(a => a.currentTime > .5), 'it played back')
  assert.deepEqual(asked.filter(u => !u.startsWith('blob:')), [], 'nothing leaves the page'); assert.equal(await kept(), before)
  // Leaving the page lets go of it.
  const url = await take.getAttribute('src'); await p.evaluate(() => { window.gone = []; const was = URL.revokeObjectURL; URL.revokeObjectURL = u => { gone.push(u); was(u) } })
  await p.getByRole('link', { name: 'Back' }).click(); await p.locator('main a.card').first().waitFor()
  assert.deepEqual(await p.evaluate(() => gone), [url])
})

test('four tabs, and everything has its home in one of them', async t => {
  const p = await person(t); await begin(p); await p.goto(U)
  const tabs = p.getByRole('navigation'), tab = name => tabs.getByRole('link', { name, exact: true }).click()
  for (const step of ['Take in', 'Use it']) await p.getByRole('heading', { name: step, exact: true }).waitFor()
  await tab('Library'); await p.waitForURL('**/library'); await p.getByRole('heading', { name: 'Library', level: 1 }).waitFor()
  for (const [name, at] of [['Real voices', '/all'], ['Videos', '/library/videos'], ['Picture books', '/books'], ['Everyday scenes', '/strips'], ['Stories', '/stories'], ['Recordings and stories', '/recordings']]) assert.equal(await p.getByRole('link', { name: new RegExp('^' + name) }).getAttribute('href'), at)
  await p.shot('210-library', true)
  await tab('Practise'); await p.waitForURL('**/practise'); await p.shot('211-practise', true)
  for (const [name, at] of [['My words', '/words'], ['Conversations', '/talks'], ['Speaking', '/practise/speaking'], ['Learn to read', '/reading'], ['By ear', '/practise/ear'], ['Together', '/practise/together']]) assert.equal(await p.getByRole('link', { name: new RegExp('^' + name) }).getAttribute('href'), at)
  await tab('You'); await p.waitForURL('**/you'); assert.equal(await tabs.locator('[aria-current]').innerText(), 'You')
  // A page opened by its address leads back to the part it belongs to.
  for (const [at, home] of [['/talks', '/practise'], ['/phonemes', '/practise/ear'], ['/books', '/library'], ['/watching', '/library/videos'], ['/studio', '/recordings'], ['/sketches', '/recordings'], ['/recordings', '/']]) { await p.goto(U + at); assert.equal(await p.getByRole('link', { name: 'Back', exact: true }).getAttribute('href'), home, at) }
})

test('By ear puts what starts at another level behind one Other levels fold', async t => {
  const p = await person(t); await begin(p); await p.goto(U + '/practise/ear')
  await p.getByRole('heading', { name: 'For your level' }).waitFor(); const fold = p.locator('details', { has: p.getByText('Other levels', { exact: true }) })
  assert.equal(await fold.count(), 1); assert.equal(await p.getByRole('link', { name: /^First words, one at a time/ }).count(), 1)
  assert.equal(await fold.getByRole('link', { name: /Days, the clock and the weather/, includeHidden: true }).count(), 1); assert.equal(await fold.getByRole('link', { name: /^First words/, includeHidden: true }).count(), 0)
  assert.equal(await p.getByRole('link', { name: /Days, the clock and the weather/ }).isVisible(), false)
  await fold.getByText('Other levels', { exact: true }).click(); await fold.getByRole('heading', { name: /^Level 2:/ }).waitFor(); await fold.getByRole('link', { name: /Days, the clock and the weather/ }).click(); await p.waitForURL('**/when')
})

/** Someone at [level], who may be listening only, and where each named link on a Practise sub-page is found: 'open' under For your level, or in the 'fold'. */
async function learner(t, level, listenOnly = false, how) {
  const p = await person(t, how); await begin(p)
  if (level > 1 || listenOnly) { await p.you(); if (level > 1) await p.locator('button.chip', { hasText: new RegExp('^Level ' + level + ':') }).click(); if (listenOnly) await p.getByLabel('Listening-only start').check() }
  return p
}
async function where(p, sub, links) {
  await p.goto(U + '/practise/' + sub); await p.getByRole('heading', { name: 'For your level' }).waitFor(); const found = {}
  for (const name of links) {
    const all = await p.getByRole('link', { name, includeHidden: true }).count(), inside = await p.locator('details.levels').getByRole('link', { name, includeHidden: true }).count()
    assert.equal(all, 1, String(name)); found[name] = inside ? 'fold' : 'open'
  }
  return found
}
/** What the page shows, in order: each heading as 'H:' and then each card. */
const laid = p => p.locator('main h2, main a.card').evaluateAll(all => all.map(e => (e.tagName === 'H2' ? 'H:' : '') + e.textContent.trim()))

test('By ear and Together open at the learner\'s own level, and the levels below it go in the fold', async t => {
  const p = await learner(t, 4)
  assert.deepEqual(await where(p, 'ear', [/^Days, the clock and the weather/, /^First words, one at a time/]), { '/^Days, the clock and the weather/': 'open', '/^First words, one at a time/': 'fold' })
  assert.deepEqual(await where(p, 'together', [/^Sentence by sentence/, /^Practise with someone/, /^Talks that stretch you/]), { '/^Sentence by sentence/': 'open', '/^Practise with someone/': 'fold', '/^Talks that stretch you/': 'fold' })
})

test('The opened Other levels fold spaces its cards and lays them in two columns on a broad screen', async t => {
  const p = await learner(t, 4, false, LAPTOP); await p.practise('together'); const cards = p.locator('details.levels a.card'); await cards.first().waitFor()
  const boxes = await cards.evaluateAll(all => all.map(e => { const r = e.getBoundingClientRect(); return { x: r.x, y: r.y, w: r.width, h: r.height } })), page = await p.locator('main.page').boundingBox()
  assert.ok(boxes.length >= 4, 'cards in the fold'); assert.ok(boxes.every(b => b.w < page.width * .6), 'no card runs the whole width')
  assert.equal(new Set(boxes.map(b => Math.round(b.x))).size, 2, 'two columns'); assert.equal(Math.round(boxes[0].y), Math.round(boxes[1].y), 'the first two share a row')
  for (let i = 0; i < boxes.length; i++) { const above = boxes.slice(0, i).filter(b => b.y + b.h <= boxes[i].y + 1); if (above.length) assert.ok(boxes[i].y - Math.max(...above.map(b => b.y + b.h)) > 4, 'a gap between rows of cards') }
  const head = await p.locator('details.levels h2').first().boundingBox(); assert.ok(boxes[0].y - (head.y + head.height) > 4, 'a gap under the level heading')
})

test('Speaking puts Tell me about your day above the levels from level 3, and Interviews start at level 3', async t => {
  const p = await learner(t, 3)
  assert.deepEqual(await where(p, 'speaking', [/^Tell me about your day/, /^Interviews & walk-of-life tours/, /^Ask someone about their life/]), { '/^Tell me about your day/': 'open', '/^Interviews & walk-of-life tours/': 'open', '/^Ask someone about their life/': 'fold' })
  const page = await laid(p), tell = page.findIndex(x => /^Tell me about your day/.test(x)); assert.ok(tell >= 0 && tell < page.indexOf('H:For your level'), 'before the level heading')
  await p.locator('details.levels > summary').click(); await p.getByRole('link', { name: /^Ask someone about their life/ }).click(); await p.waitForURL('**/asking')
})

test('Speaking and Together go by what the learner can say, not what they can follow', async t => {
  const p = await learner(t, 3, true)
  assert.deepEqual(await where(p, 'speaking', [/^Say what you know by ear/, /^Tell me about your day/, /^Interviews & walk-of-life tours/]), { '/^Say what you know by ear/': 'open', '/^Tell me about your day/': 'fold', '/^Interviews & walk-of-life tours/': 'fold' })
  const page = await laid(p); assert.ok(page.findIndex(x => /^Tell me about your day/.test(x)) > page.indexOf('H:For your level'), 'Tell me about your day waits at level 3')
  assert.deepEqual(await where(p, 'together', [/^Practise with someone/, /^Sentence by sentence/]), { '/^Practise with someone/': 'open', '/^Sentence by sentence/': 'fold' })
  assert.deepEqual(await where(p, 'ear', [/^Days, the clock and the weather/, /^First words, one at a time/]), { '/^Days, the clock and the weather/': 'open', '/^First words, one at a time/': 'fold' })
})
