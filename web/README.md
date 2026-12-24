# Guftagu on the web

A small version of Guftagu that opens from a link on any phone or laptop, with nothing to install. People can also add it to their Home Screen and use it offline. It is a first try for newcomers, and something for iPhones until there is [an iPhone app](../docs/iphone-epic.md).

**It does:** two questions and then a recording that suits you, listening before reading, questions, reading along line by line, any word in other people's sentences, themes, search in any script, keeping recordings for offline, and backups in the Android app's format. **It leaves out** reminders, recall, reading lessons, conversations, stories, speech checking and votes. One card on the first page says so, with a link to the Android app.

## How it's made

- **The rules are the app's own.** `../core` is compiled to JavaScript, and `core/src/jsMain/kotlin/app/guftagu/Web.kt` is the thin layer the page talks to. What to offer, how hard a recording is, titles, search, examples, No English and backups are the same code as on the phones.
- **The pages are plain.** `src/` is HTML, CSS and a few scripts, with no framework. `app.js` has the screens, `player.js` the sound, `offline.js` and `sw.js` offline use, and `finder.js` searches all the recordings' text beside the page.
- **Every text on screen** is a line in `app/src/main/assets/urdu.txt`, as in the app. The build stops if one is missing.
- **Fonts** are cut down from the app's by `fonts.py`. A test draws every word with both and compares them.
- **Nothing comes from anywhere else,** and `src/_headers` doesn't let the page ask. No cookies, no analytics.

**Where the sound comes from.** The recordings are uploaded with the page, rather than played from the server that AI assistants use, so the page contacts no other address, works offline and never runs into that server's limit of requests a minute. Cloudflare serves plain files free and without limit, so it costs only a second 303 MB upload, and only files that changed are sent again.

**Older iPhones.** Safari plays these recordings (Ogg Opus) from iOS 18.4. A second copy that older ones can play would add about 354 MB, so they get a message that says what to do instead.

## Try it

Needs JDK 21, Gradle and Node 22. In the main folder, then here:

    gradle :core:compileProductionExecutableKotlinJs
    cd web && npm ci
    node packs.mjs ../dist lucknow      # one small pack; leave out the name for all of them, 303 MB
    node build.mjs --few                # with whichever packs are in ../dist
    npm start                           # http://127.0.0.1:8790

`npm test` goes through it in Chromium as learners would: with English, only Hindi, only Urdu, offline, by keyboard, with large text, and with a backup from the Android app. If it has no browser yet, run `npx playwright install chromium` once. `SHOTS=shots npm test` keeps a picture of each screen. It doesn't cover Safari: try a real iPhone before telling people about it.

## Put it online

You need a free Cloudflare account.

1. `node packs.mjs ../dist` and then `node build.mjs --site https://guftagu-web.<your name>.workers.dev`. The address goes into the previews of shared links. The build stops if a pack is missing.
2. `PACKS=1 npm test`
3. `npx wrangler@4.177.0 login`
4. `npm run deploy`. It uploads about 3,800 files, 325 MB, and prints the address. The free plan allows 20,000 files of up to 25 MB.
5. Open the address on a phone. Listen to a recording, keep one, turn on flight mode and open it again.
6. In the Cloudflare dashboard, check that logs and traces are off for this Worker. [The privacy policy](../docs/privacy.md#the-web-version) promises it.

**After a new version of the app or new packs,** do steps 1, 2 and 4 again. People get the new version the next time they open the page, and keep their progress and recordings.

**To take a recording out,** add its id to `../agent/remote/leave-out.txt` and do the same. It also goes from the browsers of those who kept it, the next time they are online.

**To stop it:** `npx wrangler@4.177.0 delete`.

## Words

A word's sheet shows what the app's own texts say about it. The full dictionary belongs there too, and its place is ready:

1. `Web.meaning` in `Web.kt` calls `Meanings.of`. Give that a `Dictionary`, and pass on what it finds.
2. `meaning()` in `src/app.js` draws the result. Put the entry at the top.

Fetch `words.tsv` (1.6 MB) only when someone first opens a word, best in `finder.js`, which already waits for the text of all recordings then. Add its credit and licence (Wiktionary, CC BY-SA 4.0) to `credits()` in `app.js`.
