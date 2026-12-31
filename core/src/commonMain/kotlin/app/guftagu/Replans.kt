package app.guftagu

import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber

/**
 * Decides when an iPhone's waiting notifications are planned again, so that [replan] isn't called for every save. The plan depends on the settings,
 * on today's practice and on the week's minutes, which the weekly summary gives, so only a change in those counts. Planning takes the store's whole record, and the store may only be read on the main thread.
 * [later] runs what it is given a moment on, without waiting for it, so that a burst of changes is planned once.
 */
class Replans(private val store: Store, private val replan: () -> Unit, private val later: (() -> Unit) -> Unit) {
    /** What the last plan was made from; null before there was one. */
    private var planned: Any? = null
    private var waiting = false

    private fun basis(): Any {
        val day = store.day()
        // Monday to today, as the coming Sunday's summary adds them up.
        val minutes = (day + 1 - LocalDate.fromEpochDays(day).dayOfWeek.isoDayNumber..day).sumOf { store.log(it).seconds } / 60
        return store.log(day).let { listOf(store.settings, day, it.reviews, it.fresh, it.done, minutes) }
    }

    /** Plans now, whatever has changed: when the app opens, comes forward, is allowed a background refresh, or a backup was restored. */
    fun now() { waiting = false; planned = basis(); replan() }

    /** Called after each save. Plans soon, and once for any number of changes, if what a plan is made from is not as last planned. */
    fun saved() {
        if (waiting || basis() == planned) return
        waiting = true
        later(::settle)
    }

    /** Plans if what the last plan was made from has changed. The phone must do this before the app goes to the background, where nothing may run. */
    fun settle() { waiting = false; if (basis() != planned) now() }
}
