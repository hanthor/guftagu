# Our recordings on iPhone

Story 0.2 of [the iPhone epic](iphone-epic.md). Looked up in December 2026.

**Decision:** keep Ogg Opus as the only format we publish. If it fails on a real iPhone, the second format is **the same Opus sound in a CAF file**, which `harvest.py --format caf` can already make.

**Status:** nothing here has been tried on an iPhone yet. [The check below](#what-to-check-on-an-iphone) settles it. A [test on an iPhone simulator](../core/src/iosTest/kotlin/app/guftagu/RealSoundTest.kt) puts the built-in `cinema.ogg` through the app's own player, beside a WAV file as a control. **It passed** in the `iphone` job on `main` ([run 51846265711](https://github.com/hanthor/guftagu/actions/runs/51846265711)): on the simulator, `cinema.ogg` played from the start, from 23.55 s and slowly, and so did the WAV file.

**What this does not show:** it is a simulator, not a real iPhone. The test checks that the player starts and its position moves, not which word is heard, the pitch or that any sound comes out. It uses no recording from a pack.

## Why there is a doubt

The iPhone app plays recordings with `AVAudioPlayer` (`Gear.kt`).

- Apple added Ogg Opus [in iOS 18.4](https://webkit.org/blog/16574/webkit-features-in-safari-18-4/), but that announcement is about Safari, not apps.
- Two other projects report that `AVAudioPlayer` opens Ogg Opus and then doesn't start it: [one on the iOS 26.5 simulator](https://github.com/kaishi00/hermes-conduit/pull/3996), [one on the iOS 27 simulator](https://github.com/MustafaKoceerr/JustRelax/pull/47). We found no report from a real phone.

Our [simulator test](#our-recordings-on-iphone) did not reproduce these reports with the built-in `cinema.ogg`. What a real iPhone does is still open.

## The two formats

| | Ogg Opus (now) | Opus in CAF |
|---|---|---|
| Android app | Plays | Not accepted; packs may hold only `.ogg` |
| iPhone, `AVAudioPlayer` | Reported not to start | Reported to play once repacked (the first project above) |
| Oldest iOS | 18.4 at best | Older than that, by the same report |
| Sound | | The same, packet for packet |
| Size of the built-in `cinema` | 260 KB | 233 KB |

AAC would play everywhere too, but would mean compressing the sound a second time or harvesting everything again.

## How the CAF files are made

`tools/library/caf.py` copies the Opus packets out of the Ogg file. ffmpeg isn't used for this step: [versions from 5 on are reported](https://trac.ffmpeg.org/ticket/10465) to write Opus CAF files that Apple devices won't play, and its current source refuses to write them at all.

Every packet has the same length, stated in the header, and the file says how much silence to skip at the start, so times in `clips.txt` still fit.

`ffprobe` shows 48 kHz for these files, and for our Ogg files too. Opus always counts time at that rate; the sound going in is 24 kHz.

## What to check on an iPhone

The simulator test tries the three points below for the built-in Ogg file only, and doesn't check the word, the speed or the pitch. A simulator is not a real iPhone, so all of them stay open.

On the oldest iOS we support, with a built-in recording and one from a pack, first as Ogg and then as CAF:

- [ ] It plays from the start.
- [ ] It starts at a segment in the middle, on the right word.
- [ ] It plays at 0.75 speed, at the same pitch.

**If Ogg passes all three,** nothing changes. **If it fails and CAF passes,** there are two ways on:

1. **Repack on the phone.** Do what `caf.py` does in Kotlin when a pack is installed. One set of packs then serves both apps, and nothing is published twice. Try this first.
2. **Publish CAF packs too.** The iPhone app must then accept `.caf` in packs and have its own `catalog.json`, so that Android is never offered them.

Another way is to keep Ogg and play it with `AVAudioFile` and `AVAudioEngine`, which the second project above did. That means rewriting the player.
