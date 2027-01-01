package app.guftagu

import java.io.File
import kotlin.test.Test

/** Writes a page that shows every drawing by name, to look through after changing any: `just draw`. Does nothing without DRAWINGS_PAGE. */
class DrawingsSheet {
    @Test fun write() {
        val page = System.getenv("DRAWINGS_PAGE") ?: return
        val drawings = Content { testFiles.getValue(it) }.art.pictures
        File(page).absoluteFile.apply { parentFile.mkdirs() }.writeText("<!doctype html><meta charset=utf-8><title>Drawings</title><style>body{font:13px sans-serif;display:grid;grid-template-columns:repeat(auto-fill,160px);gap:10px}</style>" +
            drawings.entries.joinToString("\n") { (name, p) -> "<div>${p.svg()}$name</div>" })
    }
}
