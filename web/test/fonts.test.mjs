// The cut-down fonts must draw every word there is, its letters joined, exactly as the app's whole fonts do.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync, readdirSync } from 'node:fs'
import { join } from 'node:path'
import { createRequire } from 'node:module'
const { chromium } = createRequire(import.meta.url)('playwright')
const HERE = join(import.meta.dirname, '..'), url = f => `data:font/ttf;base64,${readFileSync(f).toString('base64')}`, WHOLE = join(HERE, '../app/src/main/res/font'), made = join(HERE, 'public/a')
const text = readdirSync(made).filter(f => /^(all|urdu|content|titles|names)-/.test(f)).map(f => readFileSync(join(made, f), 'utf8')).join('\n').replaceAll('\\n', ' ')

test('words look the same in the cut-down fonts', async t => {
  // Some Linux machines fit letters to the pixels by hints that the cut-down fonts leave out. iPhones and Macs ignore them.
  const b = await chromium.launch({ ...(process.env.CHROME ? { executablePath: process.env.CHROME } : {}), args: ['--font-render-hinting=none'] }), p = await b.newPage(); t.after(() => b.close())
  // Marks such as commas come from the same font in Urdu, but from the Latin half of Mukta in Hindi.
  const urdu = /[\u0600-\u06ff][\u0600-\u06ff\u200c.,:!()«»“”‘’0-9-]*/g, hindi = /[\u0900-\u097f\u200c\u200d]+/g, latin = /[\x21-\x7a\u00c0-\u024f]+/g
  for (const [cut, whole, letters] of [['nastaliq', 'noto_nastaliq', urdu], ['mukta-deva', 'mukta', hindi], ['mukta-bold-deva', 'mukta_bold', hindi], ['mukta-latin', 'mukta', latin], ['mukta-bold-latin', 'mukta_bold', latin], ['nastaliq-hello', 'noto_nastaliq', null]]) {
    const words = letters ? [...new Set(text.match(letters))] : ['گفتگو', 'اردو', 'آپ کیسے ہیں؟']
    const wrong = await p.evaluate(async ([a, b, words]) => {
      for (const [n, u] of [['cut', a], ['whole', b]]) document.fonts.add(await new FontFace(n, `url(${u})`).load())
      const c = new OffscreenCanvas(400, 90), g = c.getContext('2d', { willReadFrequently: true }), wrong = []
      const draw = (font, w) => { g.clearRect(0, 0, 400, 90); g.font = `28px ${font}`; g.fillText(w, 20, 55); return new Uint32Array(g.getImageData(0, 0, 400, 90).data.buffer) }
      for (const w of words) { const x = draw('cut', w), wide = g.measureText(w).width, y = draw('whole', w); if (wide !== g.measureText(w).width || x.some((v, i) => v !== y[i])) wrong.push(w) }
      return wrong
    }, [url(join(HERE, `fonts/${cut}.woff2`)), url(join(WHOLE, `${whole}.ttf`)), words])
    t.diagnostic(`${cut}: ${words.length} words, ${wrong.length} different`); assert.ok(!letters || words.length > 300); assert.deepEqual(wrong, [], cut)
  }
})
