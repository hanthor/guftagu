// Reads all the recordings' text beside the page, so that searching it never holds up a tap.
import { Web } from 'core'
let web
const text = async url => { const r = await fetch(url); if (!r.ok) throw new Error(r.status); return r.text() }
async function start(files, saved) {
  const [content, index, titles, names, all, dialogues, stories, bridge, tales] = await Promise.all([files.content, files.index, files.titles, files.names, files.all, files.dialogues, files.stories, files.bridge, files.tales].map(text)), parts = JSON.parse(content)
  web = new Web(n => parts[n] || '', index, titles, saved, () => 0, () => {}); web.names(names); web.texts(all); web.loadTalks(dialogues); web.loadStories(stories); web.loadBridge(bridge); web.tales(tales)
}
let started, book
const dictionary = dict => book ??= text(dict).then(t => web.book(t)).catch(e => { book = null; throw e })
onmessage = async ({ data: { n, files, saved, find, told, word, known, dict, entry, spectrum, look, spell, both } }) => {
  try {
    if (files) { started = start(files, saved); await started; return postMessage({ n, got: true }) }
    if (entry) {   // only what a word's sheet needs, the first time one is opened
      await started; await dictionary(dict)
      if (spectrum !== undefined) web.spectrum(spectrum)
      return postMessage({ n, got: web.entry(entry) })
    }
    if (look !== undefined) { await started; await dictionary(dict); return postMessage({ n, got: web.look(look) }) }
    if (spell || both !== undefined) { await started; await dictionary(dict); return postMessage({ n, got: spell ? web.spell(...spell) : web.bothScripts(both) }) }
    await started
    postMessage({ n, got: told !== undefined ? web.findTold(told) : find !== undefined ? web.find(find[0], find[1]) : web.examples(word, known) })
  } catch (e) { postMessage({ n, failed: String(e) }) }
}
