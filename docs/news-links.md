# Where the news links go

**Follow a news story** sends learners to news on other people's sites. The app copies nothing from them: it holds only the name, the address and a few words about each, in `core/src/texts/news.txt`.

## When each was looked at

All on 1 January 2027, with a tool that reads a page for us and sometimes gives a stored copy, whose date is noted. It shows that the address leads to the page, not that the sound plays or that the site opens in every country. Nobody has tried them on a phone yet.

| Source | Language | To | Address | What we saw |
|---|---|---|---|---|
| SBS Hindi | Hindi | hear | https://www.sbs.com.au/language/hindi/en/podcast/sbs-hindi | Opened (copy of 23 December 2026). News of about five minutes at the top. |
| Akashvani | Hindi | hear | https://newsonair.gov.in/national-bulletins/ | Opened, same day. Hindi bulletins. The language filter offers Urdu, but no Urdu bulletin was seen. |
| Dinbhar, BBC Hindi | Hindi | hear | https://podcasts.apple.com/us/podcast/id1563251973 | Opened. The newest episode was twelve hours old. |
| UN News in Hindi | Hindi | read | https://news.un.org/hi/ | Opened (copy of 30 December 2026). |
| Amar Ujala | Hindi | read | https://www.amarujala.com/ | Opened (copy of 31 December 2026). Nothing had to be paid. |
| BBC Hindi | Hindi | read | https://www.bbc.com/hindi | **Not checked.** The site refuses the tool we used. |
| SBS Urdu | Urdu | hear | https://www.sbs.com.au/language/urdu/ur/podcast/sbs-urdu | Opened (copy of 29 December 2026). Bulletins of five to six minutes. |
| UN News in Urdu | Urdu | read | https://news.un.org/ur/ | Opened (copy of 30 December 2026). |
| Jang | Urdu | read | https://jang.com.pk/ | Opened, same day. |
| Express News | Urdu | read | https://www.express.pk/ | Opened (copy of 31 December 2026). |
| The Wire Urdu | Urdu | read | https://thewireurdu.com/ | Opened (copy of 31 December 2026). |
| BBC Urdu | Urdu | read | https://www.bbc.com/urdu | **Not checked.** The site refuses the tool we used. A list of news sites from December 2026 has it. |

To hear in Urdu there is only SBS so far. DW in both languages, Independent Urdu, Inquilab, NDTV and Jagran couldn't be opened with the tool, so they were left out.

## Changing them

1. Open the address yourself, and check that the newest item is from this week and that it is free.
2. Add or change a line under `# sources` in `core/src/texts/news.txt`. Its first lines explain the parts. Never change an id: what people followed is kept by it.
3. If you looked at all of them, change the date in `News.CHECKED` (`News.kt`), which the app shows under the links.
4. Note here what you saw.

## The words

The steps, and the words that come up in each sort of story, are our own. They are drafts: no native speaker has read them yet. "hi" or "ur" marks a word as belonging above all to news in that language, which is our judgement.
