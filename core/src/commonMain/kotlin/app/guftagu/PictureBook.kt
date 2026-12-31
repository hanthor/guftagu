package app.guftagu

/**
 * The learner's talking picture dictionary, as docs/spec/phase-1.md sets out under P1-05: one numbered set of every picture whose name they have heard, in the order in which they met them.
 * A picture joins when it is named: in a pack, with a helper, in a routine or on a board, and whether or not they went on to the end.
 * [Store.pictures] keeps the order, so a picture's number never changes.
 */
object PictureBook {
    /** The pictures so far. The first is number 1. */
    fun items(content: Content, store: Store): List<PointItem> {
        val named = named(content)
        return store.pictures.flatMap { e -> if (':' in e) whole(content, e.split(' ')) else listOf(e) }.distinct().mapNotNull { named[it] }
    }

    private fun named(content: Content): Map<String, PointItem> = (deeds(content.routines) + content.pointing.flatMap { it.items }).associateBy { it.picture }
    /** What the packs, routines and boards with these [keys] hold: some finished before each picture was kept by itself, all on one day. */
    private fun whole(content: Content, keys: List<String>): List<String> =
        content.pointing.filter { it.key in keys }.flatMap { p -> p.items.map { it.picture } } + deeds(content.routines.filter { it.key in keys }).map { it.picture } +
            content.boards.filter { it.key in keys }.flatMap { b -> b.things.mapNotNull { of(it, content) } }

    /** Things to do that have one picture. "Sit down, and then clap" is made of two that are here already. */
    private fun deeds(routines: List<Routine>) = routines.flatMap { it.commands }.mapNotNull(::deed)
    fun deeds(routine: Routine) = deeds(listOf(routine))
    private fun deed(c: Command) = c.deeds.singleOrNull()?.takeIf { !it.not }?.let { PointItem(it.picture, c.line, doing = true) }

    // What each kind of step names, or null when it asks for something met before.
    fun of(s: PointStep): String? = s.item.picture.takeIf { s.naming }
    fun of(s: CommandStep): String? = if (s.showing) deed(s.command)?.picture else null
    fun of(s: MoveStep, content: Content): String? = if (s.part == Moving.LOOK) of(s.thing, content) else null
    /** A thing on a board is drawn a little differently, so it is found by its name. */
    private fun of(t: Movable, content: Content): String? = content.pointing.firstNotNullOfOrNull { p -> p.items.find { it.line.ur == t.line.ur } }?.picture
}
