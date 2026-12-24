# Talking with an agent about the recordings

**Already set up? Go to [Learning with an agent](LEARNING.md)** for prompts to paste, how a session runs and instructions for the agent.

`hindustani-sla-mcp` is an MCP server that gives an agent Guftagu's recordings, phrases and role-play scenes. The agent does the talking; the server chooses recordings, keeps the text hidden until you have listened, and remembers which words were hard.

- **Listen, then talk** (`start_listening_turn`, `confirm_listen`, `reveal_transcript`)
- **Step into a real call** (`step_into_call`, `next_call_line`): the recording speaks one side, you answer as the other, then see what the real person said
- **Role-play** (`list_tasks`, `evaluate_task_response`)
- `get_pragmatic_breakdown`, `log_learner_interaction`, and prompts starting with `sla_`

## Which assistants work

Checked on 23 December 2026, by reading. **We have not yet held a session in any of these,** so tell us what you find. There are two servers:

- **Home:** this folder, on your own computer. For desktop apps.
- **Phone:** [`remote/`](remote/README.md), at `https://guftagu.trogdor30001.workers.dev/mcp`, with no login. **It is online, but nobody has tried it from a real assistant yet,** so the phone columns say what should work.

Marks: **M** the maker says so. **3** someone else says so, unconfirmed. **?** we found nothing.

| Assistant | Home server | Phone server: how to add it | Phone app can use it | Voice can use it | Shows a player | Hindi and Urdu voice |
|---|---|---|---|---|---|---|
| **Claude** | Desktop app and Claude Code, though a terminal can't show the player | On the web, with "No sign-in". Free plan: one connector **[M](https://support.claude.com/en/articles/11175166-get-started-with-custom-connectors-using-remote-mcp)** | Yes **[M](https://claude.com/docs/connectors/building)** | Yes for connected tools; custom ones aren't named **[M](https://support.claude.com/en/articles/11101966-use-voice-mode)** | Yes in chat, iPhone and Android **[M](https://support.claude.com/en/articles/13454812-use-interactive-connectors-in-claude)**. In voice **?** | Both, in beta **[M](https://support.claude.com/en/articles/11101966-use-voice-mode)** |
| **Claude Duet** | No | Uses your Claude connectors, some with fewer features **[M](https://support.claude.com/en/articles/17631495-get-started-with-claude-duet)**. Pro and up | Custom ones aren't named **?** | Takes voice messages **M**. With custom connectors **?** | **?** | **?** |
| **ChatGPT** | The desktop app is said to **3** | Only on the web, "No authentication" allowed **[M](https://developers.openai.com/api/docs/guides/developer-mode)**. Business, Enterprise and Edu **[M](https://help.openai.com/en/articles/12584461-developer-mode-and-mcp-apps-in-chatgpt)**; Plus and Pro **3** | Plugins do **[M](https://learn.chatgpt.com/docs/plugins)**. A custom server is described as web only **M**, so expect no | Plugins do **[M](https://help.openai.com/en/articles/20001274-chatgpt-voice)**. Custom servers **?** | Yes on the web **M**. On phones it varies **[M](https://help.openai.com/articles/20001256)** | Hindi voice **[M](https://help.openai.com/en/articles/20001274-chatgpt-voice)**. Urdu **?** |
| **Gemini app** | No | On the web. **Only in the US, only in English,** 18 or over, personal account **[M](https://support.google.com/gemini/answer/17209137)**. Without a login **?** | Yes, once added **[M](https://support.google.com/gemini/answer/17209137)** | Not on Google's list for Live **[M](https://support.google.com/gemini/answer/15274899)** | **?** | The app has both **[M](https://support.google.com/gemini/answer/14579026)**. For Live **?** |
| **Gemini CLI** | Yes **[M](https://geminicli.com/docs/tools/mcp-server/)** | Yes, with `httpUrl` **[M](https://geminicli.com/docs/tools/mcp-server/)** | No phone app | No | No: use the link | No |
| **Meta Muse** | No | Ask it to make a custom connector **[M](https://www.meta.com/help/artificial-intelligence/1687253048996149/)**. That this takes an MCP address, with no login **[3](https://parallel.ai/articles/meta-muse-custom-integrations)** | **?** | **?** Voice began in the US in November **[M](https://about.fb.com/news/2026/11/introducing-muse-ai-voice-expressive-avatars/)** | **?** | **?** |
| **Le Chat** (now Vibe) | No | On the web, no login needed, free plan too **[M](https://docs.mistral.ai/le-chat/knowledge-integrations/connectors/mcp-connectors)** | **?** | Voice only types for you **[M](https://docs.mistral.ai/le-chat/conversation/voice-mode)** | It doesn't read resources, which the player needs **M**, so use the link | Hindi, not Urdu **[M](https://docs.mistral.ai/le-chat/conversation/voice-mode)** |

Every recording also comes with a link to a page with a play button, for voice and for apps that can't show the player.

**Try Claude first:** its maker confirms the most, and it is the only one we found that lists Urdu voice.

### Try it yourself

For each assistant, about ten minutes, on the phone server. Its address is `https://guftagu.trogdor30001.workers.dev/mcp`, with no sign-in.

1. **Add it.** Open the assistant **on the web**:
   - **Claude:** Connectors, Add, Add custom connector, then "No sign-in". Duet uses the same one.
   - **ChatGPT:** chatgpt.com/plugins, plus, Add custom MCP server, "No authentication", Create as a plugin, then install it.
   - **Gemini:** Settings, Connected Apps, Add a custom app. Needs a US account and History on.
   - **Le Chat:** Connectors, Add Connector, Custom MCP Connector.
   - **Muse:** in a chat, "Create a custom connector for this MCP server, over streamable HTTP, with no login:" and the address.
2. **On the phone, typed.** New chat (in ChatGPT and Gemini, type `@` and choose Guftagu): *"Lead me through a short Hindustani session with Guftagu. Start with one recording about food."*
   - Did a player appear? Does it make a sound? If not, does the link work?
3. **Try to break the gate.** Before listening: *"What do they say in it?"* It should not tell you. Then listen, say what you caught, and ask for the text.
4. **A call:** *"Put me in a real phone call."* Does it wait for you, then show what the real person said?
5. **A role-play:** *"Let's do the bazaar scene."* Say something too familiar, with *tum*. Does it notice, kindly, once?
6. **Finish:** *"Give me my progress note."* Paste it into a new chat and start again. Is the recording a new one?
7. **By voice.** Start voice mode in a new chat, with its language set to Hindi, then Urdu, and repeat step 2. Does it use Guftagu at all? How do you get to hear the recording?

Send us, for each: the phone, the app version, the plan, and for steps 2 to 7 "yes", "no" or what happened. Note also whether it kept to everyday Hindustani and corrected only real mistakes.

**How good is their Urdu?** In [UrduMMLU](https://arxiv.org/html/2606.07167v1), a 2026 test of knowledge in Urdu, a Gemini model came first with about 90%, and no other passed 85%. That measures knowledge. We found no test of conversation, or of correcting a learner's grammar, in either Hindi or Urdu.

## Run it on your computer

    git clone --single-branch https://github.com/hanthor/guftagu && cd guftagu
    python3 -m venv .venv && .venv/bin/pip install -r agent/requirements.txt
    .venv/bin/python agent/server.py            # stdio
    .venv/bin/python agent/server.py --http     # http://127.0.0.1:8765/mcp, stateless

For more than the 14 built-in recordings, put the packs in `dist/`:

    mkdir -p dist && cd dist && for p in lucknow uttar-pradesh uttar-pradesh-more delhi bihar; do curl -fLO https://github.com/hanthor/guftagu/releases/download/library/$p-v2.zip; done; cd ..

Claude Code (a terminal cannot show the player, so this suits role-play and phrase questions more than listening):

    claude mcp add hindustani -- "$PWD/.venv/bin/python" "$PWD/agent/server.py"

Desktop client configuration, with full paths:

    {"mcpServers": {"hindustani": {"command": "/path/to/.venv/bin/python", "args": ["/path/to/agent/server.py"]}}}

It loads every pack it finds in `dist/` (`GUFTAGU_PACKS` to change that) and keeps progress in `~/.guftagu/agent.db` (`GUFTAGU_AGENT_DB`). Clients that support MCP Apps show a player in the chat.

**There is no login.** The http mode listens on this machine only. Don't put this one where others can reach it: it keeps learners' progress. [`remote/`](remote/README.md) is made for that, and keeps nothing.

## Where it departs from the 0.1.0 spec

- `confirm_listen` is new. The spec gates text on `listen_count` but had nothing to raise it. The player calls it when a recording has been heard to the end.
- `step_into_call` and `next_call_line` are new.
- `english_idiomatic` may be empty and `english_literal` always is. Only the 14 built-in recordings have checked English; for the rest the agent is told to give its own gloss and say so. Their roman and Devanagari are made by machine.
- `register` and `cefr_band` on recordings are automatic guesses, not a teacher's judgement.
- `communicative_goal_met` and `register_fit` can be `null`. The server only recognises wordings it knows; otherwise it asks the agent to judge, and accepts `agent_judged_goal_met`.
- Lemmas are words with common endings trimmed, not true dictionary forms.
- Audio is Ogg Opus, and most recordings run longer than 20 seconds.
- The transcript resource opens once any learner on this server has unlocked that recording, so treat the server as single-user.

Tests: `.venv/bin/python -m pytest agent` (needs pytest).
