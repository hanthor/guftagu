package app.guftagu

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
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
    }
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
}
