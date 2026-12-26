package app.guftagu

import kotlin.test.*

class TwinsTest {
    private val sampleDict = """
        # CC BY-SA 4.0 test fixture
        کتاب	किताब	kitaab	n f#book~~	पुस्तक,पोथी	
        پستک	पुस्तक	pustak	n f#book~~	किताब	
        صحیفہ	सहीफ़ा	saheefa	n m#book; scripture~~	किताब	
        وقت	वक़्त	waqt	n m#time~~	समय,अरसा	
        سمے	समय	samay	n m#time~~	वक़्त	
        عرصہ	अरसा	arsa	n m#period, time~~	वक़्त	
    """.trimIndent()

    private val sampleTwins = """
        # hi_key	stop	origin	twins
        किताब	2	pa	पुस्तक:0,सहीफ़ा:4,ग्रंथ:0:گرنتھ:granth
        पुस्तक	0	sa	किताब:2,सहीफ़ा:4
        सहीफ़ा	4	pa	किताब:2,पुस्तक:0
        वक़्त	2	pa	समय:1,अरसा:3
        समय	1	sa	वक़्त:2,अरसा:3
        अरसा	3	pa	वक़्त:2,समय:1
    """.trimIndent()

    private val book = Dictionary(sampleDict, sampleTwins)

    @Test fun parsesTwinsAndResolvesRegisterAndBands() {
        assertEquals(6, book.twins.size)
        assertEquals(6, book.twins.withTwins)
        val kitab = book.find(Line("کتاب", "किताब", "", ""))!!.head
        val pustak = book.find(Line("پستک", "पुस्तक", "", ""))!!.head
        val saheefa = book.find(Line("صحیفہ", "सहीफ़ा", "", ""))!!.head
        assertEquals(2, book.register(kitab))
        assertEquals(0, book.register(pustak))
        assertEquals(4, book.register(saheefa))
        assertEquals("More Hindi", Twin(pustak.line, 0, pustak).band)
        assertEquals("More Hindi", Twin(pustak.line, 1, pustak).band)
        assertEquals("Everyday", Twin(kitab.line, 2, kitab).band)
        assertEquals("More Urdu", Twin(saheefa.line, 3, saheefa).band)
        assertEquals("More Urdu", Twin(saheefa.line, 4, saheefa).band)
    }

    @Test fun ordersTwinsTowardLearnerSpectrumAndIncludesExtraWiktionaryTwins() {
        val kitab = book.find(Line("کتاب", "किताब", "", ""))!!.head
        val hindiOrder = book.twinsOf(kitab, spectrum = 0)
        assertEquals("पुस्तक", hindiOrder.first().line.hi)
        assertEquals("सहीफ़ा", hindiOrder.last().line.hi)
        val extra = hindiOrder.first { it.head == null }
        assertEquals(Line("گرنتھ", "ग्रंथ", "granth", ""), extra.line)
        assertEquals(0, extra.stop)

        val urduOrder = book.twinsOf(kitab, spectrum = 4)
        assertEquals("सहीफ़ा", urduOrder.first().line.hi)
        assertEquals(4, urduOrder.first().stop)
    }

    @Test fun englishTwinsAreLabelledAndNeverCutFromTheList() {
        val dict = sampleDict + "\nٹائم\tटाइम\ttaaim\tn m#time~~\t\t"
        val twins = """
            वक़्त	2	pa	समय:1,अरसा:3,टाइम:2,बिज़ी:2:بزی:bizi:en
            टाइम	2	en	वक़्त:2
        """.trimIndent()
        val book = Dictionary(dict, twins)
        val waqt = book.find(Line("وقت", "वक़्त", "", ""))!!.head
        val all = book.twinsOf(waqt, spectrum = 0)
        assertEquals("English word", all.first { it.line.hi == "टाइम" }.band)
        assertEquals("English word", all.first { it.line.hi == "बिज़ी" }.band)
        assertEquals("More Hindi", all.first { it.line.hi == "समय" }.band)
        val two = book.twinsOf(waqt, spectrum = 0, limit = 2)
        assertEquals(listOf("समय", "टाइम"), two.map { it.line.hi })
    }

    @Test fun blankTwinsFileIsSafeAndEmpty() {
        val plain = Dictionary(sampleDict)
        val kitab = plain.find(Line("کتاب", "किताब", "", ""))!!.head
        assertEquals(0, plain.twins.size)
        assertNull(plain.register(kitab))
        assertEquals(emptyList(), plain.twinsOf(kitab, spectrum = 0))
    }
}
