# Publishing on Google Play

Requirements were read from Google's help pages on 22 December 2026. They change, so check each link before acting.

## In short

The app itself is close. The slow parts are Google's: verifying the account, and **a closed test with at least 12 people for 14 days in a row**, which [applies to personal accounts made after 13 November 2023](https://support.google.com/googleplay/android-developer/answer/14151465). There is no account yet, so this applies to a personal one.

## Decide first

1. **Whose account?** A personal account [shows your legal name, country and an email address](https://support.google.com/googleplay/android-developer/answer/13628312) on the store page. Earning money through Play shows your full address too. An organisation account shows the organisation, but needs a D-U-N-S number.
2. **Which signing key?** This can't be undone.
   - **Give Google the key we already use** (recommended). Phones that installed from GitHub or Obtainium can then update from either place. Google [accepts an existing key](https://support.google.com/googleplay/android-developer/answer/9842756), and advises a separate key for uploads.
   - Let Google make one, the default. Then the Play and GitHub versions can't update each other, and moving between them means uninstalling, which loses progress unless it's backed up.
3. **Free or paid?** Free is simplest. The recordings' CC BY licence allows either, with credit.

## What's ready and what isn't

| Item | State |
|---|---|
| Targets Android 16 (API 36), [needed since 31 August 2026](https://support.google.com/googleplay/android-developer/answer/11926878) | Ready |
| App bundle (`.aab`) instead of an APK | Ready. Each release run keeps one, from 1.6 on; [where to find it](../store/README.md) |
| Few permissions: internet, microphone, notifications, playing in the background, staying awake, seeing whether it is on Wi-Fi, start after a restart | Ready. The microphone is asked for only when used. Google also asks in the Play Console why the app plays in the background: it is for the listening shelf, sound the person starts and can pause from the lock screen |
| Privacy policy at a public address, [needed even if nothing is collected](https://support.google.com/googleplay/android-developer/answer/10787469) | Ready. [The policy](privacy.md) is public |
| Data safety form, and playing in the background | [Answers](../store/README.md) are settled; the owner still enters them in Play Console and records a short video of the shelf |
| Store page: icon, wide banner, screenshots, short and full description | [Ready](../store/README.md) |
| Content rating, target age, ads declaration | [Suggested answers](../store/README.md) are ready. Aim at 18 and over at first: the outside shows aren't made for children |
| Recordings someone has listened to | **Not done.** The [2,847 pack recordings](content-plan.md#what-each-unit-should-have) were chosen by software, and an AI assistant read the text of some. Nobody has listened to them all |
| Urdu checked by a native speaker | **Not done** |

The last two aren't Google's rules, but strangers will judge the app by them.

## What the privacy policy must say truthfully

- No account, no ads of our own, no tracking. Nothing is sent to us unless someone turns on votes on the recordings, which are off at first.
- Your spoken answers are recorded only to play back to you.
- **Checking what you said, and writing down a sentence you say, use the phone's speech service.** On most phones that is Google's, and it may send the sound to Google.
- **Progress may be in your phone's own backup,** because the app allows Android backup.
- Downloading packs contacts GitHub, which sees your internet address, as any website does.
- Outside shows open other companies' sites. YouTube videos can also play inside the app, in YouTube's own player and only after a tap: YouTube then sees the person's address and what they watch, and may show ads. Think of this when answering the Data safety questions and "Does your app contain ads?".

**Votes are switched on** (`VOTES` in `Posting.kt` has an address, from 1.9.1), so the app does collect data, by choice. The [suggested answers](../store/README.md) cover votes, YouTube, speech check and writing down a spoken sentence.

## Steps

1. Try the latest release on a real phone: teacher, downloads, notifications, a show link.
2. Remove bad recordings and correct the Urdu. The "something's wrong" button lets testers help: `tools/library/reports.py` joins what they share, and [votes](../votes/README.md) reach the service by themselves.
3. Make the account. This can start any time, and is worth starting early because it includes waiting for Google.
   - You need a Google account, to be 18 or over, a card for the [one-time US$25 fee](https://support.google.com/googleplay/android-developer/answer/6112435), and possibly a government ID in your legal name. If the details don't match, Google doesn't refund the fee.
   - Choose **personal** or **organisation** with care: it can't be changed later.
   - Pick a developer name, which can differ from your legal name, and a separate email address for the public page.
   - A personal account must also confirm it has a real Android phone, using the Play Console app.
4. Take the bundle from the release run, and fill in the store page and forms from [what is ready](../store/README.md).
5. Internal test with one or two people, then the closed test. There is a [draft post](drafts/testers.md). Invite about 20, since anyone who leaves early doesn't count. Learners and Lucknow friends are ideal, and their reports are the first use of the feedback plan.
6. Apply for production. Google says its review usually takes seven days or less.
7. Release to a small share of people first.

GitHub and Obtainium carry on as they are.

## Who does what

Only the owner can make and verify the account, pay its fee, accept Google's terms, hand over the key, choose testers and press publish. The rest can be prepared in this repository.
