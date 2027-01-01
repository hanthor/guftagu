# Dictionary review

**No fluent speaker has checked the dictionary's meanings yet** ([issue #104](https://github.com/hanthor/guftagu/issues/104)).

## Make the sheet

```sh
python3 tools/library/review_sheet.py --dictionary guftagu-dictionary.html
```

Send `guftagu-dictionary.html` to the reader. It is one file and needs no internet. Don't commit it.

It holds every `loan` and `gap` line of `tools/library/dictionary.txt` that is not marked `checked`, then 200 of the 1,000 most heard words in the dictionary. The 200 are the same each time until `words.tsv` changes. It is a separate sheet from the one for [native speaker review](native-review.md), and keeps its marks apart.

## For the reader

Thank you for reading. These are meanings a learner sees when they tap a word in the app.

1. Save the file and open it in a web browser, such as Chrome or Firefox. A computer is easiest.
2. For each row, ask: is this what the word means as people say it? A spelling that reads well is not enough. Are the Urdu and Devanagari right too?
3. If the row is right, tick **OK**. If not, type what it should say in **Correction**, and say why in **Note** if that helps.
4. A row may list several spellings, with commas between them. In the second part, `/` separates the uses of a word, such as noun and verb.
5. You can stop at any time. Your marks stay in that browser if you open the same file again.
6. When you stop, press **Download my marks** and send back `guftagu-dictionary-corrections.csv`. Do this after each sitting, in case the browser forgets.

Start at the top: nobody has checked the meanings written for the app.

## What comes back

A CSV file with one row for each line marked: the source file, line number, id, whether it was OK, the Urdu, Devanagari and meaning as read, the correction and the note. Attach it to issue #104. Someone then makes the corrections by hand in `tools/library/dictionary.txt`; there is no tool that applies them. Line numbers are those of the day the sheet was made, so if a file has changed since, search for the text.

- A correct entry written for the app gets `| checked` at the end of its line. Fix it first if it is wrong.
- A wrong Wiktionary meaning, from the second part, is corrected with a `mean`, `pick` or `drop` line. Don't edit `words.tsv` by hand.
- A wrong Urdu spelling of a word in the second part is corrected with a `spell | Urdu | Devanagari` line, using the Devanagari as the sheet shows it.
- No line in `dictionary.txt` changes the Devanagari of a Wiktionary word. If one is wrong, note it on issue #104.

## The sheet of unchecked entries

[dictionary-ours-review.tsv](dictionary-ours-review.tsv) holds only the entries marked `*`, each with up to 2 sentences from the recordings that say it, where one does. The sentences are found by spelling, and the transcripts have mistakes, so one may still use another word: judge the entry, not the sentence. A row has none where no sentence says it, or where the spelling cannot tell it from another word. Open it in a spreadsheet, keep it tab-separated, and put `ok` in the status column of each row whose meaning, gender and both spellings are right. Then:

```sh
python3 tools/library/dictionary.py import-ours app/src/main/assets/languages/ur/dictionary/words.tsv docs/dictionary-ours-review.tsv
```

This takes the `*` off those entries and adds `| checked` to their lines in `dictionary.txt`, so it lasts through the next build. It applies no corrections: for a row that needs one, fix its line in `dictionary.txt` as above.

To make the sheet again, which clears its status and notes, unpack or download the packs listed in `library/catalog.json` into one folder, then run `python3 tools/library/dictionary.py export-ours app/src/main/assets/languages/ur/dictionary/words.tsv docs/dictionary-ours-review.tsv <folder>`.

Commit both `words.tsv` and `dictionary.txt` after an import. For the rows approved that is enough. A correction made in `dictionary.txt` reaches the app only after `dictionary.py build` is run again with the Wiktionary extracts and the new `words.tsv` is committed. The top of `tools/library/dictionary.py` says how.
