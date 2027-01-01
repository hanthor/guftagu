@file:OptIn(ExperimentalJsExport::class)
package app.guftagu

import kotlinx.serialization.json.*
import kotlin.js.json

/** What the web version sees of the votes on activities ([Ratings]). [keep] puts them in the browser, and the page does the sending. */
@JsExport
class WebRatings internal constructor(initial: String?, private val keep: (String) -> Unit, private val store: Store, private val tally: () -> Tally, private val say: (String, Array<Any>) -> String) {
    private fun tr(en: String) = say(en, emptyArray())
    private lateinit var ratings: Ratings
    init { ratings = Ratings(initial) { keep(ratings.save().toString()) } }
    private fun RoadItem.data(): dynamic = json("id" to id, "title" to tr(title), "sub" to tr(sub), "pic" to picture, "level" to phase)
    fun all(): Array<Any?> = Road.activities.map { it.data() }.toTypedArray()
    /** The activity that the page at [path] belongs to, and the one to ask about today, or null. */
    fun at(path: String): dynamic = Road.at(path, web = true)?.data()
    fun ask(): dynamic = ratings.ask(tally(), store.day())?.data()
    fun buttons(): Array<Any?> = Verdict.entries.map { json("id" to it.wire, "label" to tr(it.label)) }.toTypedArray()
    fun flaws(): Array<Any?> = Flaw.entries.map { json("id" to it.wire, "label" to tr(it.label)) }.toTypedArray()
    fun mine(id: String): dynamic = ratings.given[id]?.let { r -> json("vote" to r.verdict.wire, "why" to r.why.map { it.wire }.toTypedArray()) }
    private fun done(id: String) = Road.done(id, tally())
    fun vote(id: String, vote: String) = ratings.vote(id, Verdict.entries.first { it.wire == vote }, done(id), store.day())
    fun why(id: String, flaw: String) = ratings.why(id, Flaw.entries.first { it.wire == flaw }, done(id))
    fun pass(id: String) = ratings.pass(id, store.day())
    /** What is to be sent, as the service reads it, or "" for nothing; and [sent] once it has arrived. */
    fun batch(): String = ratings.batch()?.toString().orEmpty()
    fun sent(batch: String) { ratings.sent(Json.parseToJsonElement(batch).jsonArray); keep(ratings.save().toString()) }
}
