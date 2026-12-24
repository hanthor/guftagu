// Reads all the recordings' text beside the page, so that searching it never holds up a tap.
import { Web } from 'core'
let web
const text = async url => { const r = await fetch(url); if (!r.ok) throw new Error(r.status); return r.text() }
async function start(files, saved) {
  const [content, index, titles, all] = await Promise.all([files.content, files.index, files.titles, files.all].map(text)), parts = JSON.parse(content)
  web = new Web(n => parts[n] || '', index, titles, saved, () => 0, () => {}); web.texts(all)
}
let started
onmessage = async ({ data: { n, files, saved, find, word, known, ping } }) => {
  try {
    if (files) { started = start(files, saved); await started; return postMessage({ n, got: true }) }
    await started
    postMessage({ n, got: ping ? true : find !== undefined ? web.find(find[0], find[1]) : web.examples(word, known).map(e => ({ ...e, id: e.row.id, row: null })) })
  } catch (e) { postMessage({ n, failed: String(e) }) }
}
