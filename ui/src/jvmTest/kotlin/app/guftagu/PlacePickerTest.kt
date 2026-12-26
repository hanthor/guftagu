package app.guftagu

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.test.runComposeUiTest
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

@OptIn(ExperimentalTestApi::class)
class PlacePickerTest {
    private val assets = File("../app/src/main/assets/languages/ur")
    private val content = Content { File(assets, it).readText() }
    private val store = Store(null, { 20810 }) {}.apply { update { it.withSpectrum(3) } }
    private val towns = object : Downloading by NoDownloads { override val towns = listOf("Lucknow" to 400) }
    private val packs = Packs(File("build/no-packs").toOkioPath()) { throw okio.IOException("offline") }

    @Test fun pakistanCanBeChosenThoughNothingWasRecordedThere() = runComposeUiTest {
        val env = Env(content, store, Mute, Deaf, NoTape, NoClips, towns, packs, NoPost, FakePhone(), lazy { Dictionary("", "") }, { it() }, {})
        setContent { CompositionLocalProvider(LocalTongue provides Tongue(Words(""), false, false)) { PlacePicker(env) } }
        onNodeWithText("Pakistan").performClick()
        assertEquals(Places.PAKISTAN to "ur", store.settings.place to store.settings.voice)
    }

    // Without towns [PlacePicker] shows nothing, so the only Pakistan chip is the one under "Focus variety".
    @Test fun pakistanFocusInSettingsSpeaksWithTheUrduVoice() = runComposeUiTest {
        val env = Env(content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, packs, NoPost, FakePhone(), lazy { Dictionary("", "") }, { it() }, {})
        setContent { CompositionLocalProvider(LocalTongue provides Tongue(Words(""), false, false)) { GuftaguTheme(Fonts(FontFamily.Default, FontFamily.Default), false) { ProgressTab(env, Modifier) {} } } }
        onNodeWithText("Pakistan").performScrollTo().performClick()
        assertEquals(Places.PAKISTAN to "ur", store.settings.place to store.settings.voice)
    }
}
