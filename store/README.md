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

Check each against the wording on the form. The account owner is answerable for them.

- **Category:** Education. **Ads:** none of ours, but YouTube's player may show its own: read the form's wording first. **In-app purchases:** no. **Sign-in needed for review:** no.
- **Target age:** 18 and over.
- **Data safety:**
  - **Votes are in the app from 1.9.1,** off until the learner says yes. Without them the makers collect nothing, and progress stays on the phone.
  - So declare data as collected, optional, not shared, encrypted on the way, and deletable in the app ("Delete what I sent"). Purposes: app functionality and analytics. Likely types, to check against Google's definitions:
    - *App activity, other user-generated content or other actions:* ratings, faults, first answers, finished, plays, level.
    - *Device or other IDs:* the random number. It is made by the app and isn't the phone's own, but it does tell one phone's votes from another's, so declaring it is the careful choice.
    - Cloudflare handles the votes for us, which Google may count as a service provider, not as sharing.
  - **Decide about "Audio: voice recordings".** Speech check hands the sound to the phone's own speech service, which may send it to Google or the phone's maker. Read Google's definitions of *collected*, *shared* and *processed ephemerally*. If in doubt, declare it as optional and used for app functionality.
  - Downloads use an encrypted connection.
- **Content rating:** the recordings are unscripted talk by adults and haven't all been listened to. Say so honestly wherever the questionnaire allows, and answer again if testers report anything unsuitable.
