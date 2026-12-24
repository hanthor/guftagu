package app.guftagu

/** Stands in until the iPhone has a download queue. It shows the packs added from files, so that they can be turned off or removed. */
class NoDownloadsYet(private val packs: Packs) : Downloading {
    override val online = false
    override val running = false
    override val wanted = emptyList<String>()
    override val current: Offer? = null
    override val problem: String? = null
    override val metered = false
    override val places get() = packs.installed.groupBy { it.title }.map { (title, have) -> Place(title, have, emptyList(), emptyList()) }
    override val left = emptyList<Offer>()
    override val towns = emptyList<Pair<String, Int>>()
    override val queued = emptyList<Offer>()
    override val progress = 0f
    override fun progress(p: Place) = 0f
    override fun from(place: String) = emptyList<Offer>()
    override fun look() {}
    override fun get(list: List<Offer>) {}
    override fun stop(list: List<Offer>) {}
    override fun go() {}
    override fun said(e: Throwable) = Packs.said(e)
}

/** Stands in until the iPhone can send votes. */
object NoVotesYet : Posting {
    override val votes = Votes(null) {}
    override val open = false
    override fun yes() {}
    override fun no() {}
    override fun forget() {}
}
