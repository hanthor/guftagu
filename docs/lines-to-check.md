# Lines waiting to be checked by ear

Nobody has listened to these yet. It takes someone who understands spoken Urdu or Hindi.

This sheet is made by `tools/library/linestocheck.py`. Don't edit it by hand. Copy it or print it to fill in the verdicts, and note the wrong lines on [issue #102](https://github.com/hanthor/guftagu/issues/102). That is all the checking takes: whoever changes the lines can follow the last part of this introduction.

## How to hear each line

**Phrases.** Download the recordings first: every pack named below, or "Download everything" on the "Get more recordings" page. Then open Library, Speaking, "Keep the talk going" and the set. The phrases come in the order given here. Press play on each. Where something was said just before, you hear that first, and "Just the phrase" repeats the phrase alone. At the end of a set, tap any phrase to hear it again. To hear the whole recording, search for its title.

**Sorry, please, would you mind.** The same way, under Library, Speaking, "Sorry, please, would you mind". Each line also says who is speaking to whom: we read that from the transcript, so say if it sounds wrong.

**Ten real lines.** With the recordings downloaded, open Library, Speaking, "Ten real lines" and the set. Press "Play them all": the lines come in the order given here.

**Chai lesson.** On a phone with an Urdu or Hindi voice, open Library, Speaking, "Make chai". Listen to the two lines on that page, then go through all three rounds. Press "Show me one way to say it" and the listen button where a line is only spoken on a tap.

**Then hear the other gender.** Where a line has `{one/other}`, the app says only one of the two: the first if the learner says "karta hoon" about themself, the second if "karti hoon". Open Progress, find "About myself I say", choose the one you didn't have, and go through "Say it as you do it" and "Teach somebody who gets it wrong" again.

## For whoever corrects or removes a line

- **A phrase** is in [`app/src/main/assets/languages/ur/real.txt`](../app/src/main/assets/languages/ur/real.txt). Its line begins with `=`: recording number, start, end, pack, then the four texts. A line beginning with `<` under it is what was said just before: start, end, the four texts. Correct the text or the times there. To remove a phrase, delete its `=` line and the `<` line under it, if it has one. To remove only what was said before, delete the `<` line.
- **A line of "Sorry, please, would you mind"** is there too, with who says it to whom in English at the end. The same words are in `urdu.txt`, translated. `RealTest.kt` wants at least 7 lines in each of these sets.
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

## Sorry, please, would you mind

### Asking for something (set `ask`)

#### Line 1

Recording x63e75273fc, "On the phone to a cricketer", pack `uttar-pradesh-hindi` (Uttar Pradesh)

- Who: A fan, to a famous cricketer
- Time: 73.21 to 76.35 seconds
- Urdu: کیا سر، آپ اپنا قیمتی سمے ہم کو دس منٹ دیں گے؟
- Devanagari: क्या सर, आप अपना क़ीमती समय हमको दस मिनट देंगे?
- Roman: kya sir, aap apna qeemti samay humko das minute denge?
- English: Sir, would you give us ten minutes of your valuable time?
- Verdict:

#### Line 2

Recording x5a51707fdc, "Tiger park trip clashes with exams", pack `uttar-pradesh-hindi-calls-5` (Uttar Pradesh)

- Who: A parent, to the head teacher
- Time: 16.28 to 18.95 seconds
- Urdu: تو ہم کو چھٹی چاہیے تھا، چار دن کے لیے، میم۔
- Devanagari: तो हमको छुट्टी चाहिए था, चार दिन के लिए, मैम।
- Roman: to humko chhutti chaahiye tha, chaar din ke liye, ma'am.
- English: So we wanted some leave, ma'am, for four days. (the standard is "chaahiye thi")
- Verdict:

#### Said just before line 2

Recording x5a51707fdc, "Tiger park trip clashes with exams", pack `uttar-pradesh-hindi-calls-5` (Uttar Pradesh)

- Time: 10.40 to 14.43 seconds
- Urdu: پیلی بھیت ہم لوگ، میم، مطلب گھومنے جا رہے ہیں، ٹائیگر ریزرو پارک۔
- Devanagari: पीलीभीत हम लोग, मैम, मतलब घूमने जा रहे हैं, टाइगर रिज़र्व पार्क।
- Roman: Pilibhit hum log, ma'am, matlab ghoomne ja rahe hain, tiger reserve park.
- English: We're going to Pilibhit, ma'am, I mean for a trip, to the tiger reserve.
- Verdict:

#### Line 3

Recording xb22d8b87ef, "Leaving college when Papa moves", pack `madhya-pradesh-hindi-calls-5` (Madhya Pradesh)

- Who: A teacher, to a student
- Time: 35.40 to 43.04 seconds
- Urdu: کیا مینیج نہیں ہو سکتا ہے کہ تم یہیں رک جاؤ؟ کیا تمہاری ممی یہاں پہ نہیں رک سکتی ہیں؟
- Devanagari: क्या मैनेज नहीं हो सकता है कि तुम यहीं रुक जाओ? क्या तुम्हारी मम्मी यहाँ पे नहीं रुक सकती हैं?
- Roman: kya manage nahin ho sakta hai ki tum yahin ruk jaao? kya tumhaari mummy yahaan pe nahin ruk sakti hain?
- English: Couldn't you manage to stay on here? Couldn't your mum stay here?
- Verdict:

#### Line 4

Recording x83a47f7520, "What do make-up and facials cost?", pack `lucknow` (Lucknow)

- Who: A customer, to a beautician
- Time: 30.10 to 32.17 seconds
- Urdu: میم، تھوڑا سا کم کر دیجیے۔
- Devanagari: मैम, थोड़ा सा कम कर दीजिए।
- Roman: ma'am, thoda sa kam kar deejiye.
- English: Ma'am, please bring it down a little.
- Verdict:

#### Said just before line 4

Recording x83a47f7520, "What do make-up and facials cost?", pack `lucknow` (Lucknow)

- Time: 26.65 to 29.60 seconds
- Urdu: نو میم، یہ نہیں ہوتا ہے اتنے تک میں۔
- Devanagari: नो मैम, यह नहीं होता है इतने तक में।
- Roman: no ma'am, yeh nahin hota hai itne tak mein.
- English: No ma'am, it can't be done for that much.
- Verdict:

#### Line 5

Recording x330b2401e3, "We've run out of gas", pack `uttar-pradesh` (Uttar Pradesh)

- Who: A customer, to the man who brings the gas
- Time: 48.63 to 50.62 seconds
- Urdu: تھوڑا جلدی کوشش کریے۔
- Devanagari: थोड़ा जल्दी कोशिश करिए।
- Roman: thoda jaldi koshish kariye.
- English: Do try to be a bit quick.
- Verdict:

#### Said just before line 5

Recording x330b2401e3, "We've run out of gas", pack `uttar-pradesh` (Uttar Pradesh)

- Time: 38.99 to 47.36 seconds
- Urdu: ارے بھائی، تھوڑا کوشش کریے گا، کیونکہ ہمارے گھر کل مہمان آنے والا ہے، سمسیا ہو جائے گا، اس لیے آپ
- Devanagari: अरे भाई, थोड़ा कोशिश करिएगा, क्योंकि हमारे घर कल मेहमान आने वाला है, समस्या हो जाएगा, इसलिए आप
- Roman: are bhai, thoda koshish kariyega, kyonki hamaare ghar kal mehmaan aane waala hai, samasya ho jaayega, isliye aap
- English: Oh, brother, please do try, because we have a guest coming tomorrow and it'll be a problem, so...
- Verdict:

#### Line 6

Recording xe0bad9d41d, "Three shirts are missing", pack `bihar` (Bihar)

- Who: A customer, to the laundry
- Time: 125.43 to 129.73 seconds
- Urdu: نہیں میم، تھوڑا جلدی بتا دیجیے نا، مجھے ضرورت ہے کپڑے کی۔
- Devanagari: नहीं मैम, थोड़ा जल्दी बता दीजिए ना, मुझे ज़रूरत है कपड़े की।
- Roman: nahin ma'am, thoda jaldi bata deejiye na, mujhe zaroorat hai kapde ki.
- English: No ma'am, please let me know a bit sooner, I need the clothes.
- Verdict:

#### Line 7

Recording x26dd88a23f, "This tea is terrible!", pack `uttar-pradesh-hindi` (Uttar Pradesh)

- Who: An unhappy customer, to a tea seller
- Time: 145.50 to 147.20 seconds
- Urdu: اچھی بنانا دوسری چائے۔
- Devanagari: अच्छी बनाना दूसरी चाय।
- Roman: achhi banaana doosri chaay.
- English: Make the second tea a good one.
- Verdict:

#### Line 8

Recording x5fa4d47bf5, "Two friends compare their colleges", pack `bihar-hindi-calls-5` (Bihar)

- Who: A friend, to a friend
- Time: 173.63 to 176.29 seconds
- Urdu: جا کر سر سے ملو، پرنسپل سے آپ بولو۔
- Devanagari: जाकर सर से मिलो, प्रिंसिपल से आप बोलो।
- Roman: jaakar sir se milo, principal se aap bolo.
- English: Go and see sir, tell the principal.
- Verdict:

### Saying yes (set `yes`)

#### Line 1

Recording x63e75273fc, "On the phone to a cricketer", pack `uttar-pradesh-hindi` (Uttar Pradesh)

- Who: A famous cricketer, to a fan
- Time: 76.95 to 80.48 seconds
- Urdu: ضرور دیں گے بھائی، جب آپ اتنے بڑے فین ہیں تو کیوں نہیں دیں گے آپ کو اپنا سمے؟
- Devanagari: ज़रूर देंगे भाई, जब आप इतने बड़े फ़ैन हैं तो क्यों नहीं देंगे आपको अपना समय?
- Roman: zaroor denge bhai, jab aap itne bade fan hain to kyon nahin denge aapko apna samay?
- English: Of course we will, brother. When you're such a big fan, why wouldn't we give you our time?
- Verdict:

#### Said just before line 1

Recording x63e75273fc, "On the phone to a cricketer", pack `uttar-pradesh-hindi` (Uttar Pradesh)

- Time: 73.21 to 76.35 seconds
- Urdu: کیا سر، آپ اپنا قیمتی سمے ہم کو دس منٹ دیں گے؟
- Devanagari: क्या सर, आप अपना क़ीमती समय हमको दस मिनट देंगे?
- Roman: kya sir, aap apna qeemti samay humko das minute denge?
- English: Sir, would you give us ten minutes of your valuable time?
- Verdict:

#### Line 2

Recording x83a47f7520, "What do make-up and facials cost?", pack `lucknow` (Lucknow)

- Who: A beautician, to a customer
- Time: 62.40 to 64.35 seconds
- Urdu: جی ٹھیک ہے، ٹھیک ہے، کر دیں گے۔
- Devanagari: जी ठीक है, ठीक है, कर देंगे।
- Roman: ji theek hai, theek hai, kar denge.
- English: Yes, all right, all right, we'll do it.
- Verdict:

#### Said just before line 2

Recording x83a47f7520, "What do make-up and facials cost?", pack `lucknow` (Lucknow)

- Time: 54.59 to 59.46 seconds
- Urdu: نہیں، تھوڑا سا کم کر دیجیے، بس اٹھارہ لے لیجیے، کر دیجیے۔
- Devanagari: नहीं, थोड़ा सा कम कर दीजिए, बस अठारह ले लीजिए, कर दीजिए।
- Roman: nahin, thoda sa kam kar deejiye, bas athaarah le leejiye, kar deejiye.
- English: No, bring it down a little, just take eighteen, please do.
- Verdict:

#### Line 3

Recording xce2faeb525, "Heels, or flat sandals?", pack `lucknow-2-2` (Lucknow)

- Who: A shopkeeper, to a customer
- Time: 53.34 to 57.54 seconds
- Urdu: اچھا ہاں، مل جائے گا، کیوں نہیں؟ کب آئیں گی آپ لینے؟
- Devanagari: अच्छा हाँ, मिल जाएगा, क्यों नहीं? कब आएँगी आप लेने?
- Roman: achha haan, mil jaayega, kyon nahin? kab aayengi aap lene?
- English: Yes, you'll get them, why not? When will you come for them?
- Verdict:

#### Said just before line 3

Recording xce2faeb525, "Heels, or flat sandals?", pack `lucknow-2-2` (Lucknow)

- Time: 48.83 to 52.93 seconds
- Urdu: مجھے ایک چپل چاہیے، اور ایک سینڈل چاہیے، اور ایک شوز چاہیے۔
- Devanagari: मुझे एक चप्पल चाहिए, और एक सैंडल चाहिए, और एक शूज़ चाहिए।
- Roman: mujhe ek chappal chaahiye, aur ek sandal chaahiye, aur ek shoes chaahiye.
- English: I want a pair of slippers, a pair of sandals and a pair of shoes.
- Verdict:

#### Line 4

Recording xb22d8b87ef, "Leaving college when Papa moves", pack `madhya-pradesh-hindi-calls-5` (Madhya Pradesh)

- Who: A teacher, to a student
- Time: 74.95 to 78.05 seconds
- Urdu: چلو بیٹا، دیکھتے ہیں، دیکھنا پڑے گا۔
- Devanagari: चलो बेटा, देखते हैं, देखना पड़ेगा।
- Roman: chalo beta, dekhte hain, dekhna padega.
- English: All right, child, let's see, we'll have to see.
- Verdict:

#### Line 5

Recording x27b3e5b0f7, "When and where can we meet?", pack `madhya-pradesh-hindi-easy-4` (Madhya Pradesh)

- Who: A shopkeeper, to a customer
- Time: 0.25 to 5.41 seconds
- Urdu: سر، بالکل سر، کریں گے سر۔ آپ ہمارے بڑے بھیا جیسے ہو، تو تھوڑا بہت تو دیکھ لیں گے ہم آپ کے لیے۔
- Devanagari: सर, बिल्कुल सर, करेंगे सर। आप हमारे बड़े भैया जैसे हो, तो थोड़ा-बहुत तो देख लेंगे हम आपके लिए।
- Roman: sir, bilkul sir, karenge sir. aap hamaare bade bhaiya jaise ho, to thoda-bahut to dekh lenge hum aapke liye.
- English: Sir, of course sir, we'll do it. You're like an elder brother to us, so we'll manage a little something for you.
- Verdict:

#### Line 6

Recording x0d4e5d9ff2, "Time off school for a wedding", pack `delhi` (Delhi)

- Who: A teacher, to a parent
- Time: 88.09 to 94.02 seconds
- Urdu: اچھا اچھا، چلو بہتر ہے۔ اگر آپ پورا کرا سکتی ہیں تو ٹھیک ہے، آپ لے لیجیے چھٹی۔
- Devanagari: अच्छा अच्छा, चलो बेहतर है। अगर आप पूरा करा सकती हैं तो ठीक है, आप ले लीजिए छुट्टी।
- Roman: achha achha, chalo behtar hai. agar aap poora kara sakti hain to theek hai, aap le leejiye chhutti.
- English: I see, very well then. If you can get it all finished, then fine, take the leave.
- Verdict:

#### Line 7

Recording xf9e58107d6, "Where to hand over the parcel", pack `madhya-pradesh-hindi-calls-5` (Madhya Pradesh)

- Who: A delivery man, to a customer
- Time: 90.00 to 95.92 seconds
- Urdu: ٹھیک ہے، تو آپ چارج دینے کے لیے ویسے ریڈی ہیں تو میں آ جاتا ہوں پھر۔ میرے کو کوئی اشو نہیں آنے میں۔
- Devanagari: ठीक है, तो आप चार्ज देने के लिए वैसे रेडी हैं तो मैं आ जाता हूँ फिर। मेरे को कोई इशू नहीं आने में।
- Roman: theek hai, to aap charge dene ke liye waise ready hain to main aa jaata hoon phir. mere ko koi issue nahin aane mein.
- English: All right, if you're ready to pay the charge then I'll come. I've no problem with coming.
- Verdict:

#### Said just before line 7

Recording xf9e58107d6, "Where to hand over the parcel", pack `madhya-pradesh-hindi-calls-5` (Madhya Pradesh)

- Time: 87.47 to 89.81 seconds
- Urdu: ہاں، تو تھوڑا بہت چارج لے لینا۔
- Devanagari: हाँ, तो थोड़ा बहुत चार्ज ले लेना।
- Roman: haan, to thoda bahut charge le lena.
- English: Yes, so take a small charge.
- Verdict:

#### Line 8

Recording xc79c51c2ae, "The medicine isn't helping", pack `lucknow` (Lucknow)

- Who: A doctor, to a patient
- Time: 59.39 to 62.63 seconds
- Urdu: کوئی بات نہیں، کل ہی آپ آ جائیے، جیسی آپ کی مرضی ہو۔
- Devanagari: कोई बात नहीं, कल ही आप आ जाइए, जैसी आपकी मर्ज़ी हो।
- Roman: koi baat nahin, kal hi aap aa jaaiye, jaisi aapki marzi ho.
- English: Never mind, come tomorrow, just as you like.
- Verdict:

#### Said just before line 8

Recording xc79c51c2ae, "The medicine isn't helping", pack `lucknow` (Lucknow)

- Time: 51.82 to 58.61 seconds
- Urdu: تو اس وقت تو ابھی ہم نہیں آ سکتے ہیں۔ کل پانچ بجے ہوگا تو صبح میں آ جائیں گے۔
- Devanagari: तो इस वक़्त तो अभी हम नहीं आ सकते हैं। कल पाँच बजे होगा तो सुबह में आ जाएँगे।
- Roman: to is waqt to abhi hum nahin aa sakte hain. kal paanch baje hoga to subah mein aa jaayenge.
- English: Well, we can't come right now. If it's open at five tomorrow, we'll come in the morning.
- Verdict:

### Turning it down (set `refuse`)

#### Line 1

Recording xb22d8b87ef, "Leaving college when Papa moves", pack `madhya-pradesh-hindi-calls-5` (Madhya Pradesh)

- Who: A student, to a teacher
- Time: 43.01 to 46.42 seconds
- Urdu: نہیں رک سکتی میم، کیونکہ ہمیں پاپا کے ساتھ ہی جانا پڑے گا۔
- Devanagari: नहीं रुक सकती मैम, क्योंकि हमें पापा के साथ ही जाना पड़ेगा।
- Roman: nahin ruk sakti ma'am, kyonki humein papa ke saath hi jaana padega.
- English: She can't stay, ma'am, because we'll have to go with Papa.
- Verdict:

#### Said just before line 1

Recording xb22d8b87ef, "Leaving college when Papa moves", pack `madhya-pradesh-hindi-calls-5` (Madhya Pradesh)

- Time: 35.40 to 43.04 seconds
- Urdu: کیا مینیج نہیں ہو سکتا ہے کہ تم یہیں رک جاؤ؟ کیا تمہاری ممی یہاں پہ نہیں رک سکتی ہیں؟
- Devanagari: क्या मैनेज नहीं हो सकता है कि तुम यहीं रुक जाओ? क्या तुम्हारी मम्मी यहाँ पे नहीं रुक सकती हैं?
- Roman: kya manage nahin ho sakta hai ki tum yahin ruk jaao? kya tumhaari mummy yahaan pe nahin ruk sakti hain?
- English: Couldn't you manage to stay on here? Couldn't your mum stay here?
- Verdict:

#### Line 2

Recording x5a51707fdc, "Tiger park trip clashes with exams", pack `uttar-pradesh-hindi-calls-5` (Uttar Pradesh)

- Who: The head teacher, to a parent
- Time: 67.81 to 69.85 seconds
- Urdu: نہیں میم، ایسا نہیں ہو سکتا ہے نا۔
- Devanagari: नहीं मैम, ऐसा नहीं हो सकता है ना।
- Roman: nahin ma'am, aisa nahin ho sakta hai na.
- English: No ma'am, that can't be done, you see.
- Verdict:

#### Said just before line 2

Recording x5a51707fdc, "Tiger park trip clashes with exams", pack `uttar-pradesh-hindi-calls-5` (Uttar Pradesh)

- Time: 64.09 to 67.23 seconds
- Urdu: تو میم، آپ کچھ، مطلب، دیکھ کر کے ایڈجسٹ کر لیجیے۔
- Devanagari: तो मैम, आप कुछ, मतलब, देख करके एडजस्ट कर लीजिए।
- Roman: to ma'am, aap kuchh, matlab, dekh karke adjust kar leejiye.
- English: Then ma'am, please see if you can, I mean, adjust something.
- Verdict:

#### Line 3

Recording x71f9df842e, "Skipping school to see tigers", pack `uttar-pradesh` (Uttar Pradesh)

- Who: The head teacher, to a parent
- Time: 29.15 to 35.17 seconds
- Urdu: چھٹی تو ابھی نہیں دے پاؤں گا آپ کو۔ ابھی تو پڑھائی چل رہی ہے، چھٹی کیسے دے پاؤں گا آپ کو؟
- Devanagari: छुट्टी तो अभी नहीं दे पाऊँगा आपको। अभी तो पढ़ाई चल रही है, छुट्टी कैसे दे पाऊँगा आपको?
- Roman: chhutti to abhi nahin de paaoonga aapko. abhi to padhaai chal rahi hai, chhutti kaise de paaoonga aapko?
- English: I won't be able to give you leave just now. Lessons are going on, so how could I give you leave?
- Verdict:

#### Said just before line 3

Recording x71f9df842e, "Skipping school to see tigers", pack `uttar-pradesh` (Uttar Pradesh)

- Time: 23.96 to 27.87 seconds
- Urdu: تو بچوں، جی، بچوں کی مجھے چار دن کی چھٹی چاہیے تھا سر۔
- Devanagari: तो बच्चों, जी, बच्चों की मुझे चार दिन की छुट्टी चाहिए था सर।
- Roman: to bachchon, ji, bachchon ki mujhe chaar din ki chhutti chaahiye tha sir.
- English: So the children, yes, I wanted four days' leave for the children, sir.
- Verdict:

#### Line 4

Recording x3836275ba3, "Not even one day off school", pack `uttar-pradesh-hindi-calls-5` (Uttar Pradesh)

- Who: A teacher, to a parent
- Time: 18.11 to 20.55 seconds
- Urdu: نہیں، ایک دن کا بھی چھٹی نہیں مل پائے گا۔
- Devanagari: नहीं, एक दिन का भी छुट्टी नहीं मिल पाएगा।
- Roman: nahin, ek din ka bhi chhutti nahin mil paayega.
- English: No, not even one day's leave is possible. (the standard is "ek din ki bhi chhutti nahin mil paayegi")
- Verdict:

#### Said just before line 4

Recording x3836275ba3, "Not even one day off school", pack `uttar-pradesh-hindi-calls-5` (Uttar Pradesh)

- Time: 13.21 to 17.60 seconds
- Urdu: تو سر، اگر ہو سکتا ہے تو دے دیجیے، مطلب دو دن کا ہی دے دیجیے پھر۔
- Devanagari: तो सर, अगर हो सकता है तो दे दीजिए, मतलब दो दिन का ही दे दीजिए फिर।
- Roman: to sir, agar ho sakta hai to de deejiye, matlab do din ka hi de deejiye phir.
- English: Then sir, if it's possible please give it, I mean just two days then.
- Verdict:

#### Line 5

Recording x83a47f7520, "What do make-up and facials cost?", pack `lucknow` (Lucknow)

- Who: A beautician, to a customer
- Time: 89.53 to 92.77 seconds
- Urdu: نہیں میم، نہیں ہو پائے گا، کیونکہ میرے سب بک ہیں نا۔
- Devanagari: नहीं मैम, नहीं हो पाएगा, क्योंकि मेरे सब बुक हैं ना।
- Roman: nahin ma'am, nahin ho paayega, kyonki mere sab book hain na.
- English: No ma'am, it won't be possible, because all mine are booked, you see.
- Verdict:

#### Said just before line 5

Recording x83a47f7520, "What do make-up and facials cost?", pack `lucknow` (Lucknow)

- Time: 84.22 to 87.81 seconds
- Urdu: اب اگر ضرورت ہمیں آج ہے، پارٹی میں آج جانا ہے تو؟
- Devanagari: अब अगर ज़रूरत हमें आज है, पार्टी में आज जाना है तो?
- Roman: ab agar zaroorat humein aaj hai, party mein aaj jaana hai to?
- English: But what if we need it today, if the party is today?
- Verdict:

#### Line 6

Recording x330b2401e3, "We've run out of gas", pack `uttar-pradesh` (Uttar Pradesh)

- Who: The man who brings the gas, to a customer
- Time: 16.57 to 21.06 seconds
- Urdu: جی، پہنچا تو سکتے ہیں، پر ابھی ٹائم لگے گا اب آپ کے گھر آنے کے لیے ہمیں۔
- Devanagari: जी, पहुँचा तो सकते हैं, पर अभी टाइम लगेगा अब आपके घर आने के लिए हमें।
- Roman: ji, pahuncha to sakte hain, par abhi time lagega ab aapke ghar aane ke liye humein.
- English: Yes, we can bring it, but it'll take us time now to get to your house.
- Verdict:

#### Said just before line 6

Recording x330b2401e3, "We've run out of gas", pack `uttar-pradesh` (Uttar Pradesh)

- Time: 14.17 to 15.97 seconds
- Urdu: گیس لا کے پہنچا سکتے ہیں؟
- Devanagari: गैस ला के पहुँचा सकते हैं?
- Roman: gas la ke pahuncha sakte hain?
- English: Can you bring the gas over?
- Verdict:

#### Line 7

Recording xf28bdc7b78, "A birthday cake with no eggs", pack `uttar-pradesh-hindi` (Uttar Pradesh)

- Who: A baker, to a customer
- Time: 171.44 to 177.40 seconds
- Urdu: دو سو گرام گجھیا نہیں مل پائے گا۔ کم سے کم آپ کو ایک کلو دینا ہوگا۔
- Devanagari: दो सौ ग्राम गुझिया नहीं मिल पाएगा। कम से कम आपको एक किलो देना होगा।
- Roman: do sau gram gujhiya nahin mil paayega. kam se kam aapko ek kilo dena hoga.
- English: Two hundred grams of gujhiya isn't possible. We'd have to give you at least a kilo.
- Verdict:

#### Said just before line 7

Recording xf28bdc7b78, "A birthday cake with no eggs", pack `uttar-pradesh-hindi` (Uttar Pradesh)

- Time: 169.98 to 171.59 seconds
- Urdu: دو سو گرام گجھیا۔
- Devanagari: दो सौ ग्राम गुझिया।
- Roman: do sau gram gujhiya.
- English: Two hundred grams of gujhiya.
- Verdict:

### Saying sorry (set `sorry`)

#### Line 1

Recording x1003504a2b, "Not allowed in the exam", pack `delhi` (Delhi)

- Who: A student, to the head teacher
- Time: 111.54 to 114.87 seconds
- Urdu: جی جی، بالکل، آئندہ ایسی غلطی نہیں ہوگی۔
- Devanagari: जी जी, बिल्कुल, आइंदा ऐसी ग़लती नहीं होगी।
- Roman: ji ji, bilkul, aainda aisi ghalti nahin hogi.
- English: Yes, yes, certainly, I won't make that mistake again.
- Verdict:

#### Line 2

Recording x694a6baed5, "Broken bicycle, missed days at work", pack `uttar-pradesh-hindi-calls-5` (Uttar Pradesh)

- Who: A worker, to the boss
- Time: 5.82 to 8.87 seconds
- Urdu: سر، سائیکل خراب تھی، اس لیے آ نہیں پائے۔
- Devanagari: सर, साइकिल ख़राब थी, इसलिए आ नहीं पाए।
- Roman: sir, cycle kharaab thi, isliye aa nahin paaye.
- English: Sir, my bicycle was broken, so I couldn't come.
- Verdict:

#### Said just before line 2

Recording x694a6baed5, "Broken bicycle, missed days at work", pack `uttar-pradesh-hindi-calls-5` (Uttar Pradesh)

- Time: 1.59 to 4.87 seconds
- Urdu: بولنا ہے کہ، مطلب، اتنا دن آتے کیوں نہیں ہو؟ کہاں گئے تھے اتنے دن؟
- Devanagari: बोलना है कि, मतलब, इतना दिन आते क्यों नहीं हो? कहाँ गए थे इतने दिन?
- Roman: bolna hai ki, matlab, itna din aate kyon nahin ho? kahaan gaye the itne din?
- English: What I want to say is, I mean, why haven't you come for so long? Where were you all these days?
- Verdict:

#### Line 3

Recording xe09ab9f642, "No water for days", pack `uttar-pradesh-hindi` (Uttar Pradesh)

- Who: The water office, to a customer
- Time: 146.50 to 149.06 seconds
- Urdu: ٹھیک ہے میم، سوری میم، ابھی ہم کروا دے
- Devanagari: ठीक है मैम, सॉरी मैम, अभी हम करवा दे
- Roman: theek hai ma'am, sorry ma'am, abhi hum karwa de
- English: All right ma'am, sorry ma'am, we'll get it done now...
- Verdict:

#### Line 4

Recording x26dd88a23f, "This tea is terrible!", pack `uttar-pradesh-hindi` (Uttar Pradesh)

- Who: A tea seller, to a customer
- Time: 104.31 to 109.03 seconds
- Urdu: ٹھیک ہے میڈم، ہاں، سوری۔ ہم آپ کو دوسری چائے بنا کر دے رہے ہیں، اچھی سی، اچھی چائے۔
- Devanagari: ठीक है मैडम, हाँ, सॉरी। हम आपको दूसरी चाय बनाकर दे रहे हैं, अच्छी सी, अच्छी चाय।
- Roman: theek hai madam, haan, sorry. hum aapko doosri chaay banaakar de rahe hain, achhi si, achhi chaay.
- English: All right madam, yes, sorry. We're making you another tea, a nice one, a good tea.
- Verdict:

#### Said just before line 4

Recording x26dd88a23f, "This tea is terrible!", pack `uttar-pradesh-hindi` (Uttar Pradesh)

- Time: 102.11 to 103.62 seconds
- Urdu: چائے ٹھیک نہیں ہے آپ کی۔
- Devanagari: चाय ठीक नहीं है आपकी।
- Roman: chaay theek nahin hai aapki.
- English: Your tea isn't right.
- Verdict:

#### Line 5

Recording xb915308e9f, "Bargaining at the computer shop", pack `delhi-easy-4` (Delhi)

- Who: A shopkeeper, to a customer
- Time: 0.25 to 4.45 seconds
- Urdu: نہیں سر، میں آپ سے معافی چاہوں گا سر، یہ کمپنی کی اپنی پالیسی ہوتی ہے۔
- Devanagari: नहीं सर, मैं आपसे माफ़ी चाहूँगा सर, यह कंपनी की अपनी पॉलिसी होती है।
- Roman: nahin sir, main aapse maafi chaahoonga sir, yeh company ki apni policy hoti hai.
- English: No sir, I must beg your pardon, sir, this is the company's own policy.
- Verdict:

#### Line 6

Recording x525ba49da8, "You left my car dirty", pack `bihar` (Bihar)

- Who: A car washer, to a customer
- Time: 47.29 to 53.02 seconds
- Urdu: اچھا، اچھا سے آئیے گا نا، ٹھیک سے ایک بار دھل جائے گا۔ لڑکن غلطی تو کیا ہے۔
- Devanagari: अच्छा, अच्छा से आइएगा ना, ठीक से एक बार धुल जाएगा। लड़कन ग़लती तो किया है।
- Roman: achha, achha se aaiyega na, theek se ek baar dhul jaayega. ladkan ghalti to kiya hai.
- English: All right, do come, it'll get one proper wash. The boys did make a mistake. (said this way in Bihar)
- Verdict:

#### Line 7

Recording x83cb50a961, "Why wasn't it finished?", pack `rajasthan-hindi-easy-4` (Rajasthan)

- Who: Someone late with their work, to the person waiting for it
- Time: 2.45 to 7.61 seconds
- Urdu: ارے، وہ ایسے ہی بیچ میں کوئی پریشانی آ گئی تھی، تو اس وجہ سے نہیں ہو پایا پورا۔
- Devanagari: अरे, वह ऐसे ही बीच में कोई परेशानी आ गई थी, तो उस वजह से नहीं हो पाया पूरा।
- Roman: are, woh aise hi beech mein koi pareshaani aa gayi thi, to us wajah se nahin ho paaya poora.
- English: Oh, some trouble just came up in the middle, so that's why it couldn't be finished.
- Verdict:

#### Said just before line 7

Recording x83cb50a961, "Why wasn't it finished?", pack `rajasthan-hindi-easy-4` (Rajasthan)

- Time: 0.25 to 1.60 seconds
- Urdu: اب تک کیا کر رہے تھے آپ؟
- Devanagari: अब तक क्या कर रहे थे आप?
- Roman: ab tak kya kar rahe the aap?
- English: What were you doing until now?
- Verdict:

### Giving your word (set `promise`)

#### Line 1

Recording x95b71492ed, "Two days off without telling me", pack `uttar-pradesh-3-1` (Uttar Pradesh)

- Who: A cleaner, to the boss
- Time: 109.50 to 111.68 seconds
- Urdu: ٹھیک ہے، ان شاء اللہ میں آئندہ خیال رکھوں گا۔
- Devanagari: ठीक है, इंशा अल्लाह मैं आइंदा ख़याल रखूँगा।
- Roman: theek hai, insha Allah main aainda khayaal rakhoonga.
- English: All right, God willing I'll be careful from now on.
- Verdict:

#### Line 2

Recording xce2faeb525, "Heels, or flat sandals?", pack `lucknow-2-2` (Lucknow)

- Who: A customer, to a shopkeeper
- Time: 112.09 to 114.47 seconds
- Urdu: نہیں نہیں، میں کل پکا ضرور آؤں گی۔
- Devanagari: नहीं नहीं, मैं कल पक्का ज़रूर आऊँगी।
- Roman: nahin nahin, main kal pakka zaroor aaoongi.
- English: No, no, I'll definitely come tomorrow, for sure.
- Verdict:

#### Said just before line 2

Recording xce2faeb525, "Heels, or flat sandals?", pack `lucknow-2-2` (Lucknow)

- Time: 104.89 to 110.82 seconds
- Urdu: نہیں نہیں، پھر دیکھ لیجیے، کیا پتہ پھر یہاں پہ کنفیوز ہو جائیں گی۔ ویسے بتا دیں گے تو پھر کیا پتہ آپ نہ آ پائیں تو۔
- Devanagari: नहीं नहीं, फिर देख लीजिए, क्या पता फिर यहाँ पे कन्फ़्यूज़ हो जाएँगी। वैसे बता देंगे तो फिर क्या पता आप न आ पाईं तो।
- Roman: nahin nahin, phir dekh leejiye, kya pata phir yahaan pe confuse ho jaayengi. waise bata denge to phir kya pata aap na aa paayin to.
- English: No, no, look at them then, who knows, you may get confused here. And if we tell you now, who knows, you might not make it.
- Verdict:

#### Line 3

Recording x26dd88a23f, "This tea is terrible!", pack `uttar-pradesh-hindi` (Uttar Pradesh)

- Who: A tea seller, to a customer
- Time: 177.66 to 180.61 seconds
- Urdu: بس میڈم، پانچ منٹ کے اندر آپ کو چائے مل جائے گی۔
- Devanagari: बस मैडम, पाँच मिनट के अंदर आपको चाय मिल जाएगी।
- Roman: bas madam, paanch minute ke andar aapko chaay mil jaayegi.
- English: Just a moment madam, you'll have your tea within five minutes.
- Verdict:

#### Line 4

Recording x694a6baed5, "Broken bicycle, missed days at work", pack `uttar-pradesh-hindi-calls-5` (Uttar Pradesh)

- Who: A worker, to the boss
- Time: 135.42 to 139.04 seconds
- Urdu: کل سر، نو، نو بجے، نو بجے صبح میں پہنچ جائیں گے ہم۔
- Devanagari: कल सर, नौ, नौ बजे, नौ बजे सुबह में पहुँच जाएँगे हम।
- Roman: kal sir, nau, nau baje, nau baje subah mein pahunch jaayenge hum.
- English: Tomorrow, sir, nine, at nine, at nine in the morning I'll be there.
- Verdict:

#### Said just before line 4

Recording x694a6baed5, "Broken bicycle, missed days at work", pack `uttar-pradesh-hindi-calls-5` (Uttar Pradesh)

- Time: 132.71 to 134.72 seconds
- Urdu: کل، کل کب سے آؤ گے؟
- Devanagari: कल, कल कब से आओगे?
- Roman: kal, kal kab se aaoge?
- English: Tomorrow, from when will you come tomorrow?
- Verdict:

#### Line 5

Recording xe0bad9d41d, "Three shirts are missing", pack `bihar` (Bihar)

- Who: The laundry, to a customer
- Time: 143.84 to 146.69 seconds
- Urdu: ٹھیک ہے، ٹھیک ہے، آپ گھبرائیے نہیں، بتا دیں گے۔
- Devanagari: ठीक है, ठीक है, आप घबराइए नहीं, बता देंगे।
- Roman: theek hai, theek hai, aap ghabraaiye nahin, bata denge.
- English: All right, all right, don't worry, we'll let you know.
- Verdict:

#### Said just before line 5

Recording xe0bad9d41d, "Three shirts are missing", pack `bihar` (Bihar)

- Time: 139.07 to 141.54 seconds
- Urdu: ٹھیک ہے میم، بتا دیجیے گا۔
- Devanagari: ठीक है मैम, बता दीजिएगा।
- Roman: theek hai ma'am, bata deejiyega.
- English: All right ma'am, please do let me know.
- Verdict:

#### Line 6

Recording xe440704bec, "Basmati rice and home delivery", pack `uttar-pradesh-hindi-calls-5` (Uttar Pradesh)

- Who: A shopkeeper, to a customer
- Time: 15.41 to 22.92 seconds
- Urdu: میں، یہاں سب ایک دم اچھی چیز ملتی ہے، برانڈڈ چیز ملتی ہے۔ کوئی بھی چیز میں اگر آپ کو ملاوٹ ملی تو ترنت میرا نام بدل دینا۔
- Devanagari: मैं, यहाँ सब एकदम अच्छी चीज़ मिलती है, ब्रांडेड चीज़ मिलती है। कोई भी चीज़ में अगर आपको मिलावट मिली तो तुरंत मेरा नाम बदल देना।
- Roman: main, yahaan sab ekdam achhi cheez milti hai, branded cheez milti hai. koi bhi cheez mein agar aapko milaawat mili to turant mera naam badal dena.
- English: Everything you get here is really good, all branded. If you find anything mixed in with any of it, you can change my name on the spot.
- Verdict:

#### Line 7

Recording x516b82232b, "Strange noise from the front wheel", pack `uttar-pradesh-calls-5` (Uttar Pradesh)

- Who: A mechanic, to a customer
- Time: 125.82 to 129.73 seconds
- Urdu: پریشان، پریشان نہ ہوں آپ، بالکل صحیح کام ہوگا۔
- Devanagari: परेशान, परेशान न हों आप, बिल्कुल सही काम होगा।
- Roman: pareshaan, pareshaan na hon aap, bilkul sahi kaam hoga.
- English: Don't, don't worry, the job will be done just right.
- Verdict:

#### Said just before line 7

Recording x516b82232b, "Strange noise from the front wheel", pack `uttar-pradesh-calls-5` (Uttar Pradesh)

- Time: 120.83 to 125.50 seconds
- Urdu: لمبا سفر ہے صاحب، لمبا سفر ہے میرا۔ بیچ میں دقت نہ آئے کچھ بھی۔
- Devanagari: लंबा सफ़र है साहब, लंबा सफ़र है मेरा। बीच में दिक़्क़त न आए कुछ भी।
- Roman: lamba safar hai saahab, lamba safar hai mera. beech mein diqqat na aaye kuchh bhi.
- English: It's a long journey, sir, I have a long journey. I don't want any trouble on the way.
- Verdict:

#### Line 8

Recording xd82fc26b33, "Transfer certificate needed by tomorrow", pack `uttar-pradesh-calls-5` (Uttar Pradesh)

- Who: The head teacher, to a student
- Time: 24.23 to 30.13 seconds
- Urdu: ہاں بتائیے، اگر ہمارے حق میں ہوگا تو ہم ضرور آپ کی پرابلم سالو کر لیں گے، ان شاء اللہ۔
- Devanagari: हाँ बताइए, अगर हमारे हक़ में होगा तो हम ज़रूर आपकी प्रॉब्लम सॉल्व कर लेंगे, इंशा अल्लाह।
- Roman: haan bataaiye, agar hamaare haq mein hoga to hum zaroor aapki problem solve kar lenge, insha Allah.
- English: Yes, tell me, if it's in our power we'll certainly solve your problem, God willing.
- Verdict:

#### Said just before line 8

Recording xd82fc26b33, "Transfer certificate needed by tomorrow", pack `uttar-pradesh-calls-5` (Uttar Pradesh)

- Time: 19.69 to 23.22 seconds
- Urdu: میم، مجھے ایک پرابلم ہو گئی ہے جو آپ پلیز سالو کر دیں۔
- Devanagari: मैम, मुझे एक प्रॉब्लम हो गई है जो आप प्लीज़ सॉल्व कर दें।
- Roman: ma'am, mujhe ek problem ho gayi hai jo aap please solve kar den.
- English: Ma'am, I have a problem, please could you solve it.
- Verdict:

## Ten real lines

### One thing, then another (set `karke`)

#### Line 1

Recording x63e75273fc, "On the phone to a cricketer", pack `uttar-pradesh-hindi` (Uttar Pradesh)

- Time: 84.06 to 86.82 seconds
- Urdu: ٹھیک ہے، آپ سے مل کر بہت ہی اچھا لگا۔
- Devanagari: ठीक है, आपसे मिल कर बहुत ही अच्छा लगा।
- Roman: theek hai, aapse mil kar bahut hi achha laga.
- English: All right, it was very nice meeting you.
- Verdict:

#### Line 2

Recording x1218df341f, "See the work, then the rate", pack `uttar-pradesh-hindi-easy-4` (Uttar Pradesh)

- Time: 0.25 to 4.16 seconds
- Urdu: ٹھیک ہے بھیا، آپ آ کر میرے گھر آفس میں دیکھ لیجیے ایک بار۔
- Devanagari: ठीक है भैया, आप आ कर मेरे घर ऑफ़िस में देख लीजिए एक बार।
- Roman: theek hai bhaiya, aap aa kar mere ghar office mein dekh leejiye ek baar.
- English: All right, brother, come to my home office and have a look some time.
- Verdict:

#### Line 3

Recording x35a161ff59, "Bulk pens, scissors and tape", pack `uttar-pradesh-hindi-calls-5` (Uttar Pradesh)

- Time: 103.26 to 107.07 seconds
- Urdu: سر، آپ ایک بار ٹوٹل بل کر کے بتائیے، پھر ہم سر آپ کو بتاتے ہیں۔
- Devanagari: सर, आप एक बार टोटल बिल कर के बताइए, फिर हम सर आपको बताते हैं।
- Roman: sir, aap ek baar total bill kar ke bataaiye, phir hum sir aapko bataate hain.
- English: Sir, add up the whole bill and tell me, and then I'll let you know, sir.
- Verdict:

#### Line 4

Recording x32a3b3099f, "Bring the clothes to my shop", pack `uttar-pradesh-easy-4` (Uttar Pradesh)

- Time: 4.86 to 8.10 seconds
- Urdu: ہاں، ٹھیک ہے، میری دکان پہ آئیے آپ کپڑے لے کے۔
- Devanagari: हाँ, ठीक है, मेरी दुकान पे आइए आप कपड़े ले के।
- Roman: haan, theek hai, meri dukaan pe aaiye aap kapde le ke.
- English: Yes, all right, bring the clothes and come to my shop.
- Verdict:

#### Line 5

Recording x6969939673, "A bouquet of jasmine", pack `uttar-pradesh` (Uttar Pradesh)

- Time: 69.85 to 73.47 seconds
- Urdu: جی، ٹھیک ہے، تو سر، پیسہ آپ آ کر دیں گے یا آن لائن پے کریں گے؟
- Devanagari: जी, ठीक है, तो सर, पैसा आप आ कर देंगे या ऑनलाइन पे करेंगे?
- Roman: ji, theek hai, to sir, paisa aap aa kar denge ya online pay karenge?
- English: Yes, fine. So sir, will you come and give the money, or pay online?
- Verdict:

#### Line 6

Recording x16bc1500e4, "Making vegetables and dal at home", pack `uttar-pradesh-hindi-easy-4` (Uttar Pradesh)

- Time: 0.25 to 3.11 seconds
- Urdu: مسالہ ڈال کر کے اس کی بھی سبزی بنا لیتی ہوں۔
- Devanagari: मसाला डाल कर के उसकी भी सब्ज़ी बना लेती हूँ।
- Roman: masaala daal kar ke uski bhi sabzi bana leti hoon.
- English: I put in spices and make a dish out of that too. (a woman speaking)
- Verdict:

#### Line 7

Recording xc7457103a2, "A live wire at home", pack `bihar` (Bihar)

- Time: 128.06 to 130.63 seconds
- Urdu: ہاں، تو وہ دیکھ کے پھر بتائیں گے نا۔
- Devanagari: हाँ, तो वह देख के फिर बताएँगे ना।
- Roman: haan, to woh dekh ke phir bataayenge na.
- English: Yes, so we'll look at it and then tell you.
- Verdict:

#### Line 8

Recording xaafa6f5fef, "Which friend wanted his tax done?", pack `uttar-pradesh` (Uttar Pradesh)

- Time: 23.48 to 27.59 seconds
- Urdu: ٹھیک ہے، میں اس سے پوچھ کے آپ کی دکان پہ آ جاؤں، آپ کی شاپ پہ آ جاؤں گا میں۔
- Devanagari: ठीक है, मैं उससे पूछ के आपकी दुकान पे आ जाऊँ, आपकी शॉप पे आ जाऊँगा मैं।
- Roman: theek hai, main usse poochh ke aapki dukaan pe aa jaaoon, aapki shop pe aa jaaoonga main.
- English: All right, I'll ask them and then come to your shop. (a man speaking)
- Verdict:

#### Line 9

Recording x99e258f8c1, "Climbing hills in Shimla", pack `lucknow-2-2` (Lucknow)

- Time: 96.92 to 102.90 seconds
- Urdu: بہت مزہ آیا، پھر ہم لوگ وہاں شملہ سے گھوم کر کے واپس اپنے گھر آ گئے۔
- Devanagari: बहुत मज़ा आया, फिर हम लोग वहाँ शिमला से घूम कर के वापस अपने घर आ गए।
- Roman: bahut maza aaya, phir hum log wahaan Shimla se ghoom kar ke waapas apne ghar aa gaye.
- English: It was great fun. Then we finished our trip to Shimla and came back home.
- Verdict:

#### Line 10

Recording x6b2f522307, "Good and bad sides of TV", pack `hyderabad` (Hyderabad)

- Time: 90.39 to 93.21 seconds
- Urdu: سب ساتھ بیٹھ کر ٹیلی ویژن دیکھتے ہیں۔
- Devanagari: सब साथ बैठ कर टेलीविज़न देखते हैं।
- Roman: sab saath baith kar television dekhte hain.
- English: Everyone sits together and watches television.
- Verdict:

### Which one, and who (set `waala`)

#### Line 1

Recording x853ff6b1fa, "Buying fish for curry and frying", pack `bihar-easy-4` (Bihar)

- Time: 0.25 to 3.52 seconds
- Urdu: ہیلو سر، مچھلی والے سے بات ہو رہی ہے؟
- Devanagari: हैलो सर, मछली वाले से बात हो रही है?
- Roman: hello sir, machhli waale se baat ho rahi hai?
- English: Hello sir, am I speaking to the fish seller?
- Verdict:

#### Line 2

Recording x46e245f252, "Pink sari at a fixed price", pack `uttar-pradesh-hindi-calls-5` (Uttar Pradesh)

- Time: 53.93 to 55.89 seconds
- Urdu: پنک والی ساڑی چار سو کی ہے۔
- Devanagari: पिंक वाली साड़ी चार सौ की है।
- Roman: pink waali saadi chaar sau ki hai.
- English: The pink sari is four hundred.
- Verdict:

#### Said just before line 2

Recording x46e245f252, "Pink sari at a fixed price", pack `uttar-pradesh-hindi-calls-5` (Uttar Pradesh)

- Time: 48.08 to 52.09 seconds
- Urdu: ہاں، تو ہم کو مطلب پنک والی ساڑی، کتنے کی ہے؟
- Devanagari: हाँ, तो हम को मतलब पिंक वाली साड़ी, कितने की है?
- Roman: haan, to hum ko matlab pink waali saadi, kitne ki hai?
- English: Yes, so I, I mean the pink sari, how much is it?
- Verdict:

#### Line 3

Recording xba26bf64e6, "Lunch for five people", pack `uttar-pradesh` (Uttar Pradesh)

- Time: 118.36 to 120.23 seconds
- Urdu: اس میں ڈیڑھ سو والی پلیٹ بھی ہے۔
- Devanagari: इसमें डेढ़ सौ वाली प्लेट भी है।
- Roman: ismein dedh sau waali plate bhi hai.
- English: There's a plate for a hundred and fifty too.
- Verdict:

#### Line 4

Recording x92b7bf513b, "Fruit packed and sent home", pack `uttar-pradesh` (Uttar Pradesh)

- Time: 27.03 to 29.51 seconds
- Urdu: ٹھیک، ٹھیک، تو ہم آپ کا پینتالیس والا پیک کر دیں؟
- Devanagari: ठीक, ठीक, तो हम आपका पैंतालीस वाला पैक कर दें?
- Roman: theek, theek, to hum aapka paintaalees waala pack kar den?
- English: Fine, fine, so shall we pack the forty-five rupee one for you?
- Verdict:

#### Line 5

Recording x525ba49da8, "You left my car dirty", pack `bihar` (Bihar)

- Time: 8.79 to 12.80 seconds
- Urdu: جی، الحمد للہ، کیا آپ کار دھونے والے بول رہے ہیں؟
- Devanagari: जी, अलहम्दुलिल्लाह, क्या आप कार धोने वाले बोल रहे हैं?
- Roman: ji, alhamdulillah, kya aap car dhone waale bol rahe hain?
- English: Yes, thank God. Is this the car wash speaking?
- Verdict:

#### Line 6

Recording x8250b3c0e3, "You said ten minutes", pack `uttar-pradesh-easy-4` (Uttar Pradesh)

- Time: 6.59 to 9.06 seconds
- Urdu: نہیں، ہمارے وہاں کوئی نہیں ہے لینے آنے والا۔
- Devanagari: नहीं, हमारे वहाँ कोई नहीं है लेने आने वाला।
- Roman: nahin, hamaare wahaan koi nahin hai lene aane waala.
- English: No, there's nobody at our place who could come and get it.
- Verdict:

#### Line 7

Recording x43d0dc1e77, "Cranes on the lake", pack `uttar-pradesh-hindi` (Uttar Pradesh)

- Time: 75.90 to 78.85 seconds
- Urdu: ہم لوگ تو دیہات میں رہنے والے ہیں۔
- Devanagari: हम लोग तो देहात में रहने वाले हैं।
- Roman: hum log to dehaat mein rehne waale hain.
- English: We're country people.
- Verdict:

#### Line 8

Recording x7242f9664f, "Talking to students from abroad", pack `uttar-pradesh-3-1` (Uttar Pradesh)

- Time: 0.25 to 5.31 seconds
- Urdu: میں علی گڑھ شہر کی رہنے والی ہوں، اور میرے شہر میں بہت سارے لوگ آتے ہیں۔
- Devanagari: मैं अलीगढ़ शहर की रहने वाली हूँ, और मेरे शहर में बहुत सारे लोग आते हैं।
- Roman: main Aligarh shehr ki rehne waali hoon, aur mere shehr mein bahut saare log aate hain.
- English: I'm from the city of Aligarh, and lots of people come to my city. (a woman speaking)
- Verdict:

#### Line 9

Recording xa7de9ed5ed, "When was the delivery due?", pack `rajasthan-hindi-easy-4` (Rajasthan)

- Time: 7.83 to 9.15 seconds
- Urdu: آج ہونے والا تھا۔
- Devanagari: आज होने वाला था।
- Roman: aaj hone waala tha.
- English: It was going to happen today.
- Verdict:

#### Line 10

Recording x6b2f522307, "Good and bad sides of TV", pack `hyderabad` (Hyderabad)

- Time: 129.08 to 130.98 seconds
- Urdu: جو کہ میں بتانے والی ہوں۔
- Devanagari: जो कि मैं बताने वाली हूँ।
- Roman: jo ki main bataane waali hoon.
- English: Which I'm about to tell you. (a woman speaking)
- Verdict:

### It takes, it seems, it feels (set `lagna`)

#### Line 1

Recording x1d9c2516ae, "I need to get there quickly", pack `madhya-pradesh-hindi-easy-4` (Madhya Pradesh)

- Time: 0.25 to 3.11 seconds
- Urdu: ہاں بھیا، کتنا سمے لگے گا یہاں سے جانے میں؟
- Devanagari: हाँ भैया, कितना समय लगेगा यहाँ से जाने में?
- Roman: haan bhaiya, kitna samay lagega yahaan se jaane mein?
- English: Yes, brother, how long will it take to go from here?
- Verdict:

#### Line 2

Recording x69d553220f, "I'll come in half an hour", pack `madhya-pradesh-hindi-easy-4` (Madhya Pradesh)

- Time: 10.52 to 12.03 seconds
- Urdu: میرے کو آدھا گھنٹہ لگ جائے گا۔
- Devanagari: मेरे को आधा घंटा लग जाएगा।
- Roman: mere ko aadha ghanta lag jaayega.
- English: It'll take me half an hour.
- Verdict:

#### Line 3

Recording x3418a4f862, "Design stitching costs extra", pack `uttar-pradesh-hindi-easy-4` (Uttar Pradesh)

- Time: 6.60 to 9.23 seconds
- Urdu: ہاں، اس کا الگ سے پیسہ لگتا ہے۔
- Devanagari: हाँ, उसका अलग से पैसा लगता है।
- Roman: haan, uska alag se paisa lagta hai.
- English: Yes, that costs extra.
- Verdict:

#### Line 4

Recording xe456ed7ee3, "It takes four or five days", pack `rajasthan-hindi-easy-4` (Rajasthan)

- Time: 5.24 to 8.61 seconds
- Urdu: ہاں، تین دن تو نہیں، چار پانچ دن تو کم سے کم لگتا ہی ہے۔
- Devanagari: हाँ, तीन दिन तो नहीं, चार पाँच दिन तो कम से कम लगता ही है।
- Roman: haan, teen din to nahin, chaar paanch din to kam se kam lagta hi hai.
- English: Well, not three days. It does take four or five days at least.
- Verdict:

#### Line 5

Recording xa3f61c8c68, "Two thousand rupees per person", pack `uttar-pradesh-easy-4` (Uttar Pradesh)

- Time: 6.76 to 11.55 seconds
- Urdu: سر، اس میں تو کچھ زیادہ مہنگا لگ رہا ہے، کار کا بتا دیں گے؟
- Devanagari: सर, इसमें तो कुछ ज़्यादा महँगा लग रहा है, कार का बता देंगे?
- Roman: sir, ismein to kuchh zyaada mehnga lag raha hai, car ka bata denge?
- English: Sir, this seems a bit too expensive. Could you tell me about a car?
- Verdict:

#### Line 6

Recording x68fdbc100c, "Flowers fall when you speak", pack `uttar-pradesh-3-1` (Uttar Pradesh)

- Time: 24.63 to 28.68 seconds
- Urdu: اردو میں شاعری بھی ہوتی ہے، جو کہ بہت پیاری لگتی ہے۔
- Devanagari: उर्दू में शायरी भी होती है, जो कि बहुत प्यारी लगती है।
- Roman: Urdu mein shaayari bhi hoti hai, jo ki bahut pyaari lagti hai.
- English: There's poetry in Urdu too, which sounds very lovely.
- Verdict:

#### Line 7

Recording xcadd3bbcaa, "Learning to sing takes practice", pack `uttar-pradesh-hindi-2` (Uttar Pradesh)

- Time: 230.27 to 232.83 seconds
- Urdu: ہمیں سننا اچھا لگتا ہے بھوجپوری گانا۔
- Devanagari: हमें सुनना अच्छा लगता है भोजपुरी गाना।
- Roman: humein sunna achha lagta hai Bhojpuri gaana.
- English: I like listening to Bhojpuri songs.
- Verdict:

#### Line 8

Recording xf92296ee43, "Scared of water and swimming", pack `delhi-easy-4` (Delhi)

- Time: 9.68 to 15.12 seconds
- Urdu: تو میرا بہت من کرتا تھا، پر مجھے ڈر لگتا تھا، کہیں میں ڈوب نہ جاؤں کہیں۔
- Devanagari: तो मेरा बहुत मन करता था, पर मुझे डर लगता था, कहीं मैं डूब न जाऊँ कहीं।
- Roman: to mera bahut man karta tha, par mujhe dar lagta tha, kahin main doob na jaaoon kahin.
- English: So I really wanted to, but I was afraid I might drown.
- Verdict:

#### Line 9

Recording x1440bae6b6, "I like it, book one", pack `delhi-easy-4` (Delhi)

- Time: 0.25 to 3.63 seconds
- Urdu: مجھے یہ اچھا لگا، تو آپ یہ ایک میرا بک کر دیجیے۔
- Devanagari: मुझे यह अच्छा लगा, तो आप यह एक मेरा बुक कर दीजिए।
- Roman: mujhe yeh achha laga, to aap yeh ek mera book kar deejiye.
- English: I like this one, so please book one for me.
- Verdict:

#### Line 10

Recording xef1d31c6bd, "New dishes during lockdown", pack `lucknow-2-2` (Lucknow)

- Time: 77.63 to 82.17 seconds
- Urdu: ہم نے انڈا رول بنایا، وہ بھی بہت ہی اچھا لگا۔
- Devanagari: हमने अंडा रोल बनाया, वह भी बहुत ही अच्छा लगा।
- Roman: humne anda roll banaaya, woh bhi bahut hi achha laga.
- English: I made egg rolls, and they were really good too.
- Verdict:

### Getting it, finding it (set `milna`)

#### Line 1

Recording x084cf23238, "My brother gave me your number", pack `bihar-easy-4` (Bihar)

- Time: 7.64 to 9.06 seconds
- Urdu: یہ نمبر آپ کو کہاں سے ملا؟
- Devanagari: यह नंबर आपको कहाँ से मिला?
- Roman: yeh number aapko kahaan se mila?
- English: Where did you get this number?
- Verdict:

#### Line 2

Recording xac865997f9, "Message received, when will you come", pack `delhi-easy-4` (Delhi)

- Time: 2.27 to 4.58 seconds
- Urdu: ہاں ہاں، میسج تو ملا ہے مجھے۔
- Devanagari: हाँ हाँ, मैसेज तो मिला है मुझे।
- Roman: haan haan, message to mila hai mujhe.
- English: Yes, yes, I did get the message.
- Verdict:

#### Line 3

Recording xef25eba9a0, "Computer work and a headache", pack `madhya-pradesh-hindi-easy-4` (Madhya Pradesh)

- Time: 6.87 to 11.17 seconds
- Urdu: سر، وہ میں نے کھا لیے ہیں، لیکن آرام نہیں مل رہا ہے۔
- Devanagari: सर, वो मैंने खा लिए हैं, लेकिन आराम नहीं मिल रहा है।
- Roman: sir, wo maine kha liye hain, lekin aaraam nahin mil raha hai.
- English: Sir, I've taken them, but I'm not getting any relief.
- Verdict:

#### Line 4

Recording xc553ae44d8, "Land to build a house", pack `bihar` (Bihar)

- Time: 28.27 to 30.98 seconds
- Urdu: وقت نہیں ملا۔
- Devanagari: वक़्त नहीं मिला।
- Roman: waqt nahin mila.
- English: I didn't get the time.
- Verdict:

#### Line 5

Recording x3f36e46e9a, "Is there any malai kofta left?", pack `delhi` (Delhi)

- Time: 75.90 to 78.37 seconds
- Urdu: جی، مٹن کی تو نہیں ملتی یہاں پہ۔
- Devanagari: जी, मटन की तो नहीं मिलती यहाँ पे।
- Roman: ji, mutton ki to nahin milti yahaan pe.
- English: No, you can't get the mutton one here.
- Verdict:

#### Line 6

Recording x26dd88a23f, "This tea is terrible!", pack `uttar-pradesh-hindi` (Uttar Pradesh)

- Time: 177.66 to 180.61 seconds
- Urdu: بس میڈم، پانچ منٹ کے اندر آپ کو چائے مل جائے گی۔
- Devanagari: बस मैडम, पाँच मिनट के अंदर आपको चाय मिल जाएगी।
- Roman: bas madam, paanch minute ke andar aapko chaay mil jaayegi.
- English: Just a moment, madam, you'll get your tea within five minutes.
- Verdict:

#### Line 7

Recording x5a51707fdc, "Tiger park trip clashes with exams", pack `uttar-pradesh-hindi-calls-5` (Uttar Pradesh)

- Time: 32.24 to 36.21 seconds
- Urdu: لیکن میم، ایسا تو کچھ نوٹس ہم کو ملا نہیں تھا، بچے لوگ تو بتائے ہی نہیں ہم کو۔
- Devanagari: लेकिन मैम, ऐसा तो कुछ नोटिस हमको मिला नहीं था, बच्चे लोग तो बताए ही नहीं हमको।
- Roman: lekin ma'am, aisa to kuchh notice humko mila nahin tha, bachche log to bataaye hi nahin humko.
- English: But ma'am, we never got any such notice. The children didn't even tell us.
- Verdict:

#### Line 8

Recording x631aff853d, "Please help me leave school quickly", pack `uttar-pradesh-3-1` (Uttar Pradesh)

- Time: 86.17 to 87.87 seconds
- Urdu: وہ آپ کو دو دن میں ملے گا۔
- Devanagari: वह आपको दो दिन में मिलेगा।
- Roman: woh aapko do din mein milega.
- English: You'll get it in two days.
- Verdict:

#### Said just before line 8

Recording x631aff853d, "Please help me leave school quickly", pack `uttar-pradesh-3-1` (Uttar Pradesh)

- Time: 82.62 to 85.38 seconds
- Urdu: تو میم، وہ مجھے کب تک مل جائے گا؟
- Devanagari: तो मैम, वह मुझे कब तक मिल जाएगा?
- Roman: to ma'am, woh mujhe kab tak mil jaayega?
- English: So ma'am, by when will I get it?
- Verdict:

#### Line 9

Recording x9e6a69d0bb, "The art shops near us", pack `delhi` (Delhi)

- Time: 6.20 to 9.83 seconds
- Urdu: ان کے پاس ہاتھ سے بنا ہوا سامان بھی ملتا ہے۔
- Devanagari: उनके पास हाथ से बना हुआ सामान भी मिलता है।
- Roman: unke paas haath se bana hua saamaan bhi milta hai.
- English: You can get handmade things from them too.
- Verdict:

#### Line 10

Recording xb9d6a50ada, "I'm looking for a job", pack `uttar-pradesh-hindi` (Uttar Pradesh)

- Time: 36.84 to 40.07 seconds
- Urdu: تو میڈم، جیسے سیلری الری کتنی ملے گی میڈم؟
- Devanagari: तो मैडम, जैसे सैलरी उलरी कितनी मिलेगी मैडम?
- Roman: to madam, jaise salary ulri kitni milegi madam?
- English: So madam, what about the salary and all that, how much will I get, madam?
- Verdict:

### The one that (set `jo`)

#### Line 1

Recording x710de004aa, "Sewing and knitting in the village", pack `uttar-pradesh-hindi-easy-4` (Uttar Pradesh)

- Time: 9.83 to 12.61 seconds
- Urdu: جو ملتا ہے، وہ لے لیتی ہوں۔
- Devanagari: जो मिलता है, वो ले लेती हूँ।
- Roman: jo milta hai, wo le leti hoon.
- English: I take whatever I can get. (a woman speaking)
- Verdict:

#### Line 2

Recording x803b4e5572, "Is my address right?", pack `uttar-pradesh` (Uttar Pradesh)

- Time: 19.26 to 21.54 seconds
- Urdu: جی جی، میں نے جو لوکیشن ڈالی ہے، وہ صحیح ہے۔
- Devanagari: जी जी, मैंने जो लोकेशन डाली है, वह सही है।
- Roman: ji ji, maine jo location daali hai, woh sahi hai.
- English: Yes, yes, the location I put in is right.
- Verdict:

#### Line 3

Recording x0606c853b2, "The famous sweet shop", pack `bihar` (Bihar)

- Time: 14.36 to 19.23 seconds
- Urdu: مجھے کچھ مٹھائی، جو فیمس ہے آپ کے یہاں کی، وہ خاص مٹھائی چاہیے۔
- Devanagari: मुझे कुछ मिठाई, जो फ़ेमस है आपके यहाँ की, वह ख़ास मिठाई चाहिए।
- Roman: mujhe kuchh mithaai, jo famous hai aapke yahaan ki, woh khaas mithaai chaahiye.
- English: I want some sweets, the special ones that your place is famous for.
- Verdict:

#### Line 4

Recording x14df59bdf3, "A bed and sofa, ready when?", pack `bihar` (Bihar)

- Time: 35.96 to 39.01 seconds
- Urdu: ہم کو جو سب سے زیادہ مہنگا ہو، ہم کو وہی چاہیے۔
- Devanagari: हमको जो सबसे ज़्यादा महँगा हो, हमको वही चाहिए।
- Roman: humko jo sabse zyaada mehnga ho, humko wahi chaahiye.
- English: Whichever is the most expensive, that's the one I want.
- Verdict:

#### Line 5

Recording x3c345149ad, "A place on the main road", pack `delhi-easy-4` (Delhi)

- Time: 10.03 to 14.29 seconds
- Urdu: کوئی نہیں جی، آپ کی پسند ہماری پسند، آپ کو جو چاہیے وہی دلوائیں گے جی آپ کو۔
- Devanagari: कोई नहीं जी, आपकी पसंद हमारी पसंद, आपको जो चाहिए वही दिलवाएँगे जी आपको।
- Roman: koi nahin ji, aapki pasand hamaari pasand, aapko jo chaahiye wahi dilwaayenge ji aapko.
- English: Not to worry, your choice is our choice. We'll get you just what you want.
- Verdict:

#### Line 6

Recording x330b2401e3, "We've run out of gas", pack `uttar-pradesh` (Uttar Pradesh)

- Time: 132.92 to 136.45 seconds
- Urdu: ٹھیک ہے، وہ پرانا جو خالی ہو گیا ہے، اس کو بھی لے کے چلے جائیں۔
- Devanagari: ठीक है, वह पुराना जो ख़ाली हो गया है, उसको भी ले के चले जाएँ।
- Roman: theek hai, woh puraana jo khaali ho gaya hai, usko bhi le ke chale jaayen.
- English: All right, and please take away the old one that's empty as well.
- Verdict:

#### Line 7

Recording x5ef3bc5f24, "A price for a welding machine", pack `lucknow-2-2` (Lucknow)

- Time: 122.76 to 126.58 seconds
- Urdu: تو آئیے، آپ میری شاپ پہ دیکھ لیجیے، جو آپ کو اچھی لگے وہ آپ لے لیجیے۔
- Devanagari: तो आइए, आप मेरी शॉप पे देख लीजिए, जो आपको अच्छी लगे वह आप ले लीजिए।
- Roman: to aaiye, aap meri shop pe dekh leejiye, jo aapko achhi lage woh aap le leejiye.
- English: So come and have a look in my shop, and take the one you like.
- Verdict:

#### Line 8

Recording xab66d0f69a, "Today's price for carrots and tomatoes", pack `uttar-pradesh` (Uttar Pradesh)

- Time: 115.64 to 120.13 seconds
- Urdu: ہمارا ایڈریس تو وہی ہے، منڈی سمیتی کے پیچھے جو گلی جا رہی ہے، وہاں پہ ہماری دکان ہے۔
- Devanagari: हमारा एड्रेस तो वही है, मंडी समिति के पीछे जो गली जा रही है, वहाँ पे हमारी दुकान है।
- Roman: hamaara address to wahi hai, mandi samiti ke peechhe jo gali ja rahi hai, wahaan pe hamaari dukaan hai.
- English: Our address is the same. Our shop is in the lane that runs behind the market committee.
- Verdict:

#### Line 9

Recording xef25eba9a0, "Computer work and a headache", pack `madhya-pradesh-hindi-easy-4` (Madhya Pradesh)

- Time: 3.61 to 8.10 seconds
- Urdu: جی، جو آپ کی دوائیاں لکھی ہوئی تھیں، وہ آپ لے رہے ہیں؟
- Devanagari: जी, जो आपकी दवाइयाँ लिखी हुई थीं, वो आप ले रहे हैं?
- Roman: ji, jo aapki dawaaiyaan likhi hui thin, wo aap le rahe hain?
- English: Yes, are you taking the medicines that were prescribed for you?
- Verdict:

#### Line 10

Recording x2bb54cea5b, "Summer power cuts", pack `lucknow-2-2` (Lucknow)

- Time: 5.14 to 9.05 seconds
- Urdu: جو بجلی آتی ہے، وہ تقریباً بیس سے بائیس گھنٹے آتی ہے۔
- Devanagari: जो बिजली आती है, वह तक़रीबन बीस से बाईस घंटे आती है।
- Roman: jo bijli aati hai, woh taqreeban bees se baais ghante aati hai.
- English: The electricity we get is on for about twenty to twenty-two hours.
- Verdict:

### Having it done (set `karwaana`)

#### Line 1

Recording xfafe9e7a1e, "Twelve blouses before the wedding", pack `uttar-pradesh-hindi-calls-5` (Uttar Pradesh)

- Time: 2.95 to 6.63 seconds
- Urdu: میم، ہمیں بلاؤز سلوانا ہے۔
- Devanagari: मैम, हमें ब्लाउज़ सिलवाना है।
- Roman: ma'am, humein blouse silwaana hai.
- English: Ma'am, I want to have a blouse stitched.
- Verdict:

#### Line 2

Recording x14d669e797, "Getting the car serviced", pack `rajasthan-hindi-easy-4` (Rajasthan)

- Time: 0.25 to 4.07 seconds
- Urdu: سر، وہ مجھے میری گاڑی کی سروس کروانی ہے سر۔
- Devanagari: सर, वह मुझे मेरी गाड़ी की सर्विस करवानी है सर।
- Roman: sir, woh mujhe meri gaadi ki service karwaani hai sir.
- English: Sir, I want to have my car serviced, sir.
- Verdict:

#### Line 3

Recording x7912103f7f, "Water bottles for the wedding guests", pack `lucknow-2-1` (Lucknow)

- Time: 36.06 to 39.78 seconds
- Urdu: تو ہم لوگ کنٹینر منگواتے ہیں۔
- Devanagari: तो हम लोग कंटेनर मँगवाते हैं।
- Roman: to hum log container mangwaate hain.
- English: So we have containers brought.
- Verdict:

#### Line 4

Recording xc4d16b1ef3, "Wood for a double bed", pack `uttar-pradesh-3-2` (Uttar Pradesh)

- Time: 28.47 to 31.24 seconds
- Urdu: مجھے ایک ڈبل بیڈ بنوانا ہے۔
- Devanagari: मुझे एक डबल बेड बनवाना है।
- Roman: mujhe ek double bed banwaana hai.
- English: I want to have a double bed made.
- Verdict:

#### Line 5

Recording x087b06e69f, "How long does a facial take?", pack `lucknow-2-2` (Lucknow)

- Time: 71.87 to 74.44 seconds
- Urdu: آپ کون کون سا میک اپ کروانا چاہیں گی؟
- Devanagari: आप कौन-कौन सा मेकअप करवाना चाहेंगी?
- Roman: aap kaun-kaun sa makeup karwaana chaahengi?
- English: Which kinds of make-up would you like to have done? (to a woman)
- Verdict:

#### Line 6

Recording x39283b9024, "What's the delivery charge?", pack `rajasthan-hindi-easy-4` (Rajasthan)

- Time: 4.38 to 9.54 seconds
- Urdu: تو ڈلیور آپ کروا دو گے، یا آنا پڑے گا؟
- Devanagari: तो डिलीवर आप करवा दोगे, या आना पड़ेगा?
- Roman: to deliver aap karwa doge, ya aana padega?
- English: So will you have it delivered, or will I have to come?
- Verdict:

#### Line 7

Recording x92b7bf513b, "Fruit packed and sent home", pack `uttar-pradesh` (Uttar Pradesh)

- Time: 6.05 to 9.39 seconds
- Urdu: بھائی، ہم کو کچھ یہ فروٹ پیک کروانا تھا، اس ٹائم ہو جائیں گے کیا؟
- Devanagari: भाई, हमको कुछ यह फ़्रूट पैक करवाना था, इस टाइम हो जाएँगे क्या?
- Roman: bhai, humko kuchh yeh fruit pack karwaana tha, is time ho jaayenge kya?
- English: Brother, I wanted to have some fruit packed. Can it be done now?
- Verdict:

#### Line 8

Recording x3cd382f428, "Bus or train to Haridwar?", pack `uttar-pradesh-hindi` (Uttar Pradesh)

- Time: 120.73 to 123.78 seconds
- Urdu: نہیں، تو آپ کو کیمرہ، آپ کو کیمرہ لگوانا چاہیے گاڑی پر۔
- Devanagari: नहीं, तो आपको कैमरा, आपको कैमरा लगवाना चाहिए गाड़ी पर।
- Roman: nahin, to aapko camera, aapko camera lagwaana chaahiye gaadi par.
- English: No, then you should have a camera, you should have a camera put on the car.
- Verdict:

#### Line 9

Recording xd3d1cb7d18, "Please wash my muddy car", pack `bihar` (Bihar)

- Time: 98.35 to 100.06 seconds
- Urdu: ٹھیک ہے، بھجوا دیجیے۔
- Devanagari: ठीक है, भिजवा दीजिए।
- Roman: theek hai, bhijwa deejiye.
- English: All right, have it sent over.
- Verdict:

#### Line 10

Recording x694a6baed5, "Broken bicycle, missed days at work", pack `uttar-pradesh-hindi-calls-5` (Uttar Pradesh)

- Time: 10.62 to 13.76 seconds
- Urdu: تو سائیکل بنوا لینا چاہیے تھا نا، پیسہ کس لیے دیتے ہیں؟
- Devanagari: तो साइकिल बनवा लेना चाहिए था ना, पैसा किसलिए देते हैं?
- Roman: to cycle banwa lena chaahiye tha na, paisa kisliye dete hain?
- English: Then you should have had the bicycle mended. What do we give you money for?
- Verdict:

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

### Make roti

| Round | Line | Phone's voice | Urdu | Devanagari | Roman | English | Verdict |
|---|---|---|---|---|---|---|---|
| Front page | what is made | on a tap | گرم اور پھولی ہوئی گیہوں کی روٹیاں | गरम और फूली हुई गेहूँ की रोटियाँ | garam aur phooli hui gehoon ki rotiyaan | Warm puffed wheat flatbreads | |
| Front page | what you'll need | on a tap | آٹا، پانی، تھوڑا سا نمک، پرات، چکلہ، بیلن اور توا | आटा, पानी, थोड़ा सा नमक, परात, चकला, बेलन और तवा | aata, paani, thoda sa namak, paraat, chakla, belan aur tawa | Flour, water, a pinch of salt, mixing bowl, rolling board, rolling pin and griddle | |
| 1. Do it | step 1 | by itself | پرات میں دو پیالی آٹا ڈالیے اور تھوڑا سا نمک ملائیے۔ | परात में दो कटोरी आटा डालिए और थोड़ा सा नमक मिलाइए। | paraat mein do katori aata daaliye aur thoda sa namak milaaiye. | Put two bowls of flour in the mixing dish and add a pinch of salt. | |
| 1. Do it | step 2 | by itself | اب تھوڑا تھوڑا پانی ڈال کر نرم آٹا گوندھ لیجیے۔ | अब थोड़ा-थोड़ा पानी डालकर नरम आटा गूँध लीजिए। | ab thoda-thoda paani daalkar naram aata goondh leejiye. | Now add water little by little and knead a soft dough. | |
| 1. Do it | step 3 | by itself | چولہے پر توا رکھیے اور درمیانی آنچ پر گرم ہونے دیجیے۔ | चूल्हे पर तवा रखिए और हल्की आँच पर गरम होने दीजिए। | choolhe par tawa rakhiye aur halki aanch par garam hone deejiye. | Put the griddle on the stove and let it heat on a gentle flame. | |
| 1. Do it | step 4 | by itself | گوندھے ہوئے آٹے سے ایک چھوٹی سی گول لوئی بنائیے۔ | गूँधे हुए आटे से एक छोटी सी गोल लोई बनाइए। | goondhe hue aate se ek chhoti si gol loi banaaiye. | Roll a small round ball from the kneaded dough. | |
| 1. Do it | step 5 | by itself | سوکھا آٹا لگا کر بیلن سے گول روٹی بیل لیجیے۔ | सूखा आटा लगाकर बेलन से गोल रोटी बेल लीजिए। | sookha aata lagaakar belan se gol roti bel leejiye. | Dust with dry flour and roll out a round flatbread with the pin. | |
| 1. Do it | step 6 | by itself | روٹی گرم توے پر ڈالیے اور ہلکی سی سِکنے پر پلٹ دیجیے۔ | रोटी गरम तवे पर डालिए और हल्की सी सिकने पर पलट दीजिए। | roti garam tawe par daaliye aur halki si sikne par palat deejiye. | Lay the roti on the hot griddle and flip it once lightly cooked. | |
| 1. Do it | step 7 | by itself | آخر میں کپڑے سے دبا کر پھولنے تک سینکیے اور گرم رکھیے۔ | आख़िर में कपड़े से दबाकर फूलने तक सेंकिए और गरम रखिए। | aakhir mein kapde se dabaakar phoolne tak senkiye aur garam rakhiye. | Press lightly with a cloth until it puffs up, and keep it warm. | |
| 2. Say it | cue 1 | no, written only | آٹا لینا | आटा लेना | aata lena | to take out the flour | |
| 2. Say it | answer 1 | on a tap | میں پرات میں آٹا ڈال {رہا/رہی} ہوں۔ | मैं परात में आटा डाल {रहा/रही} हूँ। | main paraat mein aata daal {raha/rahi} hoon. | I'm putting flour in the dish. | |
| 2. Say it | cue 2 | no, written only | آٹا گوندھنا | आटा गूँधना | aata goondhna | to knead the dough | |
| 2. Say it | answer 2 | on a tap | میں آٹا گوندھ {رہا/رہی} ہوں۔ | मैं आटा गूँध {रहा/रही} हूँ। | main aata goondh {raha/rahi} hoon. | I'm kneading the dough. | |
| 2. Say it | cue 3 | no, written only | توا گرم کرنا | तवा गरम करना | tawa garam karna | to heat the griddle | |
| 2. Say it | answer 3 | on a tap | میں توا گرم کر {رہا/رہی} ہوں۔ | मैं तवा गरम कर {रहा/रही} हूँ। | main tawa garam kar {raha/rahi} hoon. | I'm heating the griddle. | |
| 2. Say it | cue 4 | no, written only | لوئی بنانا | लोई बनाना | loi banaana | to shape a dough ball | |
| 2. Say it | answer 4 | on a tap | میں لوئی بنا {رہا/رہی} ہوں۔ | मैं लोई बना {रहा/रही} हूँ। | main loi bana {raha/rahi} hoon. | I'm shaping a dough ball. | |
| 2. Say it | cue 5 | no, written only | روٹی بیلنا | रोटी बेलना | roti belna | to roll out the roti | |
| 2. Say it | answer 5 | on a tap | میں روٹی بیل {رہا/رہی} ہوں۔ | मैं रोटी बेल {रहा/रही} हूँ। | main roti bel {raha/rahi} hoon. | I'm rolling out the roti. | |
| 2. Say it | cue 6 | no, written only | روٹی پلٹنا | रोटी पलटना | roti palatna | to flip the roti | |
| 2. Say it | answer 6 | on a tap | میں روٹی پلٹ {رہا/رہی} ہوں۔ | मैं रोटी पलट {रहा/रही} हूँ। | main roti palat {raha/rahi} hoon. | I'm flipping the roti. | |
| 2. Say it | cue 7 | no, written only | روٹی سینکنا | रोटी सेंकना | roti senkna | to puff and finish the roti | |
| 2. Say it | answer 7 | on a tap | میں روٹی سینک {رہا/رہی} ہوں۔ | मैं रोटी सेंक {रहा/रही} हूँ। | main roti senk {raha/rahi} hoon. | I'm finishing the roti on the griddle. | |
| 3. Teach | slip 1 | by itself | پورا ایک گلاس پانی ایک ساتھ ڈال دوں؟ | पूरा एक गिलास पानी एक साथ डाल दूँ? | poora ek gilaas paani ek saath daal doon? | Shall I pour in a whole glass of water at once? | |
| 3. Teach | answer 1 | on a tap | نہیں، آٹا پتلا ہو جائے گا! تھوڑا تھوڑا کر کے ڈالو۔ | नहीं, आटा पतला हो जाएगा! थोड़ा-थोड़ा करके डालो। | nahin, aata patla ho jaayega! thoda-thoda karke daalo. | No, the dough will get too runny! Add it little by little. | |
| 3. Teach | slip 2 | by itself | میری روٹی گول کے بجائے نقشے جیسی بن گئی ہے۔ | मेरी रोटी गोल के बजाय नक़्शे जैसी बन गई है। | meri roti gol ke bajaay naqshe jaisi ban gayi hai. | My roti came out shaped like a map instead of a circle. | |
| 3. Teach | answer 2 | on a tap | کوئی بات نہیں، ذرا ہلکے ہاتھ سے بیلو۔ آہستہ آہستہ گول ہو جائے گی۔ | कोई बात नहीं, ज़रा हल्के हाथ से बेलो। धीरे-धीरे गोल हो जाएगी। | koi baat nahin, zara halke haath se belo. dheere-dheere gol ho jaayegi. | No worries, roll with a lighter hand. It'll get rounder with practice. | |
| 3. Teach | slip 3 | by itself | ٹھنڈے توے پر ہی روٹی ڈال دی میں نے۔ | ठंडे तवे पर ही रोटी डाल दी मैंने। | thande tawe par hi roti daal di maine. | I put the roti on the cold griddle already. | |
| 3. Teach | answer 3 | on a tap | پہلے توے کو اچھا گرم ہونے دو، تبھی تو روٹی پھولے گی۔ | पहले तवे को अच्छा गरम होने दो, तभी तो रोटी फूलेगी। | pehle tawe ko achchha garam hone do, tabhi to roti phoolegi. | Let the griddle get nicely hot first, or the roti won't puff up. | |
| 3. Teach | slip 4 | by itself | تیز آنچ پر چھوڑ کر پانی لینے چلا جاؤں؟ | तेज़ आँच पर छोड़कर पानी लेने चला जाऊँ? | tez aanch par chhodkar paani lene chala jaaoon? | Should I leave it on high heat and go grab some water? | |
| 3. Teach | answer 4 | on a tap | نہیں، روٹی فوراً جل جائے گی! آنچ دھیمی رکھو۔ | नहीं, रोटी फ़ौरन जल जाएगी! आँच धीमी रखो। | nahin, roti fauran jal jaayegi! aanch dheemi rakho. | No, the roti will burn in seconds! Keep the flame low. | |
| 3. Teach | slip 5 | by itself | گرم روٹی کو سیدھے ہاتھ سے اٹھا لوں؟ | गरम रोटी को सीधे हाथ से उठा लूँ? | garam roti ko seedhe haath se utha loon? | Shall I grab the hot roti straight off with my hand? | |
| 3. Teach | answer 5 | on a tap | ہاتھ جل جائے گا! چمٹے سے اتارو۔ | हाथ जल जाएगा! चिमटे से उतारो। | haath jal jaayega! chimte se utaaro. | You'll burn your fingers! Lift it off with tongs. | |
| 3. Teach | last word | by itself | واہ، کیا نرم اور گرم روٹی بنی ہے! آپ نہ {ہوتے/ہوتیں} تو میری روٹی جل جاتی۔ | वाह, क्या नरम और गरम रोटी बनी है! आप न {होते/होतीं} तो मेरी रोटी जल जाती। | waah, kya naram aur garam roti bani hai! aap na {hote/hoteen} to meri roti jal jaati. | Wow, such a soft, warm roti! Without you it would have burnt. | |

### Set the table

| Round | Line | Phone's voice | Urdu | Devanagari | Roman | English | Verdict |
|---|---|---|---|---|---|---|---|
| Front page | what is made | on a tap | کھانے سے پہلے میز سلیقے سے لگانا | खाने से पहले मेज़ तरीक़े से लगाना | khaane se pehle mez tareeqe se lagaana | Getting the table ready before dinner | |
| Front page | what you'll need | on a tap | پلیٹیں، چمچ، کٹوریاں، گلاس، پانی کا جگ، تولیہ اور گرم کھانا | प्लेटें, चम्मच, कटोरियाँ, गिलास, पानी का जग, तौलिया और गरम खाना | pletein, chammach, katoriyaan, gilaas, paani ka jag, tauliya aur garam khaana | Plates, spoons, small bowls, glasses, a water jug, cloth and hot food | |
| 1. Do it | step 1 | by itself | پہلے صاف کپڑے سے کھانے کی میز اچھی طرح پونچھ لیجیے۔ | पहले साफ़ कपड़े से खाने की मेज़ अच्छी तरह पोंछ लीजिए। | pehle saaf kapde se khaane ki mez achchhi tarah ponchh leejiye. | First wipe the dining table well with a clean cloth. | |
| 1. Do it | step 2 | by itself | ہر آدمی کے لیے ایک بڑی پلیٹ برابر فاصلے پر رکھیے۔ | हर आदमी के लिए एक बड़ी प्लेट बराबर दूरी पर रखिए। | har aadmi ke liye ek badi plet baraabar doori par rakhiye. | Set one dinner plate for each person evenly spaced. | |
| 1. Do it | step 3 | by itself | ہر پلیٹ کے پاس ایک کٹوری اور ایک چمچ لگا دیجیے۔ | हर प्लेट के पास एक कटोरी और एक चम्मच लगा दीजिए। | har plet ke paas ek katori aur ek chammach laga deejiye. | Place a small bowl and a spoon beside every plate. | |
| 1. Do it | step 4 | by itself | داہنی طرف صاف گلاس رکھیے اور بیچ میں پانی کا جگ۔ | दाहिनी तरफ़ साफ़ गिलास रखिए और बीच में पानी का जग। | daahini taraf saaf gilaas rakhiye aur beech mein paani ka jag. | Put clean glasses on the right and the water jug in the middle. | |
| 1. Do it | step 5 | by itself | سب کو ہلکا ٹھنڈا پینے کا پانی گلاسوں میں بھر دیجیے۔ | सबको हल्का ठंडा पीने का पानी गिलासों में भर दीजिए। | sabko halka thanda peene ka paani gilaason mein bhar deejiye. | Pour cool drinking water into everyone's glasses. | |
| 1. Do it | step 6 | by itself | اب گرم سالن اور چاول میز کے بیچ میں لا کر رکھیے۔ | अब गरम सब्ज़ी और चावल मेज़ के बीच में लाकर रखिए। | ab garam sabzi aur chaawal mez ke beech mein laakar rakhiye. | Now bring the warm curry and rice to the middle of the table. | |
| 1. Do it | step 7 | by itself | آخر میں گھر والوں کو آواز دیجیے: ”آ جائیے، کھانا لگ گیا ہے!“ | आख़िर में घर वालों को आवाज़ दीजिए: “आ जाइए, खाना लग गया है!” | aakhir mein ghar waalon ko aawaaz deejiye: “aa jaaiye, khaana lag gaya hai!” | Finally call the family: “Come on, dinner is served!” | |
| 2. Say it | cue 1 | no, written only | میز پونچھنا | मेज़ पोंछना | mez ponchhna | to wipe the table | |
| 2. Say it | answer 1 | on a tap | میں میز پونچھ {رہا/رہی} ہوں۔ | मैं मेज़ पोंछ {रहा/रही} हूँ। | main mez ponchh {raha/rahi} hoon. | I'm wiping the table. | |
| 2. Say it | cue 2 | no, written only | پلیٹیں رکھنا | प्लेटें रखना | pletein rakhna | to place the plates | |
| 2. Say it | answer 2 | on a tap | میں پلیٹیں رکھ {رہا/رہی} ہوں۔ | मैं प्लेटें रख {रहा/रही} हूँ। | main pletein rakh {raha/rahi} hoon. | I'm setting out the plates. | |
| 2. Say it | cue 3 | no, written only | کٹوری اور چمچ رکھنا | कटोरी और चम्मच रखना | katori aur chammach rakhna | to set bowls and spoons | |
| 2. Say it | answer 3 | on a tap | میں کٹوری اور چمچ رکھ {رہا/رہی} ہوں۔ | मैं कटोरी और चम्मच रख {रहा/रही} हूँ। | main katori aur chammach rakh {raha/rahi} hoon. | I'm placing the bowls and spoons. | |
| 2. Say it | cue 4 | no, written only | گلاس اور جگ رکھنا | गिलास और जग रखना | gilaas aur jag rakhna | to put out glasses and jug | |
| 2. Say it | answer 4 | on a tap | میں گلاس اور جگ رکھ {رہا/رہی} ہوں۔ | मैं गिलास और जग रख {रहा/रही} हूँ। | main gilaas aur jag rakh {raha/rahi} hoon. | I'm setting out the glasses and jug. | |
| 2. Say it | cue 5 | no, written only | پانی بھرنا | पानी भरना | paani bharna | to fill the glasses | |
| 2. Say it | answer 5 | on a tap | میں گلاسوں میں پانی بھر {رہا/رہی} ہوں۔ | मैं गिलासों में पानी भर {रहा/रही} हूँ। | main gilaason mein paani bhar {raha/rahi} hoon. | I'm filling the glasses with water. | |
| 2. Say it | cue 6 | no, written only | کھانا میز پر لانا | खाना मेज़ पर लाना | khaana mez par laana | to bring the food to the table | |
| 2. Say it | answer 6 | on a tap | میں کھانا میز پر لا {رہا/رہی} ہوں۔ | मैं खाना मेज़ पर ला {रहा/रही} हूँ। | main khaana mez par la {raha/rahi} hoon. | I'm bringing the food to the table. | |
| 2. Say it | cue 7 | no, written only | سب کو کھانے پر بلانا | सबको खाने पर बुलाना | sabko khaane par bulaana | to call everyone to eat | |
| 2. Say it | answer 7 | on a tap | میں سب کو کھانے پر بلا {رہا/رہی} ہوں۔ | मैं सबको खाने पर बुला {रहा/रही} हूँ। | main sabko khaane par bula {raha/rahi} hoon. | I'm calling everyone to dinner. | |
| 3. Teach | slip 1 | by itself | دھونے سے پہلے ہی میز پر کھانا لا کر رکھ دوں؟ | पोंछने से पहले ही मेज़ पर खाना लाकर रख दूँ? | ponchhne se pehle hi mez par khaana laakar rakh doon? | Shall I bring the food out before wiping the table? | |
| 3. Teach | answer 1 | on a tap | نہیں، پہلے میز صاف کر لو، پھر پلیٹیں لگاؤ۔ | नहीं, पहले मेज़ साफ़ कर लो, फिर प्लेटें लगाओ। | nahin, pehle mez saaf kar lo, phir pletein lagaao. | No, wipe the table clean first, then lay out the plates. | |
| 3. Teach | slip 2 | by itself | گلاس پانی سے اوپر تک لبالب بھر دوں؟ | गिलास पानी से ऊपर तक पूरा भर दूँ? | gilaas paani se oopar tak poora bhar doon? | Shall I fill the glasses right to the very brim? | |
| 3. Teach | answer 2 | on a tap | نہیں، چلتے وقت گر جائے گا۔ تھوڑی سی جگہ خالی چھوڑو۔ | नहीं, चलते वक़्त गिर जाएगा। थोड़ी सी जगह ख़ाली छोड़ो। | nahin, chalte waqt gir jaayega. thodi si jagah khaali chhodo. | No, it'll spill when carried. Leave a little room at the top. | |
| 3. Teach | slip 3 | by itself | گرم برتن سیدھا پلاسٹک کی چادر پر رکھ دوں؟ | गरम बर्तन सीधा प्लास्टिक की चादर पर रख दूँ? | garam bartan seedha plastic ki chaadar par rakh doon? | Shall I put the hot pot right on the plastic tablecloth? | |
| 3. Teach | answer 3 | on a tap | ارے نہیں، پگھل جائے گی! نیچے موٹا کپڑا یا اسٹینڈ رکھو۔ | अरे नहीं, पिघल जाएगी! नीचे मोटा कपड़ा या स्टैंड रखो। | are nahin, pighal jaayegi! neeche mota kapda ya stand rakho. | Oh no, it'll melt! Put a thick mat or stand underneath. | |
| 3. Teach | slip 4 | by itself | سب کھانے کی چیزیں میز کے ایک کونے پر جمع کر دوں؟ | सब खाने की चीज़ें मेज़ के एक कोने पर जमा कर दूँ? | sab khaane ki cheezein mez ke ek kone par jama kar doon? | Shall I pile all the dishes in one corner of the table? | |
| 3. Teach | answer 4 | on a tap | بیچ میں رکھو، تاکہ سب کا ہاتھ آسانی سے پہنچ سکے۔ | बीच में रखो, ताकि सबका हाथ आसानी से पहुँच सके। | beech mein rakho, taake sabka haath aasaani se pahunch sake. | Put them in the center so everyone can reach easily. | |
| 3. Teach | slip 5 | by itself | مہمانوں کے لیے صرف دو چمچ رکھوں تو چلے گا؟ | मेहमानों के लिए सिर्फ़ दो चम्मच रखूँ तो चलेगा? | mehmaanon ke liye sirf do chammach rakhoon to chalega? | Is it okay if I only put out two spoons for everyone? | |
| 3. Teach | answer 5 | on a tap | نہیں، جتنے لوگ ہیں اتنے چمچ اور گلاس لگاؤ۔ | नहीं, जितने लोग हैं उतने चम्मच और गिलास लगाओ। | nahin, jitne log hain utne chammach aur gilaas lagaao. | No, lay out a spoon and a glass for every single person. | |
| 3. Teach | last word | by itself | واہ، میز کتنی صاف اور سجی ہوئی لگ رہی ہے! آپ نہ {ہوتے/ہوتیں} تو ہم چمچ رکھنا بھول جاتے۔ | वाह, मेज़ कितनी साफ़ और सजी हुई लग रही है! आप न {होते/होतीं} तो हम चम्मच रखना भूल जाते। | waah, mez kitni saaf aur saji hui lag rahi hai! aap na {hote/hoteen} to hum chammach rakhna bhool jaate. | Wow, the table looks so neat and inviting! Without you we'd have forgotten the spoons. | |

### Buy vegetables

| Round | Line | Phone's voice | Urdu | Devanagari | Roman | English | Verdict |
|---|---|---|---|---|---|---|---|
| Front page | what is made | on a tap | بازار جا کر تازہ سبزیاں چننا اور لانا | बाज़ार जाकर ताज़ा सब्ज़ियाँ चुनना और लाना | baazaar jaakar taaza sabziyaan chunna aur laana | Picking fresh vegetables at the market | |
| Front page | what you'll need | on a tap | کپڑے کا تھیلا، کچھ پیسے، چھوٹی فہرست اور تازہ آلو، ٹماٹر، پیاز، دھنیا | कपड़े का थैला, कुछ पैसे, छोटी लिस्ट और ताज़ा आलू, टमाटर, प्याज़, धनिया | kapde ka thaila, kuchh paise, chhoti list aur taaza aaloo, tamaatar, pyaaz, dhaniya | Cloth bag, cash, a short list and fresh potatoes, tomatoes, onions and coriander | |
| 1. Do it | step 1 | by itself | گھر سے نکلنے سے پہلے کپڑے کا ایک بڑا تھیلا اور کھلے پیسے رکھ لیجیے۔ | घर से निकलने से पहले कपड़े का एक बड़ा थैला और खुले पैसे रख लीजिए। | ghar se nikalne se pehle kapde ka ek bada thaila aur khulle paise rakh leejiye. | Before leaving home, grab a big cloth bag and some small change. | |
| 1. Do it | step 2 | by itself | سبزی کے ٹھیلے پر پہنچ کر پوچھیے: ”بھائی صاحب، آلو کیسے دیے؟“ | सब्ज़ी के ठेले पर पहुँचकर पूछिए: “भाई साहब, आलू कैसे दिए?” | sabzi ke thele par pahunchkar poochhiye: “bhai saahab, aaloo kaise diye?” | At the vegetable cart ask: “Brother, how much are the potatoes?” | |
| 1. Do it | step 3 | by itself | ٹماٹر چنتے وقت دیکھیے کہ وہ زیادہ نرم یا دَبا ہوا نہ ہو۔ | टमाटर चुनते वक़्त देखिए कि वह ज़्यादा नरम या दबे न हों। | tamaatar chunte waqt dekhiye ki woh zyaada naram ya dabe na hon. | When picking tomatoes, check that they aren't soft or bruised. | |
| 1. Do it | step 4 | by itself | دکاندار سے کہیے: ”آدھا کلو پیاز اور ایک پاؤ ہری مرچ تول دیجیے۔“ | दुकानदार से कहिए: “आधा किलो प्याज़ और थोड़ा हरी मिर्च तौल दीजिए।” | dukaandaar se kahiye: “aadha kilo pyaaz aur thoda hari mirch taul deejiye.” | Tell the vendor: “Please weigh half a kilo of onions and some green chillies.” | |
| 1. Do it | step 5 | by itself | آخر میں تھوڑا ہرا دھنیا اور ایک دو لیموں بھی تھیلے کے اوپر رکھیے۔ | आख़िर में थोड़ा हरा धनिया और एक-दो नींबू भी थैले के ऊपर रखिए। | aakhir mein thoda hara dhaniya aur ek-do nimbu bhi thaile ke oopar rakhiye. | Finally put fresh coriander and a lemon or two right on top. | |
| 1. Do it | step 6 | by itself | سارا حساب پوچھیے اور پیسے دے کر باقی پیسے گن لیجیے۔ | पूरा हिसाब पूछिए और पैसे देकर बाक़ी पैसे गिन लीजिए। | poora hisaab poochhiye aur paise dekar baaqi paise gin leejiye. | Ask the total, pay, and count the change carefully. | |
| 1. Do it | step 7 | by itself | گھر آ کر تھیلے سے بھاری سبزیاں پہلے نکالیے تاکہ ٹماٹر نہ دبیں۔ | घर आकर थैले से भारी सब्ज़ियाँ पहले निकालिए ताकि टमाटर न दबें। | ghar aakar thaile se bhaari sabziyaan pehle nikaaliye taake tamaatar na dabein. | Back home, take the heavy vegetables out first so the tomatoes stay firm. | |
| 2. Say it | cue 1 | no, written only | تھیلا اور پیسے لینا | थैला और पैसे लेना | thaila aur paise lena | to take a bag and change | |
| 2. Say it | answer 1 | on a tap | میں تھیلا اور پیسے لے {رہا/رہی} ہوں۔ | मैं थैला और पैसे ले {रहा/रही} हूँ। | main thaila aur paise le {raha/rahi} hoon. | I'm taking a bag and small change. | |
| 2. Say it | cue 2 | no, written only | دام پوچھنا | दाम पूछना | daam poochhna | to ask the price | |
| 2. Say it | answer 2 | on a tap | میں سبزی کے دام پوچھ {رہا/رہی} ہوں۔ | मैं सब्ज़ी के दाम पूछ {रहा/रही} हूँ। | main sabzi ke daam poochh {raha/rahi} hoon. | I'm asking the price of the vegetables. | |
| 2. Say it | cue 3 | no, written only | تازہ ٹماٹر چننا | ताज़ा टमाटर चुनना | taaza tamaatar chunna | to pick fresh tomatoes | |
| 2. Say it | answer 3 | on a tap | میں تازہ ٹماٹر چن {رہا/رہی} ہوں۔ | मैं ताज़ा टमाटर चुन {रहा/रही} हूँ। | main taaza tamaatar chun {raha/rahi} hoon. | I'm picking fresh tomatoes. | |
| 2. Say it | cue 4 | no, written only | وزن کرا کر لینا | तौलवा कर लेना | taulwa kar lena | to have it weighed | |
| 2. Say it | answer 4 | on a tap | میں پیاز وزن کرا {رہا/رہی} ہوں۔ | मैं प्याज़ तौलवा {रहा/रही} हूँ। | main pyaaz taulwa {raha/rahi} hoon. | I'm having the onions weighed. | |
| 2. Say it | cue 5 | no, written only | دھنیا اور لیموں رکھنا | धनिया और नींबू रखना | dhaniya aur nimbu rakhna | to add coriander and lemons | |
| 2. Say it | answer 5 | on a tap | میں دھنیا اور لیموں رکھ {رہا/رہی} ہوں۔ | मैं धनिया और नींबू रख {रहा/रही} हूँ। | main dhaniya aur nimbu rakh {raha/rahi} hoon. | I'm adding coriander and lemons. | |
| 2. Say it | cue 6 | no, written only | حساب کر کے پیسے دینا | हिसाब करके पैसे देना | hisaab karke paise dena | to settle the bill | |
| 2. Say it | answer 6 | on a tap | میں حساب کر کے پیسے دے {رہا/رہی} ہوں۔ | मैं हिसाब करके पैसे दे {रहा/रही} हूँ। | main hisaab karke paise de {raha/rahi} hoon. | I'm paying and counting the change. | |
| 2. Say it | cue 7 | no, written only | تھیلا خالی کرنا | थैला ख़ाली करना | thaila khaali karna | to unpack the bag | |
| 2. Say it | answer 7 | on a tap | میں سبزیوں کا تھیلا خالی کر {رہا/رہی} ہوں۔ | मैं सब्ज़ियों का थैला ख़ाली कर {रहा/रही} हूँ। | main sabziyon ka thaila khaali kar {raha/rahi} hoon. | I'm unpacking the vegetable bag. | |
| 3. Teach | slip 1 | by itself | کیا آلو کے نیچے ہی پکے ٹماٹر رکھ دوں؟ | क्या आलू के नीचे ही पके टमाटर रख दूँ? | kya aaloo ke neeche hi pake tamaatar rakh doon? | Shall I put the ripe tomatoes under the potatoes? | |
| 3. Teach | answer 1 | on a tap | ارے نہیں، سارے ٹماٹر دب کر پھوٹ جائیں گے! انھیں اوپر رکھو۔ | अरे नहीं, सारे टमाटर दबकर फूट जाएँगे! उन्हें ऊपर रखो। | are nahin, saare tamaatar dabkar phoot jaayenge! unhein oopar rakho. | Oh no, they'll all get squashed! Put them on top. | |
| 3. Teach | slip 2 | by itself | بنا دام پوچھے تھیلا بھر لوں؟ | बिना दाम पूछे थैला भर लूँ? | bina daam poochhe thaila bhar loon? | Should I fill my bag without asking the price? | |
| 3. Teach | answer 2 | on a tap | پہلے دام پوچھ لو، ورنہ حساب کے وقت پریشانی ہوگی۔ | पहले दाम पूछ लो, वरना हिसाब के वक़्त परेशानी होगी। | pehle daam poochh lo, warna hisaab ke waqt pareshaani hogi. | Ask the price first so there are no surprises when paying. | |
| 3. Teach | slip 3 | by itself | کھلے پیسے گھر چھوڑ کر بڑا نوٹ لے جاؤں؟ | खुले पैसे घर छोड़कर बड़ा नोट ले जाऊँ? | khulle paise ghar chhodkar bada note le jaaoon? | Shall I leave small change at home and only take a big bill? | |
| 3. Teach | answer 3 | on a tap | صبح سویرے اکثر کھلے نہیں ملتے۔ کچھ چھوٹے نوٹ ضرور رکھو۔ | सुबह-सुबह अक्सर खुले नहीं मिलते। कुछ छोटे नोट ज़रूर रखो। | subah-subah aksar khulle nahin milte. kuchh chhote note zaroor rakho. | Vendors rarely have change early in the morning. Bring smaller notes. | |
| 3. Teach | slip 4 | by itself | یہ مرجھایا ہوا دھنیا ہی لے لوں کیا؟ | यह मुरझाया हुआ धनिया ही ले लूँ क्या? | yeh murjhaaya hua dhaniya hi le loon kya? | Should I just take this wilted bunch of coriander? | |
| 3. Teach | answer 4 | on a tap | نہیں، ہرا اور خوشبو دار دھنیا چنو۔ | नहीं, हरा और ख़ुशबूदार धनिया चुनो। | nahin, hara aur khushboodaar dhaniya chuno. | No, pick a fresh, bright green fragrant bunch. | |
| 3. Teach | slip 5 | by itself | دو روپے کے چکر میں پانچ منٹ بحث کر لوں؟ | दो रुपये के चक्कर में पाँच मिनट बहस कर लूँ? | do rupaye ke chakkar mein paanch minute behas kar loon? | Should I argue for five minutes over two rupees? | |
| 3. Teach | answer 5 | on a tap | نہیں بھائی، بس ہنس کر ٹھیک دام طے کرو اور آگے بڑھو۔ | नहीं भाई, बस हँसकर ठीक दाम तय करो और आगे बढ़ो। | nahin bhai, bas hanskar theek daam tay karo aur aage badho. | No, friend, just agree a fair price with a smile and move on. | |
| 3. Teach | last word | by itself | واہ، کتنی تازہ سبزیاں ملی ہیں! آپ نہ {ہوتے/ہوتیں} تو سارے ٹماٹر دب جاتے۔ | वाह, कितनी ताज़ा सब्ज़ियाँ मिली हैं! आप न {होते/होतीं} तो सारे टमाटर दब जाते। | waah, kitni taaza sabziyaan mili hain! aap na {hote/hoteen} to saare tamaatar dab jaate. | Wow, such fresh vegetables! Without you all the tomatoes would be squashed. | |

### Tidy the kitchen

| Round | Line | Phone's voice | Urdu | Devanagari | Roman | English | Verdict |
|---|---|---|---|---|---|---|---|
| Front page | what is made | on a tap | کھانے کے بعد باورچی خانہ صاف اور مرتب کرنا | खाने के बाद बावर्चीख़ाना साफ़ और ठीक करना | khaane ke baad baawarchikhaana saaf aur theek karna | Cleaning and resetting the kitchen after a meal | |
| Front page | what you'll need | on a tap | اسپنج، برتن دھونے کا صابن، صاف کپڑا، ڈبہ اور جھاڑو | स्पंज, बर्तन धोने का साबुन, साफ़ कपड़ा, डिब्बा और झाड़ू | sponge, bartan dhone ka saabun, saaf kapda, dibba aur jhaadoo | A sponge, dish soap, clean cloth, lid box and broom | |
| 1. Do it | step 1 | by itself | بچا ہوا کھانا ڈھانپ کر چھوٹے ڈبوں میں رکھیے اور فریج میں لگا دیجیے۔ | बचा हुआ खाना ढँककर छोटे डिब्बों में रखिए और फ्रिज में लगा दीजिए। | bacha hua khaana dhankkar chhote dibbon mein rakhiye aur fridge mein laga deejiye. | Cover the leftover food in small boxes and put it in the fridge. | |
| 1. Do it | step 2 | by itself | میز سے سارے جھوٹے برتن اٹھا کر سنگ کے پاس رکھیے۔ | मेज़ से सारे जूठे बर्तन उठाकर सिंक के पास रखिए। | mez se saare jhoothe bartan uthaakar sink ke paas rakhiye. | Clear all the used dishes from the table over to the sink. | |
| 1. Do it | step 3 | by itself | پہلے گلاس اور چمچ، پھر پلیٹیں اور پتیلی صابن سے اچھی طرح دھو لیجیے۔ | पहले गिलास और चम्मच, फिर प्लेटें और पतीली साबुन से अच्छी तरह धो लीजिए। | pehle gilaas aur chammach, phir pletein aur pateeli saabun se achchhi tarah dho leejiye. | Wash the glasses and spoons first, then the plates and pot with soap. | |
| 1. Do it | step 4 | by itself | دھوئے ہوئے برتن جالی پر الٹے کر کے پانی نچڑنے دیجیے۔ | धुले हुए बर्तन जाली पर उलटे करके पानी निकलने दीजिए। | dhule hue bartan jaali par ulte karke paani nikalne deejiye. | Turn the washed dishes upside down on the rack to drip dry. | |
| 1. Do it | step 5 | by itself | چولہے اور سلیب کو گیلے صاف کپڑے سے اچھی طرح پونچھ دیجیے۔ | चूल्हे और स्लैब को गीले साफ़ कपड़े से अच्छी तरह पोंछ दीजिए। | choolhe aur slab ko geele saaf kapde se achchhi tarah ponchh deejiye. | Wipe the stove and counter thoroughly with a damp clean cloth. | |
| 1. Do it | step 6 | by itself | گیلا کچرا کوڑے دان میں ڈالیے اور ڈھکن بند کر دیجیے۔ | गीला कचरा कूड़ेदान में डालिए और ढक्कन बंद कर दीजिए। | geela kachra koodedaan mein daaliye aur dhakkan band kar deejiye. | Toss wet scraps into the bin and close the lid. | |
| 1. Do it | step 7 | by itself | آخر میں فرش پر جھاڑو لگائیے اور بتی بند کر دیجیے۔ | आख़िर में फ़र्श पर झाड़ू लगाइए और बत्ती बंद कर दीजिए। | aakhir mein farsh par jhaadoo lagaaiye aur batti band kar deejiye. | Finally sweep the floor and switch off the kitchen light. | |
| 2. Say it | cue 1 | no, written only | بچا کھانا سنبھالنا | बचा खाना रखना | bacha khaana rakhna | to store the leftovers | |
| 2. Say it | answer 1 | on a tap | میں بچا ہوا کھانا ڈبوں میں رکھ {رہا/رہی} ہوں۔ | मैं बचा हुआ खाना डिब्बों में रख {रहा/रही} हूँ। | main bacha hua khaana dibbon mein rakh {raha/rahi} hoon. | I'm packing away the leftovers. | |
| 2. Say it | cue 2 | no, written only | جھوٹے برتن جمع کرنا | जूठे बर्तन इकट्ठा करना | jhoothe bartan ikattha karna | to gather the used dishes | |
| 2. Say it | answer 2 | on a tap | میں جھوٹے برتن سنبھال {رہا/رہی} ہوں۔ | मैं जूठे बर्तन इकट्ठा कर {रहा/रही} हूँ। | main jhoothe bartan ikattha kar {raha/rahi} hoon. | I'm gathering the used dishes. | |
| 2. Say it | cue 3 | no, written only | برتن دھونا | बर्तन धोना | bartan dhona | to wash the dishes | |
| 2. Say it | answer 3 | on a tap | میں برتن دھو {رہا/رہی} ہوں۔ | मैं बर्तन धो {रहा/रही} हूँ। | main bartan dho {raha/rahi} hoon. | I'm washing the dishes. | |
| 2. Say it | cue 4 | no, written only | برتن سوکھنے رکھنا | बर्तन सूखने रखना | bartan sookhne rakhna | to set the dishes to dry | |
| 2. Say it | answer 4 | on a tap | میں برتن جالی پر رکھ {رہا/رہی} ہوں۔ | मैं बर्तन जाली पर रख {रहा/रही} हूँ। | main bartan jaali par rakh {raha/rahi} hoon. | I'm putting the dishes on the drying rack. | |
| 2. Say it | cue 5 | no, written only | چولہا اور سلیب صاف کرنا | चूल्हा और स्लैब साफ़ करना | choolha aur slab saaf karna | to wipe the stove and counter | |
| 2. Say it | answer 5 | on a tap | میں چولہا صاف کر {رہا/رہی} ہوں۔ | मैं चूल्हा साफ़ कर {रहा/रही} हूँ। | main choolha saaf kar {raha/rahi} hoon. | I'm wiping down the stove. | |
| 2. Say it | cue 6 | no, written only | کچرا پھینکنا | कचरा फेंकना | kachra phenkna | to empty scraps into the bin | |
| 2. Say it | answer 6 | on a tap | میں کچرا ڈبے میں ڈال {رہا/رہی} ہوں۔ | मैं कचरा डिब्बे में डाल {रहा/रही} हूँ। | main kachra dibbe mein daal {raha/rahi} hoon. | I'm putting scraps in the bin. | |
| 2. Say it | cue 7 | no, written only | جھاڑو لگانا اور بتی بجھانا | झाड़ू लगाना और बत्ती बंद करना | jhaadoo lagaana aur batti band karna | to sweep and switch off the light | |
| 2. Say it | answer 7 | on a tap | میں جھاڑو لگا {رہا/رہی} ہوں۔ | मैं झाड़ू लगा {रहा/रही} हूँ। | main jhaadoo laga {raha/rahi} hoon. | I'm sweeping the floor. | |
| 3. Teach | slip 1 | by itself | کیا سالن سے بھری پتیلی ایسے ہی صبح تک چھوڑ دوں؟ | क्या सब्ज़ी से भरी पतीली ऐसे ही सुबह तक छोड़ दूँ? | kya sabzi se bhari pateeli aise hi subah tak chhod doon? | Shall I leave the full pot of curry sitting out till morning? | |
| 3. Teach | answer 1 | on a tap | نہیں، خراب ہو جائے گا! ڈبے میں نکال کر فریج میں رکھو۔ | नहीं, ख़राब हो जाएगा! डिब्बे में निकालकर फ्रिज में रखो। | nahin, kharaab ho jaayega! dibbe mein nikaalkar fridge mein rakho. | No, it'll spoil! Move it into a box and put it in the fridge. | |
| 3. Teach | slip 2 | by itself | پہلے چکنائی والی کڑاہی دھو لوں پھر گلاس؟ | पहले तेल वाली कड़ाही धो लूँ फिर गिलास? | pehle tel waali kadaahi dho loon phir gilaas? | Should I wash the greasy pan first and the glasses last? | |
| 3. Teach | answer 2 | on a tap | نہیں، پہلے گلاس دھوتے ہیں، نہیں تو ان میں تیل لگ جائے گا۔ | नहीं, पहले गिलास धोते हैं, नहीं तो उनमें तेल लग जाएगा। | nahin, pehle gilaas dhote hain, nahin to unmein tel lag jaayega. | No, wash glasses first or they'll get greasy. | |
| 3. Teach | slip 3 | by itself | گیلے اسپنج کو چولہے کے پاس ہی چھوڑ دوں؟ | गीले स्पंज को चूल्हे के पास ही छोड़ दूँ? | geele sponge ko choolhe ke paas hi chhod doon? | Should I leave the soaking sponge right next to the stove? | |
| 3. Teach | answer 3 | on a tap | پانی نچوڑ کر رکھو، تبھی وہ صاف اور تازہ رہے گا۔ | पानी निचोड़कर रखो, तभी वह साफ़ और ताज़ा रहेगा। | paani nichodkar rakho, tabhi woh saaf aur taaza rahega. | Squeeze the water out first so it stays clean and fresh. | |
| 3. Teach | slip 4 | by itself | چولہے کی آنچ ابھی چل رہی ہے، کپڑے سے پونچھ دوں؟ | चूल्हे की आँच अभी चल रही है, कपड़े से पोंछ दूँ? | choolhe ki aanch abhi chal rahi hai, kapde se ponchh doon? | The stove flame is still on — shall I wipe it with the cloth? | |
| 3. Teach | answer 4 | on a tap | ارے نہیں! پہلے بٹن بند کرو اور ٹھنڈا ہونے دو۔ | अरे नहीं! पहले बटन बंद करो और ठंडा होने दो। | are nahin! pehle button band karo aur thanda hone do. | Oh no! Turn the knob off and let it cool first. | |
| 3. Teach | slip 5 | by itself | کوڑے دان کا ڈھکن کھلا چھوڑ دوں؟ | कूड़ेदान का ढक्कन खुला छोड़ दूँ? | koodedaan ka dhakkan khula chhod doon? | Should I leave the lid off the dustbin? | |
| 3. Teach | answer 5 | on a tap | نہیں، مکھیاں آ جائیں گی۔ ڈھکن ٹھیک سے بند کر دو۔ | नहीं, मक्खियाँ आ जाएँगी। ढक्कन ठीक से बंद कर दो। | nahin, makkhiyaan aa jaayengi. dhakkan theek se band kar do. | No, flies will gather. Close the lid properly. | |
| 3. Teach | last word | by itself | واہ، باورچی خانہ کتنا چمک رہا ہے! آپ نہ {ہوتے/ہوتیں} تو صبح تک سب پھیلا رہتا۔ | वाह, बावर्चीख़ाना कितना चमक रहा है! आप न {होते/होतीं} तो सुबह तक सब फैला रहता। | waah, baawarchikhaana kitna chamak raha hai! aap na {hote/hoteen} to subah tak sab phaila rehta. | Wow, the kitchen is sparkling! Without you everything would still be a mess in the morning. | |
