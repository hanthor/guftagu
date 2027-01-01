# Google Play files

Everything to paste or upload in Play Console. See [the plan](../docs/play-store.md) for the order of steps. The App Store text is in [app-store](app-store/README.md).

| Play Console field | File |
|---|---|
| App name (30 characters) | `en-US/title.txt` |
| Short description (80) | `en-US/short-description.txt` |
| Full description (4,000) | `en-US/full-description.txt` |
| App icon, 512 × 512 | `en-US/icon.png` |
| Feature graphic, 1024 × 500 | `en-US/feature.png` |
| Phone screenshots, 1080 × 1920 | `en-US/phone-*.png` |
| Privacy policy | https://github.com/hanthor/guftagu/blob/main/docs/privacy.md |
| App bundle | Actions → the App run for that version → Artifacts → `guftagu-<version>-play`. Kept for 90 days |

`python3 store/make.py` draws the pictures again, using the app's own screens. It also draws the iPhone app's icon.

## Suggested answers to the forms

A draft, compared with the app at 1.29 and with Google's help pages on 25 December 2026. Check each against the wording on the form. The account owner is answerable for them.

- **Category:** Education. **In-app purchases:** no. **Sign-in needed for review:** no, and the app has no accounts.
- **Contains ads:** yes. The app has none of its own and no advertising kit, but YouTube's player may show ads inside it. Google's [help page](https://support.google.com/googleplay/android-developer/answer/9859455) doesn't mention embedded players, so this is the careful reading. It puts "Contains ads" on the store page.
- **Advertising ID:** no. The app doesn't ask for that permission.
- **Target age:** 18 and over.

### Data safety

Read [Google's definitions](https://support.google.com/googleplay/android-developer/answer/10787469) with these.

- **Collects or shares data:** yes. **All encrypted on the way:** yes. **A way to ask for deletion:** yes, for votes, with **Delete what I sent**. The app can't delete what YouTube or a speech service holds.
- **Optional, and not processed only for a moment,** for every type below. Anonymous recording votes are opt-out on the last onboarding screen (**Yes, share** is pre-selected unless the person taps **No, don't share**; skipping onboarding leaves it off; toggleable under **Progress**). Voluntary **Send feedback** works anytime regardless of that setting. Nothing is sent to YouTube or a speech service until the person plays a video or taps **Check me** or **Say a sentence, and the phone writes it**.

| Data type | What it is here | Shared | Purposes |
|---|---|---|---|
| App activity: other user-generated content | Votes: how hard, how they sounded, faults; voluntary feedback tags and notes; voluntary votes on activities, with reasons from a fixed list | No | App functionality, analytics |
| App activity: other actions | Votes: first answers, finished, plays, when to hear it again, level; how often an activity voted on had been done | No | App functionality, analytics |
| App activity: app interactions | YouTube: what is watched | Yes | App functionality, analytics, advertising |
| Device or other IDs | The random number sent with votes/feedback; YouTube's cookies and browser details | Yes, for YouTube | App functionality, analytics, advertising |
| Location: approximate | YouTube can work it out from the internet address | Yes | App functionality, analytics, advertising |
| Audio: voice or sound recordings | Speech check and writing down a spoken sentence | Yes | App functionality |

Why:

- **Votes** are opt-out during onboarding (**Yes, share** pre-selected, **No, don't share** turns them off before **Start**, skipping onboarding leaves them off) and can be turned off or deleted anytime under **Progress**. Voluntary **Send feedback** is always sent only when the user taps **Send**, regardless of the votes switch. Cloudflare handles both for us as a service provider, so that isn't sharing. The random number is made by the app, but it tells one phone's votes and feedback from another's.
- **YouTube:** the app loads and controls the page the player is in, so Google's rule for web views applies. The button says YouTube will see the visit, so Google's exception for actions the person starts might cover "shared". Declaring it is the careful answer.
- **Speech check and writing down:** **Check me** and **Say a sentence, and the phone writes it** both use the phone's speech service. The app never gets or uploads the sound, but that service may send it to Google or the phone's maker. The screen with the writing button says "The phone's speech service may send your voice to the company that makes it." **Check me** has no such notice, so Google's exception for actions the person starts is weaker there. Declaring audio as shared is the careful answer.
- **Not declared:** progress and saved recordings stay on the phone. GitHub sees the internet address when recordings download. Reports and **Share how it's going** leave only when the person sends them.

**Decided** (25 December 2026): declare audio (voice or sound recordings) as collected and shared, for app functionality, and declare YouTube's types (app interactions, device or other IDs, approximate location) as shared. The account owner still checks both against the form's wording and enters them in Play Console.

### Playing in the background

Play Console asks about the `mediaPlayback` foreground service under App content ([what it asks](https://support.google.com/googleplay/android-developer/answer/13392821)).

- **Use case:** Media playback.
- **Description:** "The listening shelf plays recordings the learner has already finished, one after another. The learner starts it with Start listening. It goes on with the phone locked, with pause, skip and go back in the notification."
- **If it starts late:** "The learner taps Start listening and hears nothing, or the sound stops when the phone is locked."
- **If it is interrupted:** "Listening stops partway, and the learner has to start it again."
- **Video:** the owner records it on a phone and gives a link. Finish a few recordings first so that the shelf appears. Then open it, tap **Start listening**, lock the phone and use the pause button.

YouTube videos don't play in the background.

### Content rating

Answer what the questionnaire asks, and answer again if testers report anything unsuitable.

- The recordings are unscripted talk by adults and haven't all been listened to.
- A person can paste a link to any YouTube video, and nobody has checked those. YouTube may show ads.
- People can't talk to or message each other in the app. Vote totals are only numbers.
