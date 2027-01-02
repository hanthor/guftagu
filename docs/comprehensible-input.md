# Input a beginner can follow

People learn a language largely from messages they understand. Most of the app's recordings are real talk between adults, which a beginner can't follow yet. So for the first two levels the app needs speech whose meaning can be seen: pictures, gestures, drawing. This page says what we found, what is in the app, and what isn't.

## In the app

**Eleven picture books** from [Global Storybooks](https://globalstorybooks.net), by way of [Storybooks Pakistan](https://global-asp.github.io/storybooks-pakistan). One reader, recorded in a studio, reads the Urdu, in words that are mostly shared with Hindi. Only books under CC BY are built in. Credits are in [story-credits.md](story-credits.md).

A book goes in three steps:

1. **Look and listen.** One picture and its voice at a time, without words. They can be shown.
2. **Which picture?** A page is played, and the learner picks its picture among up to four from the same book. What they get right counts as a sign that they know its words.
3. **Read.** All the lines, with sound and meanings.

`books.txt` lists them, the easiest first. In it, `+` after a picture's number marks a page that can be asked about, because no other picture in the book fits it. `.` marks a picture that may only stand as a wrong answer. `tools/library/books.py` makes the recordings and pictures from copies of the two sources, and `tools/library/wordtimes.py` finds when each word is said (`book-times.txt`).

**512 videos for beginners**, about 54 hours, listed in `watch.txt` and played by YouTube's own player when tapped: [Comprehensible Hindi](https://www.youtube.com/@ComprehensibleHindi), BookBox's Hindi and Urdu stories, Urdu lessons and stories from Bolti Kitabain, Kids Planet Urdu, Pakkay Dost, Dream Stories Masti Urdu, Maryam Ki Duniya, Taleem Town, Hub of Kids PS, Urdu Buds and Urdu Classic, 36 [Pratham Books](https://storyweaver.org.in) stories read in Hindi by [Books That Speak](https://www.youtube.com/channel/UCI_chv9OVl7uUaDk0fLABpw), and a few from others. 257 are in Urdu. Levels 1–3 follow the makers' own labels, or for story videos their length. Books That Speak's take the publisher's own reading level, 1 or 2: the words are easy, but they're read at an everyday pace and show Hindi text on the page. News, politics, religious stories, biographies and trailers are left out, going by their titles. Where a title didn't say what a video is about, it has a numbered one, such as "Slow talk 3". New titles' Urdu and Hindi haven't been checked by a speaker. Nobody here has watched them all. A person who knows the language should, and should take out any that don't fit.

## Checked and left out

- **Nine easy books under CC BY-NC**, such as *Where is my cat?*, *My body* and *School clothes*. The app is free and earns nothing, so they may be used, but only in a pack of their own that says so.
- **Books whose pictures don't show what is said**, or whose Urdu is formal or has mistakes.
- **"Comprehensible Urdu"** on YouTube: essays and school lessons for children who already speak Urdu.
- **Hindi recordings of the same books.** The project has the Hindi text, but no recordings.

## Next

1. The nine easiest books as a labelled pack.
2. Recordings of our own: someone describes a picture slowly, in everyday words, as in [learning-from-people.md](learning-from-people.md). There is very little of this for Urdu anywhere.
