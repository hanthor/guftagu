package app.guftagu

import kotlin.test.*

/** When the iPhone's reminders are planned again. */
class ReplansTest {
    private val store = Store(null, { 20446L }) {}
    private var plans = 0
    /** What was handed over to run a moment later, and not yet run. */
    private val queue = mutableListOf<() -> Unit>()
    private val replans = Replans(store, { plans++ }) { queue += it }
    private fun moment() { queue.toList().also { queue.clear() }.forEach { it() } }

    @Test fun plansWhenAskedAndWhenAnythingChanged() {
        replans.now(); replans.now()
        assertEquals(2, plans, "on opening, and coming forward")
    }

    @Test fun anUnrelatedSaveIsNotPlanned() {
        replans.now()
        store.pass("clip:1"); replans.saved(); moment()
        store.addTime(30); replans.saved(); moment()
        assertEquals(1, plans); assertTrue(queue.isEmpty())
    }

    @Test fun timeThatChangesTheWeeksMinutesIsPlanned() {
        replans.now()
        store.finish("talk:mehmaan"); replans.saved()
        store.addTime(120); replans.saved()
        replans.settle()
        assertEquals(2, plans)
        // The minutes come after the plan was made.
        store.addTime(60); replans.saved(); moment(); moment()
        assertEquals(3, plans)
    }

    @Test fun manyChangesAreOnePlanAMomentLater() {
        replans.now()
        store.update { it.copy(nudges = Nudges.ON) }; replans.saved()
        store.update { it.copy(nudges = Nudges.ON.copy(practice = 9 * 60)) }; replans.saved()
        store.finish("talk:mehmaan"); replans.saved()
        assertEquals(1, plans, "not yet"); assertEquals(1, queue.size)
        moment()
        assertEquals(2, plans)
        moment(); replans.saved(); moment()
        assertEquals(2, plans, "nothing changed since")
    }

    @Test fun practisingIsPlanned() {
        replans.now()
        store.finish("talk:mehmaan"); replans.saved(); moment()
        assertEquals(2, plans)
        store.days[store.day()] = store.log().copy(reviews = 3); replans.saved(); moment()
        assertEquals(3, plans, "reviewing counts too")
    }

    @Test fun theLastChangeIsPlannedBeforeLeavingTheApp() {
        replans.now()
        store.update { it.copy(nudges = Nudges.ON) }; replans.saved()
        replans.settle()
        assertEquals(2, plans)
        moment()
        assertEquals(2, plans, "the moment that was waiting finds nothing left to do")
    }

    @Test fun leavingChangesNothingWhenAllIsPlanned() {
        replans.now(); replans.settle()
        assertEquals(1, plans)
    }

    @Test fun aChangeThatWasUndoneBeforeTheMomentIsNotPlanned() {
        replans.now()
        store.update { it.copy(nudges = Nudges.ON) }; replans.saved()
        store.update { it.copy(nudges = Nudges()) }
        moment()
        assertEquals(1, plans)
    }

    @Test fun aBackupRestoredIsPlannedAtOnce() {
        replans.now()
        val other = Store(null, { 20446L }) {}.also { s -> s.update { it.copy(nudges = Nudges.ON) } }
        store.restore(other.export()); replans.now()
        assertEquals(2, plans)
        moment(); assertEquals(2, plans)
    }
}
