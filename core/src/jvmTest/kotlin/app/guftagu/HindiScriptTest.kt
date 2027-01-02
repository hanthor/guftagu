package app.guftagu

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** docs/hindi-reading-script.md, the lines a Hindi reader records for the easiest picture books, follows books.txt. */
class HindiScriptTest {
    private val cells = { l: String -> l.split("|").map { it.trim() } }

    @Test fun scriptMatchesBooks() {
        val expected = LinkedHashMap<String, MutableList<List<String>>>()
        var id = ""
        File("../app/src/main/assets/languages/ur/books.txt").readLines(Charsets.UTF_8).forEach { l ->
            when {
                l.startsWith("# ") -> id = l.drop(2).split(" ")[0]
                l.startsWith("= ") -> expected.getOrPut(id) { mutableListOf() }.add(cells(l.drop(2)).let { listOf(it[0], it[1], it[2], it[4]) })
                l.startsWith("~") -> expected.getValue(id)[expected.getValue(id).lastIndex] = cells(l.drop(1)).let { e -> expected.getValue(id).last().dropLast(1) + e[1] }
            }
        }
        val script = LinkedHashMap<String, MutableList<List<String>>>()
        File("../docs/hindi-reading-script.md").readLines(Charsets.UTF_8).forEach { l ->
            if (l.startsWith("## ")) id = l.drop(3).substringBefore(" ")
            else if (l.startsWith("| ") && l[2].isDigit()) script.getOrPut(id) { mutableListOf() }.add(cells(l.trim('|')))
        }
        assertEquals(9, script.size, "the script covers the nine easiest books")
        script.forEach { (book, lines) -> assertEquals(expected.getValue(book), lines, "script lines of $book differ from books.txt") }
        val minutes = script.values.sumOf { it.last()[1].toDouble() } / 60
        assertTrue(minutes >= 5.5, "the script reads $minutes min, the goal is 5.5")
    }
}
