# Lines waiting to be checked by ear

Nobody has listened to these yet. It takes someone who understands spoken Urdu or Hindi.

This sheet is made by `tools/library/linestocheck.py`. Don't edit it by hand. Copy it or print it to fill in the verdicts, and note the wrong lines on [issue #102](https://github.com/hanthor/guftagu/issues/102). That is all the checking takes: whoever changes the lines can follow the last part of this introduction.

## How to hear each line

**Phrases.** Download the recordings first: every pack named below, or "Download everything" on the "Get more recordings" page. Then open Library, Speaking, "Keep the talk going" and the set. The phrases come in the order given here. Press play on each. Where something was said just before, you hear that first, and "Just the phrase" repeats the phrase alone. At the end of a set, tap any phrase to hear it again. To hear the whole recording, search for its title.

**Chai lesson.** On a phone with an Urdu or Hindi voice, open Library, Speaking, "Make chai". Listen to the two lines on that page, then go through all three rounds. Press "Show me one way to say it" and the listen button where a line is only spoken on a tap.

**Then hear the other gender.** Where a line has `{one/other}`, the app says only one of the two: the first if the learner says "karta hoon" about themself, the second if "karti hoon". Open Progress, find "About myself I say", choose the one you didn't have, and go through "Say it as you do it" and "Teach somebody who gets it wrong" again.

## For whoever corrects or removes a line

- **A phrase** is in [`app/src/main/assets/languages/ur/real.txt`](../app/src/main/assets/languages/ur/real.txt). Its line begins with `=`: recording number, start, end, pack, then the four texts. A line beginning with `<` under it is what was said just before: start, end, the four texts. Correct the text or the times there. To remove a phrase, delete its `=` line and the `<` line under it, if it has one. To remove only what was said before, delete the `<` line.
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
