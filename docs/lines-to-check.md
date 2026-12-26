# Lines waiting to be checked by ear

Nobody has listened to these yet. It takes someone who understands spoken Urdu or Hindi.

This sheet is made by `tools/library/linestocheck.py`. Don't edit it by hand. Copy it or print it to fill in the verdicts, and note the wrong lines on [issue #102](https://github.com/hanthor/guftagu/issues/102). That is all the checking takes: whoever changes the lines can follow the last part of this introduction.

## How to hear each line

**Phrases.** Download the recordings first: every pack named below, or "Download everything" on the "Get more recordings" page. Then open Library, Speaking, "Keep the talk going" and the set. The phrases come in the order given here. Press play on each. Where something was said just before, you hear that first, and "Just the phrase" repeats the phrase alone. At the end of a set, tap any phrase to hear it again. To hear the whole recording, search for its title.

**Ten real lines.** With the recordings downloaded, open Library, Speaking, "Ten real lines" and the set. Press "Play them all": the lines come in the order given here.

**Chai lesson.** On a phone with an Urdu or Hindi voice, open Library, Speaking, "Make chai". Listen to the two lines on that page, then go through all three rounds. Press "Show me one way to say it" and the listen button where a line is only spoken on a tap.

**Then hear the other gender.** Where a line has `{one/other}`, the app says only one of the two: the first if the learner says "karta hoon" about themself, the second if "karti hoon". Open Progress, find "About myself I say", choose the one you didn't have, and go through "Say it as you do it" and "Teach somebody who gets it wrong" again.

## For whoever corrects or removes a line

- **A phrase** is in [`app/src/main/assets/languages/ur/real.txt`](../app/src/main/assets/languages/ur/real.txt). Its line begins with `=`: recording number, start, end, pack, then the four texts. A line beginning with `<` under it is what was said just before: start, end, the four texts. Correct the text or the times there. To remove a phrase, delete its `=` line and the `<` line under it, if it has one. To remove only what was said before, delete the `<` line.
- **A line of a "Ten real lines" set** is in the same file and written the same way, with the word that shows the form in brackets in the Urdu. `RealTest.kt` wants 9 or 10 lines in each of these sets.
- **A chai line** is in [`app/src/main/assets/languages/ur/make.txt`](../app/src/main/assets/languages/ur/make.txt). Correct the text there. To remove a step, delete its `=`, `~` and `+` lines together; to remove a slip, its `!` and `-` lines.

Then run `python3 tools/library/linestocheck.py` to make this sheet again. The app's tests count and quote some of these lines, so change them in the same go:

- **Removing a phrase.** `core/src/commonTest/kotlin/app/guftagu/RealTest.kt` wants at least 3 phrases in every set. Sets with no more than that now: `greet`, `again`, `end`. For such a set, put another phrase in its place or lower the number, though not below 2: the app leaves out a set with fewer.
- **The set `no`.** `app/src/test/java/app/guftagu/RealTest.kt` counts its phrases, steps through them, and expects something said before the first.
- **Removing a step or slip.** `core/src/commonTest/kotlin/app/guftagu/MakeTest.kt` and `app/src/test/java/app/guftagu/MakeTest.kt` expect 8 steps and 6 slips.
- **Correcting.** Both `MakeTest.kt` files expect some of the lesson's wording, such as every "Say it" answer ending in "raha hoon" or "rahi hoon". The core `RealTest.kt` wants what was said before to end near where its phrase starts. `core/src/jvmTest/kotlin/app/guftagu/DictionaryTest.kt` wants nearly every Urdu word of the phrases and the lesson to be in the app's dictionary.
- **Against the recordings.** `RealLinesTest` compares the Devanagari text and the times of each phrase, and of what was said before it, with the recording's own transcript. It doesn't check the Urdu, roman or English. It only runs when `GUFTAGU_PACKS` gives the absolute path of a folder of pack zips: download every pack that `real.txt` names, from its `url` in `library/catalog.json`. `RealLinesTest` doesn't open the zips, so first run `gradle :app:testDebugUnitTest --tests "*LearnerTest.twoMonths" --rerun`, which unpacks them into `installed` inside that folder. Then run `gradle :app:testDebugUnitTest --tests "*RealLinesTest" --rerun`. After adding or updating a zip, delete `installed` and unpack again.

## Keep the talk going

### After the greeting (set `greet`)

#### Phrase 1

Recording xf1c1f868e9, "What's cooking at your hotel?", pack `uttar-pradesh-hindi` (Uttar Pradesh)

- Time: 19.16 to 21.06 seconds
- Urdu: اور بچے؟ سب ٹھیک ٹھاک؟
- Devanagari: और बच्चे? सब ठीक-ठाक?
- Roman: aur bachche? sab theek-thaak?
- English: And the children? All well?
- Verdict:

#### Said just before phrase 1

Recording xf1c1f868e9, "What's cooking at your hotel?", pack `uttar-pradesh-hindi` (Uttar Pradesh)

- Time: 13.69 to 16.35 seconds
- Urdu: اچھے ہیں، سب بڑھیا ہے۔
- Devanagari: अच्छे हैं, सब बढ़िया है।
- Roman: achhe hain, sab badhiya hai.
- English: We're fine, all's well.
- Verdict:

#### Phrase 2

Recording xc287cc6bd5, "Planning my grandson's birthday", pack `delhi` (Delhi)

- Time: 3.65 to 6.21 seconds
- Urdu: آ خیریت سے ہیں، اپنا سنائیے۔
- Devanagari: आ ख़ैरियत से हैं, अपना सुनाइए।
- Roman: aa khairiyat se hain, apna sunaaiye.
- English: Er, all's well here. Tell me about yourself.
- Verdict:

#### Said just before phrase 2

Recording xc287cc6bd5, "Planning my grandson's birthday", pack `delhi` (Delhi)

- Time: 1.61 to 3.25 seconds
- Urdu: اور سب؟
- Devanagari: और सब?
- Roman: aur sab?
- English: And everything else?
- Verdict:

#### Phrase 3

Recording xf1c1f868e9, "What's cooking at your hotel?", pack `uttar-pradesh-hindi` (Uttar Pradesh)

- Time: 30.23 to 33.83 seconds
- Urdu: سب ٹھیک ٹھاک ہے۔ اور کیسے یاد کیا؟
- Devanagari: सब ठीक-ठाक है। और कैसे याद किया?
- Roman: sab theek-thaak hai. aur kaise yaad kiya?
- English: All's well. So what made you think of me?
- Verdict:

### Go on (set `on`)

#### Phrase 1

Recording xeaf518e351, "We want to go out somewhere", pack `uttar-pradesh-hindi-easy-4` (Uttar Pradesh)

- Time: 5.76 to 9.63 seconds
- Urdu: میں گھر پر ہوں، اور بتائیے۔
- Devanagari: मैं घर पर हूँ, और बताइए।
- Roman: main ghar par hoon, aur bataaiye.
- English: I'm at home. Go on, tell me more.
- Verdict:

#### Said just before phrase 1

Recording xeaf518e351, "We want to go out somewhere", pack `uttar-pradesh-hindi-easy-4` (Uttar Pradesh)

- Time: 1.26 to 6.13 seconds
- Urdu: نمستے، اور کہاں ہیں آپ؟
- Devanagari: नमस्ते, और कहाँ हैं आप?
- Roman: namaste, aur kahaan hain aap?
- English: Hello, so where are you?
- Verdict:

#### Phrase 2

Recording x0406f8c13c, "At the chemist's", pack `delhi` (Delhi)

- Time: 34.81 to 37.01 seconds
- Urdu: ہاں، مل جائے گا۔ اور بتائیے۔
- Devanagari: हाँ, मिल जाएगा। और बताइए।
- Roman: haan, mil jaayega. aur bataaiye.
- English: Yes, we have it. What else?
- Verdict:

#### Phrase 3

Recording xd27c2b0ba5, "Make-up like the film stars", pack `uttar-pradesh-3-2` (Uttar Pradesh)

- Time: 17.95 to 19.33 seconds
- Urdu: اوکے، اور کچھ؟
- Devanagari: ओके, और कुछ?
- Roman: okay, aur kuchh?
- English: Okay, anything else?
- Verdict:

#### Said just before phrase 3

Recording xd27c2b0ba5, "Make-up like the film stars", pack `uttar-pradesh-3-2` (Uttar Pradesh)

- Time: 14.75 to 17.51 seconds
- Urdu: ہاں، تھریڈنگ بھی اور فیشیل بھی کروانا تھا۔
- Devanagari: हाँ, थ्रेडिंग भी और फ़ेशियल भी करवाना था।
- Roman: haan, threading bhi aur facial bhi karwaana tha.
- English: Yes, I wanted threading and a facial too.
- Verdict:

#### Phrase 4

Recording xdc0d6ff6c7, "Stomach ache after dinner", pack `uttar-pradesh` (Uttar Pradesh)

- Time: 41.43 to 42.66 seconds
- Urdu: اور کیا پرابلم ہے؟
- Devanagari: और क्या प्रॉब्लम है?
- Roman: aur kya problem hai?
- English: What else is the matter?
- Verdict:

### Didn't catch that (set `again`)

#### Phrase 1

Recording xd95290785d, "Two kilos of mangoes, please", pack `uttar-pradesh` (Uttar Pradesh)

- Time: 40.38 to 42.18 seconds
- Urdu: صاف آواز نہیں آ رہی آپ کی۔
- Devanagari: साफ़ आवाज़ नहीं आ रही आपकी।
- Roman: saaf aawaaz nahin aa rahi aapki.
- English: I can't hear you clearly.
- Verdict:

#### Phrase 2

Recording x7c68c878bd, "Fifty yards of land in Delhi", pack `delhi` (Delhi)

- Time: 18.44 to 20.62 seconds
- Urdu: ہاں سر، آواز کلیئر نہیں آ رہی تھی آپ کی۔
- Devanagari: हाँ सर, आवाज़ क्लियर नहीं आ रही थी आपकी।
- Roman: haan sir, aawaaz clear nahin aa rahi thi aapki.
- English: Yes sir, your voice wasn't coming through clearly.
- Verdict:

#### Phrase 3

Recording x9199e8fd05, "Land for a college", pack `bihar` (Bihar)

- Time: 177.34 to 178.17 seconds
- Urdu: کیا بولے؟
- Devanagari: क्या बोले?
- Roman: kya bole?
- English: What did you say? (said this way in the east)
- Verdict:

### One minute (set `wait`)

#### Phrase 1

Recording x7561e0000e, "Bridal make-up is too expensive", pack `uttar-pradesh-3-1` (Uttar Pradesh)

- Time: 84.54 to 85.38 seconds
- Urdu: ایک منٹ۔
- Devanagari: एक मिनट।
- Roman: ek minute.
- English: One minute.
- Verdict:

#### Said just before phrase 1

Recording x7561e0000e, "Bridal make-up is too expensive", pack `uttar-pradesh-3-1` (Uttar Pradesh)

- Time: 80.89 to 82.98 seconds
- Urdu: تین بجے سے تھوڑا پہلے بلا لیجیے نا۔
- Devanagari: तीन बजे से थोड़ा पहले बुला लीजिए ना।
- Roman: teen baje se thoda pehle bula leejiye na.
- English: Do call me in a little before three.
- Verdict:

#### Phrase 2

Recording x0406f8c13c, "At the chemist's", pack `delhi` (Delhi)

- Time: 29.17 to 30.56 seconds
- Urdu: ایک سیکنڈ رکیے۔
- Devanagari: एक सेकंड रुकिए।
- Roman: ek second rukiye.
- English: Wait a second.
- Verdict:

#### Phrase 3

Recording x7561e0000e, "Bridal make-up is too expensive", pack `uttar-pradesh-3-1` (Uttar Pradesh)

- Time: 74.36 to 77.03 seconds
- Urdu: ٹھیک ہے، میں بات کر دیکھتی ہوں پھر۔
- Devanagari: ठीक है, मैं बात कर देखती हूँ फिर।
- Roman: theek hai, main baat kar dekhti hoon phir.
- English: All right, I'll have a word and see, then. (a woman speaking)
- Verdict:

#### Said just before phrase 3

Recording x7561e0000e, "Bridal make-up is too expensive", pack `uttar-pradesh-3-1` (Uttar Pradesh)

- Time: 70.43 to 72.51 seconds
- Urdu: میم، کر لیجیے نا۔
- Devanagari: मैम, कर लीजिए ना।
- Roman: ma'am, kar leejiye na.
- English: Please do it, ma'am.
- Verdict:

#### Phrase 4

Recording xe0bad9d41d, "Three shirts are missing", pack `bihar` (Bihar)

- Time: 93.90 to 95.75 seconds
- Urdu: ٹھیک ہے، دیکھ کے بتائیں گے۔
- Devanagari: ठीक है, देख के बताएँगे।
- Roman: theek hai, dekh ke bataayenge.
- English: All right, we'll look and let you know.
- Verdict:

### A soft no (set `no`)

#### Phrase 1

Recording x83a47f7520, "What do make-up and facials cost?", pack `lucknow` (Lucknow)

- Time: 80.98 to 82.50 seconds
- Urdu: شام میں نہیں ہو پائے گا۔
- Devanagari: शाम में नहीं हो पाएगा।
- Roman: shaam mein nahin ho paayega.
- English: It won't be possible in the evening.
- Verdict:

#### Said just before phrase 1

Recording x83a47f7520, "What do make-up and facials cost?", pack `lucknow` (Lucknow)

- Time: 74.46 to 79.52 seconds
- Urdu: نہیں، آج کر دیجیے، کسی بھی ٹائم آ جائیں، شام میں آ جائیں، کر دیجیے۔
- Devanagari: नहीं, आज कर दीजिए, किसी भी टाइम आ जाएँ, शाम में आ जाएँ, कर दीजिए।
- Roman: nahin, aaj kar deejiye, kisi bhi time aa jaayen, shaam mein aa jaayen, kar deejiye.
- English: No, please do it today. Come at any time, come in the evening, please.
- Verdict:

#### Phrase 2

Recording x82c7c15d17, "When will my gas cylinder come?", pack `uttar-pradesh-3-1` (Uttar Pradesh)

- Time: 28.09 to 29.79 seconds
- Urdu: ابھی اتنا جلدی نہیں ہو پائے گا۔
- Devanagari: अभी इतना जल्दी नहीं हो पाएगा।
- Roman: abhi itna jaldi nahin ho paayega.
- English: It can't be done that soon.
- Verdict:

#### Phrase 3

Recording x34319373ea, "Fifty kilos of wedding chicken", pack `lucknow` (Lucknow)

- Time: 92.08 to 93.85 seconds
- Urdu: ڈیڑھ سو روپے میں بھی نہیں ہو پائے گا۔
- Devanagari: डेढ़ सौ रुपए में भी नहीं हो पाएगा।
- Roman: dedh sau rupaye mein bhi nahin ho paayega.
- English: It won't be possible for a hundred and fifty either.
- Verdict:

#### Said just before phrase 3

Recording x34319373ea, "Fifty kilos of wedding chicken", pack `lucknow` (Lucknow)

- Time: 89.65 to 91.26 seconds
- Urdu: ارے، چلیے، ڈیڑھ سو روپے۔
- Devanagari: अरे, चलिए, डेढ़ सौ रुपए।
- Roman: are, chaliye, dedh sau rupaye.
- English: Oh come on, a hundred and fifty rupees.
- Verdict:

#### Phrase 4

Recording xf8339f763a, "Flowers at gold prices", pack `lucknow-2-2` (Lucknow)

- Time: 103.83 to 105.44 seconds
- Urdu: اتنا کم نہیں ہو پائے گا۔
- Devanagari: इतना कम नहीं हो पाएगा।
- Roman: itna kam nahin ho paayega.
- English: It can't go that low.
- Verdict:

### Winding up (set `end`)

#### Phrase 1

Recording xce2faeb525, "Heels, or flat sandals?", pack `lucknow-2-2` (Lucknow)

- Time: 146.27 to 148.45 seconds
- Urdu: ٹھیک ہے، شکریہ فون کرنے کا۔
- Devanagari: ठीक है, शुक्रिया फ़ोन करने का।
- Roman: theek hai, shukriya phone karne ka.
- English: All right, thanks for calling.
- Verdict:

#### Phrase 2

Recording xed09487d93, "A teacher praises a good student", pack `delhi` (Delhi)

- Time: 138.48 to 140.67 seconds
- Urdu: ٹھیک ہے، اب بعد میں بات کرتا ہوں۔
- Devanagari: ठीक है, अब बाद में बात करता हूँ।
- Roman: theek hai, ab baad mein baat karta hoon.
- English: All right, I'll talk to you later. (a man speaking)
- Verdict:

#### Phrase 3

Recording xc1846150b7, "Which phone should I buy?", pack `uttar-pradesh` (Uttar Pradesh)

- Time: 139.93 to 142.80 seconds
- Urdu: ٹھیک ہے بھائی، مجھے انتظار رہے گا۔
- Devanagari: ठीक है भाई, मुझे इंतज़ार रहेगा।
- Roman: theek hai bhai, mujhe intezaar rahega.
- English: All right, brother, I'll be waiting.
- Verdict:

### Three ways to say you (set `you`)

#### Phrase 1

Recording x9951bea9f9, "Two rooms to rent, electricity extra", pack `uttar-pradesh-hindi-calls-5` (Uttar Pradesh)

- Time: 1.98 to 3.95 seconds
- Urdu: ہاں نمستے سر، بتائیے۔
- Devanagari: हाँ नमस्ते सर, बताइए।
- Roman: haan namaste sir, bataaiye.
- English: Yes, hello sir, go ahead. (aap)
- Verdict:

#### Phrase 2

Recording xb0e3336176, "Only one kilo of vegetables", pack `bihar-hindi-calls-5` (Bihar)

- Time: 124.95 to 126.18 seconds
- Urdu: جلدی آئیے۔
- Devanagari: जल्दी आइए।
- Roman: jaldi aaiye.
- English: Come soon. (aap)
- Verdict:

#### Phrase 3

Recording x5fa4d47bf5, "Two friends compare their colleges", pack `bihar-hindi-calls-5` (Bihar)

- Time: 3.32 to 5.60 seconds
- Urdu: نمستے، بولو، کیسے؟
- Devanagari: नमस्ते, बोलो, कैसे?
- Roman: namaste, bolo, kaise?
- English: Hello, tell me, how's things? (tum, between friends)
- Verdict:

#### Phrase 4

Recording x5fa4d47bf5, "Two friends compare their colleges", pack `bihar-hindi-calls-5` (Bihar)

- Time: 10.14 to 12.03 seconds
- Urdu: ٹھیک ہیں نا، سناؤ۔
- Devanagari: ठीक हैं ना, सुनाओ।
- Roman: theek hain na, sunaao.
- English: I'm fine. And you, what's your news? (tum, between friends)
- Verdict:

#### Phrase 5

Recording x5fa4d47bf5, "Two friends compare their colleges", pack `bihar-hindi-calls-5` (Bihar)

- Time: 17.43 to 19.62 seconds
- Urdu: بہت اچھا۔ تیرا؟
- Devanagari: बहुत अच्छा। तेरा?
- Roman: bahut achha. tera?
- English: Very well. Yours? (tu, to a friend)
- Verdict:

#### Said just before phrase 5

Recording x5fa4d47bf5, "Two friends compare their colleges", pack `bihar-hindi-calls-5` (Bihar)

- Time: 13.40 to 16.93 seconds
- Urdu: میرا بھی سب ٹھیک ہے۔ کیسی پڑھائی تمہاری چل رہی ہے؟
- Devanagari: मेरा भी सब ठीक है। कैसी पढ़ाई तुम्हारी चल रही है?
- Roman: mera bhi sab theek hai. kaisi padhaai tumhaari chal rahi hai?
- English: I'm all right too. How are your studies going?
- Verdict:

#### Phrase 6

Recording x5fa4d47bf5, "Two friends compare their colleges", pack `bihar-hindi-calls-5` (Bihar)

- Time: 163.55 to 165.06 seconds
- Urdu: جا کر چینج تو کر۔
- Devanagari: जाकर चेंज तो कर।
- Roman: jaakar change to kar.
- English: Go and get it changed, will you. (tu, the bare stem)
- Verdict:

## Ten real lines

### "hum" for "I" (set `hum`)

#### Line 1

Recording x3e6cd1ba51, "Mango, guava and lychee today", pack `bihar-hindi-calls-5` (Bihar)

- Time: 5.05 to 7.23 seconds
- Urdu: ہاں ہاں، ہم پھل کے دکاندار بول رہے ہیں۔
- Devanagari: हाँ हाँ, हम फल के दुकानदार बोल रहे हैं।
- Roman: haan haan, hum phal ke dukaandaar bol rahe hain.
- English: Yes, yes, this is the fruit seller speaking.
- Verdict:

#### Line 2

Recording xc0933530cb, "Exams are close, let's plan", pack `lucknow-2-2` (Lucknow)

- Time: 5.53 to 11.65 seconds
- Urdu: میم، ہم اسکول کی ٹیچر بول رہے ہیں، اور جی میم۔
- Devanagari: मैम, हम स्कूल की टीचर बोल रहे हैं, और जी मैम।
- Roman: ma'am, hum school ki teacher bol rahe hain, aur ji ma'am.
- English: Ma'am, this is a teacher from the school speaking, and yes, ma'am.
- Verdict:

#### Line 3

Recording x86348ca9cd, "Pens, scissors and paper", pack `uttar-pradesh` (Uttar Pradesh)

- Time: 6.78 to 8.77 seconds
- Urdu: جی، ہم گولا اسٹیشن سے بول رہے ہیں۔
- Devanagari: जी, हम गोला स्टेशन से बोल रहे हैं।
- Roman: ji, hum Gola station se bol rahe hain.
- English: Yes, I'm calling from Gola station.
- Verdict:

#### Line 4

Recording x5b57605bd9, "Ten litres of milk a day", pack `uttar-pradesh-hindi` (Uttar Pradesh)

- Time: 169.12 to 171.49 seconds
- Urdu: ہم لکھنؤ سے ہیں۔
- Devanagari: हम लखनऊ से हैं।
- Roman: hum Lakhnau se hain.
- English: I'm from Lucknow.
- Verdict:

#### Line 5

Recording x6021e82a60, "I've always dreamed of dancing", pack `uttar-pradesh-hindi` (Uttar Pradesh)

- Time: 15.67 to 18.27 seconds
- Urdu: میم، ہم بھی ڈانس سیکھنا چاہتے ہیں۔
- Devanagari: मैम, हम भी डांस सीखना चाहते हैं।
- Roman: ma'am, hum bhi dance seekhna chaahte hain.
- English: Ma'am, I want to learn to dance too.
- Verdict:

#### Line 6

Recording xb6804e6241, "Teak furniture for the wedding", pack `lucknow-2-2` (Lucknow)

- Time: 14.36 to 17.74 seconds
- Urdu: جی، ہم کو ٹیک لکڑی چاہیے، ٹیک۔
- Devanagari: जी, हमको टीक लकड़ी चाहिए, टीक।
- Roman: ji, humko teak lakdi chaahiye, teak.
- English: Yes, I need teak wood, teak.
- Verdict:

#### Line 7

Recording xaeb47fabdf, "A trader asks a farmer's rates", pack `bihar-hindi-calls-5` (Bihar)

- Time: 8.45 to 12.07 seconds
- Urdu: اچھا، ہم کو ابھی آلو لینا ہے۔ ٹھیک ہے، کیا ریٹ؟
- Devanagari: अच्छा, हमको अभी आलू लेना है। ठीक है, क्या रेट?
- Roman: achha, humko abhi aaloo lena hai. theek hai, kya rate?
- English: Right, I need to get potatoes now. So, what's the rate?
- Verdict:

#### Line 8

Recording x0c6cd1dcfd, "Fish at a fair price", pack `bihar` (Bihar)

- Time: 21.93 to 25.08 seconds
- Urdu: ہم کو مچھلی لینا تھا۔ کون کون سی مچھلی ہے؟ اس کا نام بتائیے آپ۔
- Devanagari: हमको मछली लेना था। कौन कौन सी मछली है? इसका नाम बताइए आप।
- Roman: humko machhli lena tha. kaun kaun si machhli hai? iska naam bataaiye aap.
- English: I wanted to buy fish. Which fish are there? Tell me their names.
- Verdict:

#### Line 9

Recording x0df096aa30, "My phone was stolen", pack `lucknow-2-2` (Lucknow)

- Time: 85.21 to 88.93 seconds
- Urdu: ابھی میں جا رہا ہوں ایک جگہ، میلہ لگا ہوا ہے، وہاں کی سکیورٹی بھیجنا ہے ہم کو۔
- Devanagari: अभी मैं जा रहा हूँ एक जगह, मेला लगा हुआ है, वहाँ की सिक्योरिटी भेजना है हमको।
- Roman: abhi main ja raha hoon ek jagah, mela laga hua hai, wahaan ki security bhejna hai humko.
- English: I'm going somewhere just now. There's a fair on, and I have to send security there. ("main" and "humko" together)
- Verdict:

#### Line 10

Recording x692501f431, "Chilli chicken for a thousand rupees", pack `bihar-hindi-calls-5` (Bihar)

- Time: 40.28 to 45.91 seconds
- Urdu: کم والا نہیں ہے سر۔ سر، ہم پہلی بار آپ کے دکان پر آئے ہیں، تو اسی لیے بول رہے ہیں کہ
- Devanagari: कम वाला नहीं है सर। सर, हम पहली बार आपके दुकान पर आए हैं, तो इसीलिए बोल रहे हैं कि
- Roman: kam waala nahin hai sir. sir, hum pehli baar aapke dukaan par aaye hain, to isiliye bol rahe hain ki
- English: It's not about less, sir. Sir, it's the first time I've come to your shop, so that's why I'm saying...
- Verdict:

### "mere ko" for "mujhe" (set `mereko`)

#### Line 1

Recording xde5a6ec726, "From Laxmi Nagar to Shahdara", pack `delhi-2` (Delhi)

- Time: 20.98 to 24.32 seconds
- Urdu: اور میرے کو جانا ہے ادھر۔ آپ کتنی دیر میں آؤ گے؟
- Devanagari: और मेरे को जाना है इधर। आप कितनी देर में आओगे?
- Roman: aur mere ko jaana hai idhar. aap kitni der mein aaoge?
- English: And I have to get going from here. How long will you be?
- Verdict:

#### Line 2

Recording xd33fe6e798, "Late for my meeting", pack `delhi-2` (Delhi)

- Time: 17.23 to 20.00 seconds
- Urdu: اب آپ بتائیے، میرے کو تو اپنی کیب کینسل کرنی ہے۔
- Devanagari: अब आप बताइए, मेरे को तो अपनी कैब कैंसिल करनी है।
- Roman: ab aap bataaiye, mere ko to apni cab cancel karni hai.
- English: Now you tell me. I want to cancel my cab.
- Verdict:

#### Line 3

Recording x34fed8dedc, "I learn cooking from YouTube", pack `delhi-2` (Delhi)

- Time: 22.38 to 27.49 seconds
- Urdu: تو یوٹیوب سے میرے کو بہت سارے آئیڈیا، کہ گلے کیسے بنانے ہیں، باجو کیسے بنانی ہے، ڈیزائن وغیرہ۔
- Devanagari: तो यूट्यूब से मेरे को बहुत सारे आइडिया, कि गले कैसे बनाने हैं, बाज़ू कैसे बनानी है, डिज़ाइन वग़ैरह।
- Roman: to YouTube se mere ko bahut saare idea, ki gale kaise banaane hain, baazu kaise banaani hai, design waghaira.
- English: So I get lots of ideas from YouTube: how to do necklines, how to do sleeves, designs and so on.
- Verdict:

#### Line 4

Recording x65720cf0cb, "Order needed by nine thirty", pack `delhi-easy-4` (Delhi)

- Time: 2.17 to 4.07 seconds
- Urdu: جی، میرے کو ساڑھے نو بجے تک چاہیے۔
- Devanagari: जी, मेरे को साढ़े नौ बजे तक चाहिए।
- Roman: ji, mere ko saadhe nau baje tak chaahiye.
- English: Yes, I need it by half past nine.
- Verdict:

#### Line 5

Recording xe272275336, "Someone to build my website", pack `delhi` (Delhi)

- Time: 25.31 to 31.55 seconds
- Urdu: ویب سائٹ، میرے کو نیوز کی ویب سائٹ بنوانی ہے۔
- Devanagari: वेबसाइट, मेरे को न्यूज़ की वेबसाइट बनवानी है।
- Roman: website, mere ko news ki website banwaani hai.
- English: A website. I want to have a news website made.
- Verdict:

#### Line 6

Recording x0406f8c13c, "At the chemist's", pack `delhi` (Delhi)

- Time: 73.25 to 76.58 seconds
- Urdu: جی، میرے کو، کیونکہ انجکشن، کچھ انجکشن بھی چاہیے تھے۔
- Devanagari: जी, मेरे को, क्योंकि इंजेक्शन, कुछ इंजेक्शन भी चाहिए थे।
- Roman: ji, mere ko, kyunki injection, kuchh injection bhi chaahiye the.
- English: Yes, I, because, injections, I wanted some injections too.
- Verdict:

#### Line 7

Recording x3e326a3318, "Phone battery, charger and warranty", pack `hyderabad-calls-5` (Hyderabad)

- Time: 45.07 to 51.56 seconds
- Urdu: اب میرے کو جو ہے میں ایک زیادہ کام ہے، تو ایک بار چارج کراتا ہوں، چلے جاتا ہوں، مطلب کتنی دیر میں چارجنگ ہوتا بھائی یہ؟
- Devanagari: अब मेरे को जो है में एक ज़्यादा काम है, तो एक बार चार्ज कराता हूँ, चले जाता हूँ, मतलब कितनी देर में चार्जिंग होता भाई यह?
- Roman: ab mere ko jo hai mein ek zyaada kaam hai, to ek baar charge karaata hoon, chale jaata hoon, matlab kitni der mein charging hota bhai yeh?
- English: Now, I've got a lot of work, so I charge it once and head off. So how long does it take to charge, brother?
- Verdict:

#### Line 8

Recording xe4eaa7ed92, "Welder looking for a job", pack `hyderabad-calls-5` (Hyderabad)

- Time: 107.94 to 110.40 seconds
- Urdu: پیر سے میڈم، تو میڈم، اپنے کو اوقات کیا رہیں گے میڈم، نوکری کے؟ صبح کب سے، صبح کب سے شام تک؟
- Devanagari: पीर से मैडम, तो मैडम, अपने को औक़ात क्या रहेंगे मैडम, नौकरी के? सुबह कब से, सुबह कब से शाम तक?
- Roman: peer se madam, to madam, apne ko auqaat kya rahenge madam, naukri ke? subah kab se, subah kab se shaam tak?
- English: From Monday, madam. So what will my hours be, madam, for the job? From when in the morning until evening?
- Verdict:

#### Line 9

Recording x76b62217fc, "Do you deliver meat and fish?", pack `delhi` (Delhi)

- Time: 12.88 to 14.15 seconds
- Urdu: مجھے فش چاہیے۔
- Devanagari: मुझे फ़िश चाहिए।
- Roman: mujhe fish chaahiye.
- English: I want fish. (the standard "mujhe")
- Verdict:

#### Line 10

Recording x6af4c15ecc, "Which biryani would you like?", pack `hyderabad-easy-4` (Hyderabad)

- Time: 26.14 to 30.05 seconds
- Urdu: جی، مجھے مٹن، مٹن بریانی چاہیے۔
- Devanagari: जी, मुझे मटन, मटन बिरयानी चाहिए।
- Roman: ji, mujhe mutton, mutton biryani chaahiye.
- English: Yes, I want mutton, mutton biryani. (the standard "mujhe")
- Verdict:

## Make chai

Where a line has `{one/other}`, hear both forms: see "Then hear the other gender" above.

| Round | Line | Phone's voice | Urdu | Devanagari | Roman | English | Verdict |
|---|---|---|---|---|---|---|---|
| Front page | what is made | on a tap | دودھ والی ادرک کی چائے، دو پیالی | दूध वाली अदरक की चाय, दो प्याली | doodh waali adrak ki chaai, do pyaali | Milky ginger tea, two cups | |
| Front page | what you'll need | on a tap | پانی، دودھ، چائے کی پتی، چینی، ادرک، دو الائچیاں، ایک پتیلی، ایک چمچ اور چھنّی | पानी, दूध, चाय की पत्ती, चीनी, अदरक, दो इलायचियाँ, एक पतीली, एक चम्मच और छन्नी | paani, doodh, chaai ki patti, cheeni, adrak, do ilaaychiyaan, ek pateeli, ek chammach aur chhanni | Water, milk, tea leaves, sugar, ginger, two cardamom pods, a pan, a spoon and a strainer | |
| 1. Do it | step 1 | by itself | پتیلی میں ایک کپ پانی ڈالیے اور چولہے پر چڑھا دیجیے۔ | पतीली में एक कप पानी डालिए और चूल्हे पर चढ़ा दीजिए। | pateeli mein ek cup paani daaliye aur choolhe par chadha deejiye. | Pour one cup of water into the pan and put it on the stove. | |
| 1. Do it | step 2 | by itself | جب تک پانی گرم ہو، ادرک کوٹ لیجیے، اور دونوں الائچیاں بھی۔ | जब तक पानी गरम हो, अदरक कूट लीजिए, और दोनों इलायचियाँ भी। | jab tak paani garam ho, adrak koot leejiye, aur donon ilaaychiyaan bhi. | While the water heats, crush the ginger, and both the cardamoms too. | |
| 1. Do it | step 3 | by itself | پانی کھولنے لگے تو کٹی ہوئی ادرک اور الائچی اس میں ڈال دیجیے۔ | पानी खौलने लगे तो कुटी हुई अदरक और इलायची उसमें डाल दीजिए। | paani khaulne lage to kuti hui adrak aur ilaaychi us mein daal deejiye. | When the water starts to boil, put the crushed ginger and cardamom in it. | |
| 1. Do it | step 4 | by itself | اب دو چمچ پتی ڈالیے، اور ایک دو منٹ پکنے دیجیے۔ | अब दो चम्मच पत्ती डालिए, और एक दो मिनट पकने दीजिए। | ab do chammach patti daaliye, aur ek do minute pakne deejiye. | Now add two spoons of tea leaves, and let it cook for a minute or two. | |
| 1. Do it | step 5 | by itself | پھر ایک کپ دودھ ڈالیے، اور چینی اپنے حساب سے۔ | फिर एक कप दूध डालिए, और चीनी अपने हिसाब से। | phir ek cup doodh daaliye, aur cheeni apne hisaab se. | Then add a cup of milk, and sugar to your taste. | |
| 1. Do it | step 6 | by itself | جیسے ہی اُبال آئے، آنچ دھیمی کر دیجیے، ورنہ چائے اُبل کر گر جائے گی۔ | जैसे ही उबाल आए, आँच धीमी कर दीजिए, वरना चाय उबल कर गिर जाएगी। | jaise hi ubaal aaye, aanch dheemi kar deejiye, warna chaai ubal kar gir jaayegi. | As soon as it comes to the boil, turn the flame down, or the tea will boil over. | |
| 1. Do it | step 7 | by itself | دو تین منٹ اور پکنے دیجیے، اور بیچ بیچ میں چلاتے رہیے۔ | दो तीन मिनट और पकने दीजिए, और बीच बीच में चलाते रहिए। | do teen minute aur pakne deejiye, aur beech beech mein chalaate rahiye. | Let it cook two or three minutes more, and keep stirring now and then. | |
| 1. Do it | step 8 | by itself | اب چولہا بند کیجیے اور چائے پیالیوں میں چھان لیجیے۔ | अब चूल्हा बंद कीजिए और चाय प्यालियों में छान लीजिए। | ab choolha band keejiye aur chaai pyaaliyon mein chhaan leejiye. | Now turn off the stove and strain the tea into the cups. | |
| 2. Say it | cue 1 | no, written only | پانی چڑھانا | पानी चढ़ाना | paani chadhaana | to put the water on | |
| 2. Say it | answer 1 | on a tap | میں پانی چڑھا {رہا/رہی} ہوں۔ | मैं पानी चढ़ा {रहा/रही} हूँ। | main paani chadha {raha/rahi} hoon. | I'm putting the water on. | |
| 2. Say it | cue 2 | no, written only | ادرک کوٹنا | अदरक कूटना | adrak kootna | to crush the ginger | |
| 2. Say it | answer 2 | on a tap | میں ادرک کوٹ {رہا/رہی} ہوں۔ | मैं अदरक कूट {रहा/रही} हूँ। | main adrak koot {raha/rahi} hoon. | I'm crushing the ginger. | |
| 2. Say it | cue 3 | no, written only | ادرک اور الائچی ڈالنا | अदरक और इलायची डालना | adrak aur ilaaychi daalna | to put the ginger and cardamom in | |
| 2. Say it | answer 3 | on a tap | میں ادرک اور الائچی ڈال {رہا/رہی} ہوں۔ | मैं अदरक और इलायची डाल {रहा/रही} हूँ। | main adrak aur ilaaychi daal {raha/rahi} hoon. | I'm putting the ginger and cardamom in. | |
| 2. Say it | cue 4 | no, written only | پتی ڈالنا | पत्ती डालना | patti daalna | to add the tea leaves | |
| 2. Say it | answer 4 | on a tap | میں پتی ڈال {رہا/رہی} ہوں۔ | मैं पत्ती डाल {रहा/रही} हूँ। | main patti daal {raha/rahi} hoon. | I'm adding the tea leaves. | |
| 2. Say it | cue 5 | no, written only | دودھ اور چینی ملانا | दूध और चीनी मिलाना | doodh aur cheeni milaana | to mix in the milk and sugar | |
| 2. Say it | answer 5 | on a tap | میں دودھ اور چینی ملا {رہا/رہی} ہوں۔ | मैं दूध और चीनी मिला {रहा/रही} हूँ। | main doodh aur cheeni mila {raha/rahi} hoon. | I'm mixing in the milk and sugar. | |
| 2. Say it | cue 6 | no, written only | آنچ دھیمی کرنا | आँच धीमी करना | aanch dheemi karna | to turn the flame down | |
| 2. Say it | answer 6 | on a tap | میں آنچ دھیمی کر {رہا/رہی} ہوں۔ | मैं आँच धीमी कर {रहा/रही} हूँ। | main aanch dheemi kar {raha/rahi} hoon. | I'm turning the flame down. | |
| 2. Say it | cue 7 | no, written only | چائے چلانا | चाय चलाना | chaai chalaana | to stir the tea | |
| 2. Say it | answer 7 | on a tap | میں چائے چلا {رہا/رہی} ہوں۔ | मैं चाय चला {रहा/रही} हूँ। | main chaai chala {raha/rahi} hoon. | I'm stirring the tea. | |
| 2. Say it | cue 8 | no, written only | چائے چھاننا | चाय छानना | chaai chhaanna | to strain the tea | |
| 2. Say it | answer 8 | on a tap | میں چائے چھان {رہا/رہی} ہوں۔ | मैं चाय छान {रहा/रही} हूँ। | main chaai chhaan {raha/rahi} hoon. | I'm straining the tea. | |
| 3. Teach | slip 1 | by itself | سب سے پہلے دودھ چڑھا دوں؟ | सबसे पहले दूध चढ़ा दूँ? | sab se pehle doodh chadha doon? | Shall I put the milk on first of all? | |
| 3. Teach | answer 1 | on a tap | نہیں، دودھ بعد میں۔ پہلے پانی چڑھاؤ۔ | नहीं, दूध बाद में। पहले पानी चढ़ाओ। | nahin, doodh baad mein. pehle paani chadhaao. | No, the milk comes later. Put the water on first. | |
| 3. Teach | slip 2 | by itself | ادرک پوری کی پوری ڈال دوں؟ | अदरक पूरी की पूरी डाल दूँ? | adrak poori ki poori daal doon? | Shall I put the ginger in whole? | |
| 3. Teach | answer 2 | on a tap | ایسے نہیں، پہلے کوٹ لو۔ تبھی تو ذائقہ آئے گا۔ | ऐसे नहीं, पहले कूट लो। तभी तो ज़ायक़ा आएगा। | aise nahin, pehle koot lo. tabhi to zaayqa aayega. | Not like that, crush it first. That's how the flavour comes. | |
| 3. Teach | slip 3 | by itself | میں نے پتی ڈال دی، پانی تو ابھی ٹھنڈا ہے۔ | मैंने पत्ती डाल दी, पानी तो अभी ठंडा है। | main ne patti daal di, paani to abhi thanda hai. | I've put the tea leaves in. The water's still cold, though. | |
| 3. Teach | answer 3 | on a tap | ارے، اتنی جلدی کیوں ڈال دی؟ پہلے پانی کو کھولنے دیتے۔ | अरे, इतनी जल्दी क्यों डाल दी? पहले पानी को खौलने देते। | are, itni jaldi kyon daal di? pehle paani ko khaulne dete. | Oh, why so soon? You should have let the water boil first. | |
| 3. Teach | slip 4 | by itself | چینی نہیں مل رہی۔ نمک ڈال دوں؟ وہ بھی تو سفید ہوتا ہے۔ | चीनी नहीं मिल रही। नमक डाल दूँ? वह भी तो सफ़ेद होता है। | cheeni nahin mil rahi. namak daal doon? woh bhi to safed hota hai. | I can't find the sugar. Shall I put salt in? That's white too. | |
| 3. Teach | answer 4 | on a tap | نمک مت ڈالنا! چینی اوپر والے ڈبے میں ہے۔ | नमक मत डालना! चीनी ऊपर वाले डिब्बे में है। | namak mat daalna! cheeni oopar waale dibbe mein hai. | Don't put salt in! The sugar's in the top tin. | |
| 3. Teach | slip 5 | by itself | آنچ تیز کر دی ہے۔ اب میں ذرا فون دیکھ لوں؟ | आँच तेज़ कर दी है। अब मैं ज़रा फ़ोन देख लूँ? | aanch tez kar di hai. ab main zara phone dekh loon? | I've turned the flame up. Can I have a quick look at my phone now? | |
| 3. Teach | answer 5 | on a tap | فون چھوڑو، چائے اُبل کر گر جائے گی۔ آنچ دھیمی کرو۔ | फ़ोन छोड़ो, चाय उबल कर गिर जाएगी। आँच धीमी करो। | phone chhodo, chaai ubal kar gir jaayegi. aanch dheemi karo. | Leave the phone, the tea will boil over. Turn the flame down. | |
| 3. Teach | slip 6 | by itself | بن گئی! سیدھے پیالی میں ڈال دوں؟ | बन गई! सीधे प्याली में डाल दूँ? | ban gayi! seedhe pyaali mein daal doon? | It's done! Shall I pour it straight into the cup? | |
| 3. Teach | answer 6 | on a tap | پہلے چھان لو، نہیں تو پتی منہ میں آئے گی۔ | पहले छान लो, नहीं तो पत्ती मुँह में आएगी। | pehle chhaan lo, nahin to patti munh mein aayegi. | Strain it first, or you'll get tea leaves in your mouth. | |
| 3. Teach | last word | by itself | واہ، مزے دار بنی ہے! آپ نہ {ہوتے/ہوتیں} تو میں نمک ڈال دیتا۔ | वाह, मज़ेदार बनी है! आप न {होते/होतीं} तो मैं नमक डाल देता। | waah, mazedaar bani hai! aap na {hote/hoteen} to main namak daal deta. | Wow, it's turned out delicious! If you hadn't been here, I'd have put salt in. | |

### Make nimbu pani

| Round | Line | Phone's voice | Urdu | Devanagari | Roman | English | Verdict |
|---|---|---|---|---|---|---|---|
| Front page | what is made | on a tap | ٹھنڈا میٹھا اور نمکین لیموں پانی | ठंडा मीठा और नमकीन नींबू पानी | thanda meetha aur namkeen nimbu paani | Cool sweet-and-salty nimbu pani | |
| Front page | what you'll need | on a tap | ایک گلاس، ایک لیموں، چھری، چھنّی، ٹھنڈا پانی، چینی، کالا نمک، بھنا زیرہ اور برف | एक गिलास, एक नींबू, छुरी, छन्नी, ठंडा पानी, चीनी, काला नमक, भुना जीरा और बर्फ़ | ek gilaas, ek nimbu, chhuri, chhanni, thanda paani, cheeni, kaala namak, bhuna zeera aur barf | A glass, a lemon, a knife, a strainer, cold water, sugar, black salt, roasted cumin and ice | |
| 1. Do it | step 1 | by itself | پہلے لیموں کو چھری سے بیچ سے دو ٹکڑوں میں کاٹ لیجیے۔ | पहले नींबू को छुरी से बीच से दो टुकड़ों में काट लीजिए। | pehle nimbu ko chhuri se beech se do tukdon mein kaat leejiye. | First cut the lemon in half with a knife. | |
| 1. Do it | step 2 | by itself | اب گلاس کے اوپر چھنّی رکھ کر دونوں حصے نچوڑ دیجیے، تاکہ بیج اندر نہ جائیں۔ | अब गिलास के ऊपर छन्नी रखकर दोनों हिस्से निचोड़ दीजिए, ताकि बीज अंदर न जाएँ। | ab gilaas ke oopar chhanni rakh kar donon hisse nichod deejiye, taake beej andar na jaayen. | Now hold the strainer over the glass and squeeze both halves so the seeds stay out. | |
| 1. Do it | step 3 | by itself | اب دو چمچ چینی ڈالیے، اپنے ذائقے کے حساب سے۔ | अब दो चम्मच चीनी डालिए, अपने ज़ायक़े के हिसाब से। | ab do chammach cheeni daaliye, apne zaayqe ke hisaab se. | Now add two spoons of sugar, to your taste. | |
| 1. Do it | step 4 | by itself | پھر ایک چٹکی کالا نمک اور تھوڑا سا بھنا زیرہ ملا دیجیے۔ | फिर एक चुटकी काला नमक और थोड़ा सा भुना जीरा मिला दीजिए। | phir ek chutki kaala namak aur thoda sa bhuna zeera mila deejiye. | Then mix in a pinch of black salt and a little roasted cumin. | |
| 1. Do it | step 5 | by itself | اب گلاس میں ٹھنڈا پانی ڈال کر بھر دیجیے۔ | अब गिलास में ठंडा पानी डालकर भर दीजिए। | ab gilaas mein thanda paani daal kar bhar deejiye. | Now pour cold water into the glass to fill it up. | |
| 1. Do it | step 6 | by itself | چمچ سے اچھی طرح ہلائیے، جب تک چینی پوری گھل نہ جائے۔ | चम्मच से अच्छी तरह हिलाइए, जब तक चीनी पूरी घुल न जाए। | chammach se achchhi tarah hilaaiye, jab tak cheeni poori ghul na jaaye. | Stir well with a spoon until all the sugar dissolves. | |
| 1. Do it | step 7 | by itself | آخر میں دو تین برف کے ٹکڑے اور پودینے کے پتے ڈال کر پی لیجیے۔ | आख़िर में दो-तीन बर्फ़ के टुकड़े और पुदीने के पत्ते डालकर पी लीजिए। | aakhir mein do teen barf ke tukde aur podeene ke patte daal kar pee leejiye. | Finally drop in two or three ice cubes and mint leaves, and drink up. | |
| 2. Say it | cue 1 | no, written only | لیموں کاٹنا | नींबू काटना | nimbu kaatna | to cut the lemon | |
| 2. Say it | answer 1 | on a tap | میں لیموں کاٹ {رہا/رہی} ہوں۔ | मैं नींबू काट {रहा/रही} हूँ। | main nimbu kaat {raha/rahi} hoon. | I'm cutting the lemon. | |
| 2. Say it | cue 2 | no, written only | لیموں نچوڑنا | नींबू निचोड़ना | nimbu nichodna | to squeeze the lemon | |
| 2. Say it | answer 2 | on a tap | میں لیموں نچوڑ {رہا/رہی} ہوں۔ | मैं नींबू निचोड़ {रहा/रही} हूँ। | main nimbu nichod {raha/rahi} hoon. | I'm squeezing the lemon. | |
| 2. Say it | cue 3 | no, written only | چینی ڈالنا | चीनी डालना | cheeni daalna | to add the sugar | |
| 2. Say it | answer 3 | on a tap | میں چینی ڈال {رہا/رہی} ہوں۔ | मैं चीनी डाल {रहा/रही} हूँ। | main cheeni daal {raha/rahi} hoon. | I'm adding the sugar. | |
| 2. Say it | cue 4 | no, written only | نمک اور زیرہ ڈالنا | नमक और जीरा डालना | namak aur zeera daalna | to add salt and cumin | |
| 2. Say it | answer 4 | on a tap | میں کالا نمک اور زیرہ ڈال {رہا/رہی} ہوں۔ | मैं काला नमक और जीरा डाल {रहा/रही} हूँ। | main kaala namak aur zeera daal {raha/rahi} hoon. | I'm adding black salt and cumin. | |
| 2. Say it | cue 5 | no, written only | ٹھنڈا پانی ڈالنا | ठंडा पानी डालना | thanda paani daalna | to pour cold water | |
| 2. Say it | answer 5 | on a tap | میں ٹھنڈا پانی ڈال {رہا/رہی} ہوں۔ | मैं ठंडा पानी डाल {रहा/रही} हूँ। | main thanda paani daal {raha/rahi} hoon. | I'm pouring cold water. | |
| 2. Say it | cue 6 | no, written only | اچھی طرح ہلانا | अच्छी तरह हिलाना | achchhi tarah hilaana | to stir well | |
| 2. Say it | answer 6 | on a tap | میں چینی گھول {رہا/رہی} ہوں۔ | मैं चीनी घोल {रहा/रही} हूँ। | main cheeni ghol {raha/rahi} hoon. | I'm dissolving the sugar. | |
| 2. Say it | cue 7 | no, written only | برف اور پودینہ ڈالنا | बर्फ़ और पुदीना डालना | barf aur podeena daalna | to add ice and mint | |
| 2. Say it | answer 7 | on a tap | میں برف اور پودینہ ڈال {رہا/رہی} ہوں۔ | मैं बर्फ़ और पुदीना डाल {रहा/रही} हूँ। | main barf aur podeena daal {raha/rahi} hoon. | I'm adding ice and mint. | |
| 3. Teach | slip 1 | by itself | چھنّی نہیں مل رہی، ایسے ہی نچوڑ دوں؟ | छन्नी नहीं मिल रही, ऐसे ही निचोड़ दूँ? | chhanni nahin mil rahi, aise hi nichod doon? | I can't find the strainer, shall I just squeeze it straight in? | |
| 3. Teach | answer 1 | on a tap | نہیں، نہیں تو سارے بیج گلاس میں چلے جائیں گے۔ چھنّی لگا کر نچوڑو۔ | नहीं, नहीं तो सारे बीज गिलास में चले जाएँगे। छन्नी लगाकर निचोड़ो। | nahin, nahin to saare beej gilaas mein chale jaayenge. chhanni laga kar nichodo. | No, or all the seeds will go into the glass. Squeeze it through the strainer. | |
| 3. Teach | slip 2 | by itself | جلدی سے گھل جائے اس لیے گرم پانی ڈال دوں؟ | जल्दी से घुल जाए इसलिए गरम पानी डाल दूँ? | jaldi se ghul jaaye is liye garam paani daal doon? | Shall I put hot water in so it dissolves faster? | |
| 3. Teach | answer 2 | on a tap | گرم پانی سے لیموں پانی کا مزہ خراب ہو جائے گا۔ ٹھنڈا پانی ہی ڈالو۔ | गरम पानी से नींबू पानी का मज़ा ख़राब हो जाएगा। ठंडा पानी ही डालो। | garam paani se nimbu paani ka maza kharaab ho jaayega. thanda paani hi daalo. | Hot water will spoil the nimbu pani. Use cold water. | |
| 3. Teach | slip 3 | by itself | کالا نمک ختم ہے، لال مرچ ڈال دوں؟ | काला नमक ख़त्म है, लाल मिर्च डाल दूँ? | kaala namak khatm hai, laal mirch daal doon? | We're out of black salt, shall I add red chilli? | |
| 3. Teach | answer 3 | on a tap | ارے نہیں، لال مرچ مت ڈالنا! تھوڑا سادہ نمک ڈال لو۔ | अरे नहीं, लाल मिर्च मत डालना! थोड़ा सादा नमक डाल लो। | are nahin, laal mirch mat daalna! thoda saada namak daal lo. | Oh no, don't put red chilli in! Use a little plain salt. | |
| 3. Teach | slip 4 | by itself | میں پورا لیموں ایسے ہی پانی میں ڈال رہا ہوں۔ | मैं पूरा नींबू ऐसे ही पानी में डाल रहा हूँ। | main poora nimbu aise hi paani mein daal raha hoon. | I'm just dropping the whole lemon into the water. | |
| 3. Teach | answer 4 | on a tap | ایسے کھٹا کہاں ہوگا؟ پہلے چھری سے کاٹو اور نچوڑو۔ | ऐसे खट्टा कहाँ होगा? पहले छुरी से काटो और निचोड़ो। | aise khatta kahaan hoga? pehle chhuri se kaato aur nichodo. | How will it get sour like that? Cut it with a knife and squeeze it first. | |
| 3. Teach | slip 5 | by itself | چینی نیچے بیٹھ گئی، ابھی پی لوں؟ | चीनी नीचे बैठ गई, अभी पी लूँ? | cheeni neeche baith gayi, abhi pee loon? | The sugar's sitting at the bottom, shall I drink it now? | |
| 3. Teach | answer 5 | on a tap | پہلے چمچ سے اچھی طرح ہلا لو، ورنہ ساری مٹھاس نیچے رہ جائے گی۔ | पहले चम्मच से अच्छी तरह हिला लो, वरना सारी मिठास नीचे रह जाएगी। | pehle chammach se achchhi tarah hila lo, warna saari mithaas neeche reh jaayegi. | Stir it well with a spoon first, or all the sweetness stays at the bottom. | |
| 3. Teach | last word | by itself | واہ، کتنا تازہ اور ٹھنڈا بنا ہے! آپ نہ {ہوتے/ہوتیں} تو میں لال مرچ ڈال دیتا۔ | वाह, कितना ताज़ा और ठंडा बना है! आप न {होते/होतीं} तो मैं लाल मिर्च डाल देता। | waah, kitna taaza aur thanda bana hai! aap na {hote/hoteen} to main laal mirch daal deta. | Wow, that turned out so fresh and cool! If you hadn't been here, I'd have put red chilli in. | |

### Pack a bag

| Round | Line | Phone's voice | Urdu | Devanagari | Roman | English | Verdict |
|---|---|---|---|---|---|---|---|
| Front page | what is made | on a tap | ایک دو دن کے سفر کے لیے بیگ باندھنا | एक-दो दिन के सफ़र के लिए बैग बाँधना | ek do din ke safar ke liye bag baandhna | Packing a bag for a short trip | |
| Front page | what you'll need | on a tap | بیگ، صاف کپڑے، برش اور پیسٹ، چارجر، پانی کی بوتل، ٹکٹ، شناختی کارڈ اور ہلکی شال | बैग, साफ़ कपड़े, ब्रश और पेस्ट, चार्जर, पानी की बोतल, टिकट, पहचान पत्र और हल्की शॉल | bag, saaf kapde, brush aur paste, charger, paani ki botal, ticket, pehchaan patra aur halki shawl | A bag, clean clothes, toothbrush and paste, charger, water bottle, ticket, ID card and a light shawl | |
| 1. Do it | step 1 | by itself | پہلے بیٹھ کر چھوٹی سی فہرست بنا لیجیے، تاکہ کچھ چھُوٹے نہیں۔ | पहले बैठकर छोटी सी लिस्ट बना लीजिए, ताकि कुछ छूटे नहीं। | pehle baith kar chhoti si list bana leejiye, taake kuchh chhoote nahin. | First sit down and make a quick list so nothing gets left behind. | |
| 1. Do it | step 2 | by itself | اب سارے کپڑے سلیقے سے تہ کر کے بیگ کے نیچے رکھیے۔ | अब सारे कपड़े तरीक़े से तह करके बैग के नीचे रखिए। | ab saare kapde tareeqe se teh kar ke bag ke neeche rakhiye. | Now fold all the clothes neatly and place them at the bottom of the bag. | |
| 1. Do it | step 3 | by itself | برش، صابن اور کنگھی الگ چھوٹے تھیلے میں بند کر دیجیے۔ | ब्रश, साबुन और कंघी अलग छोटे थैले में बंद कर दीजिए। | brush, saabun aur kanghi alag chhote thaile mein band kar deejiye. | Seal the toothbrush, soap and comb in a separate small pouch. | |
| 1. Do it | step 4 | by itself | فون کا چارجر اور پاور بینک بیگ کی سائیڈ جیب میں ڈال دیجیے۔ | फ़ोन का चार्जर और पावर बैंक बैग की साइड जेब में डाल दीजिए। | phone ka charger aur power bank bag ki side jeb mein daal deejiye. | Put the phone charger and power bank in the side pocket of the bag. | |
| 1. Do it | step 5 | by itself | ٹکٹ اور شناختی کارڈ محفوظ جیب میں رکھ کر یاد کر لیجیے کہاں ہیں۔ | टिकट और पहचान पत्र सुरक्षित जेब में रखकर याद कर लीजिए कहाँ हैं। | ticket aur pehchaan patra surakshit jeb mein rakh kar yaad kar leejiye kahaan hain. | Tuck the ticket and ID card into a safe pocket and remember where they are. | |
| 1. Do it | step 6 | by itself | پانی کی بوتل بھر کر باہر والی جالی میں لگا دیجیے۔ | पानी की बोतल भरकर बाहर वाली जाली में लगा दीजिए। | paani ki botal bhar kar baahar waali jaali mein laga deejiye. | Fill the water bottle and slip it into the outer mesh holder. | |
| 1. Do it | step 7 | by itself | آخر میں بیگ اچھی طرح بند کیجیے اور دیکھ لیجیے کہ ٹھیک سے بند ہے۔ | आख़िर में बैग अच्छी तरह बंद कीजिए और देख लीजिए कि ठीक से बंद है। | aakhir mein bag achchhi tarah band keejiye aur dekh leejiye ke theek se band hai. | Finally zip the bag up firmly and check that it is properly closed. | |
| 2. Say it | cue 1 | no, written only | فہرست دیکھنا | लिस्ट देखना | list dekhna | to check the list | |
| 2. Say it | answer 1 | on a tap | میں فہرست دیکھ {رہا/رہی} ہوں۔ | मैं लिस्ट देख {रहा/रही} हूँ। | main list dekh {raha/rahi} hoon. | I'm checking the list. | |
| 2. Say it | cue 2 | no, written only | کپڑے تہ کرنا | कपड़े तह करना | kapde teh karna | to fold the clothes | |
| 2. Say it | answer 2 | on a tap | میں کپڑے تہ کر {رہا/رہی} ہوں۔ | मैं कपड़े तह कर {रहा/रही} हूँ। | main kapde teh kar {raha/rahi} hoon. | I'm folding the clothes. | |
| 2. Say it | cue 3 | no, written only | چھوٹے تھیلے میں رکھنا | छोटे थैले में रखना | chhote thaile mein rakhna | to put in a small pouch | |
| 2. Say it | answer 3 | on a tap | میں برش اور صابن الگ تھیلے میں رکھ {رہا/رہی} ہوں۔ | मैं ब्रश और साबुन अलग थैले में रख {रहा/रही} हूँ। | main brush aur saabun alag thaile mein rakh {raha/rahi} hoon. | I'm putting the toothbrush and soap in a separate pouch. | |
| 2. Say it | cue 4 | no, written only | چارجر جیب میں ڈالنا | चार्जर जेब में डालना | charger jeb mein daalna | to put the charger in the pocket | |
| 2. Say it | answer 4 | on a tap | میں چارجر جیب میں ڈال {رہا/رہی} ہوں۔ | मैं चार्जर जेब में डाल {रहा/रही} हूँ। | main charger jeb mein daal {raha/rahi} hoon. | I'm putting the charger in the pocket. | |
| 2. Say it | cue 5 | no, written only | ٹکٹ اور کارڈ رکھنا | टिकट और कार्ड रखना | ticket aur card rakhna | to tuck in the ticket and ID | |
| 2. Say it | answer 5 | on a tap | میں ٹکٹ اور کارڈ محفوظ جیب میں رکھ {رہا/رہی} ہوں۔ | मैं टिकट और कार्ड सुरक्षित जेब में रख {रहा/رही} हूँ। | main ticket aur card surakshit jeb mein rakh {raha/rahi} hoon. | I'm tucking the ticket and ID into a safe pocket. | |
| 2. Say it | cue 6 | no, written only | بوتل باہر لگانا | बोतल बाहर लगाना | botal baahar lagaana | to put the bottle outside | |
| 2. Say it | answer 6 | on a tap | میں پانی کی بوتل بھر کر رکھ {رہا/رہی} ہوں۔ | मैं पानी की बोतल भरकर रख {रहा/रही} हूँ। | main paani ki botal bhar kar rakh {raha/rahi} hoon. | I'm filling the water bottle and packing it. | |
| 2. Say it | cue 7 | no, written only | بیگ بند کرنا | बैग बंद करना | bag band karna | to zip up the bag | |
| 2. Say it | answer 7 | on a tap | میں بیگ بند کر {رہا/رہی} ہوں۔ | मैं बैग बंद कर {रहा/रही} हूँ। | main bag band kar {raha/rahi} hoon. | I'm zipping up the bag. | |
| 3. Teach | slip 1 | by itself | یہ گیلا تولیہ سوکھے کپڑوں کے اوپر رکھ دوں؟ | यह गीला तौलिया सूखे कपड़ों के ऊपर रख दूँ? | yeh geela tauliya sookhe kapdon ke oopar rakh doon? | Shall I put this wet towel right on top of the dry clothes? | |
| 3. Teach | answer 1 | on a tap | ارے نہیں، سارے کپڑے گیلے ہو جائیں گے! اسے پہلے الگ تھیلے میں رکھو۔ | अरे नहीं, सारे कपड़े गीले हो जाएँगे! इसे पहले अलग थैले में रखो। | are nahin, saare kapde geele ho jaayenge! ise pehle alag thaile mein rakho. | Oh no, all the clothes will get damp! Put it in a separate pouch first. | |
| 3. Teach | slip 2 | by itself | چارجر دیوار میں ہی لگا ہوا ہے، بعد میں لے لوں؟ | चार्जर दीवार में ही लगा हुआ है, बाद में ले लूँ? | charger deewaar mein hi laga hua hai, baad mein le loon? | The charger's still plugged into the wall, should I grab it later? | |
| 3. Teach | answer 2 | on a tap | بعد میں بھول جاؤ گے۔ ابھی نکال کر سائیڈ جیب میں رکھ لو۔ | बाद में भूल जाओगे। अभी निकालकर साइड जेब में रख लो। | baad mein bhool jaoge. abhi nikaal kar side jeb mein rakh lo. | You'll forget it later. Unplug it now and put it in the side pocket. | |
| 3. Teach | slip 3 | by itself | شناختی کارڈ گھر چھوڑ دوں تو چلے گا؟ | पहचान पत्र घर छोड़ दूँ तो चलेगा? | pehchaan patra ghar chhod doon to chalega? | Is it okay if I leave my ID card at home? | |
| 3. Teach | answer 3 | on a tap | نہیں، سفر میں کارڈ ضرور چاہیے۔ اسے ابھی محفوظ جیب میں رکھو۔ | नहीं, सफ़र में कार्ड ज़रूर चाहिए। इसे अभी सुरक्षित जेब में रखो। | nahin, safar mein card zaroor chaahiye. ise abhi surakshit jeb mein rakho. | No, you definitely need your ID when travelling. Put it in a safe pocket now. | |
| 3. Teach | slip 4 | by itself | جوتے سیدھے صاف شرٹ کے ساتھ بھر دوں؟ | जूते सीधे साफ़ शर्ट के साथ भर दूँ? | joote seedhe saaf shirt ke saath bhar doon? | Shall I shove my shoes straight in next to the clean shirt? | |
| 3. Teach | answer 4 | on a tap | گندے ہو جائیں گے! جوتوں کو پہلے الگ تھیلے میں ڈال لو۔ | गंदे हो जाएँगे! जूतों को पहले अलग थैले में डाल लो। | gande ho jaayenge! jooton ko pehle alag thaile mein daal lo. | They'll make everything dirty! Put the shoes in a separate bag first. | |
| 3. Teach | slip 5 | by itself | بیگ تھوڑا بھرا ہے، کھلا چھوڑ دوں؟ | बैग थोड़ा भरा है, खुला छोड़ दूँ? | bag thoda bhara hai, khula chhod doon? | The bag's a bit full, should I leave the zip open? | |
| 3. Teach | answer 5 | on a tap | نہیں، چیزیں راستے میں گر جائیں گی۔ ہلکا سا دبا کر بیگ بند کرو۔ | नहीं, चीज़ें रास्ते में गिर जाएँगी। हल्का सा दबाकर बैग बंद करो। | nahin, cheezen raaste mein gir jaayengi. halka sa daba kar bag band karo. | No, things will fall out on the way. Press down gently and close the zip. | |
| 3. Teach | last word | by itself | شکر ہے، سب سامان ٹھیک سے بندھ گیا! آپ نہ {ہوتے/ہوتیں} تو میرا کارڈ گھر رہ جاتا۔ | शुक्र है, सब सामान ठीक से बँध गया! आप न {होते/होतीं} तो मेरा कार्ड घर रह जाता। | shukr hai, sab saamaan theek se bandh gaya! aap na {hote/hoteen} to mera card ghar reh jaata. | Thank goodness, everything's packed properly! If you hadn't been here, I'd have left my ID at home. | |

### Morning routine

| Round | Line | Phone's voice | Urdu | Devanagari | Roman | English | Verdict |
|---|---|---|---|---|---|---|---|
| Front page | what is made | on a tap | صبح اٹھنے سے نکلنے تک کی تیاری | सुबह उठने से निकलने तक की तैयारी | subah uthne se nikalne tak ki taiyaari | Getting ready in the morning | |
| Front page | what you'll need | on a tap | الارم، پانی کا گلاس، برش، صابن، تولیہ، صاف کپڑے، کنگھی، ناشتہ اور چابیاں | अलार्म, पानी का गिलास, ब्रश, साबुन, तौलिया, साफ़ कपड़े, कंघी, नाश्ता और चाबियाँ | alarm, paani ka gilaas, brush, saabun, tauliya, saaf kapde, kanghi, naashta aur chaabiyaan | An alarm, a glass of water, toothbrush, soap, towel, clean clothes, comb, breakfast and keys | |
| 1. Do it | step 1 | by itself | الارم بجتے ہی بند کر کے اٹھ بیٹھیے اور تھوڑی سی انگڑائی لے لیجیے۔ | अलार्म बजते ही बंद करके उठ बैठिए और थोड़ी सी अँगड़ाई ले लीजिए। | alarm bajte hi band kar ke uth baithiye aur thodi si angdaai le leejiye. | When the alarm rings, turn it off, sit up and have a good stretch. | |
| 1. Do it | step 2 | by itself | پہلے ایک گلاس نیم گرم یا سادہ پانی آرام سے پی لیجیے۔ | पहले एक गिलास गुनगुना या सादा पानी आराम से पी लीजिए। | pehle ek gilaas gunguna ya saada paani aaraam se pee leejiye. | First drink a glass of warm or plain water slowly. | |
| 1. Do it | step 3 | by itself | اب دانت صاف کیجیے اور ٹھنڈے پانی سے منہ دھو لیجیے۔ | अब दाँत साफ़ कीजिए और ठंडे पानी से मुँह धो लीजिए। | ab daant saaf keejiye aur thande paani se munh dho leejiye. | Now brush your teeth and wash your face with cool water. | |
| 1. Do it | step 4 | by itself | نہا کر صاف تولیے سے اچھی طرح خشک ہو لیجیے۔ | नहाकर साफ़ तौलिए से अच्छी तरह पोंछ लीजिए। | naha kar saaf tauliye se achchhi tarah ponchh leejiye. | Have a bath and dry yourself well with a clean towel. | |
| 1. Do it | step 5 | by itself | صاف کپڑے پہن کر بالوں میں کنگھی کر لیجیے۔ | साफ़ कपड़े पहनकर बालों में कंघी कर लीजिए। | saaf kapde pehen kar baalon mein kanghi kar leejiye. | Put on clean clothes and comb your hair. | |
| 1. Do it | step 6 | by itself | اب آرام سے بیٹھ کر ہلکا سا ناشتہ کر لیجیے۔ | अब आराम से बैठकर हल्का सा नाश्ता कर लीजिए। | ab aaraam se baith kar halka sa naashta kar leejiye. | Now sit down comfortably and eat a light breakfast. | |
| 1. Do it | step 7 | by itself | نکلتے وقت چابیاں اور فون چیک کیجیے، بتی بند کیجیے اور دروازہ لگائیے۔ | निकलते वक़्त चाबियाँ और फ़ोन चेक कीजिए, बत्ती बंद कीजिए और दरवाज़ा लगाइए। | nikalte waqt chaabiyaan aur phone check keejiye, batti band keejiye aur darwaaza lagaaiye. | On your way out, check your keys and phone, switch off the light and close the door. | |
| 2. Say it | cue 1 | no, written only | اٹھنا اور انگڑائی لینا | उठना और अँगड़ाई लेना | uthna aur angdaai lena | to wake up and stretch | |
| 2. Say it | answer 1 | on a tap | میں اٹھ کر انگڑائی لے {رہا/رہی} ہوں۔ | मैं उठकर अँगड़ाई ले {रहा/रही} हूँ। | main uth kar angdaai le {raha/rahi} hoon. | I'm waking up and stretching. | |
| 2. Say it | cue 2 | no, written only | پانی پینا | पानी पीना | paani peena | to drink water | |
| 2. Say it | answer 2 | on a tap | میں پانی پی {رہا/رہی} ہوں۔ | मैं पानी पी {रहा/रही} हूँ। | main paani pee {raha/rahi} hoon. | I'm drinking water. | |
| 2. Say it | cue 3 | no, written only | دانت صاف کرنا اور منہ دھونا | दाँत साफ़ करना और मुँह धोना | daant saaf karna aur munh dhona | to brush teeth and wash face | |
| 2. Say it | answer 3 | on a tap | میں دانت صاف کر {رہا/رہی} ہوں۔ | मैं दाँत साफ़ कर {रहा/रही} हूँ। | main daant saaf kar {raha/rahi} hoon. | I'm brushing my teeth. | |
| 2. Say it | cue 4 | no, written only | نہانا اور تولیے سے پونچھنا | नहाना और तौलिए से पोंछना | nahaana aur tauliye se ponchhna | to bathe and towel dry | |
| 2. Say it | answer 4 | on a tap | میں تولیے سے پونچھ {رہا/رہی} ہوں۔ | मैं तौलिए से पोंछ {रहा/रही} हूँ। | main tauliye se ponchh {raha/rahi} hoon. | I'm drying off with a towel. | |
| 2. Say it | cue 5 | no, written only | کپڑے پہننا اور کنگھی کرنا | कपड़े पहनना और कंघी करना | kapde pehenna aur kanghi karna | to get dressed and comb hair | |
| 2. Say it | answer 5 | on a tap | میں صاف کپڑے پہن {رہا/رہی} ہوں۔ | मैं साफ़ कपड़े पहन {रहा/रही} हूँ। | main saaf kapde pehen {raha/rahi} hoon. | I'm putting on clean clothes. | |
| 2. Say it | cue 6 | no, written only | ناشتہ کرنا | नाश्ता करना | naashta karna | to eat breakfast | |
| 2. Say it | answer 6 | on a tap | میں ناشتہ کر {رہا/رہی} ہوں۔ | मैं नाश्ता कर {रहा/रही} हूँ। | main naashta kar {raha/rahi} hoon. | I'm eating breakfast. | |
| 2. Say it | cue 7 | no, written only | چابیاں چیک کر کے نکلنا | चाबियाँ चेक करके निकलना | chaabiyaan check karke nikalna | to check keys and head out | |
| 2. Say it | answer 7 | on a tap | میں چابیاں لے کر نکل {رہا/رہی} ہوں۔ | मैं चाबियाँ लेकर निकल {रहा/रही} हूँ। | main chaabiyaan lekar nikal {raha/rahi} hoon. | I'm taking my keys and heading out. | |
| 3. Teach | slip 1 | by itself | الارم تین بار بند کر کے پھر سو جاؤں؟ | अलार्म तीन बार बंद करके फिर सो जाऊँ? | alarm teen baar band karke phir so jaaoon? | Shall I snooze the alarm three times and go back to sleep? | |
| 3. Teach | answer 1 | on a tap | نہیں تو پھر بہت دیر ہو جائے گی! پہلی گھنٹی پر اٹھ بیٹھو۔ | नहीं तो फिर बहुत देर हो जाएगी! पहली घंटी पर उठ बैठो। | nahin to phir bahut der ho jaayegi! pehli ghanti par uth baitho. | Or you'll be really late! Sit up on the first ring. | |
| 3. Teach | slip 2 | by itself | میں نے جلدی میں الٹی چپل پہن لی ہے، کوئی بات نہیں نا؟ | मैंने जल्दी में उल्टी चप्पल पहन ली है, कोई बात नहीं ना? | main ne jaldi mein ulti chappal pehen li hai, koi baat nahin na? | In my rush I put my slippers on backwards — doesn't matter, right? | |
| 3. Teach | answer 2 | on a tap | اچھا نہیں لگے گا اور پاؤں میں بھی چبھے گی۔ سیدھی کر کے پہنو۔ | अच्छा नहीं लगेगा और पाँव में भी चुभेगी। सीधी करके पहनो। | achchha nahin lagega aur paon mein bhi chubhegi. seedhi kar ke pehno. | It'll look odd and feel uncomfortable too. Turn them the right way round. | |
| 3. Teach | slip 3 | by itself | ناشتہ چھوڑ دوں اور سیدھا نکل جاؤں؟ | नाश्ता छोड़ दूँ और सीधा निकल जाऊँ? | naashta chhod doon aur seedha nikal jaaoon? | Shall I skip breakfast and head straight out? | |
| 3. Teach | answer 3 | on a tap | دوپہر تک بھوک لگے گی اور چکر آنے لگیں گے۔ تھوڑا سا کھا کر نکلو۔ | दोपहर तक भूख लगेगी और चक्कर आने लगेंगे। थोड़ा सा खाकर निकलो। | dopahar tak bhookh lagegi aur chakkar aane lagenge. thoda sa kha kar niklo. | You'll be starving and dizzy by noon. Eat a little before you go. | |
| 3. Teach | slip 4 | by itself | چابیاں میز پر ہی چھوڑ دی ہیں، باہر سے تالا لگا دوں؟ | चाबियाँ मेज़ पर ही छोड़ दी हैं, बाहर से ताला लगा दूँ? | chaabiyaan mez par hi chhod di hain, baahar se taala laga doon? | I left the keys on the table — shall I lock up from outside? | |
| 3. Teach | answer 4 | on a tap | پھر اندر کیسے جاؤ گے؟ پہلے چابیاں جیب میں رکھو۔ | फिर अंदर कैसे जाओगे? पहले चाबियाँ जेब में रखो। | phir andar kaise jaoge? pehle chaabiyaan jeb mein rakho. | How will you get back inside? Put the keys in your pocket first. | |
| 3. Teach | slip 5 | by itself | پنکھا اور بتی چل رہے ہیں، ایسے ہی چھوڑ جاؤں؟ | पंखा और बत्ती चल रहे हैं, ऐसे ही छोड़ जाऊँ? | pankha aur batti chal rahe hain, aise hi chhod jaaoon? | The fan and light are still on — should I just leave them? | |
| 3. Teach | answer 5 | on a tap | بجلی بے کار جائے گی۔ نکلتے وقت دونوں بٹن بند کر دو۔ | बिजली बेकार जाएगी। निकलते वक़्त दोनों बटन बंद कर दो। | bijli bekaar jaayegi. nikalte waqt donon button band kar do. | That'll waste electricity. Flip both switches off on your way out. | |
| 3. Teach | last word | by itself | بہت اچھا، آج وقت پر تیار ہو گئے! آپ نہ {ہوتے/ہوتیں} تو میں چابیاں بھول جاتا۔ | बहुत अच्छा, आज वक़्त पर तैयार हो गए! आप न {होते/होतीं} तो मैं चाबियाँ भूल जाता। | bahut achchha, aaj waqt par taiyaar ho gaye! aap na {hote/hoteen} to main chaabiyaan bhool jaata. | Wonderful, ready on time today! If you hadn't been here, I'd have forgotten my keys. | |
