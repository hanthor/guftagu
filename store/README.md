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

`python3 store/make.py` draws the pictures again, using the app's own screens.

## Suggested answers to the forms

Check each against the wording on the form. The account owner is answerable for them.

- **Category:** Education. **Ads:** no. **In-app purchases:** no. **Sign-in needed for review:** no.
- **Target age:** 18 and over.
- **Data safety:**
  - The app's makers collect nothing, and progress stays on the phone.
  - **Decide about "Audio: voice recordings".** Speech check hands the sound to the phone's own speech service, which may send it to Google or the phone's maker. Read Google's definitions of *collected*, *shared* and *processed ephemerally*. If in doubt, declare it as optional and used for app functionality.
  - Downloads use an encrypted connection.
- **Content rating:** the recordings are unscripted talk by adults and haven't all been listened to. Say so honestly wherever the questionnaire allows, and answer again if testers report anything unsuitable.
