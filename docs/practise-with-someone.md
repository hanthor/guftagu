# Practise with someone: a learner, a guide and one phone

Decision record for [issue 129](https://github.com/hanthor/guftagu/issues/129). Stages 1 and 2 are in the app from 1.27, and stage 3 from 1.30: `Together.kt` chooses the steps and `TogetherScreen.kt` shows them.

**What we call them.** The person who sits with the learner is their **guide**: *rehnuma*, रहनुमा, رہنما. We said `helper` and `madadgaar` until the end of 2026, but in India that first word often means household staff. Hindi and Urdu speak of a guide with respect (रहनुमा बताते हैं, never बताता है). Names in the code may still say `helper` or `nurturer`. [`test_wording.py`](../tools/library/test_wording.py) finds the old words in anything people read. Our guides to a phase or a film are never just "a guide" in the app, so that nobody mixes them up.

## The decision

Add a mode in which the app leads a learner and a native speaker beside them (a tutor, a partner, a relative) through a session. It works without a connection, on one phone.

**Against "Ask someone about their life".** That card is for someone who already converses: one opening question, then the talk is theirs. It stays as it is. This mode is for earlier on, when the learner can't yet hold that talk and the guide doesn't know how to teach.

**Against leaving out object games and command drills.** [Learning from people](learning-from-people.md) left them out because the learner it describes already talks, and they are too easy for that learner. That still holds there: Today and the course don't push this mode on them. It is for a learner who can't yet: Today offers it at the first two levels, and it is never assigned. We add no silent period as a rule: the learner needn't speak in stage 1, and may.

**For somebody with nobody to practise with,** this mode is not put forward at all. They say so on its first page, in the opening questions or in the web version's settings, and Today then leaves it out. A page called "Learning on your own" shows what stands in for a guide at each level ([`alone.txt`](../core/src/texts/alone.txt)), and from level 3 Today has one idea a week for finding people, guide or not.

## The stages

The plan has four stages.

1. **Point and do.** The guide names a picture or gives a simple command. The learner points or does it, without having to speak.
2. **Describe pictures together.**
3. **Retell a story from pictures.**
4. **Stories from the guide's own life.**

One session now takes in stages 1 and 2: five pictures to point at, four things to do, up to three pictures to name, and a busy picture with two questions about it.

**Only words from an earlier day are named.** The learner has to have known them by ear on a day before today, in a session or in the picture packs, so a first session has none. After each try the guide taps how it came out: **not yet**, **I understood**, **it was clear** or **just as we say it**. The app then tells the guide what to say before the next try. There are three tries at most, and fewer if one was just right. The guide says the word once more, and that word is done for the day: it isn't repeated at the end. The rules are in [`Tries.kt`](../core/src/commonMain/kotlin/app/guftagu/Tries.kt).

**The same can be done alone,** under Speaking in the Library. The learner sees a picture, records the word, hears themselves and then a speaker, and tries again or goes on, with the same limit of three. The app doesn't judge how it sounded.

**A busy picture can also be a session of its own,** for a learner who knows a few words. There are sixteen: a market, a kitchen, a yard, a station, a park, a classroom, a wedding, a clinic, a river, a village, a street in the rain, a roadside café, a fair, rooftops, a house being moved and a street of trades. Each has eight questions. The first three ask where something is, so a finger is answer enough, and the guide taps whether the learner found it. Then come who, what and how many, and the last two ask why. For someone who only listens, the guide answers those themselves.

To change or add one, draw it in [`tools/art/busy/pictures.py`](../tools/art/busy/pictures.py), run `python3 tools/art/busy/draw.py`, and write its questions in [`sittings.txt`](../core/src/texts/sittings.txt).

**Stage 3 is a session of its own,** chosen at the start by a learner who knows a few words. It begins with twenty stories of our own, six pictures each and no words, set in places a South Asian speaker knows: a kite in a tree, a cow in the road, a wedding next door. Then come the pictures of six [picture books](comprehensible-input.md), five to seven pictures each, without the books' words:

1. For each picture the guide asks what is happening, and both say it in a line or two. There's no right answer. Each picture of our own stories has two questions written for it; the books have the same two throughout.
2. The learner tells the whole story from the pictures, and the guide listens.
3. The learner tells it once more without them. Then the guide picks one sentence and asks how else it could be said.

After a book, the learner can open it and hear how it tells the story. The stories take turns, and nothing is kept but the day each was told.

**To change or add a story of our own,** draw it in [`tools/art/wordless/stories.py`](../tools/art/wordless/stories.py), run `python3 tools/art/wordless/draw.py`, and write a question for each picture in [`sittings.txt`](../core/src/texts/sittings.txt). Draw our own situations, never one from a published book.

**Eight old tales take turns with the six books.** Each has a single drawing, so the guide asks three things about it: what is happening, what happened before, and what will happen next. The learner then tells the whole story, and tells it again without the drawing. The tale itself is there to read afterwards.

**A learner who knows nothing yet** gets a session of their own: four pictures they meet first, with the word and its meaning, then those same four to point at, three things to do, and a first hello and name instead of a picture to talk about. A few phrases to say when stuck stay on screen. This is the default for someone at the first level until they have done one session.

## Forty planned sessions

**A learner and a guide can open one page and have an hour laid out.** "Forty sessions with a guide" goes from a first hello to telling a story from pictures. Each session has hellos or small talk, something from last time, one to four new things, a pair of sounds to tell apart, and an everyday situation. Every picture pack, command routine, board, map, clock set and everyday game of the first level has its place in one of them.

**New words, commands and sentences come from the guide's mouth.** The page says what to say, and the learner points, acts or listens. Things that have a page of their own, such as the maps or the sounds, open from the session after a word to the guide, and are ticked when the pair comes back.

**Missing or repeating one does no harm,** because nothing goes by the calendar. What comes back is what the pair did last, never what an earlier session should have held. A session can be left halfway and gone on with, ended early, skipped or held again. Words already met are asked for again rather than introduced twice. If nothing is behind the pair yet, today's words come back at the end instead.

**It grows with the learner.** For fifteen sessions they only listen and answer hellos. From the sixteenth they name a few things known from another day, and talk about the situations. From the thirty-third they retell each one. From the thirty-sixth on the pair chooses what goes in. Someone who only listens is never asked to speak.

The order is our own, and no teacher has tried it yet. It is in [`sessions.txt`](../core/src/texts/sessions.txt), one line for each session, and the rules are in [`Sessions.kt`](../core/src/commonMain/kotlin/app/guftagu/Sessions.kt). To fit in a new activity, add the name of its page to a line.

## Today comes first

**From level 2 on, a session opens with the day, the date, the time and the weather,** on this month's calendar and a clock. So does a session at level 1 once the learner has done one set of "Days, the clock and the weather". The one who speaks the language asks, the learner answers by pointing or with a word, and then hears the whole answer.

**The two of them say what it's like outside,** by tapping one of ten pictures. The app asks for no location and looks nothing up. With two phones, the calendar and the clock are on the learner's, and the other shows the learner's day and time, since the two may be far apart.

The words are in [`when.txt`](../core/src/texts/when.txt) and the rules in [`When.kt`](../core/src/commonMain/kotlin/app/guftagu/When.kt).

## Small talk to begin

**Then comes a question that hasn't come up before,** from a list of sixty that starts with things a word or two will answer. The guide asks it, the learner answers and asks it back, and then notes what they learned in a few words or a drawing. Either can ask for another question. When the list is used up, the pair thinks of something they have never asked each other. Another round in the same sitting goes straight on, and someone who knows nothing yet has the hellos instead.

**The learner is asked about the note later:** at a meeting from the next day on, then after a week, then after a month. They try to remember first, and can then look. With two phones, the guide sees the question on theirs.

**The notes are about the guide, so they are private.** They stay on the learner's device and out of every backup. The questions are in [`sittings.txt`](../core/src/texts/sittings.txt) and the rules in [`SmallTalk.kt`](../core/src/commonMain/kotlin/app/guftagu/SmallTalk.kt). Never use the id of one question for another.

## After the small talk

**From level 3 on, a few minutes of chat lead to something to do.** By then a learner can chat for an hour, and would mostly say what they can say already. After five minutes the small talk says that something else comes next. It cuts nothing off.

**Then the pair chooses.** What they put on [their own lists](../core/src/commonMain/kotlin/app/guftagu/Lists.kt) leads. After it come the activities for two at the learner's level and those before it, down to level 3, with what they haven't tried first. What they picked at the start of the session is there too, and leads if it was anything but the usual round. They can also ask for other ideas, or chat a bit longer and be offered something again. Back from an activity, they can choose another or look back together. With two phones, the learner's shows the choices, and the guide's says what is going on.

A planned session goes back to its own page after the small talk, where the next thing is waiting. The rules are in [`AfterChat.kt`](../core/src/commonMain/kotlin/app/guftagu/AfterChat.kt). Five minutes, three ideas at a time and their order are our own choices.

## A short look back

**A session ends with up to five minutes in any language the two share.** The page asks what went well, what the learner wanted to say and couldn't, and what to do next time. The guide is told to say the missing thing for the learner to hear, and to leave the rules of grammar out. A clock counts the five minutes down, and nothing happens when they are over but a line that says so.

**What they want to do next comes back when they next sit down,** at the top of a planned session or of "Practise with someone". The two notes are optional and short. They stay with the learner's progress, and so go into backups.

**Every few sessions the learner talks for a minute,** always about the same thing: themselves and what is going on in their life. The first minute is recorded at the first look back from the second level on, and another after every fourth session day. "A minute of you, over the months" plays the first beside the latest, without a score. Someone who only listens is never asked. The recordings stay on the device, outside backups, until the learner deletes them.

The rules are in [`LookBack.kt`](../core/src/commonMain/kotlin/app/guftagu/LookBack.kt), and the questions in [`sittings.txt`](../core/src/texts/sittings.txt). Every fourth session is our own choice.

## Your guide's story, in drawings

**The guide tells something from their own life and draws it as they go,** just as the learner does in "Sketch a life story". The learner helps with the drawing and asks about it. Then they hear the recording while the drawing grows again with the voice, and tell the story back with the drawing in front of them. They can record that, or only say it to their guide.

**A story drawn on the guide's own phone** comes to the learner's phone with its drawing, and waits there to be told back in the same way. What the learner drew about their own life is never on this page.

## The same story, told to a friend

Once the learner knows one of their guide's stories well, the guide is asked to tell it again to somebody who speaks the language, with the learner out of the room. It comes out faster and looser, and knowing the story carries the learner through it. The page keeps both recordings side by side, with questions to ask about what changed. The guide can record it on the learner's phone, or on their own in guide mode and send it, and then it finds its place beside the first by itself. A recording that came some other way can be chosen by hand. Only the second recording knows what it belongs to (`PrivateStory.friend`), so deleting the first leaves it as a recording like any other.

## Ten steps through a recording

For a recording of people talking to each other, and not to the learner. They choose one, hear it once without stopping, say what they think it was about, and hear how close they were. Then they go through it bit by bit, keep the new words, mark what they don't know about life here and find out more about it, ask whatever else they'd like to know, and tell it back.

- **With a guide,** the guide hears what the learner understood and answers in easy words. That answer can be recorded, and is kept beside the recording as a talk about it.
- **Alone,** every step has another form. The learner hears their own first account again, listens once more, looks at the text if there is one, and looks things up. What only a person can answer stays on a list. It can be changed at any step.
- **A long recording** is cut into parts of about five minutes, between two sentences where the text shows them. On the first day it is heard whole, then comes a part a day, each beginning with the last one told from memory, and on the last day all of it is told. Nobody is held to that: "Go on now" is always there. Today brings back one that was left.

Where a learner has got to is kept with their progress (`Worked`), by the recording's id. Deleting the recording removes it. The recordings themselves aren't touched.

## Two sides to each step

- **Guide:** what to say and do, in Hindi or Urdu, written and read aloud. No English is needed.
- The guide may know no English at all, so their introduction, tips, buttons and thanks are in Hindi or Urdu too, never in the app's language.
- **Learner:** what to do, in the app's language. It doesn't give away the word being listened for.

After each step of pointing or doing, the guide taps **knew it** or **not yet**, and after naming, how it came out. Meeting a word, talking about a picture and telling a story have only **Next**. Each word marked not yet in pointing or doing gets one repeat at the end, of the step where it was first missed. Only the first try counts towards what the learner knows.

Words always come inside short whole sentences, and those change. There are four ways to ask for a picture, to ask what it is and to give a command, and two ways to name a picture. A word uses two of the four in one session and the other two in the next, and whatever comes back after **not yet** comes back in other words. The app counts the sessions for this (`Store.helped`), so on the web it works too.

## Tips for the guide

One at a time, each time the kind of step changes:

- Meeting a word: take it easy, with a smile.
- Pointing: speak at a normal speed, not word by word. Don't translate.
- Doing: give the learner time to think. After a slip, just say it again.
- Naming: after a slip, don't stop the learner; say the right word yourself. Three tries are enough.
- Talking: listen more than you speak. If the learner gets stuck, give one word.
- Building a story: it belongs to you both, and there's no one right answer.
- Hearing the story: don't stop the learner on the way.
- Hearing it again: let the learner try to say it better first, then tell them how you would.

**Fifty-seven original four-panel everyday situations** (`Everyday situations`, `strips/<id>-01..04.jpg`) sit alongside the stories for learners who know some words. Each wordless strip covers a common South Asian moment — welcoming a guest, at the chai stall, asking the way, in the market, spilling tea, borrowing something, taking an auto, at the pharmacy, when the power goes out, caught in the rain, the wrong order, saying goodbye, being late for work, giving up a seat, a wrong number, at the tailor's, a wedding, and many more. The first few to choose from are the ones the pair hasn't done yet; the rest are one tap away. The pair walks panel by panel (panel 1 gives an opening cue for the guide; panels 2–4 ask what happens next and what people would say), then retells with and without the pictures. When `listenOnly` is enabled, speaking steps (`NAME`, `TALK`, `TELL`, `RECALL`) are skipped so the guide simply narrates and models natural speech.

## What is stored

Nothing about the guide is recorded unless the user taps **Record your guide** during a story or everyday situation. Any optional recording uses a flat cache key (`together-<id>`) outside backups and stays strictly on this phone, with replay and delete controls right beside the button. What the learner knew is about the learner. When a session is finished, it goes into what the app knows of each word, and so into what Today picks. The next session puts the pictures and commands they know least first.

Only words on the app's [common-word list](../app/src/main/assets/common.txt) are remembered. These aren't on it: دروازہ (door), پتنگ (kite), تالی (clap), کان (ear) and ہنسنا (laugh). So nothing is kept for the door and kite pictures, or the door, clap, ear and laugh commands. However well the learner knows them, the next session ranks them as never met: after those marked not yet, and before those known.

## Still to do

Stage 4. A native speaker should check the Hindi and Urdu lines, and a real pair should try it: so far only automated walk-throughs have.
