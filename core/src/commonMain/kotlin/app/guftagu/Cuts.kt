package app.guftagu

/** A long recording and the stretches cut from it hold the same sound, so one heard isn't new under the other's id. Stretches of one recording are different sound. */
object Cuts {
    fun same(a: Clip, b: Clip) = a.cutFrom == b.id || b.cutFrom == a.id
    /** For each recording of [clips] whose sound was heard under another id, finished or played through, the last day it was. */
    fun heard(clips: List<Clip>, finished: Map<String, Long>): Map<String, Long> {
        val out = HashMap<String, Long>()
        /** When [id] itself was last heard. One that is only away, as in [Store.past], never was. */
        fun day(id: String) = listOfNotNull(finished["clip:$id"], finished["on:$id"]).filter { it < Long.MAX_VALUE }.maxOrNull()
        fun note(id: String, day: Long?) { if (day != null) out[id] = maxOf(out[id] ?: day, day) }
        clips.forEach { c -> c.cutFrom?.let { source -> note(c.id, day(source)); note(source, day(c.id)) } }
        return out
    }
}
