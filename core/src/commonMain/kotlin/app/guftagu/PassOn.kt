package app.guftagu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.*

/** Somebody who was told a story: [who] they are, as the learner will remember them, and the [day] they heard it. */
data class HeardIt(val day: Long, val who: String)

/** What the learner decided about a story: it may be told to others, or it's [PRIVATE]. */
enum class MayTell(val wire: String) { OPEN("open"), PRIVATE("private") }

/** How one story is going round. [name] is what somebody else's story is called, with names left out. It is blank for the learner's own, which have a title already. */
data class Going(val may: MayTell? = null, val name: String = "", val told: List<HeardIt> = emptyList())

/**
 * Which stories may be told, and who has heard each. It is about other people, so like [People] it isn't part of [Store], which goes into backups.
 * Each platform gives it a file of its own on the device, written through [persist].
 */
class PassedOn(initial: String? = null, private val persist: (String) -> Unit = {}) {
    var all by mutableStateOf(emptyMap<String, Going>()); private set

    init { initial?.let { runCatching { decode(it) }.getOrNull() }?.let { all = it } }

    fun of(key: String) = all[key] ?: Going()
    /** [who] has heard it. False if nobody is named. */
    fun told(key: String, who: String, day: Long): Boolean {
        val name = who.trim().take(Meeting.WHO); if (name.isEmpty()) return false
        put(key, of(key).let { it.copy(told = it.told + HeardIt(day, name)) }); return true
    }
    fun untold(key: String, n: Int) = put(key, of(key).let { it.copy(told = it.told.filterIndexed { i, _ -> i != n }) })
    /** Somebody else's story may be told as [name]. False, and nothing is kept, if that is empty or has the name of [teller] in it. */
    fun allow(key: String, name: String, teller: String): Boolean {
        val t = name.trim().take(Tales.LETTERS); if (t.isEmpty() || PassOn.names(t, teller)) return false
        put(key, of(key).copy(may = MayTell.OPEN, name = t)); return true
    }
    /** It isn't to be told, so what it was called goes too. */
    fun close(key: String) = put(key, of(key).copy(may = MayTell.PRIVATE, name = ""))
    /** Nothing has been decided about it after all. */
    fun reopen(key: String) = put(key, of(key).copy(may = null, name = ""))
    /** The story itself is gone. */
    fun forget(key: String) { if (key in all) { all = all - key; save() } }

    private fun put(key: String, g: Going) { all = all + (key to g); save() }
    private fun save() = persist(JsonObject(all.mapValues { (_, g) -> buildJsonObject {
        g.may?.let { put("may", it.wire) }; put("name", g.name); put("told", JsonArray(g.told.map { h -> buildJsonObject { put("day", h.day); put("who", h.who) } }))
    } }).toString())
    private fun decode(json: String) = Json.parseToJsonElement(json).jsonObject.mapValues { (_, e) -> e.jsonObject.let { o ->
        val may = o["may"]?.jsonPrimitive?.content
        // A decision this version doesn't know is taken for the careful one.
        Going(may?.let { w -> MayTell.entries.find { it.wire == w } ?: MayTell.PRIVATE }, o["name"]?.jsonPrimitive?.content.orEmpty(),
            o["told"]?.jsonArray.orEmpty().map { it.jsonObject }.map { h -> HeardIt(h.getValue("day").jsonPrimitive.long, h.getValue("who").jsonPrimitive.content) })
    } }
}

/** A story there is to tell: one the learner tells themselves, as a [tale], or a recording of somebody else's, as a [story]. */
class Tellable(val key: String, val tale: Tale?, val story: PrivateStory?, val going: Going) {
    /** Whether it belongs to somebody else, or to somebody the app knows nothing of: a story both have heard, in the pair's own words. */
    val theirs get() = tale == null || tale.kind == TaleKind.BACK && tale.about.isEmpty()
    val private get() = going.may == MayTell.PRIVATE
    /** Whether it may be told. Somebody else's may only once the learner has said so, and has a name for it that gives nobody away. */
    val open get() = !private && (!theirs || going.may == MayTell.OPEN && going.name.isNotEmpty())
    val undecided get() = theirs && going.may == null
    private val begun get() = tale?.parts.orEmpty().filter { it.told }
    /** Whether the guide has heard it, who is the first to. */
    val guided get() = begun.isNotEmpty()
    /** How many different people have heard it, the guide among them. */
    val people get() = going.told.distinctBy { it.who.lowercase() }.size + if (guided) 1 else 0
    /** The last day it was told, or null if it never was. */
    val last get() = (going.told.map { it.day } + begun.map { it.day }).maxOrNull()
}

/** The same story for one person after another: each telling is better than the one before. */
object PassOn {
    /** The page with every story, or with one of them by its key. */
    const val PAGE = "passon"
    /** After this many people a story isn't suggested any more. By then it comes easily. */
    const val PEOPLE = 5
    /** How many days a story rests before it is suggested again. */
    const val REST = 3
    /** The level from which Today suggests telling one, and for how many days it is quiet after one was told or left. */
    const val FROM = 4
    const val QUIET = 2

    fun key(t: Tale) = "tale:${t.id}"
    /** For a recording, by its id. */
    fun key(story: String) = "story:$story"

    /**
     * Everything there is to tell, the latest first. Of the recordings, those made for something else, such as a picture story or a guide's telling of what the learner told, are left out.
     */
    fun all(store: Store, stories: Collection<PrivateStory>, passed: PassedOn): List<Tellable> {
        val used = store.events.values.mapTo(HashSet()) { it.story }; store.tales.values.forEach { t -> t.parts.mapTo(used) { it.story } }
        return store.tales.values.sortedByDescending { it.at }.map { t -> key(t).let { Tellable(it, t, null, passed.of(it)) } } +
            stories.filter { it.id !in used && it.newWord == null && it.retold == null && it.discussion == null && it.friend.isEmpty() && (it.source != StorySource.NURTURER || it.sent) }
                .sortedByDescending { it.createdAt }.map { s -> key(s.id).let { Tellable(it, null, s, passed.of(it)) } }
    }

    /** Those of [all] to tell again, or for the first time if somebody else's may now be told. What was told longest ago comes first. */
    fun due(all: List<Tellable>, today: Long): List<Tellable> = all.filter { t -> t.open && t.people < PEOPLE && (t.last?.let { today - it >= REST } ?: t.theirs) }
        .sortedBy { it.last ?: Long.MIN_VALUE }
    /** What Today suggests, or null if it's not the time. */
    fun today(all: List<Tellable>, store: Store): Tellable? = if (time(store)) due(all, store.day()).firstOrNull() else null
    fun time(store: Store) = store.settings.effectivePhase >= FROM && !store.settings.listenOnly && listOfNotNull(store.finished[PAGE], store.passed[PAGE]).none { store.day() - it < QUIET }

    /** The learner told [key] to [who] on [day]. The progress only keeps that something was told. */
    fun told(key: String, who: String, day: Long, passed: PassedOn, store: Store) = passed.told(key, who, day).also { if (it) store.finish(PAGE) }

    /** Who hasn't heard [t], of those the learner has met or told something else. Whoever told it to them isn't among them. */
    fun others(t: Tellable, people: People, passed: PassedOn): List<String> {
        val had = t.going.told.mapTo(HashSet()) { it.who.lowercase() }
        return (people.all.map { it.who } + passed.all.values.flatMap { it.told }.sortedByDescending { it.day }.map { it.who })
            .distinctBy { it.lowercase() }.filter { it.lowercase() !in had && !(t.story != null && names(it, t.story.speaker)) }
    }

    /** Whether [text] has a name of [teller] in it, or any part of one. Only what is written alike is found. */
    fun names(text: String, teller: String): Boolean {
        fun words(s: String) = s.lowercase().split(Regex("[\\s.,;:!?()\"'’·\\-۔،؟।]+")).filter { it.length > 1 }
        val theirs = words(teller).toSet() - PLAIN
        return words(text).any { it in theirs }
    }
    /** What stands for a name when there is none, and words that go with many. */
    private val PLAIN = setOf("guide", "personal", "the", "my", "and", "of", "from", "जी", "की", "के", "का", "मेरी", "मेरे", "और", "جی", "کی", "کے", "کا", "میری", "میرے", "اور", "ji", "ki", "ke", "ka", "meri", "mere", "mera", "aur")

    /** How to begin: with one's own story, and with somebody else's. */
    val MINE = Line("میں آپ کو ایک بات سنانا {چاہتا/چاہتی} ہوں۔ آپ کے پاس دو منٹ ہیں؟", "मैं आपको एक बात सुनाना {चाहता/चाहती} हूँ। आपके पास दो मिनट हैं?", "main aap ko ek baat sunaana {chaahta/chaahti} hoon. aap ke paas do minute hain?", "There's something I'd like to tell you. Do you have two minutes?")
    val THEIRS = Line("مجھے کسی نے ایک بات سنائی تھی۔ کس نے، یہ نہیں بتا {سکتا/سکتی}، پر بات بہت دلچسپ ہے۔", "मुझे किसी ने एक बात सुनाई थी। किसने, यह नहीं बता {सकता/सकती}, पर बात बहुत दिलचस्प है।", "mujhe kisi ne ek baat sunaai thi. kis ne, yeh nahin bata {sakta/sakti}, par baat bahut dilchasp hai.", "Someone told me something. I can't say who, but it's very interesting.")
    /** And what to ask once it is told. */
    val AFTER = Line("کیا آپ کے ساتھ بھی کبھی ایسا کچھ ہوا ہے؟", "क्या आपके साथ भी कभी ऐसा कुछ हुआ है?", "kya aap ke saath bhi kabhi aisa kuchh hua hai?", "Has anything like that ever happened to you?")
}
