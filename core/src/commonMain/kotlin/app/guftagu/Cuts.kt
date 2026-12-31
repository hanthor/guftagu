package app.guftagu

/** A long recording and the stretches cut from it hold the same sound, so one heard isn't new under the other's id. Stretches of one recording are different sound. */
object Cuts {
    fun same(a: Clip, b: Clip) = a.cutFrom == b.id || b.cutFrom == a.id
    /**
     * Tells each long recording of [clips] which stretches were cut from it. To be done with every recording that is installed, before any is hidden:
     * a stretch that was heard and then hidden must still count.
     */
    fun link(clips: Collection<Clip>): List<Clip> {
        val into = clips.filter { it.cutFrom != null }.groupBy({ it.cutFrom }, { it.id })
        return clips.map { c -> into[c.id]?.let { ids -> c.copy(cutInto = ids).also { it.needed = c.needed } } ?: c }
    }
    /** For each recording of [clips] whose sound was heard under another id, finished or played through, the last day it was. */
    fun heard(clips: List<Clip>, finished: Map<String, Long>): Map<String, Long> {
        val out = HashMap<String, Long>()
        /** When [id] itself was last heard. One that is only away, as in [Store.past], never was. */
        fun day(id: String) = listOfNotNull(finished["clip:$id"], finished["on:$id"]).filter { it < Long.MAX_VALUE }.maxOrNull()
        fun note(id: String, day: Long?) { if (day != null) out[id] = maxOf(out[id] ?: day, day) }
        clips.forEach { c ->
            c.cutFrom?.let { source -> note(c.id, day(source)); note(source, day(c.id)) }
            c.cutInto.forEach { note(c.id, day(it)) }
        }
        return out
    }
}
