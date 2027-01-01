package app.guftagu

import kotlin.js.json

private fun Line.data(): dynamic = json("ur" to ur, "hi" to hi, "ro" to ro, "en" to en, "man" to man)
private fun List<Line>.data(): Array<Any?> = map { it.data() }.toTypedArray()

/** A session for a learner and a guide as the page knows it: all its steps, as they come when everything is known. The page brings back what wasn't. */
internal fun Together.data(): dynamic {
    val steps = ArrayList<dynamic>(); var cur = this
    while (cur.step != null) { val s = cur.step!!
        steps.add(json("id" to s.id, "doing" to s.part.name, "checked" to s.part.checked, "helper" to s.helper.data(), "again" to s.again?.helper?.data(), "learner" to s.learner.data(), "word" to s.word.data(),
            // What the learner sees beside what they're told: a new word, or how to answer a hello.
            "said" to if (s.part == Doing.MEET || s.id.startsWith("talk:")) s.said.data() else null,
            "tries" to if (s.part == Doing.NAME) ladder(s.said) else null, "pic" to (s.picture ?: ""), "meets" to s.named, "among" to s.among.toTypedArray(), "pages" to s.pages.toTypedArray()))
        cur = cur.tap(true)
    }
    return json("steps" to steps.toTypedArray(), "rescue" to Together.RESCUE.data(), "tale" to tale)
}
/** The tries at saying [said]: tap() takes the number of a rung, and the rest tells what comes of it. */
private fun ladder(said: Line): dynamic { var t = Tries()
    return json("rungs" to Rung.entries.map { it.label }.data(), "tap" to { rung: Int -> t = t.tried(Rung.entries[rung]) }, "over" to { t.over }, "came" to { t.best > Rung.NOT_YET },
        "helper" to { t.helper(said)?.data() }, "learner" to { t.learner?.data() })
}
