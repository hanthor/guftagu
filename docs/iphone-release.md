# Sending the iPhone app to TestFlight

`tools/testflight.sh` builds the iPhone app on a Mac and uploads it. It takes `versionName` and `versionCode` from `app/build.gradle.kts`, so both apps have one version.

**Nothing has been uploaded yet, and signing hasn't been tried.** Both need the Apple account below. Until then the script says that TestFlight is not set up and stops.

The app opens the same practice screens as Android and keeps its progress on the phone. It has the optional votes, off until the learner says yes. It plays YouTube videos in YouTube's own player, only after a tap, and keeps clips from them. It downloads recording packs while it is open, though a real download hasn't been tried on an iPhone or a simulator, and packs can be added from a file. Its listening shelf is made to play on with the phone locked, with controls on the lock screen, though this hasn't been tried on an iPhone. It plans reminders for the day's practice, the run of days and the week, and phrase cards, and asks the phone's permission after the first practice, though none has been seen arriving on an iPhone. Lines to answer in a notification aren't there yet.

**Builds aren't for learners yet,** because of what is missing and because downloading, the video player, edge swipe, file pickers, share sheet, microphone, sound and locked-phone playback haven't been tried on an iPhone. For now a build is for trying those, and for checking that sending one works.

**The `iphone` CI job is off** for now, because it takes about as long as its time limit. So no completed CI run has built the Swift background-refresh code in `PhoneApp.swift`, or run the app's UI tests with it. Before a build goes to learners, build the app in Xcode and try the reminders. The `testflight` job below needs the `iphone` job, so it won't run until that is on again.

## What Apple checks after the upload

Apple refuses an app that uses [certain APIs](https://developer.apple.com/documentation/bundleresources/describing-use-of-required-reason-api) without giving a reason. The reasons are in `iosApp/iosApp/PrivacyInfo.xcprivacy`, for file details, the time since the phone started, and free space. It also lists the data that the optional votes and YouTube's player collect. **Update that file** when our code or a library starts to use another API on the list, or when the app starts to collect other data.

Apple reports a missing reason by email after the upload, as `ITMS-91053: Missing API declaration`. **So a green job doesn't prove that Apple accepted the build.** Look for the build in TestFlight, and for an email to the account's owner.

## What the owner has to do

1. Join the [Apple Developer Program](https://developer.apple.com/programs/enroll/). It is paid, yearly.
2. Under [Identifiers](https://developer.apple.com/account/resources/identifiers/list), register the bundle id `app.guftagu`.
3. In [App Store Connect](https://appstoreconnect.apple.com/apps), create the app with that bundle id.
4. In App Store Connect, under Users and Access, Integrations, create a team key for the App Store Connect API. Its role must allow cloud signing. Choose Admin: others [report](https://developer.apple.com/forums/thread/698117) that lesser roles are refused. An Admin key can change the whole account, so keep it only in the secret below. The `.p8` file can be downloaded only once.
5. In this repository's Settings, under Secrets and variables, Actions, add four secrets:

| Secret | What it is |
|---|---|
| `APPLE_TEAM_ID` | The team id, from Membership details in the developer account |
| `APP_STORE_KEY_ID` | The key's id, shown next to it |
| `APP_STORE_ISSUER_ID` | The issuer id, shown above the list of keys |
| `APP_STORE_KEY` | The `.p8` file, as printed by `base64 < AuthKey_XXXX.p8 \| tr -d '\n'` |

6. Add the job below to the workflow.
7. Answer Apple's export compliance question about encryption yourself, in App Store Connect, when a build asks for it. The project leaves `ITSAppUsesNonExemptEncryption` unset on purpose, because the answer is yours to give.
8. Before submitting to the App Store, confirm or change the drafted App Privacy answers, including the one on tracking, and the age rating. They are in [the App Store files](../store/app-store/README.md).

## The job for the workflow

**This job isn't in the workflow yet.** Paste it under `jobs:` in `.github/workflows/app.yml`:

```yaml
  # Sends the iPhone app to TestFlight. See docs/iphone-release.md.
  testflight:
    needs: [test, iphone]
    if: needs.test.outputs.release == 'true'
    runs-on: macos-15
    timeout-minutes: 60
    permissions:
      contents: read
    steps:
      - uses: actions/checkout@v7
      - uses: actions/setup-java@v6
        with: { distribution: temurin, java-version: 21 }
      - uses: gradle/actions/setup-gradle@v6
        with: { gradle-version: '8.14.3' }
      - run: tools/testflight.sh
        env:
          # Apple refuses uploads made with the runner's usual Xcode, 16.4.
          DEVELOPER_DIR: /Applications/Xcode_26.3.app/Contents/Developer
          APPLE_TEAM_ID: ${{ secrets.APPLE_TEAM_ID }}
          APP_STORE_KEY_ID: ${{ secrets.APP_STORE_KEY_ID }}
          APP_STORE_ISSUER_ID: ${{ secrets.APP_STORE_ISSUER_ID }}
          APP_STORE_KEY: ${{ secrets.APP_STORE_KEY }}
```

- **Xcode:** since April 2026 Apple [accepts only uploads](https://developer.apple.com/news/upcoming-requirements/?id=02032026a) made with Xcode 26 or later. The `iphone` job still uses 16.4, and the app hasn't been built with 26 yet. Kotlin 2.2.21, which the project uses, [is listed](https://kotlinlang.org/docs/multiplatform/multiplatform-compatibility-guide.html) for Xcode 26.0, but the job above selects 26.3, so if that build fails, Kotlin may still need raising.
- **If the job fails,** run that job again from the same run. The next push won't send the build, because the version will already have its Android release.

The workflow doesn't run `:iosApp:jvmTest` yet either. It tests the iPhone app's permission reasons. To add it, change the Gradle line in the `test` job to:

```yaml
      - run: gradle :core:jvmTest :ui:jvmTest :iosApp:jvmTest testDebugUnitTest
```

## Trying it

    tools/testflight.sh --dry-run    # on any computer: the version, and which details are missing

Without `--dry-run`, and with the four details set as environment variables, it builds and uploads from a Mac with Xcode 26.

`python3 store/make.py` draws the app's icon again, from the same drawing as Android's.
