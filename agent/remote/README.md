# Guftagu for phones: the remote server

The same recordings, phrases and role-plays as [the server for your own computer](../README.md), at a public address, so that assistants on a phone can use them. It is online at https://guftagu.trogdor30001.workers.dev. Cloudflare builds it again from this repository when its files, the pack list or the app's content change on `main`; the steps below are for doing it by hand.

## What it is

One Cloudflare Worker, with no database and no login.

| Address | What it does |
|---|---|
| `/mcp` | The tools, over Streamable HTTP. Works with older and newer versions of MCP |
| `/audio/<id>.ogg` | One recording |
| `/listen/<id>` | A page with a play button and no text, for voice mode and apps without a player |
| `/` | What this is, how to add it, what we keep |

**Is read-only enough for a first version? Yes.** Everything a session needs works without knowing who the learner is.

- **Where a session has got to** travels in the `turn_id`: a short text signed by the server, good for two days. The server remembers nothing.
- **The text stays shut** until `confirm_listen` is accepted, which needs the learner's word and enough time to have heard the recording. Skipping needs `force`, and the assistant is told to say so. Unlike the home server, words from a recording are never sent ahead for the assistant to keep to itself.
- **Progress** is a short note such as `guftagu level=0; heard=…; practise=…;`. The learner keeps it and pastes it next time.
- **No handles are asked for,** and one that is sent anyway is ignored.
- **What reaches us:** the words of a role-play reply or a phrase to look up. They are compared and forgotten. We never get audio of the learner. Request logs and traces are off; only our own error lines are kept, without words or addresses.
- **Licence, source and changes** come with every recording. To take one out, put its id in `leave-out.txt` and deploy again. The packs hold no consent records for speakers: those stay with [the dataset](https://huggingface.co/datasets/ai4bharat/IndicVoices).

**To save progress for each learner later,** add OAuth with [Cloudflare's provider library](https://github.com/cloudflare/workers-oauth-provider) and a small D1 table keyed by a random id, not an email. Claude, ChatGPT and Gemini can all sign in that way. It would also need a delete button, a changed privacy policy and someone to look after the data. Listening could stay open to all, with sign-in only for progress.

## Try it on your computer

Needs Node 22 or later and Python 3.

    cd agent/remote && npm ci
    python3 build.py ../../dist      # the packs you downloaded; with none, just the 14 built-in recordings
    npm test                         # starts it and holds a whole session through a real MCP client

To use it by hand, put `TURN_KEY=any-long-text-for-testing` in `.dev.vars`, then `npm run dev -- --port 8790`.

## Deploy

You need a Cloudflare account. The free plan is enough to start.

1. **Get every pack** into `dist/` at the top of the repository:
   `mkdir -p ../../dist && python3 -c "import json;[print(p['url']) for p in json.load(open('../../library/catalog.json'))['packs']]" | (cd ../../dist && xargs -n1 curl -fLO)`
2. **Build and test:** `npm ci && python3 build.py ../../dist && npm test`
3. **Sign in:** `npx cf auth login`
4. **Check without sending anything:** `npm run check`
5. **First deploy,** with a new secret key:
   `echo "TURN_KEY=$(openssl rand -hex 32)" > .env.first && npx cf deploy --secrets-file .env.first; rm .env.first`
6. **Later deploys:** `python3 build.py ../../dist && npm run deploy`. The key stays.

It prints the address, like `https://guftagu.<your-name>.workers.dev`. Open it, press play on `/listen/mol`, then add `…/mcp` to an assistant. That address shows your Cloudflare subdomain to everyone. To use your own domain, add `domains: ["talk.example.com"]` to `cloudflare.config.ts` **before** telling anyone: people have to add the connector again if it changes.

**To turn it off:** `npx cf workers delete guftagu`.

## Sizes and costs

All 15 packs and the built-in recordings, built on 23 December 2026: 1,267 recordings, 24.6 hours, 302 MB of sound, 9 MB of text, 2,534 files. The largest recording is 1.6 MB. Prices are from Cloudflare's pages for [Workers](https://developers.cloudflare.com/workers/platform/pricing/) (updated 21 December 2026), [assets](https://developers.cloudflare.com/workers/static-assets/billing-and-limitations/) and [R2](https://developers.cloudflare.com/r2/pricing/) (15 December 2026).

| | Free plan | Paid plan |
|---|---|---|
| Price | $0. Over the limit it stops until midnight UTC; it can't run up a bill | $5 a month at least |
| Requests | 100,000 a day | 10 million a month, then $0.30 a million |
| Processing | 10 ms a request | 30 million ms a month, then $0.02 a million |
| Files stored with the Worker | Free, up to 20,000 files of 25 MiB | Free, up to 100,000 files |

A 15-minute session should take about 40 requests (our estimate), so the free plan covers roughly 2,500 sessions a day. On this machine a tool call took about 2 ms of processing, but the first ones after a start took up to 38 ms. If error 1102 shows up in the dashboard, move to the paid plan.

**Why not link to where the packs are published?** GitHub holds them as zips, so one recording can't be linked. **Why not R2?** 0.3 GB would fit its free 10 GB, but it is a second thing to set up, with no saving at this size.

## Limits against abuse

- 600 tool calls and 120 files a minute per internet address, counted roughly and separately at each Cloudflare location. **An assistant's calls come from its maker's addresses, so the first limit is shared by many learners.** Raise it in `cloudflare.config.ts` if real learners see "Too many requests".
- Requests over 32 KB are refused, and every field has a length limit.
- The daily limit of the free plan is the ceiling on cost.
- Without a login we can't tell one learner from another, so we can't block just one.

## Not yet known

- Nobody has used it from a real assistant. The player was tested in a desktop Chromium sized like a phone, inside a stand-in for the assistant's app.
- The recordings are Ogg Opus, which iPhones play [from iOS 18.4](https://webkit.org/blog/16574/webkit-features-in-safari-18-4/). Older iPhones show a message. We haven't tried one.
- How well an assistant keeps the text to itself is up to the assistant.

`src/talk.js` follows `agent/server.py`. If you change how recordings are chosen or replies judged in one, change the other.
