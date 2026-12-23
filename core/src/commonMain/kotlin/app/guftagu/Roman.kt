package app.guftagu

/** Everyday roman spelling of Devanagari, made by rule. The same rule as roman() in agent/corpus.py. */
object Roman {
    private val CON = "कखगघङचछजझञटठडढणतथदधनपफबभमयरलवशषसह".toList().zip("k kh g gh n ch chh j jh n t th d dh n t th d dh n p ph b bh m y r l v sh sh s h".split(" ")).toMap()
    private val DOT = mapOf('क' to "q", 'ख' to "kh", 'ग' to "gh", 'ज' to "z", 'फ' to "f", 'ड' to "d", 'ढ' to "dh")
    private val VOW = "अआइईउऊऋएऐओऔऑािीुूृेैोौॉ".toList().zip("a aa i ee u oo ri e ai o au o aa i ee u oo ri e ai o au o".split(" ")).toMap()
    private val USUAL = mapOf("वह" to "woh", "यह" to "yeh", "में" to "mein", "मैं" to "main", "नहीं" to "nahin", "कि" to "ki", "और" to "aur", "हूँ" to "hoon", "हूं" to "hoon", "न" to "na", "ये" to "ye", "वो" to "vo",
        "मैंने" to "maine", "पहले" to "pehle", "बहुत" to "bahut", "कह" to "keh", "रह" to "reh", "शहर" to "shehar")
    /** Letters that Unicode also has with their dot built in. */
    private val BUILT = "\u0958\u0959\u095A\u095B\u095C\u095D\u095E".toList().zip("कखगजडढफ".toList()).toMap()
    private val WORD = Regex("[\u0900-\u0963]+")
    private class Sound(val s: String, val vowel: Boolean, val inherent: Boolean = false)

    fun of(text: String) = WORD.replace(text) { word(it.value) }.replace('।', '.')

    private fun word(w: String): String {
        USUAL[w]?.let { return it }
        val d = w.map { c -> BUILT[c]?.let { "$it\u093C" } ?: "$c" }.joinToString("")
        val out = mutableListOf<Sound>()
        d.forEachIndexed { i, c -> val next = d.getOrNull(i + 1)
            when (c) {
                in CON -> { out += Sound(if (next == '\u093C') DOT[c] ?: CON.getValue(c) else CON.getValue(c), false); out += Sound("a", true, true) }
                in VOW -> { if (c >= '\u093E' && out.isNotEmpty()) out.removeAt(out.lastIndex); out += Sound(VOW.getValue(c), true) }
                '\u094D' -> if (out.isNotEmpty()) out.removeAt(out.lastIndex)
                '\u0902', '\u0901' -> out += Sound(if (next != null && next in "पफबभ") "m" else "n", false)
                '\u0903' -> out += Sound("h", false)
            }
        }
        if (out.size > 2 && out.last().inherent) out.removeAt(out.lastIndex)
        // An unstressed inner "a" isn't said: samajhna, not samajhana.
        for (i in out.size - 3 downTo 2) if (out[i].inherent && !out[i - 1].vowel && out[i - 2].vowel && !out[i + 1].vowel && out[i + 2].vowel) out.removeAt(i)
        val s = out.joinToString("") { it.s }.replace("ie", "iye")
        return if (s.length > 2) s.replace(Regex("aa$"), "a").replace(Regex("ee$"), "i") else s
    }
}
