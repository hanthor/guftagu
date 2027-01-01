# Something to read

"Something to read" (app: Library, and Practise, Learn to read; web: `/reads`) is fifty-four texts for adults to read alone, in both scripts, from a notice about a broken lift to newspaper Hindi and literary Urdu. A tap on any word opens the dictionary, where the word can be kept with the line it stood in. The English of a paragraph shows only when asked for.

The texts are in [`reads.txt`](../core/src/texts/reads.txt), whose first lines explain the format, and the rules in [`Reads.kt`](../core/src/commonMain/kotlin/app/guftagu/Reads.kt). The phone apps carry the file inside; the web fetches it when the page opens.

## What we know, and what we don't

- **No native speaker has read the Hindi and Urdu yet.** They are drafts, and the page says so. Feedback sent from a text's page names the text.
- **The steps are our judgement.** A test holds them to three measures, averaged over a step: how long a text is, how many rarer words it has, and how long its sentences are. Each step asks for more than the one before. Nobody has tried them on learners.
- **The roman was made from the Devanagari by rule**, with the spellings Guftagu's other texts use.
- **The people are made up**, apart from those known from history. The three news pieces and the interview say so themselves.

## Where the words come from

Everything was written for Guftagu except these, whose authors died centuries ago:

| Text | Borrowed | Why it is free to use |
|---|---|---|
| `ghalib` | One couplet, "ham ko maaloom hai jannat ki haqeeqat…" | Mirza Ghalib died in 1869 |
| `kabir` | Two couplets sung under Kabir's name, "bura jo dekhan main chala…" and "pothi padhi padhi jag mua…" | Of the fifteenth century or handed down since; no author can claim them |

`mulla`, `birbal` and `elephant` are old tales that belong to nobody, retold in our own words. `rokeya` tells what "Sultana's Dream" is about, in our words.

## Sources of the facts

Read on 31 December 2026.

| Text | What was checked | Where |
|---|---|---|
| `zero` | Brahmagupta's rules, the stone at Gwalior and its fifty garlands | MacTutor History of Mathematics, "A history of Zero" |
| `salt` | Dates, distance and numbers of the Salt March | Wikipedia, "Salt March" |
| `chilli` | How the chilli came to India | Deccan Herald, "Scarlet spice" |
| `beedance` | The waggle dance; the Nobel Prize of 1973 | Wikipedia, "Waggle dance"; nobelprize.org |
| `gtroad` | The road's names, age and course | Wikipedia, "Grand Trunk Road" |
| `ghalib` | That he said he had turned letters into conversation | The News on Sunday, "Write as if you were speaking" |
| `phule` | Her life, her school and the two saris | Wikipedia, "Savitribai Phule" |
| `rokeya` | Her life, her school and "Sultana's Dream" | Wikipedia, "Begum Rokeya" |

Written from general knowledge, and not looked up: `monsoon`, `sleep`, `twoscripts`, the life of Kabir, Ghalib's remark about mangoes, and how "sifr" became "zero".

## To add one

Add a `# piece` part at the end of its step, with the same words in both scripts, and a line here for anything borrowed or looked up. Borrow only what is clearly free to reuse, and say at the end of the text whose it is. Never rename an id: what people have finished is kept by it. `ReadsTest.kt` checks that every line is whole and every word can be tapped, and `DictionaryTest.kt` that the dictionary knows every word: add a missing one to `tools/library/dictionary.txt`.
