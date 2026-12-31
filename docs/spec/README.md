# The specification

What Guftagu has to do to take someone from knowing no Hindi or Urdu to living in it. It turns the six phase guides of the Growing Participator approach into requirements for an app, joined with the listening-first rules in [approaches.md](../approaches.md).

| | From | To |
| --- | --- | --- |
| [Phase 1](phase-1.md), [meeting by meeting](phase-1-programme.md) | knowing nothing | following whole sentences about what they can see |
| [Phase 2](phase-2.md) | broken phrases | following a simple story, and telling it back |
| [Phase 3](phase-3.md) | simple stories | rich stories on familiar ground, and slow conversation |
| [Phase 4](phase-4.md) | rich stories | knowing a few people's lives from the inside |
| [Phase 5](phase-5.md) | people who make allowances | speakers talking among themselves |
| [Phase 6](phase-6.md) | understanding most of it | growing by living it |
| [Every phase](everywhere.md) | | rules that always hold |

**[Where it stands today](status.md)** counts what is built and lists what can start now. It is rewritten with each release, so it can be a day behind; `just spec` and `just next` are always current.

## When is it finished?

When every entry is built. Then a learner with a guide, or alone, has something to do at every step from the first meeting to the last, in Hindi, Urdu or between them, and the content is there to fill it. Hours are counted separately in [goals.md](../goals.md), and no learner ever sees them.

Three kinds of work get us there, and they don't hold each other up:

- **code:** screens and rules. Anyone who can build the app can do these, including an AI agent.
- **content:** writing and drawing, which a native speaker then reads through.
- **people:** recordings, reviews and trials. Only speakers and learners can do these.

## How to work through it

1. **Pick.** `just next` prints the pieces that can start now, the ones that hold up the most others first. `just next content` and `just next people` do the same for the other two kinds.
2. **Build one.** The *Must* lines say when it is done. If one of them turns out wrong, change it here in the same pull request and say why.
3. **Test it.** Each *Must* that code can check gets a test.
4. **Say so.** Change its *Status*, point *Have* at the code and the test, and shorten or remove *Gap*.
5. **Show it to learners.** Something to open gets a `RoadItem` in [Road.kt](../../core/src/commonMain/kotlin/app/guftagu/Road.kt), which puts it on the page of its level in the app and on the web. Anything else is named in `ASIDE` there, with the reason. The next step fails when an entry is in neither.
6. **Check.** `just spec-check` checks every claim. Then `just test`. Leave `status.md` alone: the daily release rewrites it on main, and two pull requests that both change it would conflict.
7. **Send one pull request** for that one piece, and begin again.

An entry can be built in parts. Leave it *partial* and write what is still missing in *Gap*, so that whoever comes next can carry on.

## How an entry is written

```text
### P1-02 · Two things, then one more
A line or two on what happens and why.
- Must: something that can be seen to be true or not. As many lines as it takes.
- Status: built, partial or missing
- Owner: code, content or people
- Needs: P1-01, X-05
- Have: path/to/file.kt#words that are in it, another/file.txt
- Gap: What is still missing.
- Check: pointing_packs >= 12
- Audit: dirty_dozen
- Source: Phase 1 guide, meetings 1–4
```

`tools/library/spec.py` reads these, and CI fails when a claim doesn't hold:

- *Have* must point at files that exist and hold the words after the `#`.
- *Check* counts the content. A piece whose count falls short can't be called built.
- *Audit* names an activity in `ramp_audit.py`. A piece can't be missing if the audit calls it built.
- *Needs* must exist and can't go round in a circle. A piece can start once everything it needs is at least partly there.

An id is never used again for something else, even if its entry goes.

## Our words, not the phase guides'

This repository is public, and the phase guides belong to their authors. Everything here is in our own words, and *Source* says where in the guides an idea comes from. Don't copy their text, tables or drawings into this repository, and draw our own situations rather than tracing theirs.

The phase guides are by Greg Thomson and Angela Thomson, and are [published by the authors](https://growingparticipatorapproach.wordpress.com/six-phase-programme/).
