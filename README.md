# Guftagu (گفتگو)

Offline Android app for zabaan as people really speak it, in Lucknow and beyond: everyday Hindi and Urdu, for people who can already say a little. Kotlin and Compose, Android 8+.

## Install

**With [Obtainium](https://obtainium.imranr.dev/), for automatic updates:** open **[Add Guftagu to Obtainium](https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22app.guftagu%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fhanthor%2Fguftagu%22%2C%22author%22%3A%22hanthor%22%2C%22name%22%3A%22Guftagu%22%2C%22preferredApkIndex%22%3A0%2C%22additionalSettings%22%3A%22%7B%5C%22filterReleaseTitlesByRegEx%5C%22%3A%5C%22%5EGuftagu%20%5C%22%7D%22%2C%22overrideSource%22%3Anull%7D)** on your phone. Or add `https://github.com/hanthor/guftagu` in Obtainium yourself; the default settings work.

**By hand:** download the APK from the [latest release](https://github.com/hanthor/guftagu/releases/latest).

Both install the same signed app, so you can switch between them and keep your progress.

**On an iPhone or a laptop:** there is a small [web version](https://guftagu.org), with nothing to install ([how it's made](web/README.md)). An [iPhone app](docs/iphone-epic.md) is being built too, and isn't out yet.

## What's in it

**The start** asks your level, what you can read, whether you lean towards Hindi or Urdu, which place you want to hear most, and your interests. **Today** then puts together three steps for that learner and that day. **Remember** brings back the phrases and words about to be forgotten, and is left out when none are. **Take in** is real people talking, every day from level 2, and beside them one more thing from the Library at your level, whose formats take turns. It aims for ten minutes of new speech a day: recordings at your level one after another (**Keep listening**), or videos where there aren't enough new recordings. That part can be done while walking or cooking, so it isn't counted in your practice time. New flashcards wait while reviews pile up, and a beginner is offered level 2 only after two weeks of practice. **Use it** is one thing from Practise, where saying, hearing and reading take turns. A beginner's first day has no such step; from level 3 it is there from the start. When there is time to spare there is more of the last two, and once you're done there is always one more. Each says why it is there and can be swapped for something else. Your ratings move the level, one of six, and a sentence says why today's recording was chosen.

**Picture books** are for the start, when you know little or nothing yet. A person reads each page while you look at its picture. Then you hear a page and find its picture, and only then you see the words. Today brings beginners a new one every few days, the easiest first. **Videos for beginners**, slow talk about what can be seen, are listed in order and play from YouTube. Where both come from: [docs/comprehensible-input.md](docs/comprehensible-input.md).

**Themes.** There are 13 everyday themes: receiving a guest, telling a story, food, the bazaar, disagreeing politely and so on. They are filters on the Library's lists, not a place of their own. Every list puts what is at your level first, then the rest by level, can be narrowed by level and theme, and marks what you have started or finished. Search covers every kind of thing. The themes are listed in one text file, and new recordings join by topic: see [docs/content-plan.md](docs/content-plan.md).

**Real voices** is a ladder of 14 recordings of people from Lucknow talking unscripted, from 7 seconds to a two-and-a-half-minute phone call. Each one goes: listen with no text, answer questions, build it up in pieces that keep getting longer, then read along in Urdu, Devanagari, roman and English.

**No English** (in the questions at the start and under You) removes every English and roman word from the app. Meanings are given in simpler Urdu, speaking cards ask you to say a plain sentence more beautifully, and the app itself switches to Devanagari or, with Devanagari off, to Urdu script.

**The dictionary** has about 12,000 words and needs no connection. Look one up from the top of the Library, in Urdu script, in Devanagari, in roman however you spell it, or in English; forms such as *jaaenge* lead to their word. Or press and hold a word in a phrase, story or recording. Its page has the sound, what kind of word it is, real people saying it in whole sentences, lines from the stories and phrases, other words for it, and its forms. The meaning comes in steps: guess from a sentence, then another Urdu or Hindi word for it, then English, and you can go straight to the English. The meanings come from Wiktionary, but for about 320 words it lacks, which were written for the app; their pages say that nobody has checked them yet.

**My words** (in Practise) holds the words you keep from there. From the next day they come back in Recall, first in the line where you met them and later in someone else's. You guess, and then check: in simpler words, then in English. Meanings come from the app's own lists and the dictionary. For a word in neither the app says so, and you can write one or open the word in a dictionary app or on Wiktionary. Once you know a word, you make a sentence with it about your own life, and that brings it back from then on. Words share the day's new cards with the phrases, and take up to three in four of them.

**Tell me about your day** (Practise, Speaking): talk for a minute or two, listen back, and mark where you got stuck or used English. Then write down what you said, or say it again a sentence at a time and let the phone's speech recogniser write it, and correct that. **Sentence by sentence** goes through the recording with someone who speaks the language: stop after each sentence, and record or write how they'd say it beside your own. Forms you keep missing lead to real lines that use them. **Make a report** turns it into a text for any AI assistant, with your level, the words you're learning, and how to answer: at most three points, a hint before each correction. You see all of it and copy or share it yourself; the app sends nothing. The next day Today offers to let you tell it again and hear both. The first round of any speaking topic can be kept in the same way.

**More recordings** come as packs. In the app, open Library, Real voices, Get more recordings, and take everything or choose places. You can also add a pack from a file there. The app goes online only when you open that page or have a download under way, or once a day on Wi-Fi if you turn on "Get new recordings by themselves", or to send votes if you turn those on. See [LIBRARY.md](LIBRARY.md) for sources, how to make packs and how to host them.

**Practise with someone** (Practise, Together): a learner and somebody who speaks the language share one phone. The guide needs no English and the learner may know nothing yet: they point at pictures, follow simple commands, name things and then talk. See [the plan](docs/practise-with-someone.md).

**One question, several voices:** three to five people answer the same everyday question, one after another. You say whether each says much the same as the others or something different, see the words they shared, and then record your own answer. It comes up on Today now and then, and Practise, Speaking lists every question your downloads can answer.

**Role-plays for two** (Practise, Together): eighteen situations from daily life for a learner and a guide with one phone, such as a ride from the station or a lost bag. Each reads a secret card that says what they want, never what to say. They talk until it's settled, then swap parts, and something is different. In **Be me for a while** the guide plays the learner first, so the learner hears what they could say, and then plays themselves. Both rounds can be recorded and gone through, in the app and in the browser.

**At the market** (Practise, Ear training and Together): ask what something costs, bargain, pay with notes and coins of our own drawing, and count the change. Someone alone hears both sides first, then takes each side aloud. Two people each read a secret card, bargain in their own words with the money on the screen between them, and swap parts, in the app and in the browser.

**Watch a film together** (Practise, Together): fourteen films and serials to go through with a guide, eight in Hindi and six in Urdu, each with three or four scenes and a question for each step. The learner first says what they see with the sound off, then what they understood with it on, clears up the rest with the guide, and asks why. The films open outside Guftagu. [How it was made, and what is unchecked](docs/film-guides.md).

**Talks that stretch you** (Practise, Speaking; Together on the web): argue for a view, explain your work, give a short talk or go on with a long story. There are eight subjects of each kind, or bring your own. You come back to one for days, with a new question each day, and can record yourself for up to fifteen minutes, mark it, and give it again.

**Something to read** (Library): fifty-four short texts for adults in both scripts, in five steps from a notice about a broken lift to newspaper Hindi and literary Urdu: letters, jokes, recipes, stories, old tales, history, science and news. A tap on any word looks it up, and it can be kept; the English of a paragraph shows only when asked for. All of them are our own, apart from three old couplets. [Where they come from, how they are graded, and what is unchecked](docs/graded-reading.md).

**Follow a news story** (Practise, Speaking): one story in the news for several days, with three things to do each day, words that come up in such stories, and twelve places to hear or read the news in Hindi and Urdu. [When each link was looked at](docs/news-links.md).

**One thing, four ways** (Practise, Speaking): twelve things to get said, each to a child, a close friend, an elder and an official. You hear the four, work out who is listening, compare them, and say it to each yourself. Below them are the recordings by setting: at a shop, at school, at the doctor's, at work, at an office, among friends, or answering an interviewer. A recording is marked only when its own words, or the question that comes with it, show where it is.

**What was really going on?** (Practise, Speaking, and from the fourth level at the end of a recording): questions to talk over once you've followed the words. Who are they to each other, why do they say it like that, was it right, and what would you have done? There is a set for stories, one for conversations and one for speeches, and they also suit a film or a talk you heard elsewhere. Whatever only a person can explain goes on your list with **Ask a friend**. It comes up again on Today and when you sit down with your guide, with the place in the recording to play to them and room for what they said.

**Your listening shelf:** what you've finished, from first picture packs to long recordings, plays one after another while you walk or cook, recent ones most. It goes on with the phone locked, with pause and skip on the lock screen. On iPhone this hasn't been tried on a real phone yet.

**Words that shrink away:** your kept words go round and round in real lines. Take each one out as it gets easy, until none are left.

**Keep the talk going, and Ten real lines** (Practise, Speaking): phrases that keep a phone call moving, and up to ten lines with one form, all picked by hand from real recordings. Hear them, notice what they share, then use them yourself. **Sorry, please, would you mind** does the same for asking, agreeing, saying no, apologising and promising, with who says it to whom. **A proverb for the moment** is there too.

**Make chai** (Practise, Speaking, Routines): do it as you're told, say it as you do it, then teach somebody who gets it wrong.

**What stopped you?** When you open the text of a piece, you can say whether it was a new word, the speed or the meaning. Those places come back once, each with its own advice, before the longer pieces, and Progress shows what stops you most.

**Poor recordings** can be hidden with a reason. Now and then the app asks whether someone was just talking or reading aloud, and offers fewer that sound read. If you turn on **Vote on the recordings** under You, your answers also help choose recordings for everyone. It is off until you say yes; [the privacy policy](docs/privacy.md) lists what is sent.
**Search** is at the top of the Library: one box for words, recordings, stories and phrases, in any script or in English. Each recording found plays the line where the word is said.

**Four tabs.** **Today** is what to do next. **Library** is everything to take in, as tiles of one size: real voices, videos, picture books, everyday scenes, stories, shows and podcasts, phrases and the dictionary. Under Real voices, every theme has its picture too, and lists all its recordings, the shortest first, with a search by word or title in any script. Each has a short title, says how hard it is for you and names a new word or two. **Practise** is everything to do: Recall, My words, conversations, speaking, reading, ear training and working with someone. **You** holds your progress and settings. Each kind of content or activity has one home, in `ui/`'s `LIBRARY` or `PRACTISE` list. What you record, bring in or get from a paired phone is under **Recordings and stories**, on Today and in the Library.

**Tablets.** Held sideways, a tablet shows an activity's picture large on one side, with the voice, the choices and the guide's lines beside it. A new activity gets this by putting its pictures in `Look` or `Looks` (`Ui.kt`), directly in its `Page`.

**A teacher** introduces each kind of practice once, in everyday Urdu, whatever language is on screen, and starts each phrase, story and recording by itself. It uses the phone's own Hindi voice, or the Urdu one. Tap it at the top to hear an instruction again or turn it off. What it says is in `teacher.txt`. In conversations men and women have voices to match, set at the end of each heading in `dialogues.txt`, and each word is highlighted as it is read.

**Out in the world** are assignments for advanced learners: a link to a real podcast or drama, then questions about it to answer aloud. They're listed in `shows.txt`.

**Clips from YouTube.** Watch a video in YouTube's own player, which loads only when you tap it, mark a sentence or two, and keep that clip with a question or note of your own. It comes back in Recall like a kept word. This works with the videos in `shows.txt` and with any link you paste. The app never copies a video, its sound or its captions. Questions about a clip can be added by someone who has watched it: see [LIBRARY.md](LIBRARY.md#questions-about-a-video).

**Reading** (in Practise, Learn to read) is a course in Devanagari and one in Nastaliq, letters to words to whole lines, with a chart of every letter. You write each new letter by hand, sound words out, spell what you hear, and reread lines for speed. Words come back on a spaced schedule.

**Reminders** (You, Reminders) let you practise in the notification itself: reveal and mark a phrase card, or write back to a line of conversation. They keep to your days and hours, stop once you've practised, and ease off if you're away. All of it is worked out on the phone; nothing is sent anywhere.

There is also spaced review of 610 phrases, branching conversations, timed speaking and short stories, and 17 longer stories from Pratham Books, the easiest first. The plot of each local story can be read beforehand in English, a part a day, so that the story is familiar when you first hear it.

## Learn with an AI agent

[agent/](agent/README.md) is an MCP server that lets an assistant such as Claude lead your practice with the same recordings: listen and discuss, take one side of a real phone call, or play a scene. On a phone, add `https://guftagu.trogdor30001.workers.dev/mcp` to the assistant as a custom connector, with no sign-in. [Which assistants work](agent/README.md#which-assistants-work).

1. Set up the server: [agent/README.md](agent/README.md#run-it).
2. Open a chat and paste:

   > Lead me through a 15-minute Hindustani session with the hindustani tools. My learner handle is `my-alias`. Speak Lucknow-style Hindustani with me, in Devanagari and Nastaliq. Start with one recording, talk with me about it, then put me in a short real call or a role-play. Finish by logging what was easy and hard.

3. More prompts, how to steer a session and instructions for the agent: [agent/LEARNING.md](agent/LEARNING.md).

## Build

Needs JDK 21, the Android SDK (API 36) and Gradle 8.14.

    gradle assembleRelease      # app/build/outputs/apk/release
    gradle testDebugUnitTest    # screenshots land in app/build/screens
    gradle :core:jvmTest        # the shared code
    gradle :ui:jvmTest          # the shared screens; screenshots land in ui/build/screens
    gradle :core:jsNodeTest     # the same tests in JavaScript, for web/
    gradle :iosApp:jvmTest      # the iPhone app's permission reasons, catalogue address and connection rules, on any computer
    gradle :iosApp:compileKotlinIosSimulatorArm64  # whether the iPhone app compiles, on any computer
    gradle :core:iosSimulatorArm64Test  # the shared code and screens on an iPhone simulator; needs a Mac

The iPhone app opens the same practice screens as Android and keeps its progress on the phone. It has the optional votes, off until you say yes. It plays YouTube videos in YouTube's own player, only after a tap, and keeps clips from them. It downloads recording packs while it is open, though a real download hasn't been tried on an iPhone or a simulator, and packs can be added from a file. It reminds you of the day's practice, your run of days and the week, and sends phrase cards, as set under Reminders. Lines to answer in a notification aren't there yet, and reminders haven't been tried on an iPhone. It needs a Mac with Xcode 16.3 or later, and `gradle` from Homebrew or on the `PATH`. Open `iosApp/iosApp.xcodeproj`, or run:

    xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -destination 'generic/platform=iOS Simulator' build

### Signing

Android only installs an update over an existing app if both were signed with the same key. Put the key in `signing/guftagu.jks` and its details in `signing/key.properties` (`storePassword`, `keyAlias`, `keyPassword`). Git ignores that folder, so keep your own copy. Without it, release builds are signed with the local debug key and won't update an app signed with yours.

## Releases

**The Android app releases itself.** Every push to `main` is tested. Once a day, at 10:23 UTC, GitHub Actions looks whether the app has changed since its last release. If it has, it raises `versionName` and `versionCode`, writes the titles of the changes into `CHANGELOG.md`, and builds, signs and publishes the app. If that fails, it opens an issue here.

- **To release at once:** Actions → App → Run workflow, on `main`.
- **To write the notes or choose the number yourself:** raise `versionName` and `versionCode` in `app/build.gradle.kts`, add a section to `CHANGELOG.md`, and merge. That is published straight away.
- Pull request titles become the release notes, so write them for the people who use the app.

This needs one repository secret, `SIGNING_KEY`: `tar -C signing -cz guftagu.jks key.properties | base64 -w0`. A build signed with any other key is refused.

**Everything else goes online by itself too** when `main` changes:

| What | How |
|---|---|
| New recordings | GitHub Actions (`packs.yml`) takes the packs that `library/catalog.json` lists from the `packs` branch and publishes them |
| [Web version](web/README.md), [assistant server](agent/remote/README.md), [votes service](votes/README.md) | Cloudflare runs the `cloudflare.sh` in each folder, when something it uses has changed |

If Cloudflare can't put one online, people keep the version before it, and `deployed.yml` opens an issue here. It closes the issue once that works again.

The iPhone app isn't sent anywhere yet. [Sending it to TestFlight](docs/iphone-release.md) says what is ready and what is still needed.

Recording packs are published separately; see [LIBRARY.md](LIBRARY.md).

## Layout

- `app/src/main/assets/languages/ur/`: everything in one language; Urdu, with Hindi, is the only one. `language.txt` names its scripts, phone voices and the places its recordings are from, and a test checks them against the code.
- `app/src/main/assets/languages/ur/*.txt`: all teaching content, as plain `Urdu | Devanagari | roman | English | note` lines. `{raha/rahi}` marks masculine/feminine forms. Keep phrase ids stable, since saved progress refers to them.
- `app/src/main/assets/languages/ur/tales.txt`: the longer stories and the old tales, with who made each. `covers/` has their covers and drawings.
- `app/src/main/assets/languages/ur/drawings.txt`: drawings written by hand, and pictures made of them in words, such as `2 small red cup on table`. Its first lines say how, and `just draw` shows them all.
- `app/src/main/assets/languages/ur/art.txt`: the Library's drawings and more. It is generated: change `tools/art/draw.py` and run it. `Art.kt` in `core/` says which drawing stands for what.
- `app/src/main/assets/languages/ur/role_plays.txt`: the role-plays for two. Its first lines say how to write one.
- `app/src/main/assets/languages/ur/course.txt`: the units. A test checks that every phrase, recording, conversation, story and speaking topic has exactly one place.
- `app/src/main/assets/languages/ur/devanagari.txt`, `script.txt`: the reading lessons. `# title | tip`, then letters as `glyph=roman~other script=note`, then twelve words as `word,other script,roman`. A test checks that every word uses only letters already taught.
- `app/src/main/assets/languages/ur/voices*`: the recordings and their timed transcripts. These are generated: edit `tools/voices/voices.src.txt`, then run `tools/voices/build.py`.
- `app/src/main/assets/languages/ur/urdu.txt`: `key | Urdu | Devanagari` for Urdu-only mode. The key is the English text, or a phrase id for its simpler wording. A test fails if any on-screen text has no entry.
- `tools/library/`: turns speech datasets into packs. `readaloud.py` lists recordings that look read aloud, for `app/src/main/assets/languages/ur/doubts.txt`.
- `app/src/main/assets/languages/ur/dictionary/words.tsv`: the dictionary, under its own licence. It is generated: `python3 tools/library/dictionary.py` explains how. Correct it in `tools/library/dictionary.txt`, which holds the choices made by hand and the words Wiktionary lacks, and build again. It counts the words of the app's stories, phrases and exercises as well as the recordings, so build it again when those change.
- `library/`: the list of packs the app downloads, and `titles.txt`, the titles and tags of the recordings in them.
- `votes/`: the optional voting service, a Cloudflare Worker. See [its README](votes/README.md).
- `docs/spec/`: [the specification](docs/spec/README.md), what each of the six phases needs and [how far each has come](docs/spec/status.md). `just next` says what to build next.
- `web/`: the small web version. See [its README](web/README.md).
- `core/`: everything that doesn't depend on the phone, shared with the [iPhone app](docs/iphone-epic.md). `Content.kt` reads the teaching content, `Fsrs.kt` and `Queue.kt` do spaced repetition, `Videos.kt` has the page around YouTube's player and what a clip is, `Store.kt` holds progress and backups (see [the format](docs/backup-format.md)), `Nudges.kt` plans reminders, `Notices.kt` words them ahead for the iPhone, `Ladder.kt` and `Course.kt` pick recordings, `Rounds.kt` groups answers to one question, `Labels.kt` holds their titles and tags and the search, `Quality.kt` moves poor ones back, `Votes.kt` decides what may be sent, `Reading.kt` runs the reading lessons, `Packs.kt` downloads, checks and keeps recording packs, `Downloads.kt` is the download queue, `Posting.kt` sends votes, `Words.kt` is Urdu-only mode, `Kept.kt` holds the learner's own words and finds their meanings, `Dictionary.kt` finds and searches words in the dictionary, `Telling.kt` holds what they say about their day and writes the report. `Sound.kt` chooses voices, explains failures and decides who may play or listen at a time for the iPhone, whose own `Speaker`, `Listener`, `VoiceNote` and `ClipPlayer` are in `src/iosMain`. `ProgressFile.kt` keeps progress in a file on the iPhone. `PacksIos.kt` holds the iPhone's side of packs: its downloads, where the queue is kept and files from the Files app. `PostIos.kt` sends votes from the iPhone and keeps them out of its backup. `RemindersIos.kt` hands it the coming reminders, `Replans.kt` decides when to plan them again and `NotifyIos.kt` asks the phone's permission. `VideoPage.kt` is its browser view around YouTube's player. The tests also run in JavaScript, and can run on an iPhone simulator (that CI job is turned off for now). What only phones can do is in `phoneMain`, and `Web.kt` in `jsMain` is what the web version sees.
- `ui/`: the screens, in Compose Multiplatform, shared in the same way. `Practice.kt`, `HomeTabs.kt`, `ReadingScreen.kt`, `ClipScreen.kt`, `Listing.kt`, `ShowScreen.kt`: practice and the home tabs. `Library.kt`: the Library's front page, its parts and the pictures. `LibraryScreen.kt`: themes, lists and the download page. `MyWords.kt`: kept words. `RoundScreen.kt`: several voices on one question. `RealScreen.kt`: phrases, forms and proverbs, from `real.txt`. `VideoScreen.kt`: YouTube videos and the clips kept from them. `WordPage.kt`: a word's page and the search. `Navigation.kt`: which page is open. `TellScreen.kt`: telling about your day. `VotesPanel.kt`: voting. They reach the phone only through the interfaces in `Phone.kt` and in `Devices.kt`, `Downloads.kt` and `Posting.kt` in `core/`.
- `iosApp/`: the iPhone app. `Main.kt` puts the shared screens together with the content from the app bundle, the saved progress and the iPhone's sound. `IPhone.kt`: file pickers, the video player, sharing and the phone's settings. `Network.ios.kt` watches the connection for the download queue. The Xcode project copies the content and fonts from `app/`, and the catalogue and recordings' titles from `library/`.
- `app/`: the Android app. `Clips.kt`: recordings. `Packs.kt`: Android's files and connections for the shared packs and their download queue. `Post.kt`: Android's connection for sending votes. `AndroidPhone.kt`: file pickers, sharing and the phone's settings. `MainActivity.kt`: starts the shared screens, and says which page a tapped notification opens. `Reminder.kt`, `NudgeScreen.kt`: notifications. `Speech.kt`: voice, recogniser, recorder.

## Licence

The code and the lessons written for Guftagu are under the [MIT licence](LICENSE): use them however you like, and keep the copyright notice. **It doesn't cover the recordings, their transcripts, the longer stories from Pratham Books (in `tales.txt`) and their covers, the dictionary or the fonts**, which belong to others and keep the licences listed below.

## Credits

- Recordings and transcripts: [IndicVoices](https://huggingface.co/datasets/ai4bharat/IndicVoices) by AI4Bharat, [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Changes: cut to length, noise reduced, levels evened, two-sided call mixed to one track, compressed; transcripts lightly corrected; Devanagari, roman and English added.
- Old tales: told in our own words, with drawings by E. Boyd Smith from a [book of 1908](https://archive.org/details/tortoisegeeseoth00dutt_0) that is out of copyright.
- Longer stories: 17 books from [Pratham Books' StoryWeaver](https://storyweaver.org.in), [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), by way of [global-asp/pb-source](https://github.com/global-asp/pb-source). [Who wrote, translated and drew each](docs/story-credits.md). Changes: covers made smaller, Urdu script made from the Hindi, roman, questions and word lists added, some words made simpler, text cut into lines, quizzes, fact pages and a few remarks left out, English fitted to the Hindi.
- Dictionary: adapted from [Wiktionary](https://en.wiktionary.org) by its contributors, [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/), taken from the extracts at [kaikki.org](https://kaikki.org/dictionary/) made with Wiktextract (Tatu Ylonen, LREC 2022). The file `app/src/main/assets/languages/ur/dictionary/words.tsv` is under the same licence, not MIT: if you share a changed version of it, keep that licence and the credit. [What was changed](app/src/main/assets/languages/ur/dictionary/LICENSE.txt). Its entries marked `*`, about 320, are Guftagu's own and unchecked.
- Proverbs: from [Urdu Maxims, Proverbs, & Wise Idioms](https://urdu.la.utexas.edu/wp-content/uploads/sites/10/2022/12/Proverbs-Maxims-UT-Urdu-OER.pdf) by Gregory M. Bruce, University of Texas at Austin, [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Six are used, some in another common wording. The other 94 of the 100 are traditional sayings, and couplets by poets long out of copyright (Ghalib, Iqbal, Zafar, Kabir). The moments, translations and explanations are ours.
- Fonts: Noto Nastaliq Urdu and Mukta, SIL Open Font License (see `licenses/`).
- Pack Devanagari is generated with help from [Wiktionary](https://www.wiktionary.org) (via [kaikki.org](https://kaikki.org)), [OPUS](https://opus.nlpl.eu) and [Tatoeba](https://tatoeba.org). None of that data is included in the packs.
