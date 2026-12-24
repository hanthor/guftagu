// Draws the icons and the picture for shared links. Only needed when they change: node pictures/make.cjs (needs Playwright with Chromium)
const { chromium } = require('playwright'), fs = require('fs'), path = require('path')
const at = f => path.join(__dirname, f), font = f => `data:font/woff2;base64,${fs.readFileSync(at('../fonts/' + f)).toString('base64')}`
;(async () => {
  const b = await chromium.launch(), p = await b.newPage(), svg = fs.readFileSync(at('icon.svg'), 'utf8'), square = svg.replace(' rx="24"', '')
  const shot = async (html, w, h, file, clear) => { await p.setViewportSize({ width: w, height: h }); await p.setContent(`<style>*{margin:0}svg{display:block}</style>${html}`); await p.evaluate(() => document.fonts.ready); await p.screenshot({ path: at(file), omitBackground: !!clear }) }
  for (const n of [192, 512]) await shot(`<div style="width:${n}px">${svg}</div>`, n, n, `icon-${n}.png`, true)
  await shot(`<div style="width:180px">${square}</div>`, 180, 180, 'icon-180.png'); await shot(`<div style="width:512px">${square}</div>`, 512, 512, 'icon-maskable.png')
  await shot(`<style>@font-face{font-family:N;src:url(${font('nastaliq.woff2')})}@font-face{font-family:M;font-weight:700;src:url(${font('mukta-bold-latin.woff2')});unicode-range:U+0-8FF,U+2000-20FF}@font-face{font-family:M;font-weight:700;src:url(${font('mukta-bold-deva.woff2')});unicode-range:U+900-97F}
    body{background:#faf6ee;color:#1f3a4d;font:700 46px/1.35 M;width:1200px;height:630px;display:grid;place-content:center;gap:30px;text-align:center}</style>
    <div style="display:flex;gap:70px;align-items:center;justify-content:center"><span style="font-size:110px">गुफ़्तगू</span><div style="width:150px">${svg}</div><span dir="rtl" style="font:400 100px/2 N">گفتگو</span></div><div style="color:#22282c">Real people talking<br>in everyday Hindi and Urdu</div>`, 1200, 630, 'preview.png')
  await b.close()
})()
