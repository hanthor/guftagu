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

This is a draft. Check each answer against [Apple's definitions](https://developer.apple.com/app-store/app-privacy-details/). The account owner is answerable for them.

- **Do you or your partners collect data from this app?** Yes. The iPhone app has the optional votes, so the label can't be *Data Not Collected*, even though they are off until the learner says yes. The Android answers in [the Play files](../README.md) say what is sent and why. YouTube's player collects data too, as described below. The votes count as other user content, product interaction and device ID, for app functionality and analytics. They are linked to the learner because the random number ties one phone's votes together. `iosApp/iosApp/PrivacyInfo.xcprivacy` declares the data of both the votes and the player. Keep it and the table below alike. Apple counts data as collected when it leaves the phone and the makers or their partners can keep it longer than the request needs.
- **Tracking:** no is the suggested answer, but it isn't certain.
  - **Why no:** the app uses no advertising ID, and the player's cookies are never written to the phone and go when the learner leaves the video. The player comes from youtube-nocookie.com, and [YouTube's help page](https://support.google.com/youtube/answer/171780) says ads in that privacy-enhanced mode are non-personalized.
  - **The doubt:** the same page says the mode is available only for embedded players on websites. So it may not hold inside an app.
  - **If you conclude that the ads are targeted using data from other companies' apps or sites,** the answer is yes. Before release, the app would then need Apple's tracking permission prompt, or would have to open videos outside the app.
- **Progress, settings and typed replies:** stay on the phone, or in the owner's own backup.
- **Audio data:** the app never uploads recordings. Speech check uses Apple's speech recognition, which may send the sound to Apple. Apple says you aren't responsible for disclosing data that Apple collects. If the finished app uses any other speech service, this answer must change.
- **Notifications:** set on the phone through Apple's notifications, with no push server and no push address.
- **YouTube videos:** YouTube's own player can load inside the app, only after a tap on a button that says YouTube will see the visit. YouTube and Google then get the phone's internet address and what is watched, and may show ads. The makers receive none of it. It still has to be declared: Apple says that ["data collected via web traffic must be declared, unless you are enabling the user to navigate the open web"](https://developer.apple.com/app-store/app-privacy-details/), and the app shows only YouTube's player. Asking for a tap first doesn't meet all of Apple's conditions for leaving it out. So tick, for the player:
  - *Product interaction:* what is watched.
  - *Device ID:* the player's cookies and details of the phone's browser.
  - *Coarse location:* YouTube can work out roughly where the phone is from its internet address. The app itself never reads the phone's location.
  - All three are for app functionality, analytics and third-party advertising. Calling them linked to the learner is the careful choice, since we can't see what YouTube does with them.
- **Downloads:** GitHub sees the phone's internet address, as for any website. The makers don't receive it.
- **Share how it's going:** the learner sees the text, then sends it themselves outside the app.

What to tick in all, for the votes and the player together:

| Data type | From | Purposes | Linked to the learner | Tracking |
|---|---|---|---|---|
| Other user content | Votes, on recordings and on activities | App functionality, analytics | Yes | No |
| Product interaction | Votes, YouTube | App functionality, analytics, third-party advertising | Yes | No |
| Device ID | Votes, YouTube | App functionality, analytics, third-party advertising | Yes | No |
| Coarse location | YouTube | App functionality, analytics, third-party advertising | Yes | No |

## Still to do

- Screenshots in Apple's sizes, drawn from the iPhone app. The icon is in the app already.
- Age rating. These are suggested answers, a draft like the ones above. Check them against [Apple's definitions](https://developer.apple.com/help/app-store-connect/reference/app-information/age-ratings-values-and-definitions). The account owner is answerable for them too.
  - **Advertising:** yes, because YouTube may show ads.
  - **Unrestricted web access:** no, because the player's page can't lead anywhere else inside the app. But a learner can paste a link to any YouTube video, so weigh it.
  - **Messaging and chat:** no.
  - **User-generated content:** for the owner to weigh. YouTube's videos are made by its users, though not by users of this app.
  - **Questions about the content,** such as strong language, sex, violence or drugs: say honestly that the recordings are unscripted talk by adults and haven't all been listened to, and that nobody has vetted the videos a learner may open.
  - **The rating:** App Store Connect works it out from the answers. If it comes out lower, and *Override to Higher Age Rating* offers 18+, choose that, to match the 18 and over in [the Android draft](../README.md).
- The Apple developer account, the choice between TestFlight and the App Store, and the submission. Only the owner can do these.
