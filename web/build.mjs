// Builds the web version into public/. Run `gradle :core:compileProductionExecutableKotlinJs` first.
//   node build.mjs [folder of pack zips] [--site https://its.address] [--few]
// Without a folder it looks in ../dist. --few builds with whichever packs are there, even none, for trying things out.
import { createHash } from 'node:crypto'
import { existsSync, mkdirSync, readFileSync, readdirSync, rmSync, writeFileSync, copyFileSync } from 'node:fs'
import { join } from 'node:path'
import { gzipSync, inflateRawSync } from 'node:zlib'
import { build } from 'esbuild'

const HERE = import.meta.dirname, TOP = join(HERE, '..'), OUT = join(HERE, 'public'), ASSETS = join(TOP, 'app/src/main/assets/languages/ur')
const args = process.argv.slice(2), few = args.includes('--few'), at = args.indexOf('--site'), SITE = (at >= 0 ? args[at + 1] : 'https://guftagu.org').replace(/\/$/, '')
const PACKS = args.find((a, i) => !a.startsWith('--') && args[i - 1] !== '--site') || join(TOP, 'dist')
const asset = f => readFileSync(join(ASSETS, f), 'utf8'), src = f => readFileSync(join(HERE, 'src', f), 'utf8'), sha = b => createHash('sha256').update(b).digest('hex')
const die = m => { console.error(m); process.exit(1) }
const html = s => s.replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c])

const CORE = join(TOP, 'core/build/compileSync/js/main/productionExecutable/kotlin/guftagu-core.mjs')
if (!existsSync(CORE)) die('Build the shared code first: gradle :core:compileProductionExecutableKotlinJs')
rmSync(OUT, { recursive: true, force: true }); for (const d of ['a', 'r', 't', 'theme', 'story', 'talk', 'reading', 'book', 'strip', 'phonemes', 'point', 'when', 'do', 'put', 'way', 'si', 'silent', 'interview', 'role', 'audio', 'library', 'practise', 'sessions', 'session']) mkdirSync(join(OUT, d), { recursive: true })
/** Writes a file under a name that changes with its content, so that browsers can keep it for good. */
const A = {}
function put(key, ext, data, name = key) { const p = `/a/${name}-${sha(data).slice(0, 10)}.${ext}`; writeFileSync(join(OUT, p), data); A[key] = p; return p }
const bundle = async (entry, define = {}) => (await build({ ...typeof entry === 'string' ? { entryPoints: [entry] } : { stdin: entry }, bundle: true, minify: true, write: false, format: 'esm', target: ['es2022', 'safari15'], legalComments: 'none', charset: 'utf8', define, nodePaths: [join(HERE, 'node_modules')], logLevel: 'error',
  plugins: [{ name: 'core', setup: b => b.onResolve({ filter: /^core$/ }, () => ({ path: A.core, external: true })) }] })).outputFiles[0].contents
put('core', 'js', await bundle(CORE))
const { lines, levels, phases, spectra, beats, drawings, boardDrawings, mapDrawings, halfDrawings, Web } = await import(join(OUT, A.core))

// ---- The packs: their recordings' sound, their text one by one and all together, and an index with neither.
/** The files in a zip. */
function unzip(b) {
  let end = b.length - 22; while (b.readUInt32LE(end) !== 0x06054b50) end--
  const files = {}; let p = b.readUInt32LE(end + 16)
  for (let n = b.readUInt16LE(end + 10); n > 0; n--) {
    const how = b.readUInt16LE(p + 10), size = b.readUInt32LE(p + 20), name = b.readUInt16LE(p + 28), start = b.readUInt32LE(p + 42), from = start + 30 + b.readUInt16LE(start + 26) + b.readUInt16LE(start + 28), raw = b.subarray(from, from + size)
    files[b.toString('utf8', p + 46, p + 46 + name)] = () => how === 8 ? inflateRawSync(raw) : raw
    p += 46 + name + b.readUInt16LE(p + 30) + b.readUInt16LE(p + 32)
  }
  return files
}
const common = asset('common.txt'), pace = asset('pace.txt'), titles = readFileSync(join(TOP, 'library/titles.txt'), 'utf8')
// One list for both servers of recordings to leave out, for example because a speaker asked.
const outFile = join(TOP, 'agent/remote/leave-out.txt'), leave = new Set(existsSync(outFile) ? readFileSync(outFile, 'utf8').split('\n').map(l => l.split('#')[0].trim()).filter(Boolean) : [])
const own = [...asset('voices.txt').matchAll(/^# (\w+) \|/gm)].map(m => m[1]), index = [], texts = new Map(), spoken = new Map(), topics = new Map()
index.push(...own.map(i => { copyFileSync(join(ASSETS, `voices/${i}.ogg`), join(OUT, `audio/${i}.ogg`)); return `=${i}|${readFileSync(join(ASSETS, `voices/${i}.ogg`)).length}` }))
for (const p of JSON.parse(readFileSync(join(TOP, 'library/catalog.json'))).packs) {
  const file = join(PACKS, decodeURIComponent(new URL(p.url).pathname.split('/').pop()))
  if (!existsSync(file)) { if (few) continue; die(`${file} is missing. See README.md for fetching the packs.`) }
  const zip = readFileSync(file); if (sha(zip) !== p.sha256) die(`${file} isn't the published pack.`)
  const files = unzip(zip), about = JSON.parse(files['pack.json']()), text = files['clips.txt']().toString('utf8')
  index.push(`%${p.id}|${p.title}|${about.changes?.includes('Urdu script made by machine') ? 'hindi' : 'urdu'}`)
  const timed = join(ASSETS, `times/${p.id}.txt`), times = existsSync(timed) ? beats(readFileSync(timed, 'utf8')) : {}
  const blocks = new Map(text.split(/^(?=#)/m).filter(b => b.trim()).map(b => [b.slice(1).split('|')[0].trim(), b.trimEnd() + '\n']))
  for (const l of lines(text, common, pace, i => files[`${i}.ogg`]().length, asset('readings.txt'))) {
    const id = l.slice(1).split('|')[0]; if (!/^\w{1,40}$/.test(id)) die(`Bad id: ${id}`); if (leave.has(id)) continue
    index.push(l); texts.set(id, blocks.get(id)); spoken.set(id, times[id] || ''); topics.set(id, l.split('|')[3]); writeFileSync(join(OUT, `audio/${id}.ogg`), files[`${id}.ogg`]())
  }
}
// Where a recording was made is a line of its own in its text, so that the page of one needn't fetch all of ways.txt.
const marked = new Map(readFileSync(join(TOP, 'core/src/texts/ways.txt'), 'utf8').split(/^# /m).filter(p => p.startsWith('in ')).flatMap(p => [...p.matchAll(/^clips \| (.+)$/gm)].flatMap(m => m[1].trim().split(/\s+/)).map(id => [id, p.match(/^in (\w+)/)[1]])))
// After each recording's text come its word times, so that they are fetched, kept and removed with it, and a few short others on other topics, for the wrong answers to "Which of these did you hear?".
const held = new Set(titles.split('\n').filter(l => l.split('|')[1]?.includes('!')).map(l => l.split('|')[0].trim()))
const pool = [...texts].filter(([i, t]) => !held.has(i) && t.length < 5000 && t.split('\n').filter(l => l[0] === '=').length >= 4).map(([i]) => i)
for (const [id, t] of texts) {
  let n = parseInt(sha(id).slice(0, 8), 16); const others = []
  for (let k = 0; k < pool.length && others.length < 3; k++, n += 7) { const o = pool[n % pool.length]; if (topics.get(o) !== topics.get(id) && !others.includes(o)) others.push(o) }
  writeFileSync(join(OUT, `t/${id}.txt`), t + (marked.has(id) ? `%${marked.get(id)}\n` : '') + spoken.get(id) + others.map(o => texts.get(o)).join(''))
}
put('index', 'txt', index.join('\n') + '\n'); put('all', 'txt', [...texts.values()].join('')); // A column at a time, because like packs well with like. Web.kt makes rows of it again.
const titleRows = titles.split('\n').filter(l => l.trim() && l[0] !== '#').map(l => l.split('|').map(x => x.trim())); if (titleRows.some(r => r.length !== 5)) die('Each line of titles.txt has five parts.')
// English is what a first visit shows. The names in the other two scripts come with the rest of the app's Urdu and Hindi.
const column = c => titleRows.map(r => r[c]).join('\n'); put('titles', 'txt', [0, 1, 2].map(column).join('\f')); put('names', 'txt', [3, 4].map(column).join('\f'))

// ---- The app's texts. Those that only other parts of the Android app use stay behind.
const content = Object.fromEntries(['language', 'voices', 'common', 'readings', 'doubts', 'course', 'times', 'watch', 'metadata', 'scenes', 'topics'].map(f => [f + '.txt', asset(f + '.txt')]))
// How each downloaded recording is spoken is in the index already.
content['pace.txt'] = pace.split('\n').filter(l => own.includes(l.split(' ')[0])).join('\n')
put('content', 'json', JSON.stringify(content)); for (const f of ['sittings', 'frames', 'alone', 'films', 'market', 'stretch', 'turns', 'questions', 'when', 'ways', 'reads', 'unseen', 'plots', 'acting', 'sessions', 'groups', 'newer', 'writing', 'meeting', 'known_plots', 'news', 'behind', 'shared', 'lifelists', 'weeks', 'noticing', 'comeback', 'steps']) put(f, 'txt', readFileSync(join(TOP, `core/src/texts/${f}.txt`), 'utf8')); put('week', 'txt', asset('week.txt')); put('urdu', 'txt', asset('urdu.txt')); put('hindi', 'txt', asset('hindi.txt')); put('dict', 'txt', asset('dictionary/words.tsv') + '\f' + asset('dictionary/twins.tsv')); put('phrases', 'txt', asset('phrases.txt')); put('real', 'txt', asset('real.txt')); put('make', 'txt', asset('make.txt')); put('dialogues', 'txt', asset('dialogues.txt')); const lessonText = asset('devanagari.txt') + '\f' + asset('script.txt'); put('lessons', 'txt', lessonText); put('stories', 'txt', asset('stories.txt')); put('bridge', 'txt', asset('bridge.txt')); put('tales', 'txt', asset('tales.txt')); const shelf = asset('books.txt') + '\f' + asset('book-times.txt'); put('books', 'txt', shelf); put('strips', 'txt', asset('strips.txt')); put('phonemes', 'txt', asset('phonemes.txt')); put('pointing', 'txt', asset('pointing.txt') + '\f' + asset('numbers.txt')); put('commands', 'txt', asset('commands.txt')); const boards = [asset('places.txt'), boardDrawings(asset('places.txt'), asset('art.txt'), asset('drawings.txt'))]; put('places', 'txt', boards.join('\f')); const maps = [asset('maps.txt'), mapDrawings(asset('maps.txt'), asset('art.txt'), asset('drawings.txt'))]; put('maps', 'txt', maps.join('\f')); put('halves', 'txt', [asset('places.txt'), asset('halves.txt'), halfDrawings(asset('places.txt'), asset('halves.txt'), asset('art.txt'), asset('drawings.txt'))].join('\f')); put('si', 'txt', asset('structured_input.txt')); put('silent_videos', 'txt', asset('silent_videos.txt')); put('life_prompts', 'txt', asset('life_prompts.txt')); put('interviews', 'txt', asset('interviews.txt')); put('role_plays', 'txt', asset('role_plays.txt')); put('rounds', 'txt', asset('rounds.txt')); put('shows', 'txt', asset('shows.txt'))
const web = new Web(n => content[n] || '', index.join('\n'), titles, null, () => 0, () => {}); web.loadPhrases(asset('phrases.txt')); web.loadTalks(asset('dialogues.txt')); web.loadLessons(asset('devanagari.txt'), asset('script.txt')); web.loadStories(asset('stories.txt')); web.loadBridge(asset('bridge.txt')); web.tales(asset('tales.txt')); web.shelf(shelf); web.loadStrips(asset('strips.txt')); web.loadPhonemes(asset('phonemes.txt')); web.loadPointing(asset('pointing.txt'), asset('numbers.txt')); web.loadRoutines(asset('commands.txt')); web.loadBoards(...boards); web.loadMaps(...maps); web.loadSi(asset('structured_input.txt')); web.loadSilentVideos(asset('silent_videos.txt')); web.loadLifePrompts(asset('life_prompts.txt')); web.loadInterviews(asset('interviews.txt')); web.loadRolePlays(asset('role_plays.txt')); web.loadRounds(asset('rounds.txt')); web.loadShows(asset('shows.txt'))
// The app's drawings, and the covers of the longer stories.
const PICS = {}, drawn = drawings(asset('art.txt'), asset('drawings.txt')), told = [...web.stories(), ...web.bridge(), ...web.longer(), ...web.fables(), ...web.talks()]
for (const p of new Set(['stories', 'talks', ...Object.keys(drawn), ...told.map(c => c.pic)])) PICS[p] = p.startsWith('cover-') ? put(p, 'jpg', readFileSync(join(ASSETS, `covers/${p.slice(6)}.jpg`))) : put('art-' + p, 'svg', drawn[p])

// The pictures of the picture books, in a folder named for what is in it, and their voices.
const leaves = readdirSync(join(ASSETS, 'books')).sort(), BOOKS = `/a/books-${sha(Buffer.concat(leaves.map(f => readFileSync(join(ASSETS, 'books', f))))).slice(0, 10)}/`
mkdirSync(join(OUT, BOOKS)); for (const f of leaves) copyFileSync(join(ASSETS, 'books', f), join(OUT, BOOKS, f))
for (const c of web.books()) copyFileSync(join(ASSETS, `voices/book-${c.id}.ogg`), join(OUT, `audio/book-${c.id}.ogg`))
// The busy pictures to talk about with a helper.
const busyFiles = readdirSync(join(ASSETS, 'busy')).sort(), BUSY = `/a/busy-${sha(Buffer.concat(busyFiles.map(f => readFileSync(join(ASSETS, 'busy', f))))).slice(0, 10)}/`
mkdirSync(join(OUT, BUSY)); for (const f of busyFiles) copyFileSync(join(ASSETS, 'busy', f), join(OUT, BUSY, f))
// The pictures of the Everyday situations strips (#198).
const stripFiles = readdirSync(join(ASSETS, 'strips')).sort(), STRIPS = `/a/strips-${sha(Buffer.concat(stripFiles.map(f => readFileSync(join(ASSETS, 'strips', f))))).slice(0, 10)}/`
mkdirSync(join(OUT, STRIPS)); for (const f of stripFiles) copyFileSync(join(ASSETS, 'strips', f), join(OUT, STRIPS, f))
// The pictures of our own wordless stories, to make up with a helper.
const wordlessFiles = readdirSync(join(ASSETS, 'wordless')).filter(f => f.endsWith('.jpg')).sort(), WORDLESS = `/a/wordless-${sha(Buffer.concat(wordlessFiles.map(f => readFileSync(join(ASSETS, 'wordless', f))))).slice(0, 10)}/`
mkdirSync(join(OUT, WORDLESS)); for (const f of wordlessFiles) copyFileSync(join(ASSETS, 'wordless', f), join(OUT, WORDLESS, f))
// Optional watercolor scene illustrations pilot (lazy-loaded, excluded from firstFiles).
const sceneFiles = readdirSync(join(ASSETS, 'scenes')).sort(), SCENES = `/a/scenes-${sha(Buffer.concat(sceneFiles.map(f => readFileSync(join(ASSETS, 'scenes', f))))).slice(0, 10)}/`
mkdirSync(join(OUT, SCENES)); for (const f of sceneFiles) copyFileSync(join(ASSETS, 'scenes', f), join(OUT, SCENES, f))

// ---- Styles, fonts and scripts.
let css = src('app.css')
for (const f of ['mukta-latin', 'mukta-bold-latin', 'mukta-deva', 'mukta-bold-deva', 'nastaliq', 'nastaliq-hello']) css = css.replace(`{${f}}`, put(f, 'woff2', readFileSync(join(HERE, `fonts/${f}.woff2`))))
put('css', 'css', (await build({ stdin: { contents: css, loader: 'css' }, minify: true, write: false })).outputFiles[0].contents, 'app')
const hindiWord = new Map(asset('hindi.txt').split('\n').filter(l => l.includes('|') && l[0] !== '#').map(l => { const [en, hi] = l.split('|').map(x => x.trim()); return [en, hi] }))
const word = new Map(asset('urdu.txt').split('\n').filter(l => l.includes('|') && l[0] !== '#').map(l => { const [en, ur, hi] = l.split('|').map(x => x.trim()); return [en, [ur, hindiWord.get(en) ?? hi]] }))
/** The texts a piece of code puts on screen. */
export const said = code => [...code.matchAll(/\b(?:tr|k|quiet)\((?:[^'"()]*\? ?)?(?:'((?:[^'\\]|\\.)+)'|"((?:[^"\\]|\\.)+)")(?: : (?:'((?:[^'\\]|\\.)+)'|"((?:[^"\\]|\\.)+)"))?/g)].flatMap(m => m.slice(1).filter(Boolean)).map(s => s.replace(/\\'/g, "'"))
const app = src('app.js'), early = app.slice(app.indexOf('// ---- The two questions'), app.indexOf('// ---- Home.')) + app.slice(app.indexOf('const CANT'), app.indexOf('const cant'))
const EARLY = Object.fromEntries([...said(early), ...levels().flat(), ...phases().flatMap(p => p.slice(1)), ...spectra().flatMap(s => s.slice(1))].filter(k => word.has(k)).map(k => [k, word.get(k)]))
const files = ['core', 'content', 'index', 'titles', 'names', 'urdu', 'hindi', 'all', 'dict', 'phrases', 'dialogues', 'lessons', 'stories', 'bridge', 'tales', 'books', 'strips', 'phonemes', 'pointing', 'commands', 'places', 'maps', 'si', 'silent_videos', 'life_prompts', 'interviews', 'role_plays', 'rounds', 'shows', 'real', 'make', 'week', 'sittings', 'frames', 'alone', 'films', 'sessions', 'ways', 'reads', 'market', 'stretch', 'turns', 'when', 'questions', 'unseen', 'plots', 'acting', 'groups', 'newer', 'writing', 'meeting', 'known_plots', 'news', 'behind', 'shared', 'lifelists', 'weeks', 'noticing', 'comeback', 'steps', 'halves']
put('finder', 'js', await bundle(join(HERE, 'src/finder.js')))
put('studio', 'js', await bundle(join(HERE, 'src/studio.js')))
put('sketches', 'js', await bundle(join(HERE, 'src/sketches.js')))
put('partner', 'js', await bundle(join(HERE, 'src/partner.js')))
put('way', 'js', await bundle(join(HERE, 'src/way.js')))
put('days', 'js', await bundle(join(HERE, 'src/days.js')))
put('planned', 'js', await bundle(join(HERE, 'src/sessions.js')))
put('ratings', 'js', await bundle(join(HERE, 'src/ratings.js')))
put('own', 'js', await bundle(join(HERE, 'src/own.js')))
put('pairwasm', 'wasm', readFileSync(join(HERE, 'pair/made/pair_bg.wasm')), 'pair')
put('pair', 'js', await bundle(join(HERE, 'src/pair.js')))
put('app', 'js', await bundle(join(HERE, 'src/app.js'), { A: JSON.stringify(Object.fromEntries([...files, 'finder', 'studio', 'sketches', 'partner', 'way', 'days', 'planned', 'ratings', 'own', 'pair', 'pairwasm'].map(f => [f, A[f]]))), EARLY: JSON.stringify(EARLY), MARKS: JSON.stringify(Object.fromEntries(own.filter(i => marked.has(i)).map(i => [i, marked.get(i)]))), LEVELS: JSON.stringify(levels()), PHASES: JSON.stringify(phases()), SPECTRA: JSON.stringify(spectra()), PICS: JSON.stringify(PICS), BOOKS: JSON.stringify(BOOKS), STRIPS: JSON.stringify(STRIPS), WORDLESS: JSON.stringify(WORDLESS), SCENES: JSON.stringify(SCENES), BUSY: JSON.stringify(BUSY), WORDS: String([A.all, A.dict].reduce((n, f) => n + gzipSync(readFileSync(join(OUT, f))).length, 0)) }))
for (const f of ['icon.svg', 'icon-180.png', 'icon-192.png', 'icon-512.png', 'icon-maskable.png', 'preview.png']) copyFileSync(join(HERE, 'pictures', f), join(OUT, 'a', f))
writeFileSync(join(OUT, 'manifest.webmanifest'), JSON.stringify({ name: 'Guftagu', short_name: 'Guftagu', id: '/', start_url: '/', scope: '/', display: 'standalone', background_color: '#faf6ee', theme_color: '#1f3a4d', description: 'Real people talking in everyday Hindi and Urdu',
  icons: [{ src: '/a/icon-192.png', sizes: '192x192', type: 'image/png' }, { src: '/a/icon-512.png', sizes: '512x512', type: 'image/png' }, { src: '/a/icon-maskable.png', sizes: '512x512', type: 'image/png', purpose: 'maskable' }] }))
const firstFiles = [...Object.entries(A).filter(([k]) => k !== 'all' && k !== 'sessions' && k !== 'planned' && k !== 'ratings' && k !== 'dict' && k !== 'studio' && k !== 'sketches' && k !== 'own' && k !== 'pair' && k !== 'pairwasm' && k !== 'partner' && k !== 'way' && k !== 'maps' && k !== 'days' && k !== 'when' && k !== 'halves' && k !== 'life_prompts' && k !== 'interviews' && k !== 'week' && k !== 'films' && k !== 'reads' && k !== 'ways' && k !== 'market' && k !== 'questions' && k !== 'turns' && k !== 'unseen' && k !== 'plots' && k !== 'acting' && k !== 'groups' && k !== 'newer' && k !== 'writing' && k !== 'known_plots' && k !== 'news' && k !== 'behind' && k !== 'steps' && k !== 'meeting' && k !== 'shared' && k !== 'lifelists' && k !== 'weeks' && k !== 'noticing' && k !== 'comeback' && k !== 'role_plays' && k !== 'real' && k !== 'make' && !/^(art|cover)-/.test(k)).map(([, p]) => p), '/a/icon.svg', '/a/icon-180.png', '/a/icon-192.png', '/manifest.webmanifest']

// ---- One page for each address, all alike but for what a shared link shows.
const shell = src('index.html')
const ABOUT = 'Hear real people talk in everyday Hindi and Urdu, and understand a little more each day. Free, with no account.'
const preload = [A.app, ...['content', 'index', 'titles'].map(f => A[f])].slice(1).map(f => `<link rel="preload" href="${f}" as="fetch" crossorigin>`).join('\n')
function page(file, path, title, about, heading = title) {
  const v = { title, about, heading, url: SITE + path, site: SITE, css: A.css, core: A.core, app: A.app }
  writeFileSync(join(OUT, file), shell.replace('{preload}', preload).replace(/\{(\w+)\}/g, (_, k) => html(v[k])))
}
page('index.html', '/', 'Guftagu: real people talking Hindi and Urdu', ABOUT, 'Guftagu')
page('404.html', '/', 'Guftagu', ABOUT); page('all.html', '/all', 'All recordings · Guftagu', ABOUT); page('videos.html', '/videos', 'Clips from YouTube · Guftagu', 'Keep sentences from any video, and practise them'); page('you.html', '/you', 'Profile · Guftagu', ABOUT); page('profile.html', '/profile', 'Profile · Guftagu', ABOUT); page('words.html', '/words', 'My words · Guftagu', ABOUT); page('recall.html', '/recall', 'Recall · Guftagu', ABOUT)
for (const t of web.themes()) page(`theme/${t.id}.html`, `/theme/${t.id}`, `${t.title} · Guftagu`, `${t.count} recordings of real people talking in everyday Hindi and Urdu. Listen first, then read along.`, t.title)
page('pair.html', '/pair', 'Pair with a learner\'s phone · Guftagu', 'Record stories on your computer and send them straight to the phone of someone who is learning Hindi or Urdu.', 'Pair with a learner\'s phone'); page('library.html', '/library', 'Library · Guftagu', 'Real voices, videos, picture books and stories in everyday Hindi and Urdu.', 'Library'); page('library/videos.html', '/library/videos', 'Videos · Guftagu', ABOUT, 'Videos')
page('practise.html', '/practise', 'Practise · Guftagu', 'Conversations, speaking, reading and listening practice in Hindi and Urdu.', 'Practise')
for (const [p, name] of [['speaking', 'Speaking'], ['ear', 'By ear'], ['together', 'Together']]) page(`practise/${p}.html`, `/practise/${p}`, `${name} · Guftagu`, ABOUT, name)
page('books.html', '/books', 'Picture books · Guftagu', 'Picture books read aloud in Hindi and Urdu, for beginners.', 'Picture books'); page('strips.html', '/strips', 'Everyday scenes · Guftagu', 'Four-panel picture situations in everyday Hindi and Urdu.', 'Everyday scenes')
page('speaking.html', '/speaking', 'One question, several voices · Guftagu', 'Hear several people answer one question, then record your own answer and play it back.', 'One question, several voices')
page('together.html', '/together', 'Practise with someone · Guftagu', 'Share one screen with a guide. Turn on By ear (no reading) to hear every prompt spoken aloud.', 'Practise with someone')
web.hold('sessions.txt', readFileSync(join(TOP, 'core/src/texts/sessions.txt'), 'utf8')); page('sessions.html', '/sessions', 'Forty sessions with a guide · Guftagu', 'An hour of Hindi or Urdu laid out for a learner and a guide, forty times over: something new, something from last time, sounds and an everyday situation.', 'Forty sessions with a guide')
page('sessions/all.html', '/sessions/all', 'All forty sessions · Guftagu', 'Forty hours for a learner of Hindi or Urdu and a guide, in order.', 'All forty sessions')
for (let n = 1; n <= 40; n++) page(`session/${n}.html`, `/session/${n}`, `Session ${n} of 40 · Guftagu`, 'An hour of Hindi or Urdu laid out for a learner and a guide.', `Session ${n} of 40`)
page('smalltalk.html', '/smalltalk', 'What you\'ve learned about people · Guftagu', 'Your own notes from talking to people, stored only in this browser.', 'What you\'ve learned about people')
page('say.html', '/say', 'Say what you know by ear · Guftagu', 'Say Hindi and Urdu words you know by ear, up to three tries each, and hear yourself beside a speaker. The recording never leaves the page.', 'Say what you know by ear')
page('meeting.html', '/meeting', 'Meet new people · Guftagu', 'Ideas for meeting people who speak Hindi or Urdu, for where you live, and something to say.', 'Meet new people')
page('comeback.html', '/comeback', 'Coming back after a break · Guftagu', 'For somebody who once learned Hindi or Urdu and stopped: a short check by ear of what you can still follow, and six sessions to get going again.', 'Coming back after a break')
page('alone.html', '/alone', 'Learning on your own · Guftagu', 'What takes the place of a guide at each level of Hindi and Urdu, and how to find people to talk to.', 'Learning on your own')
for (const [p, title, about] of [['remember', 'Remember when we…', 'Do something together in Hindi or Urdu, and the next time you meet, tell each other what happened, with your own photos.'], ['photos', 'Photos of the day', 'Photos for telling the story of a day, kept only in this browser.'], ['remembered', 'Remember when we…', 'The story of a day you shared, with its photos, kept only in this browser.']]) page(`${p}.html`, `/${p}`, `${title} · Guftagu`, about, title)
for (const p of ['noticing', 'explained']) page(`${p}.html`, `/${p}`, 'Look closely, then talk it over · Guftagu', 'Sit somewhere, note what you see, and find out from one person after another what it meant, in Hindi or Urdu.', 'Look closely, then talk it over')
page('passon.html', '/passon', 'Tell it to many people · Guftagu', 'Tell the same story in Hindi or Urdu to one person after another, and keep track of who has heard it.', 'Tell it to many people')
page('writing.html', '/writing', 'Write to someone · Guftagu', 'Keep a journal in Hindi or Urdu, each page written to somebody you know, with room for their answer.', 'Write to someone')
page('behind.html', '/behind', 'What was really going on? · Guftagu', 'Questions to talk over after a story, a conversation or a speech in Hindi or Urdu: who they are, why they say it like that, and what you would have done.', 'What was really going on?')
page('steps.html', '/steps', 'Ten steps through a recording · Guftagu', 'Take one recording of people talking in Hindi or Urdu from a first hearing to telling it back, in ten small steps, with a guide or on your own. A long one is spread over several days.', 'Ten steps through a recording')
page('news.html', '/news', 'Follow a news story · Guftagu', 'Follow one story in the news for several days in Hindi or Urdu, a step a day, with places to hear and read it.', 'Follow a news story')
page('weeks.html', '/weeks', 'A few weeks on one part of life · Guftagu', 'Stay with one real situation in Hindi or Urdu for a few weeks: the words, a role-play, the real thing, and talking it over.', 'A few weeks on one part of life')
page('lifelists.html', '/lifelists', 'Lists of life · Guftagu', 'Ask one person after another what else belongs on a list, in Hindi or Urdu, and what they call all of it.', 'Lists of life')
page('newer.html', '/newer', "Be someone's guide · Guftagu", 'Help someone newer to Hindi or Urdu with what helped you, and ask a speaker you know to record something for them.', "Be someone's guide")
page('groups.html', '/groups', 'Join a group · Guftagu', 'How to find a group that does something you like in Hindi or Urdu, and take part: first listening, then small jobs, then talking.', 'Join a group')
page('week.html', '/week', 'Your week in the language · Guftagu', 'See which parts of your week could be lived in Hindi or Urdu, and choose small changes to try.', 'Your week in the language')
page('room.html', '/room', 'Making room in the week · Guftagu', 'Ideas for giving Hindi or Urdu more of your week, at home, at work, in your studies and with friends: for you, your family or your team.', 'Making room in the week')
page('partner.html', '/partner', 'Half the facts each · Guftagu', 'Each person sees half the facts on their own screen, with no login or install.', 'Half the facts each')
for (const [p, title, about] of [['tell', 'Tell me about your day', 'Talk for a minute or two in Hindi or Urdu, listen back, and say one thing better. The recording stays in your browser.'], ['told', 'Recordings of you', 'What you have told in Hindi and Urdu, kept only in this browser.'], ['topics', 'Things to talk about', 'Tell the same story three times in Hindi or Urdu, and hear it get easier.'],
  ['life', 'Three stories from your life', 'Three stories to tell now and again every three months, to hear how far you have come.'], ['asking', 'Ask someone about their life', 'Questions that open up a life story in Hindi or Urdu, and the way through the answer, one step at a time.'],
  ['pictures', 'Make up a story from pictures', 'Look at pictures with someone who speaks Hindi or Urdu, and make up the story together.'], ['tales', 'Tell it to your guide', 'Tell someone a story in Hindi or Urdu, then hear them tell it their own way.'], ['events', 'How a day goes', 'Everyday things told step by step in Hindi or Urdu by someone who does them.'], ['known', 'Places and things we both know', 'Talk through a street, a market or an umbrella in Hindi or Urdu with someone who knows it too.'], ['lists', 'Lists to draw on', 'Events, days, places, things and situations to talk about together in Hindi and Urdu.'],
  ['phrases', 'Phrases', 'Sets of Hindi and Urdu phrases, each for one kind of moment, to hear and to read.'], ['look', 'Look up a word', 'Find a Hindi or Urdu word in either script, in English letters, or by its meaning.'], ['shows', 'Shows and podcasts', 'Programmes in Hindi and Urdu to listen to, with questions to answer aloud afterwards.'],
  ['sayings', 'A proverb for the moment', 'A hundred everyday moments, and the Hindi and Urdu proverbs people say in them.'], ['routines', 'Routines', 'Make tea and do other everyday things in Hindi and Urdu: do it as you hear it, say it, then teach it.'], ['calls', 'Keep the talk going', 'Short phrases from real phone calls in Hindi and Urdu, for when you would otherwise fall silent.'],
  ['listen', 'Keep listening', 'Real recordings in Hindi and Urdu, one after another, with nothing to answer.'], ['shelf', 'Your listening shelf', 'What you have already worked through in Hindi and Urdu, played one after another.'], ['path', 'Your way through each level', 'What to do next in Hindi or Urdu at each of six levels, in order, with what you have done.'], ['placement', 'Check by ear', 'A few minutes of listening in Hindi and Urdu, to find where to start.'],
  ['stretch', 'Talks that stretch you', 'Argue for a view, explain your work or give a short talk in Hindi or Urdu, and come back to the same subject with a new question each day.'],
  ['reads', 'Something to read', 'Letters, notices, jokes, stories, history and news for adults in Hindi and Urdu, from easy to hard, where a tap on any word looks it up.'],
  ['ways', 'One thing, four ways', 'One thing said in Hindi and Urdu to a child, a friend, an elder and an official, and recordings of real people by where they are talking.'],
  ['cinema', 'Watch a film together', 'Films and serials in Hindi and Urdu to go through scene by scene with someone who speaks the language, with questions.'],
  ['acts', 'Sorry, please, would you mind', 'Hear how people really ask, agree, refuse, apologise and promise in Hindi and Urdu.'], ['forms', 'Ten real lines', 'Hear one form of Hindi and Urdu in lines people really said, then tell something with it.']]) page(`${p}.html`, `/${p}`, `${title} · Guftagu`, about, title)
page('recordings.html', '/recordings', 'Recordings and stories · Guftagu', 'Record someone you know or bring in a recording. It is stored only in this browser.', 'Recordings and stories')
page('studio.html', '/studio', 'Private recording studio · Guftagu', 'Record or import private stories with short word clips, stored only in this browser.', 'Private recording studio')
page('sketches.html', '/sketches', 'Sketch a life story · Guftagu', 'Draw scenes, story frames, or a quick map while recording a personal story, stored only in this browser.', 'Sketch a life story')
page('friend.html', '/friend', 'The same story, told to a friend · Guftagu', 'Hear a story you know told at full speed in Hindi or Urdu, by your guide to a friend of theirs, beside the way they told it to you. Stored only in this browser.', 'The same story, told to a friend')
page('theirs.html', '/theirs', "Your guide's story, in drawings · Guftagu", 'Someone who speaks Hindi or Urdu draws and tells a story from their life, and then you tell it back. Stored only in this browser.', "Your guide's story, in drawings")
page('interviews.html', '/interviews', 'Interviews & walk-of-life tours · Guftagu', 'Guided routines, shared memories, walk-of-life tours, and field listening in Hindi and Urdu.', 'Interviews & walk-of-life tours')
for (const g of web.interviews()) page(`interview/${g.id}.html`, `/interview/${g.id}`, `${g.title} · Guftagu`, `${g.kindLabel}. Questions to ask and listen for, in everyday Hindi and Urdu.`, g.title)
page('lookback.html', '/lookback', 'A short look back · Guftagu', 'The last five minutes of a session with someone who speaks Hindi or Urdu: what went well, and what to do next time.', 'A short look back')
page('minutes.html', '/minutes', 'A minute of you, over the months · Guftagu', 'The same question in Hindi or Urdu every few sessions, kept only in this browser, to hear how far you have come.', 'A minute of you, over the months')
page('acting.html', '/acting', 'Act it out · Guftagu', 'Charades in Hindi and Urdu for two: one of you acts out a feeling, a taste or a small action, and the other says what is happening.', 'Act it out')
page('bingo.html', '/bingo', 'Number bingo · Guftagu', 'Number bingo in Hindi and Urdu for two or more people: listen for your numbers and fill your card first.', 'Number bingo')
page('roles.html', '/roles', 'Role-plays for two · Guftagu', 'Everyday situations for two people to act out in Hindi and Urdu, each with a secret card.', 'Role-plays for two')
for (const r of web.rolePlays()) page(`role/${r.id}.html`, `/role/${r.id}`, `${r.title} · Guftagu`, 'An everyday situation for two people to act out in Hindi and Urdu, each with a secret card.', r.title)
page('sprints.html', '/sprints', 'Focus sprints & lifestyle · Guftagu', 'Rate the parts of your life, see where to work first, and note an everyday habit.', 'Focus sprints & lifestyle')
page('growing.html', '/growing', 'Am I still growing? · Guftagu', 'A few quick questions every three months for people who live with Hindi or Urdu: do you follow most of what you hear, and do you hear enough of it?', 'Am I still growing?')
page('phonemes.html', '/phonemes', 'Train your ear · Guftagu', 'Tell tricky Hindi and Urdu sounds apart by ear.', 'Train your ear')
for (const p of web.phonemes()) page(`phonemes/${p.id}.html`, `/phonemes/${p.id}`, `${p.title} · Guftagu`, `${p.cue} Minimal-pair ear training in Hindi and Urdu.`, p.title)
page('point.html', '/point', 'First words · Guftagu', 'Your first Hindi and Urdu words by ear: two pictures to begin with, then one more at a time.', 'First words, one at a time')
for (const p of web.pointPacks()) page(`point/${p.id}.html`, `/point/${p.id}`, `${p.title} · Guftagu`, `${p.sub}. First Hindi and Urdu words by ear, one at a time.`, p.title)
page('market.html', '/market', 'At the market · Guftagu', 'Ask the price, bargain, pay and count your change in Hindi and Urdu, by ear, aloud, or with someone beside you.', 'At the market')
page('yesno.html', '/yesno', 'Yes or no? · Guftagu', 'Hear a sentence in Hindi or Urdu about a picture you know, and say whether it is true.', 'Yes or no?')
web.hold('when.txt', readFileSync(join(TOP, 'core/src/texts/when.txt'), 'utf8')); page('when.html', '/when', 'Days, the clock and the weather · Guftagu', 'Hear a day, a date, a time or the weather in Hindi or Urdu, and find it on a calendar or a clock.', 'Days, the clock and the weather')
for (const [id, title, about] of [['today', 'Today', 'The date, the time and the weather today, in everyday Hindi and Urdu.'], ...web.play.whens().map(w => [w.id, w.title, `${w.sub}. Everyday Hindi and Urdu by ear, a few words at a time.`])]) page(`when/${id}.html`, `/when/${id}`, `${title} · Guftagu`, about, title)
page('unseen.html', '/unseen', 'Heard first, seen later · Guftagu', 'Picture stories in Hindi and Urdu to hear before you see them: first as they happen, and later told in the past.', 'Heard first, seen later')
page('plots.html', '/plots', 'Know the plot first · Guftagu', 'Read what happens in stories from India and Pakistan, a few lines a day, and then hear them in Hindi and Urdu.', 'Know the plot first')
page('questions.html', '/questions', 'Who, where, when, why? · Guftagu', 'Question words in Hindi and Urdu by ear: hear a question about a journey, and tap the picture that answers it.', 'Who, where, when, why?')
page('youask.html', '/youask', 'Now you ask · Guftagu', 'A game in Hindi and Urdu: ask who, where, when and why until you know which journey is meant.', 'Now you ask')
page('refresh.html', '/refresh', 'The big review · Guftagu', 'Everything you have met so far in Hindi or Urdu comes back by ear, the longest unheard first.', 'The big review')
page('askmore.html', '/askmore', 'What to ask more about · Guftagu', 'What to ask about next in Hindi or Urdu, from what people have already told you about their lives.', 'What to ask more about')
page('pointed.html', '/pointed', 'Your picture words · Guftagu', 'The Hindi and Urdu words you have met in pictures: listen, and point at each one as you hear it.', 'Your picture words')
page('sentences.html', '/sentences', 'Sentence by sentence · Guftagu', 'Go through a recording of yourself talking Hindi or Urdu with someone who speaks it, and hear how they would say it.', 'Sentence by sentence')
page('swaps.html', '/swaps', 'Be me for a while · Guftagu', 'Hear what you could say in an everyday moment in Hindi or Urdu, then say it yourself.', 'Be me for a while')
page('askfriend.html', '/askfriend', 'Ask a friend · Guftagu', 'What you could not follow in a Hindi or Urdu recording, kept as questions to ask someone who can tell you.', 'Ask a friend')
page('rate.html', '/rate', 'Vote on the activities · Guftagu', 'Say which activities for learning Hindi and Urdu to keep, improve or drop, with a tap each.', 'Vote on the activities')
page('rated.html', '/rated', "Everyone's votes · Guftagu", 'Which activities for learning Hindi and Urdu people would keep, improve or drop.', "Everyone's votes")
page('snags.html', '/snags', 'What you missed comes back · Guftagu', 'The Hindi and Urdu sounds and sentences you miss most come back by ear, a few at a time, until you have them.', 'What you missed comes back')
page('race.html', '/race', 'Who finds it first? · Guftagu', 'A game for two on one screen: hear a word in Hindi or Urdu, and be the first to tap its picture.', 'Who finds it first?')
page('do.html', '/do', 'Hear it and do it · Guftagu', 'Hindi and Urdu commands to hear and act out on your own, two to begin with, then one more at a time.', 'Hear it and do it')
for (const r of web.routines()) page(`do/${r.id}.html`, `/do/${r.id}`, `${r.title} · Guftagu`, `${r.sub}. Hindi and Urdu commands to hear and act out on your own.`, r.title)
page('put.html', '/put', 'Put it there · Guftagu', 'Hear in Hindi and Urdu where things go, in a room, a market and a town, and put them there.', 'Put it there')
for (const b of web.boards()) page(`put/${b.id}.html`, `/put/${b.id}`, `${b.title} · Guftagu`, `${b.sub}. Hear in Hindi and Urdu where things go, and put them there.`, b.title)
page('way.html', '/way', 'Find the way · Guftagu', 'Hear directions in Hindi and Urdu, and drive a car across the map: turn right, go past the bank, stop in front of the temple.', 'Find the way')
for (const m of web.maps()) page(`way/${m.id}.html`, `/way/${m.id}`, `${m.title} · Guftagu`, `${m.sub}. Hear directions in Hindi and Urdu, and drive a car across the map.`, m.title)
page('si.html', '/si', 'Listen and point · Guftagu', 'Hear a sentence and tap the matching picture before seeing the words.', 'Listen and point')
for (const s of web.siSets()) page(`si/${s.id}.html`, `/si/${s.id}`, `${s.title} · Guftagu`, `${s.sub} Comprehension-first listening in Hindi and Urdu.`, s.title)
page('silent.html', '/silent', 'Wordless shorts to narrate · Guftagu', 'Watch CC-BY wordless animated shorts and narrate what happens.', 'Wordless shorts to narrate')
for (const v of web.silentVideos()) page(`silent/${v.id}.html`, `/silent/${v.id}`, `${v.title} · Guftagu`, `${v.sub} Wordless animated short for live narration.`, v.title)
page('stories.html', '/stories', 'Stories · Guftagu', 'Short stories in everyday Hindi and Urdu, to hear and to read. Tap any word for its meaning.', 'Stories'); page('talks.html', '/talks', 'Conversations · Guftagu', 'Take one side of a conversation in Hindi and Urdu, and see how your reply compares.', 'Conversations')
for (const c of told) page(`${c.kind}/${c.id}.html`, `/${c.kind}/${c.id}`, `${c.title} · Guftagu`, `${c.sub.replace(/[.]$/, '')}. ${c.kind === 'story' ? 'A story to hear and read in Hindi and Urdu, with any word a tap away from its meaning.' : 'A conversation in Hindi and Urdu, in which you take one side.'}`, c.title)
for (const c of web.books()) page(`book/${c.id}.html`, `/book/${c.id}`, `${c.title} · Guftagu`, `${c.sub}. A picture book read aloud in Hindi and Urdu, for beginners.`, c.title)
for (const c of web.strips()) page(`strip/${c.id}.html`, `/strip/${c.id}`, `${c.title} · Guftagu`, `${c.sub}. A 4-panel picture situation in everyday Hindi and Urdu, for beginners.`, c.title)
page('watching.html', '/watching', 'Videos for beginners · Guftagu', 'Slow talk in Hindi and Urdu about what you can see, made for learners by people on YouTube.', 'Videos for beginners')
page('reading.html', '/reading', 'Reading · Guftagu', 'Learn to read Hindi and Urdu, a few letters at a time, starting from words you know by ear.', 'Reading')
for (const s of ['deva', 'script']) page(`reading/lines-${s}.html`, `/reading/lines-${s}`, 'Read whole lines · Guftagu', 'Read a few whole lines aloud, then again, a little smoother.', 'Read whole lines')
for (const s of ['deva', 'script']) for (const l of web.lessons(s)) page(`reading/${s}-${l.index}.html`, `/reading/${s}-${l.index}`, `${l.title} · Guftagu`, 'A short lesson in reading, a few letters at a time.', l.title)
const ids = [...own, ...texts.keys()]
for (const id of ids) { const r = web.row(id), who = r.who.replace(/[\u2066\u2069]/g, ''); page(`r/${id}.html`, `/r/${id}`, `${r.name} · Guftagu`, `${r.own ? r.place : `${who}, ${r.place}`} (${r.time}). Listen to a real person, answer a question or two, then read along in Urdu, Hindi or English letters.`, r.name) }

// ---- The service worker's version changes whenever anything it keeps does.
const FILES = { first: firstFiles, all: A.all, dict: A.dict }, version = sha(JSON.stringify(FILES) + readFileSync(join(OUT, 'index.html')) + src('sw.js')).slice(0, 10)
writeFileSync(join(OUT, 'sw.js'), await bundle(join(HERE, 'src/sw.js'), { FILES: JSON.stringify(FILES), VERSION: JSON.stringify(version) }))
copyFileSync(join(HERE, 'src/_headers'), join(OUT, '_headers'))

// ---- Checks.
const need = [...said(app), ...said(src('sessions.js')), ...said(src('ratings.js')), ...said(src('sketches.js')), ...said(src('studio.js')), ...said(src('own.js')), ...said(src('partner.js')), ...said(src('way.js')), ...said(src('days.js')), ...said(src('asks.js')), ...said(src('sentences.js')), ...said(src('discuss.js')), ...said(src('passon.js')), ...said(src('lifelists.js')), ...said(src('weeks.js')), ...said(src('writing.js')), ...said(src('helper.js')), ...said(src('pictures.js')), ...said(src('swaps.js')), ...said(src('market.js')), ...said(src('more.js')), ...said(src('play.js')), ...said(src('comeback.js')), ...said(src('questions.js')), ...said(src('unseen.js')), ...said(src('theirs.js')), ...said(src('friend.js')), ...said(src('plots.js')), ...said(src('acting.js')), ...said(src('groups.js')), ...said(src('newer.js')), ...said(src('news.js')), ...said(src('behind.js')), ...said(src('steps.js')), ...said(src('lookback.js')), ...said(src('remember.js')), ...said(src('afterchat.js')), ...said(src('noticing.js')), ...said(src('snags.js')), ...said(src('pair.js')), ...levels().flat(), ...phases().flatMap(p => p.slice(1)), ...spectra().flatMap(s => s.slice(1))], none = [...new Set(need.filter(k => !word.has(k) && k !== 'Roman'))]
if (none.length) die('These texts have no line in urdu.txt:\n' + none.join('\n'))
console.log(`${ids.length} recordings, ${readdirSync(join(OUT, 'audio')).length} sound files, for ${SITE}`)
