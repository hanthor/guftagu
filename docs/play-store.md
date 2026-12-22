# Publishing on Google Play

Requirements were read from Google's help pages on 22 December 2026. They change, so check each link before acting.

## In short

The app itself is close. The slow parts are Google's: verifying the account, and **a closed test with at least 12 people for 14 days in a row**, which [applies to personal accounts made after 13 November 2023](https://support.google.com/googleplay/android-developer/answer/14151465). An older personal account doesn't need it.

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
| App bundle (`.aab`) instead of an APK | Not built yet: `gradle bundleRelease`, then add it to the release workflow |
| Few permissions: internet, microphone, notifications, start after a restart | Ready. The microphone is asked for only when used |
| Privacy policy at a public address, [needed even if nothing is collected](https://support.google.com/googleplay/android-developer/answer/10787469) | To write |
| Data safety form | To fill in; see below |
| Store page: icon, wide banner, screenshots, short and full description | To make |
| Content rating, target age, ads declaration | To answer. Aim at 18 and over at first: the outside shows aren't made for children |
| Recordings someone has listened to | **Not done.** 1,117 were chosen by software only |
| Urdu checked by a native speaker | **Not done** |

The last two aren't Google's rules, but strangers will judge the app by them.

## What the privacy policy must say truthfully

- No account, no ads, no analytics, and nothing sent to us.
- Your spoken answers are recorded only to play back to you.
- **Checking what you said uses the phone's speech service.** On most phones that is Google's, and it may send the sound to Google.
- **Progress may be in your phone's own backup,** because the app allows Android backup.
- Downloading packs contacts GitHub, which sees your internet address, as any website does.
- Outside shows open other companies' sites.

How the speech service counts in the Data safety form needs a careful reading of Google's definitions when it's filled in.

## Steps

1. Try 1.5 on a real phone: teacher, downloads, notifications, a show link.
2. Remove bad recordings and correct the Urdu. Add the "something's wrong" button from [the feedback plan](feedback-plan.md) first, so testers can help.
3. Make the account and verify it.
4. Build the bundle, privacy policy, store page and forms.
5. Internal test with one or two people, then the closed test. Invite about 20, since anyone who leaves early doesn't count. Learners and Lucknow friends are ideal, and their reports are the first use of the feedback plan.
6. Apply for production. Google says its review usually takes seven days or less.
7. Release to a small share of people first.

GitHub and Obtainium carry on as they are.

## Who does what

Only the owner can make and verify the account, pay its fee, accept Google's terms, hand over the key, choose testers and press publish. The rest can be prepared in this repository.
