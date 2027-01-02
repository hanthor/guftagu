// What the tests that go through the web version share: a server, a browser, and people to use it.
// SHOTS=folder keeps a picture of every screen. PACKS=1 insists that the packs' recordings are there too.
import { before, after } from 'node:test'
import assert from 'node:assert/strict'
import { mkdirSync, readFileSync, readdirSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'
import { createRequire } from 'node:module'
import { serve } from '../serve.mjs'

const { chromium } = createRequire(import.meta.url)('playwright')
export const TOP = join(import.meta.dirname, '../..'), PUBLIC = join(import.meta.dirname, '../public'), SHOTS = process.env.SHOTS
export const packs = readdirSync(join(PUBLIC, 't')).length > 1000
if (process.env.PACKS) assert.ok(packs, 'the packs are in the build')
if (SHOTS) mkdirSync(SHOTS, { recursive: true })
export let U
let server, browser
before(async () => { server = await serve(0); U = `http://127.0.0.1:${server.address().port}`; browser = await chromium.launch({ ...(process.env.CHROME ? { executablePath: process.env.CHROME } : {}), args: ['--use-fake-device-for-media-stream', '--use-fake-ui-for-media-stream'] }) })
after(async () => { await browser.close(); server.close(); server.closeAllConnections() })

export const IPHONE = { viewport: { width: 390, height: 844 }, deviceScaleFactor: 2, isMobile: true, hasTouch: true, locale: 'en-GB' }
export const SMALL = { viewport: { width: 320, height: 568 }, deviceScaleFactor: 2, isMobile: true, hasTouch: true, locale: 'en-IN' }
export const LAPTOP = { viewport: { width: 1280, height: 800 }, locale: 'en-US' }

/** A browser of someone's own. Any error on the page, and any request to anywhere else, fails the test. */
export async function person(t, how = IPHONE) {
  const c = await browser.newContext(how), p = await c.newPage(), wrong = []
  p.setDefaultTimeout(15000)
  c.on('request', r => { if (!r.url().startsWith(U) && !(p.tube && r.url().startsWith(TUBE)) && !/^(blob|data):/.test(r.url())) wrong.push('asked ' + r.url()) })
  p.on('pageerror', e => wrong.push(e.stack)); p.on('console', m => { if (m.type() === 'error' && !/ERR_INTERNET_DISCONNECTED|ERR_FAILED|status of 404/.test(m.text())) wrong.push(m.text()) })
  t.after(async () => { const cookies = await c.cookies(); await c.close(); assert.deepEqual(wrong, []); assert.deepEqual(cookies, []) })
  p.shot = async (name, full = false) => { await fits(p, name); if (SHOTS) await p.screenshot({ path: join(SHOTS, name + '.png'), fullPage: full }) }
  // The Practise sub-pages fold every level but the learner's; other tests open the fold to reach any entry, and p.folded keeps it shut.
  const go = p.goto.bind(p), again = p.reload.bind(p); p.folded = false
  const unfold = async r => {
    if (!p.folded && /\/practise\/(speaking|ear|together)$/.test(p.url())) { await p.getByRole('heading', { name: 'For your level' }).waitFor(); await p.evaluate(() => document.querySelectorAll('details.levels').forEach(d => { d.open = true })) }
    return r
  }
  p.goto = async (...a) => unfold(await go(...a)); p.reload = async (...a) => unfold(await again(...a))
  p.tap1 = name => p.getByRole('button', { name, exact: true }).click()
  // Settings on You are shut until asked for.
  p.you = async () => { await p.goto(U + '/you'); await p.locator('#settings > summary').click() }
  return p
}
/** Gives the browser voices that say a word every [ms] and keep what they were asked to say. Chromium here has none of its own.
 * A voice's fourth value is how it misbehaves: true never speaks and says so, 'mute' never speaks and says nothing, 'stalls' goes quiet after its first word, and 'plain' takes 200 ms a letter and tells of no words. */
export const speaks = (p, voices = [['Lekha', 'hi-IN', true]], ms = 25) => p.addInitScript(([voices, ms]) => {
  const all = voices.map(([name, lang, localService, dumb]) => ({ name, lang, localService, dumb, voiceURI: name })); let on = null; window.said = []
  const synth = { getVoices: () => all, get speaking() { return !!on }, pending: false, addEventListener() {}, cancel() { const u = on; on = null; u?.onerror?.({ error: 'interrupted' }) },
    speak(u) { on = u; window.said.push([u.voice.name, u.text, u.pitch, u.rate]); if (u.voice.dumb === true) return setTimeout(() => { if (on === u) { on = null; u.onerror({ error: 'synthesis-failed' }) } }, 20)
      if (u.voice.dumb === 'mute') return
      if (u.voice.dumb === 'plain') return setTimeout(() => { if (on !== u) return; u.onstart?.({}); setTimeout(() => { if (on === u) { on = null; u.onend?.({}) } }, u.text.length * 200 / u.rate) }, 5)
      if (u.voice.dumb === 'stalls') return setTimeout(() => { if (on !== u) return; u.onstart?.({}); u.onboundary?.({ name: 'word', charIndex: 0 }) }, 5)
      setTimeout(async () => { if (on !== u) return; u.onstart?.({}); for (const m of u.text.matchAll(/\S+/g)) { u.onboundary?.({ name: 'word', charIndex: m.index }); await new Promise(ok => setTimeout(ok, window.pace ?? ms)); if (on !== u) return } on = null; u.onend?.({}) }, 5) } }
  Object.defineProperty(window, 'speechSynthesis', { value: synth }); window.SpeechSynthesisUtterance = function (text) { this.text = text }
}, [voices, ms])
/** Makes the first of those voices fail from now on. */
export const dumb = p => p.evaluate(() => { speechSynthesis.getVoices()[0].dumb = true })
/** Whether [found] is on the screen, with nothing over it. */
export const inSight = found => found.evaluate(e => { const r = e.getBoundingClientRect(); return e.contains(document.elementFromPoint(r.x + r.width / 2, r.y + r.height / 2)) })
/** Text twice the size, as someone may have set it. */
export const large = p => p.evaluate(() => { document.documentElement.style.fontSize = '200%' })
/** Marks the live regions on the page now. Only what turns up in one that was there already is sure to be read out. */
export const early = p => p.evaluate(() => document.querySelectorAll('[role=status], [role=alert], [aria-live]').forEach(e => e.dataset.early = ''))
/** Sees that [note] turned up in one of those. */
export const announced = (p, note) => p.locator('[data-early]').filter({ hasText: note }).waitFor({ timeout: 5000 })
/** How much of the height of [of], or of the screen, [found] takes up. */
export const share = (found, of) => found.evaluate((e, of) => e.getBoundingClientRect().height / (of ? e.closest(of).getBoundingClientRect().height : innerHeight), of)
export const TUBE = 'https://www.youtube-nocookie.com/embed/'
/** Stands in for YouTube's player: it answers the same messages, says who asked for it, and plays nothing. [wrong] is a problem it reports instead. */
export async function tube(p, wrong = 0) {
  p.tube = []
  await p.context().route(TUBE + '**', async r => { p.tube.push([r.request().url(), await r.request().headerValue('referer')]); await r.fulfill({ contentType: 'text/html', body: `<body style="background:#333;color:#fff">player<script>
    let t = +new URLSearchParams(location.search).get('start'), on = 0; const tell = (event, info) => parent.postMessage(JSON.stringify({ event, info, id: 1 }), '*')
    addEventListener('message', e => { const m = JSON.parse(e.data)
      if (m.event === 'listening') ${wrong} ? tell('onError', ${wrong}) : (tell('onReady', null), tell('initialDelivery', { duration: 100, currentTime: t, playerState: -1 }))
      if (m.func === 'seekTo') t = m.args[0]; if (m.func === 'playVideo') on = 1; if (m.func === 'pauseVideo') on = 0
      if (m.event === 'command') tell('infoDelivery', { currentTime: t, playerState: on ? 1 : 2 }) })
    setInterval(() => { if (on) tell('infoDelivery', { currentTime: t += .1 }) }, 100)</script>` }) })
}
/** Nothing sticks out sideways. */
export async function fits(p, name) { const [w, inner] = await p.evaluate(() => [document.scrollingElement.scrollWidth, innerWidth]); assert.ok(w <= inner, `${name} is ${w} wide on a screen of ${inner}`) }
export const latin = p => p.evaluate(() => [...document.querySelectorAll('#app *, dialog *')].filter(e => e.checkVisibility() && !e.closest('details > div')).flatMap(e => [...[...e.childNodes].filter(n => n.nodeType === 3).map(n => n.data), e.getAttribute('aria-label') || '', e.placeholder || '']).filter(x => /[A-Za-z]/.test(x)))
export const day = (p, n) => p.clock.setFixedTime(new Date(Date.UTC(2026, 11, 1 + n, 9)))

/** Answers whatever is asked, and says how it was. */
export async function through(p, felt = 'Just right') {
  await p.locator('.bottom button.main').click()
  while (await p.locator('.choice').count()) { await p.locator('.choice').first().click(); assert.equal(await p.locator('.choice.right').count(), 1); await p.locator('.bottom button').click() }
  await p.tap1(felt)
}
export async function begin(p, level = /^Just starting/, tick = []) {
  await p.goto(U); await p.getByRole('button', { name: level }).click()
  for (const x of tick) await p.getByLabel(x).check()
  await p.tap1('Start listening'); await p.waitForURL('**/r/*'); await p.locator('.play').first().waitFor()
}
