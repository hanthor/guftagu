# Epic: Guftagu on iPhone

**Goal:** someone with an iPhone can do the same daily practice as on Android: recall, real recordings, conversations, speaking, stories and Nastaliq, in the Urdu-only mode if they like, with reminders they can practise from.

**Status:** under way. The iPhone app has the practice screens, but isn't out yet. Stories that have been started say below what is built and what is left. Facts about iOS were looked up in December 2026; sources are at the end.

## Recommendation

*December 2026: a small web version is being built as a first try, in [web/](../web/README.md). It covers part of Track B, including stories, conversations and reading lessons. The iPhone app is being built too, for the reasons below.*

**Build an iPhone app, sharing the Kotlin code with Android. Don't start with a PWA.** The part of Guftagu that brings people back is practice inside notifications, and a web app on iPhone can't do it.

| | iPhone app | PWA (web app on the Home Screen) |
|---|---|---|
| Timed reminders | Set on the phone, offline | Needs a push server that knows each person's times |
| Mark a card from the notification | Yes, with action buttons | No. Safari doesn't support notification buttons |
| Type a reply in the notification | Yes | No |
| Recordings and packs offline | Yes | Yes. Safari plays our Ogg Opus files from 18.4 |
| Speech checking | Through Apple's recogniser, in Hindi | Unreliable: reports of it failing in Home Screen apps, some as recent as iOS 26 and 27 |
| Shared code | Content, scheduling and most screens | Content and scheduling; screens rewritten |
| Getting it to people | TestFlight or App Store; paid Apple developer account | A link, free, works on every device |
| Data safety | Normal app storage and backup | Browser storage, which the system may clear when space is short |

**Choose the PWA instead if** paying Apple or passing App Review is a deal-breaker, or if reaching people on any device with one link matters more than reminders. Track B covers it.

## Decisions needed first

1. **iPhone app or PWA?** Recommended: iPhone app.
2. **Who gets it?** Just you and friends (TestFlight), or everyone (App Store). TestFlight builds expire and need replacing regularly.
3. **Oldest iPhone supported?** Recommended: iOS 18.4, the first whose Safari plays our recordings as they are. Story 0.2 finds out whether the same holds inside an app.

## Milestone 0: Find the blockers (do this before anything else)

**0.1 Speech on a real iPhone.** *Size S*
- List the voices and recogniser languages an iPhone actually offers for `ur` and `hi`.
- Apple lists dictation for Hindi but not Urdu, so expect to check speech against the Devanagari line, as Android already does when it falls back to Hindi.
- **Done when** we know, for each script setting, what "Listen" and "Check me" can do, and what they say when they can't.

**0.2 Our recordings on iPhone.** *Size S*
- Play a built-in clip and a pack clip, seek to a segment, and play at 0.75 speed.
- **Done when** all three work with the current files, or we have chosen a second format and `harvest.py` can produce it.
- **Chosen:** CAF, still holding Opus, if the current files fail on a real iPhone. [The decision and what is left to check](iphone-recordings.md).

**0.3 Nastaliq on iPhone.** *Size S*
- Show the longest phrase, a couplet and a mixed line in the bundled Noto Nastaliq font, in both layout directions.
- **Done when** nothing is clipped and line breaks match Android.

**Stop here and decide again** if 0.2 or 0.3 fails.

## Milestone 1: Share the code *(needed by both tracks)*

**1.1 Move the core into a shared Kotlin module.** *Size M*
- Moves: `Fsrs`, `Queue`, `Match`, `Content`, `Store`, `Words`, `Planner`, `Ladder`, `buildUp`, `heardLines`.
- Replace what only exists on Java: `java.time`, `org.json`, `java.text.Normalizer`, `String.format`.
- **Done when** the Android app behaves the same, its tests pass, and `CoreTest` also runs on the new target.
- **Done:** the code is in `core/`, and its tests can also run on an iPhone simulator. The CI job that did so on every push is turned off for now.

**1.2 One backup format.** *Size S*
- **Done when** a backup made on Android restores on the new app, and the other way round, with reminders, streak and card dates unchanged. This is how someone moves between phones.
- **Done:** [the format](backup-format.md) is written down, and a move in both directions is tested on the JVM through the shared code and files, not through either app's buttons. The iPhone app keeps its progress in a `Store` saved on the phone, has the buttons to save and restore a backup, and sets its reminders again after a restore, as Android does. The iPhone CI job is turned off for now, so nothing runs on an iPhone simulator.
- **Not tried on an iPhone:** saving and restoring with its file pickers. That is among the checks under A2.2.

## Track A: iPhone app *(recommended)*

### Milestone 2: Practice without reminders

**A2.1 Project and builds.** *Size M*
- Compose Multiplatform app target, built and tested on a Mac runner in GitHub Actions.
- **Done when** each push to `main` is tested on both platforms and a version bump sends a build to TestFlight.
- **Done so far:** the app target, and a job that tests the shared code and screens on an iPhone simulator, builds the app and opens it. The job is turned off for now.
- **Still to do:** the Apple account, its secrets and the workflow job. [What is ready, and the steps](iphone-release.md).

**A2.2 Screens.** *Size L*
- As a learner, I can do every kind of practice I can on Android.
- **Done when** recall, conversations, stories, script, speaking, Library and Progress work, the back swipe works, and large text and dark mode hold up.
- **In the app now:** the shared screens, with progress saved on the phone, the optional votes, help with voices that speaks of the iPhone's own settings, YouTube's player, with clips marked and kept from it, downloading recording packs (A2.5), and a listening shelf that plays on with the phone locked, with controls on the lock screen. It stops for headphones coming out and pauses for calls. **Locked-phone playback hasn't been tried on an iPhone.** The shared screens, with large text and dark mode, have tests for a simulator, in the CI job that is turned off for now. In [the real app](../iosApp/iosAppUITests/AppUITests.swift) only the back swipe from the edge is tested. **Still to do:** checking the phone's own text size and dark setting in the real app, and the checks that need real sound, microphone, playback (with the phone locked too), file pickers (including saving and restoring a backup) and share sheet. A real download hasn't been tried on an iPhone or a simulator. On the CI simulator, a built-in recording played through the app's player from the start, from the middle and slowly; [this does not show how a real iPhone behaves](iphone-recordings.md).
- **Decided:** outside the app, a word opens only in Wiktionary. iOS has no equivalent of Android's list of apps that take a word.

**A2.3 Listening, speaking, recording.** *Size M*
- iPhone versions of `Speaker`, `ClipPlayer`, `Listener` and `VoiceNote`.
- **Done when** sound respects the silent switch sensibly, stops for a phone call, and a refused microphone explains itself and blocks nothing else.
- **In the app now:** all four. **Still to do:** try them on a real iPhone.

**A2.4 Urdu only.** *Size S*
- **Done when** the "no Latin letter anywhere" test passes on iPhone in both scripts, including permission messages, which iOS shows in the app's own words.
- **Permission messages follow iOS, not Guftagu.** iOS shows them in the language [it has chosen for the app](https://developer.apple.com/library/archive/qa/qa1828/_index.html): the first of the phone's preferred languages that the app supports, or the one picked for Guftagu in the phone's settings. It reads them from that language's [`InfoPlist.strings`](https://developer.apple.com/library/archive/documentation/General/Reference/InfoPlistKeyReference/Articles/AboutInformationPropertyListFiles.html). It knows nothing of Guftagu's Urdu-only or script setting, so someone with an English phone would see an English message in Urdu-only mode.
- **Recommended:** ship `en`, `ur` and `hi` (Devanagari) versions, made from `Prompts.kt` and `urdu.txt`. Just before iOS asks, show the same reason on our own screen, in the script the learner chose. Set [`UIPrefersShowingLanguageSettings`](https://developer.apple.com/videos/play/wwdc2024/10185/) so that the phone's settings always offer a language for Guftagu, and when Urdu only is turned on, offer a button that opens them. Don't try to change the app's iOS language from inside the app.
- **In the app now:** the `en`, `ur` and `hi` messages, the language setting, the reason on our own screen just before iOS asks, the button that opens the phone's settings when No English is on, and [a walk in both scripts](../ui/src/jvmTest/kotlin/app/guftagu/UrduOnlyTest.kt) that fails on any Latin letter shown or read out. The walk runs on the JVM over the shared screens, with stand-ins for the iPhone's sound, settings and downloads. **It has not been run on an iPhone or a simulator, because the iPhone CI job is turned off,** and the iPhone code for the reason and the button hasn't been compiled for iOS. It doesn't go through two phones connected to each other.

**A2.5 Recording packs.** *Size M*
- **Done when** packs download from the same `catalog.json`, are checked by SHA-256, can be added from Files, and can be removed.
- **In the app now:** the download queue Android uses, from the same catalogue, with a copy of the catalogue in the app. It starts by itself only on a connection that is neither expensive nor in Low Data Mode. It uses such a connection only for what the learner asked for while on one, and otherwise begins no new pack there; this is so on Android too. A download cut off by leaving the app continues when the learner comes back. If the phone closed the app meanwhile, or it had already stopped, it continues by itself only on Wi-Fi or the like, and otherwise waits for Continue. Packs can be added from Files and removed. **A real download hasn't been tried on an iPhone or a simulator.**

### Milestone 3: Reminders worth having

An iPhone doesn't run our code at the moment a timed notification appears. Android decides then whether a nudge is still wanted; on iPhone that has to be **worked out ahead and corrected** whenever the learner practises.

**A3.1 Plan ahead.** *Size M*
- Use `Planner` to set the coming days' notifications, within iOS's limit of 64 waiting at once.
- Plan again when the app opens, when practice is done, when settings change, and when iOS allows a background refresh.
- **Done when** practising cancels that day's reminder and streak word, days off and quiet hours hold, and someone who stops opening the app hears less and less.
- **Built, in the shared code:** `Notices.ahead` plans up to 64 notifications, and `Reminders.replan()` sets them.
- **In the app now:** it makes one `Reminders` for as long as it lives and plans the daily reminder, phrase cards (with their pictures), the evening word and the weekly summary again when it opens or comes forward, a few seconds after practice or settings change (`Replans`, so that other saves plan nothing), just before it goes to the background, after a backup is restored or merged, and when iOS allows a background refresh (`BGAppRefreshTask`, registered in `PhoneApp.swift`). Settings, Reminders and the offer on Today offer those four kinds, and the page sets the days and the hours. Lines to answer are left out of the plan until A3.3 handles them, even in a restored Android backup. **Not tried on a phone or simulator yet:** notifications arriving, and iOS running the refresh. The iOS code is not compiled by CI while the `iphone` job is turned off.

**A3.2 Phrase cards in the notification.** *Size M*
- As a learner, I can see a phrase in Nastaliq, reveal its meaning and mark Again, Hard or Good without opening the app.
- **Done when** the mark counts once in the spaced repetition, and a card already answered in the app isn't counted again.
- **Built, in the shared code:** the same wording as on Android, the buttons, a mark that counts once, and the picture of the line in Nastaliq (`PhraseNotice` and `PhrasePicture`). `Reminders.replan()` schedules the cards with their pictures, registers the buttons in the app's language, and takes away cards already answered in the app.
- **In the app now:** the notification delegate, the app's only one. `PhoneApp.swift` calls `setUpNotifications()` as the app finishes launching, also when iOS starts it in the background to deliver a button press. The delegate passes the press to `PhraseNotice.answered`, which saves the mark, then plans again (`Replans.settle()`) before it calls the phone's completion handler. The app plans phrase cards with their pictures, and offers them on the reminders page (one to six times a day) and in the offer on Today.
- **Still to do:** try it all on a phone or a simulator. **Nothing here has been tried on either.** The iOS code is not compiled by CI while the `iphone` job is turned off, and `CardAnswersTest` has not run.

**A3.3 A line to answer.** *Size M*
- As a learner, I can type a reply in the notification and see a good answer.
- **Done when** all three scripts are judged as on Android, and nothing I typed is stored or sent.
- **Built, in the shared code:** the question, its buttons and the answer (`LineNotice`).
- **Still to do:** pass what the learner types from the notification delegate to `LineNotice.answered`, plan this kind (add it to the app's `kinds`) and offer it on the reminders page, and try it in the running app.

**A3.4 Asking permission.** *Size S*
- iOS asks only once, so ask after the first finished practice, and only when the learner chooses reminders.
- **Done when** refusing leaves a clear way to turn them on later.
- **Built, in the shared code:** the rule for when to ask (`NotifyAsk`).
- **In the app now:** `Notify` asks when the learner leaves a page after practising and when they change reminders, only while the rule says so. If the phone's answer was no, the reminders page says so and opens the app's page in the phone's settings. **Not tried on an iPhone yet.**

### Milestone 4: Release

**A4.1 Store page and review.** *Size M*
- Icon, screenshots, privacy details, IndicVoices credit, and a clear note that nobody has listened to every pack recording.
- **Done when** the app is available to the people chosen in decision 2.
- **Done so far:** the icon, the privacy manifest, and [drafts of the store text and privacy answers](../store/app-store/README.md).
- **Still to do:** screenshots, the age rating, the Apple account and the submission.

**A4.2 Try it with real learners.** *Size S*
- [The plan for the trial](learner-trial.md): who, what they do, and how problems are collected.
- **Done when** at least three people have used it for two weeks and their problems are fixed or written up.

## Track B: PWA *(only if chosen instead)*

*A small first version is in [web/](../web/README.md): listening, reading along, words, themes, search, stories, conversations, reading lessons in Devanagari and Nastaliq, hearing several people answer a question and then recording your own answer, kept words that come back in recall, clips from YouTube, offline and backups, on the shared core. [Its README](../web/README.md) says what it leaves out. Not yet tried in Safari or on a real iPhone.*

**B1 Installable, offline app.** *Size L*: screens rebuilt for the web on the shared core. **Done when** a full session works in flight mode from the Home Screen.

**B2 Recordings and packs offline.** *Size M*: **done when** a pack survives a restart, the app asks for lasting storage, and it nudges people to save backups.

**B3 Reminders by push.** *Size L*: a small server that stores only a push address, times and days. **Done when** a reminder arrives and opens the right screen. Cards and replies happen in the app, not the notification.

**B4 Voice without the recogniser.** *Size S*: **done when** recording yourself and comparing works, and speech checking appears only where it has been seen to work.

## Not in this epic

- Accounts or automatic sync between phones. Backups cover moving.
- iPad layouts, Apple Watch, widgets and Siri. Good follow-ups.
- New learning content, or changes to how practice works.
- The agent server, which stays separate.

## Risks

| Risk | What we do |
|---|---|
| No good Urdu voice on iPhone | Read the Devanagari with the Hindi voice; lean on real recordings |
| Notifications planned ahead go stale | Correct them on every practice; keep wording true whatever happens (no "12 to review" days in advance) |
| Moving the core breaks Android | Milestone 1 ships as an ordinary Android release first |
| App Review objects to downloaded packs | They are audio and text only, never code; keep built-in content useful alone |
| The Urdu hasn't been reviewed by a native speaker | Get one to read it before a public release |

## The epic is done when

An iPhone learner can restore their Android backup, practise for a week in Urdu only, mark cards from notifications, and never need the Android app.

## Sources

- [Notification features by browser](https://github.com/mdn/browser-compat-data/blob/main/api/ServiceWorkerRegistration.json) (MDN): `actions` unsupported in Safari
- [Web push for Home Screen web apps](https://developer.apple.com/documentation/usernotifications/sending-web-push-notifications-in-web-apps-and-browsers) (Apple)
- [Typed replies in notifications](https://developer.apple.com/documentation/usernotifications/untextinputnotificationaction) (Apple)
- [iOS features by language](https://www.apple.com/ios/feature-availability/) (Apple): dictation lists Hindi, not Urdu
- [Opus in browsers](https://caniuse.com/opus): full support in Safari on iOS from 18.4
- [Speech recognition in Home Screen apps](https://bugs.webkit.org/show_bug.cgi?id=225298) and [a recent report](https://bugs.webkit.org/show_bug.cgi?id=321436) (WebKit)
- [Storage policy](https://webkit.org/blog/14403/updates-to-storage-policy/) (WebKit)
- [Compose Multiplatform for iOS is stable](https://blog.jetbrains.com/kotlin/2025/05/compose-multiplatform-1-8-0-released-compose-multiplatform-for-ios-is-stable-and-production-ready/) (JetBrains)

The limit of 64 waiting notifications, TestFlight expiry and the paid account are from general knowledge; confirm them in milestone 0.
