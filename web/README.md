# Guftagu on the web

A small version of Guftagu that opens from a link on any phone or laptop, with nothing to install. People can also add it to their Home Screen and use it offline. It is a first try for newcomers, and something for iPhones until there is [an iPhone app](../docs/iphone-epic.md).

**It does:** the app's four tabs (Today, Library, Practise, You), two questions and then a recording that suits you, listening before reading, questions, reading along with each word marked as it's said, any word in other people's sentences, themes, search in any script, stories to hear and read, conversations in which you take one side, reading lessons in Devanagari and Nastaliq with new letters written by hand, reading whole lines aloud, several people answering one question and then recording your own answer, telling about your day or your life and listening back, asking somebody about theirs a step at a time, making up a story with a guide from pictures, whose new words are numbered, recorded and found again and which the guide then tells in the past, everyday situations in four pictures, telling a guide a long story in parts and hearing them tell it too, recording how an everyday event goes a step at a time, lists a pair keeps of what to do next, sets of phrases, a dictionary to look any word up in, proverbs for the moment, making tea and other things by ear and then teaching them, short phrases and one form at a time in lines people really said, podcasts to hear elsewhere and talk about here, listening to new or finished recordings one after another, short checks for finding a level and moving up, keeping recordings for offline, clips kept from YouTube videos, words kept from recordings, stories and conversations, phrases and kept words that come back in recall, backups in the Android app's format, practice with a guide on one shared screen (also by ear, with no reading), and one place, Recordings and stories, for recording, bringing in or sketching stories that stay in the browser. It can also be [paired with a learner's phone](../docs/nurturer-pairing.md#from-a-computer), to send it stories. **It leaves out** activities on two devices, reminders, recall of clips, speech checking and votes on recordings. Votes on activities are in `ratings.js`. One card on the first page says so, with a link to the Android app.

## How it's made

- **The rules are the app's own.** `../core` is compiled to JavaScript, and `core/src/jsMain/kotlin/app/guftagu/Web.kt` is the thin layer the page talks to. What to offer, how hard a recording is, titles, search, examples, No English and backups are the same code as on the phones.
- **The pages are plain.** `src/` is HTML, CSS and a few scripts, with no framework. `app.js` has the screens, `player.js` the sound of recordings, `voice.js` the browser's own voice, `offline.js` and `sw.js` offline use, and `finder.js` searches all the recordings' text beside the page.
- **Tablets and laptops** get a picture on one side and the rest of the page beside it. `page()` in `app.js` looks for a picture among the page's own parts (`LOOK`) and `app.css` does the rest, so a new activity gets it by using the same classes. Below 56rem, with very large text, or on a screen lower than 35rem, everything stays in one column. Something with the class `beside` shows only next to the rest, as in the later turns of a conversation.
- **Word times** come from the app's `times.txt` and `times/`. `build.mjs` adds those of a downloaded recording to its text in `t/`, about 115 bytes each, so they are fetched, kept for offline and removed with it. Those of the app's own recordings, 2 KB in all, come with the app's texts. `Web.words` says when each word is said and where it stands in each script, and `follow()` in `app.js` marks it. A line without times lights up whole. [How they're made](../LIBRARY.md#how-word-times-are-made-and-when-theyre-not-trusted).
- **Stories, conversations and reading lessons** have no recordings, so `voice.js` has the browser read them, as the phone does in the Android app: its Hindi voice if it has one, or else its Urdu one, and one on the device before one that works online. The page says so when only an online voice is there, because that one sends what it reads to the browser's maker. Without any voice, the text is there to read. The longer stories (`tales.txt`) and their covers are fetched only once someone opens or searches for one, and `build.mjs` turns the app's drawings into SVG files.
- **Speaking** uses the app's rule for which answers go together (`Rounds`). The page records with `MediaRecorder` and keeps the take in memory only. What the learner tells about their day or their life is kept, in a database of its own in the browser (`tape.js`), and other people's stories are kept beside the studio's (`studio.js`). `own.js` has those screens, `sentences.js`, `asks.js`, `discuss.js`, `helper.js` and `pictures.js` the ones for a learner and a guide together, and `WebOwn.kt` what they ask of the shared code. `more.js` has the phrases, word look-up, sayings, routines and lines from the recordings (`WebMore.kt`), and `play.js` the listening without stopping and the level checks (`WebPlay.kt`); what is said aloud on those pages stays in the page's memory. The mix is run by the app's own `ShelfRun`, with the page as its player. `src/_headers` allows the microphone for our own page and nothing else.
- **Every text on screen** is a line in `app/src/main/assets/languages/ur/urdu.txt`, as in the app. The build stops if one is missing.
- **Fonts** are cut down from the app's by `fonts.py`. A test draws every word with both and compares them.
- **Pairing with a phone** is `pair.js`, over iroh compiled to WebAssembly. `pair/src/lib.rs` is the thin layer over it, and `pair/made/` holds what it compiles to, so putting the site online needs no Rust. After changing it, or when the Android app moves to another iroh, run `pair/build.sh`. To go through pairing with a stand-in for a phone and for the relay, `cargo build --manifest-path pair/phone/Cargo.toml` and then `node --test pair/pair.e2e.mjs`; `.github/workflows/pairing.yml` does the same.
- **Only one thing on the other pages comes from anywhere else:** a YouTube video that someone taps to play. `tube.js` puts YouTube's player in a frame from youtube-nocookie.com, the only outside address `src/_headers` allows there besides our own votes service. None of YouTube's code runs in our page. The two send each other the messages that YouTube's own script uses, which YouTube doesn't document, so if the buttons for clips ever stop working, look there first. The page itself has no cookies and no analytics.

**Where the sound comes from.** The recordings are uploaded with the page, rather than played from the server that AI assistants use, so the page contacts no other address for them, works offline and never runs into that server's limit of requests a minute. Cloudflare serves plain files free and without limit, so it costs only a second 349 MB upload, and only files that changed are sent again.

**Older iPhones.** Safari plays these recordings (Ogg Opus) from iOS 18.4. A second copy that older ones can play would add about 354 MB, so they get a message that says what to do instead.

## Try it

Needs JDK 21, Gradle and Node 22. In the main folder, then here:

    gradle :core:compileProductionExecutableKotlinJs
    cd web && npm ci
    node packs.mjs ../dist lucknow      # one small pack; leave out the name for all of them, 349 MB
    node build.mjs --few                # with whichever packs are in ../dist
    npm start                           # http://127.0.0.1:8790

`npm test` goes through it in Chromium as learners would (`web.test.mjs`, and `stories.test.mjs` with a stand-in for the browser's voice, since Chromium has none there): with English, only Hindi, only Urdu, offline, by keyboard, with large text, and with a backup from the Android app. If it has no browser yet, run `npx playwright install chromium` once. `SHOTS=shots npm test` keeps a picture of each screen. It doesn't cover Safari or any real voice: try a real iPhone before telling people about it.

**Listening to the browser's voice.** Play a story and a conversation, once with a man and once with a woman, in Chrome on an Android phone and in Chrome and Edge on a laptop. Note which voice it was, and:

- words said wrongly
- silence, at the start or partway through a line
- a voice that doesn't suit the speaker

## Put it online

It is at https://guftagu.org, and still at its first address, https://guftagu-web.trogdor30001.workers.dev. A browser keeps progress and recordings apart for each address, so moving from one to the other takes a backup. Cloudflare builds it again with `cloudflare.sh` whenever `main` changes in something it uses, so there is nothing to do after a new version of the app or new packs. People get the new version the next time they open the page, and keep their progress and recordings.

To put up a copy of your own by hand, you need a free Cloudflare account.

1. `node packs.mjs ../dist` and then `node build.mjs --site https://guftagu-web.<your name>.workers.dev`. The address goes into the previews of shared links. The build stops if a pack is missing.
2. `PACKS=1 npm test`
3. `npx wrangler@4.177.0 login`
4. Take `routes` out of `wrangler.jsonc`, since guftagu.org is ours, and run `npm run deploy`. It uploads about 3,800 files, 325 MB, and prints the address. The free plan allows 20,000 files of up to 25 MB.
5. Open the address on a phone. Listen to a recording, keep one, turn on flight mode and open it again.
6. In the Cloudflare dashboard, check that logs and traces are off for this Worker. [The privacy policy](../docs/privacy.md#the-web-version) promises it.

**To take a recording out,** add its id to `../agent/remote/leave-out.txt`. It also goes from the browsers of those who kept it, the next time they are online.

**To stop it:** `npx wrangler@4.177.0 delete`.

## Words

A word's sheet shows its entry in the app's dictionary and what the app's own texts say about it. `finder.js` fetches the dictionary the first time someone opens a word, and it comes along with the first recording kept for offline. `Web.entry` in `Web.kt` picks what to show, and `meaning()` in `src/app.js` draws it.
