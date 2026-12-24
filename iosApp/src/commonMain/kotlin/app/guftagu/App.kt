package app.guftagu

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The iPhone app's first screen: one phrase for each [day], until the practice screens are shared. */
@Composable fun App(content: Content, day: Long, nastaliq: FontFamily) {
    val phrases = content.decks.flatMap { it.phrases }
    val line = phrases[day.mod(phrases.size)].line.forSpeaker(feminine = false)
    // The Android app's colours.
    val dark = isSystemInDarkTheme()
    val ink = if (dark) Color(0xFFEDE8DD) else Color(0xFF22282C)
    Column(Modifier.fillMaxSize().background(if (dark) Color(0xFF12191E) else Color(0xFFFAF6EE)).verticalScroll(rememberScrollState()).safeDrawingPadding().padding(24.dp),
        Arrangement.spacedBy(16.dp)) {
        // Nastaliq slopes steeply and needs far more line height than Latin text.
        BasicText(line.ur, Modifier.fillMaxWidth(), TextStyle(ink, 32.sp, fontFamily = nastaliq, lineHeight = 69.sp, textDirection = TextDirection.Rtl))
        BasicText(line.hi, style = TextStyle(ink, 24.sp))
        BasicText(line.ro, style = TextStyle(ink, 17.sp))
        BasicText(line.en, style = TextStyle(ink, 17.sp))
    }
}
