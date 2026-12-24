// The cut-down fonts must draw every word there is, its letters joined, exactly as the app's whole fonts do.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync, readdirSync } from 'node:fs'
import { join } from 'node:path'
import { createRequire } from 'node:module'
const { chromium } = createRequire(import.meta.url)('playwright')
const HERE = join(import.meta.dirname, '..'), url = f => `data:font/ttf;base64,${readFileSync(f).toString('base64')}`, WHOLE = join(HERE, '../app/src/main/res/font'), made = join(HERE, 'public/a')
const text = readdirSync(made).filter(f => /^(all|urdu|content|titles)-/.test(f)).map(f => readFileSync(join(made, f), 'utf8')).join('\n').replaceAll('\\n', ' ')

test('words look the same in the cut-down fonts', async t => {
  const b = await chromium.launch(), p = await b.newPage(); t.after(() => b.close())
  for (const [cut, whole, letters] of [['nastaliq', 'noto_nastaliq', /[\u0600-\u06ff]/], ['mukta-deva', 'mukta', /[\u0900-\u097f]/], ['mukta-bold-deva', 'mukta_bold', /[\u0900-\u097f]/], ['mukta-latin', 'mukta', /[A-Za-z]/], ['mukta-bold-latin', 'mukta_bold', /[A-Za-z]/]]) {
    const words = [...new Set(text.split(/[\s|{}\/]+/))].filter(w => letters.test(w) && ![...w].some(c => letters.source.includes('A-Z') ? c > '\u024f' : /[A-Za-z]/.test(c) || !letters.test(c) && c > '\u024f'))
    const wrong = await p.evaluate(async ([a, b, words]) => {
      for (const [n, u] of [['cut', a], ['whole', b]]) document.fonts.add(await new FontFace(n, `url(${u})`).load())
      const c = new OffscreenCanvas(400, 90), g = c.getContext('2d', { willReadFrequently: true }), wrong = []
      const draw = (font, w) => { g.clearRect(0, 0, 400, 90); g.font = `28px ${font}`; g.fillText(w, 20, 55); return new Uint32Array(g.getImageData(0, 0, 400, 90).data.buffer) }
      for (const w of words) { const x = draw('cut', w), y = draw('whole', w); if (g.measureText(w).width === 0 || x.some((v, i) => v !== y[i])) wrong.push(w) }
      return wrong
    }, [url(join(HERE, `fonts/${cut}.woff2`)), url(join(WHOLE, `${whole}.ttf`)), words])
    t.diagnostic(`${cut}: ${words.length} words, ${wrong.length} different`); assert.ok(words.length > 300); assert.deepEqual(wrong, [], cut)
  }
})
