# Guftagu privacy policy

Last changed: 23 December 2026

Guftagu is a free app for practising Urdu and Hindi. It has no accounts, no advertising and no tracking. **The people who make it receive nothing about you unless you choose to send it.**

## What stays on your phone

- **Your progress and settings:** what you've practised, when, and your answers and ratings.
- **Your recorded answers.** When you tap a record button, the app records you so that you can play it back. Recordings are kept in the app's temporary storage. The app never uploads them.

Your phone may include the app's progress and settings in its own backup, for example to your Google account. You control that in the phone's settings.

## What other companies may receive

- **Speech check.** If you ask the app to check what you said, it uses your phone's speech recognition service. On many phones that is Google's. It may send your voice to that company to turn it into text, under that company's privacy policy. The app gets back only the text, uses it to compare your answer, and doesn't send it anywhere. You can practise without speech check.
- **The spoken teacher** uses your phone's text-to-speech service to read the app's own sentences. Nothing you say is part of that.
- **Downloading recordings** contacts GitHub. That happens when you open Get more recordings, while a download you started is unfinished, and, only if you turn on "Get new recordings by themselves", up to once a day on Wi-Fi. Like any website, GitHub sees your internet address. See [GitHub's privacy statement](https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement).
- **Links to shows and other sites** open outside the app, where those sites' own policies apply.

## What you can choose to share

**Share how it's going** makes a short text with the number of each recording you heard, how it felt, how many first answers were right, any fault you reported, and how the speaker sounded if you said. It has no name, voice or dates. The app shows you all of it, and you choose whether to send it and to whom. **Send to the makers** opens a new issue on GitHub with that text filled in. Nothing is sent until you submit it there. It is then public, under your GitHub name, and [GitHub's own policy](https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement) applies. A backup file you save goes only where you put it.

**Vote on the recordings** is off unless you turn it on, under Progress. Versions without that switch send no votes. From the moment you say yes, the app sends these for each recording you hear:

- the recording's number, and what you said about it: how hard it was, how they sounded, and anything wrong with it
- how many first answers were right, whether you finished, and how often you played it
- the level you gave at the start, from 1 to 4
- a random number made for this purpose, so that each vote counts once and can be deleted

It never sends your voice, your sentences, your name or your other practice. Votes go over an encrypted connection to a small service run by the app's makers at Cloudflare. We store the day of each vote, and a scrambled form of the random number. Cloudflare sees your internet address, as any website's host does, and uses it to block floods of requests. We don't store it. See [Cloudflare's privacy policy](https://www.cloudflare.com/privacypolicy/). While voting is on, the app also fetches everyone's totals once a day. Totals are public and only cover recordings that at least three phones voted on. The list of recordings set aside is public too.

Turn the switch off to stop. **Delete what I sent** stops it and deletes your votes from the service, as soon as the phone is online. Cloudflare keeps recovery copies of the database for up to 30 more days. Otherwise votes are kept for as long as the service runs. The random number isn't in any backup, so if you uninstall the app or clear its storage, we can no longer tell which votes were yours. Delete them first.

## Practising with an AI assistant

This is separate from the app and optional. You add our practice server to an assistant such as Claude or ChatGPT yourself.

- **On your own computer,** the server keeps the alias you choose and what you found hard in a file on that computer.
- **The server for phones** isn't open to the public yet. It is built to have no account and to keep nothing about you. When the assistant checks a reply or looks up a phrase, the words are compared and forgotten. An internet address, usually the assistant company's, is used for a minute to limit overuse. It would run on Cloudflare, which handles addresses as any host does.
- **What you say to the assistant** goes to the company that makes it, under that company's policy.

## Permissions

- **Microphone:** to record you or check what you said, only when you tap to do so.
- **Notifications:** for reminders, if you turn them on.
- **Internet:** to download recordings, and to send votes if you turn them on.
- **Network state:** to tell Wi-Fi from mobile data.
- **Start after a restart:** so your reminders keep working.

## Deleting your data

Clear the app's storage in your phone's settings, or uninstall the app. If you turned on votes, tap **Delete what I sent** first. Backups made by your phone or saved by you have to be deleted where they are kept.

## Children

The app is meant for adults. It isn't directed at children.

## Changes and questions

Changes appear on this page, with the date at the top. The [history](https://github.com/hanthor/guftagu/commits/main/docs/privacy.md) shows every earlier version. Ask questions at [the project's issue page](https://github.com/hanthor/guftagu/issues), which is public, so leave out anything private.
