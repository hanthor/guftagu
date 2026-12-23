# Talking with an agent about the recordings

**Already set up? Go to [Learning with an agent](LEARNING.md)** for prompts to paste, how a session runs and instructions for the agent.

`hindustani-sla-mcp` is an MCP server that gives an agent Guftagu's recordings, phrases and role-play scenes. The agent does the talking; the server chooses recordings, keeps the text hidden until you have listened, and remembers which words were hard.

- **Listen, then talk** (`start_listening_turn`, `confirm_listen`, `reveal_transcript`)
- **Step into a real call** (`step_into_call`, `next_call_line`): the recording speaks one side, you answer as the other, then see what the real person said
- **Role-play** (`list_tasks`, `evaluate_task_response`)
- `get_pragmatic_breakdown`, `log_learner_interaction`, and prompts starting with `sla_`

## Which assistants work

Checked on 23 December 2026 by reading, mostly guides by third parties. **We have not yet held a session in any of these,** so tell us what you find. The server runs on your own computer. Assistants that only accept a public web address can't reach it, and we don't host one.

| Assistant | With this server | Without it |
|---|---|---|
| **Claude Desktop** | Yes: it runs local servers. The one to try first | Text and voice |
| **Claude Code** | Yes, but a terminal can't show the player, so role-play and phrases only | Text |
| **Claude on the web and phone** | Not yet: needs a public address. [Custom connectors](https://support.claude.com/en/articles/11176164-use-connectors-to-extend-claude-s-capabilities) work there | [Voice includes Hindi](https://support.claude.com/en/articles/11101966-use-voice-mode); Urdu isn't listed |
| **Claude Duet** | Not yet: it shares your Claude account's connected apps, so the same limit should apply | Text and voice |
| **ChatGPT** | Web and phone: not yet, needs a public address and, depending on the guide, a paid plan. The desktop app is said to run local servers | Text and voice |
| **Gemini app** | Reports conflict. Gemini CLI runs local servers | Text and voice |
| **Meta Muse** | Reports conflict, and a public address is needed in any case | Voice languages not stated for the app |

**How good is their Urdu?** In [UrduMMLU](https://arxiv.org/html/2606.07167v1), a 2026 test of knowledge in Urdu, a Gemini model came first with about 90%, and no other passed 85%. That measures knowledge. We found no test of conversation, or of correcting a learner's grammar, in either Hindi or Urdu.

**To test one,** paste "Let the agent lead" from [LEARNING.md](LEARNING.md) and note: did it keep to everyday Hindustani, wait for you, hide the text until you'd listened, and correct real mistakes without inventing any?

## Run it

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

**There is no login.** The http mode listens on this machine only. Add authentication before putting it anywhere others can reach.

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
