# Native speaker review

**No native speaker has read any of the Urdu or Hindi yet** ([issue #103](https://github.com/hanthor/guftagu/issues/103)).

## Make the sheet

```sh
python3 tools/library/review_sheet.py guftagu-review.html
```

Send `guftagu-review.html` to the reader. It is one file and needs no internet. Don't commit it.

It holds every text on screen, the conversations and stories, the bridge stories (`bridge.txt`), the real lines and sayings (`real.txt`: the hand-picked talk, act and form lines, and the 100 proverbs, couplets and shared references with the moment each fits and what it means), the 54 graded readings for adults (`reads.txt`), and 200 titles of recordings spread over `library/titles.txt`. It also holds the activity texts of phases 1 to 6 in `core/src/texts/*.txt`, one section for each file (the cards, questions, sittings, films, ways of saying a thing and so on). Their ids, pictures, clips and links are left out, as are the recording ids, times and packs of `real.txt`, and so are `plots.txt` and `comeback.txt`, which have no Urdu. It also holds every other authored text in `app/src/main/assets/languages/ur/*.txt`, one section for each file: the books, phrase decks, teacher's lines, week and make-it lists, strips, role-plays, interviews, sounds and letters, and the Hindi overrides. Left out are the corpus clip lines of `voices.txt`, the raw questions that key `rounds.txt`, a book's credits, and the files that are word lists made from the corpus or only ids, times and settings (`NOT_READ_UR` in `tools/library/review_sheet.py`). The **Show** menu at the top of the page limits the sheet to one section and gives each section's row count.

## For the reader

Thank you for reading. These are the words a learner of Urdu or Hindi sees in the app. The Urdu script was made by machine from the Hindi in many places, and the other way round in others.

1. Save the file and open it in a web browser, such as Chrome or Firefox. A computer is easiest.
2. Read each row. Is the Urdu right and natural? Is the Devanagari right? Do they match each other and the English?
3. If the row is good, tick **OK**. If not, type how it should read in **Correction**, and say why in **Note** if that helps.
4. `{one/other}` means a man says the first and a woman the second. Keep the braces and both forms. Keep `%s` and `%d` too: the app puts a name or a number there.
5. You can stop at any time. Your marks stay in that browser if you open the same file again.
6. When you stop, press **Download my marks** and send back `guftagu-corrections.csv`. Do this after each sitting, in case the browser forgets.

Start at the top: the texts on screen matter most.

## What comes back

A CSV file with one row for each line marked: the source file, line number, id, whether it was OK, the Urdu and Devanagari as read, the correction and the note. Attach it to issue #103. Someone then makes the corrections by hand in the files named; there is no tool that applies them. Line numbers are those of the day the sheet was made, so if a file has changed since, search for the text.
