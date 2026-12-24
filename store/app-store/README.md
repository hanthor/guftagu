# App Store files

A draft of the text to paste into App Store Connect, made before the iPhone app was finished. **Before submitting, compare every sentence with the finished app** and remove what it doesn't do. See [the epic](../../docs/iphone-epic.md), story A4.1.

| App Store Connect field | File |
|---|---|
| Name (30 characters) | `name.txt` |
| Subtitle (30 characters) | `subtitle.txt` |
| Keywords (100 bytes) | `keywords.txt` |
| Description (4,000 characters) | `description.txt` |
| App Review notes (4,000 bytes) | `review-notes.txt` |
| Privacy policy | https://github.com/hanthor/guftagu/blob/main/docs/privacy.md |
| Support address | https://github.com/hanthor/guftagu/issues. Apple wants contact details there, so the owner may need to give another |

`python3 store/check_app_store.py` checks the lengths, the credit and the note about unheard recordings. `python3 -m pytest store` tests the check.

Apple [doesn't allow other phone platforms to be named](https://developer.apple.com/app-store/review/guidelines/) in this text (2.3.10), and asks that [keywords don't repeat the app's name](https://developer.apple.com/help/app-store-connect/reference/app-information/platform-version-information).

## Suggested App Privacy answers

Check each against [Apple's definitions](https://developer.apple.com/app-store/app-privacy-details/). The account owner is answerable for them.

- **Do you or your partners collect data from this app?** If the iPhone app has the optional votes, yes: see the Android answers in [the Play files](../README.md). Without them no, so the label reads *Data Not Collected*. Apple counts data as collected when it leaves the phone and the makers or their partners can keep it longer than the request needs.
- **Tracking:** no.
- **Progress, settings and typed replies:** stay on the phone, or in the owner's own backup.
- **Audio data:** the app never uploads recordings. Speech check uses Apple's speech recognition, which may send the sound to Apple. Apple says you aren't responsible for disclosing data that Apple collects. If the finished app uses any other speech service, this answer must change.
- **Notifications:** set on the phone through Apple's notifications, with no push server and no push address.
- **Downloads:** GitHub sees the phone's internet address, as for any website. The makers don't receive it.
- **Share how it's going:** the learner sees the text, then sends it themselves outside the app.

## Still to do

- Screenshots in Apple's sizes, drawn from the iPhone app. The icon is in the app already.
- Age rating. Say honestly that the recordings are unscripted talk by adults and haven't all been listened to.
- The Apple developer account, the choice between TestFlight and the App Store, and the submission. Only the owner can do these.
