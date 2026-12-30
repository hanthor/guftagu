package app.guftagu

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.test.runComposeUiTest
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

@OptIn(ExperimentalTestApi::class)
class PlacePickerTest {
    private val assets = File("../app/src/main/assets/languages/ur")
    private val content = Content { File(assets, it).readText() }
    private val store = Store(null, { 20810 }) {}.apply { update { it.withSpectrum(3) } }
    private var towns: Downloading = object : Downloading by NoDownloads { override val towns = listOf("Lucknow" to 400) }
    private val packs = Packs(File("build/no-packs").toOkioPath()) { throw okio.IOException("offline") }

    @Test fun pakistanCanBeChosenThoughNothingWasRecordedThere() = runComposeUiTest {
        val env = Env(content, store, Mute, Deaf, NoTape, NoClips, towns, packs, NoPost, FakePhone(), lazy { Dictionary("", "") }, { it() }, {})
        setContent { CompositionLocalProvider(LocalTongue provides Tongue(Words(""), false, false)) { PlacePicker(env) } }
        onNodeWithText("Pakistan").performClick()
        assertEquals(Places.PAKISTAN to "ur", store.settings.place to store.settings.voice)
    }

    private fun ComposeUiTest.settings() {
        val env = Env(content, store, Mute, Deaf, NoTape, NoClips, towns, packs, NoPost, FakePhone(), lazy { Dictionary("", "") }, { it() }, {})
        setContent { CompositionLocalProvider(LocalTongue provides Tongue(Words(""), false, false)) { GuftaguTheme(Fonts(FontFamily.Default, FontFamily.Default), false) { ProgressTab(env, Modifier) {} } } }
        waitForIdle(); openSettings()
    }
    /** Settings on You are shut until asked for. */
    private fun ComposeUiTest.openSettings() { val shut = onAllNodesWithTag("fold_shut"); if (shut.fetchSemanticsNodes().isNotEmpty()) { shut.onFirst().run { runCatching { performScrollTo() }; performClick() }; waitForIdle() } }
    private fun ComposeUiTest.has(text: String) = onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()

    // Settings has one place selector, the chips under "Focus variety". [onNodeWithText] fails if there are two.
    @Test fun settingsChoosesThePlaceInOneRowAndBringsBackItsRecordings() = runComposeUiTest {
        val lucknow = Offer("lucknow", "Lucknow", 1, 400, 60, 1, "https://example.org/lucknow.zip", "")
        towns = object : Downloading by towns { override fun from(place: String) = if (place == "Lucknow") listOf(lucknow) else emptyList() }
        store.update { it.copy(placesOff = setOf("Lucknow", "Hyderabad"), askedMore = true) }
        settings()
        assertFalse(has("Which place do you want to hear most?"))
        onNodeWithText("Lucknow").performScrollTo().performClick()
        assertEquals(setOf("Hyderabad") to false, store.settings.placesOff to store.settings.askedMore)
    }

    @Test fun pakistanFocusInSettingsSpeaksWithTheUrduVoiceAndSaysSo() = runComposeUiTest {
        settings()
        onNodeWithText("Pakistan").performScrollTo().performClick()
        assertEquals(Places.PAKISTAN to "ur", store.settings.place to store.settings.voice)
        assertTrue(has("Reading aloud uses Pakistani Urdu where the phone has it."))
        assertTrue(has("Speech check listens in Pakistani Urdu where the phone has it."))
    }

    @Test fun withHindiLeadingTheNoteSaysHindiComesFirst() = runComposeUiTest {
        store.update { it.withSpectrum(2) }
        settings()
        onNodeWithText("Pakistan").performScrollTo().performClick()
        assertTrue(has("Reading aloud uses Hindi first."))
        assertTrue(has("Speech check listens in Hindi first."))
        assertFalse(has("Reading aloud uses Pakistani Urdu"))
    }

    @Test fun onboardingPlacePickerHidesSinglePlaceOfferAndExplainsSmallTowns() = runComposeUiTest {
        val nashik = Offer("maharashtra", "Maharashtra", 1, 27, 5, 1_000_000, "https://example.org/mh.zip", "", mapOf("Nashik" to 27))
        val dl = Offer("delhi", "Delhi", 1, 471, 80, 10_000_000, "https://example.org/dl.zip", "", mapOf("Delhi" to 471))
        towns = object : Downloading by NoDownloads {
            override val towns = listOf("Delhi" to 471, "Nashik" to 27)
            override val left = listOf(dl, nashik)
            override fun from(place: String) = if (place == "Nashik") listOf(nashik) else if (place == "Delhi") listOf(dl) else emptyList()
        }
        val env = Env(content, store, Mute, Deaf, NoTape, NoClips, towns, packs, NoPost, FakePhone(), lazy { Dictionary("", "") }, { it() }, {})
        setContent { CompositionLocalProvider(LocalTongue provides Tongue(Words(""), false, false)) { GuftaguTheme(Fonts(FontFamily.Default, FontFamily.Default), false) { PlacePicker(env, showOffer = false) } } }
        onNodeWithText("Nashik · 27").performClick()
        assertEquals("Nashik", store.settings.place)
        assertTrue(has("Nashik has 27 recordings so far"))
        assertFalse(has("Voices from Nashik"))
        assertFalse(has("Download ·"))
    }

    @Test fun libraryScreenShowsSortedPlaceCountsAndRecoveryButtons() = runComposeUiTest {
        val clipTemplate = content.clips.first()
        val delhiClips = (1..5).map { clipTemplate.copy(id = "d$it", title = "Cooking", sub = "Delhi", seconds = 15f) }
        val nashikClips = (1..2).map { clipTemplate.copy(id = "n$it", title = "Cooking", sub = "Nashik", seconds = 30f) }
        val fakePacks = object {
            val dir = File("build/test-packs-ui").apply { mkdirs() }
        }
        val env = Env(
            content,
            store,
            Mute,
            Deaf,
            NoTape,
            NoClips,
            towns,
            Packs(fakePacks.dir.toOkioPath()) { throw okio.IOException("offline") },
            NoPost,
            FakePhone(),
            lazy { Dictionary("", "") },
            { it() },
            {},
        )
        // Install synthetic packs by writing minimal pack.json + clips.txt + dummy ogg files.
        fun writePack(id: String, title: String, clips: List<Clip>) {
            val pDir = File(fakePacks.dir, id).apply { deleteRecursively(); mkdirs() }
            File(pDir, "pack.json").writeText("""{"format":1,"id":"$id","title":"$title","version":1,"credit":"test","source":"https://example.org","licence":"CC BY 4.0"}""")
            val txt = clips.joinToString("\n\n") { c ->
                "# ${c.id} | ${c.step} | ${c.title} | ${c.sub} | ${c.who} | ${c.seconds}\n= 0 | ${c.seconds} | پانی دو | पानी दो | paani do | Give water"
            }
            File(pDir, "clips.txt").writeText(txt)
            clips.forEach { File(pDir, "${it.id}.ogg").writeBytes(byteArrayOf(0)) }
        }
        writePack("delhi", "Delhi", delhiClips)
        writePack("maharashtra", "Maharashtra", nashikClips)
        env.packs.load()
        try {
            setContent { CompositionLocalProvider(LocalTongue provides Tongue(Words(""), false, false)) { GuftaguTheme(Fonts(FontFamily.Default, FontFamily.Default), false) { LibraryScreen(env, "food") {} } } }
            waitForIdle()
            assertTrue(has("Delhi · 5"))
            assertTrue(has("Maharashtra · 2"))
            // Narrow to Maharashtra (2 clips) -> shows recovery button to return to full pool.
            onNodeWithText("Maharashtra · 2").performClick()
            waitForIdle()
            assertTrue(has("Show all places"))
            // Combining with Under 20 s yields 0 matches -> shows both Show all places and Clear filters.
            onNodeWithText("Under 20 s").performClick()
            waitForIdle()
            assertTrue(has("Nothing here with these choices."))
            assertTrue(has("Show all places"))
            assertTrue(has("Clear filters"))
            onNodeWithText("Show all places", substring = true).performClick()
            waitForIdle()
            assertFalse(has("Nothing here with these choices."))
        } finally {
            fakePacks.dir.deleteRecursively()
        }
    }
}
