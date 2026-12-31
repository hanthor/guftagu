# Films and serials, scene by scene

"Watch a film together" (app: Practise, Together; web: `/cinema`) takes a learner and someone who speaks the language through a film or a serial, one scene at a time. Each scene is gone through four times: with the sound off, saying everything there is to see; with the sound, saying what was understood; bit by bit, clearing up what was hard; and once more, asking why.

The texts are in [`films.txt`](../core/src/texts/films.txt), whose first lines explain the format, and the rules in [`Films.kt`](../core/src/commonMain/kotlin/app/guftagu/Films.kt).

## What we know, and what we don't

- **Nobody here has watched along.** The scenes come from published accounts of each story. The page says so, and tells people to trust the film. So a question may only take for granted what an account says happens, and has no time stamp and no right answer.
- **No native speaker has read the Hindi and Urdu yet.** They are drafts.
- **Nothing of a film is in this repository**: no lines, no pictures, no sound. Write every question in our own words.
- **The links lead to whoever may show it**: the maker's or broadcaster's own channel or app, a streaming service, or JustWatch, which lists who has it in each country. Never link to somebody else's upload. Some services were read about rather than opened, because this work was done where video sites can't be reached.
- When you look at the links again, change `CHECKED` in `Films.kt`.

## Sources

Read on 31 December 2026. Year, director, length and story are from the Wikipedia page of each and other published accounts.

| Id | Film or serial | Where it can be watched, and how we know |
|---|---|---|
| `juice` | Juice (2017) | The makers' YouTube channel; link given in their press release on mediainfoline.com |
| `malgudi` | Malgudi Days (1986) | JustWatch lists it |
| `gullak` | Gullak (2019) | SonyLIV, which made it |
| `panchayat` | Panchayat (2020) | Prime Video, which made it |
| `lunchbox` | The Lunchbox (2013) | JustWatch |
| `vinglish` | English Vinglish (2012) | JustWatch |
| `piku` | Piku (2015) | JustWatch |
| `zamin` | Do Bigha Zamin (1953) | ShemarooMe's own page for it |
| `sunochanda` | Suno Chanda (2018) | Hum TV's own site; its page was found by search but couldn't be opened from here |
| `kabhimain` | Kabhi Main Kabhi Tum (2024) | ARY Digital's YouTube channel |
| `parizaad` | Parizaad (2021) | Hum TV's own site |
| `humsafar` | Humsafar (2011) | Hum TV's YouTube channel |
| `tanhaiyaan` | Tanhaiyaan (1985) | PTVFLIX, the broadcaster's own app; The News names the serial among what is there. No source gave the number of episodes for certain |
| `dhoopkinare` | Dhoop Kinare (1987) | PTVFLIX, as above |

Left out because we found nowhere lawful to watch them: Garm Hava, Sadgati. Taare Zameen Par wasn't streaming in India.

## To add one

Find an account of the story you can trust and a lawful place to watch it, add a `# film` part to `films.txt`, and a line here. `FilmsTest.kt` checks that every line is whole in each script and that no question comes twice. Never use the id of one film for another, and add new scenes after the old ones: what people have finished is kept by id and number.
