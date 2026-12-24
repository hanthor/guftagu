package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The iPhone app's first screen: one phrase for each [day], until it opens the shared practice screens. */
@Composable fun App(content: Content, day: Long, fonts: Fonts) = GuftaguTheme(fonts) {
    val phrases = content.decks.flatMap { it.phrases }
    val line = phrases[day.mod(phrases.size)].line.forSpeaker(feminine = false)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.verticalScroll(rememberScrollState()).safeDrawingPadding().padding(24.dp), Arrangement.spacedBy(16.dp)) {
            Urdu(line.ur, 32, Modifier.fillMaxWidth())
            Text(line.hi, style = MaterialTheme.typography.headlineMedium)
            Text(line.ro, style = MaterialTheme.typography.bodyLarge)
            Text(line.en, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
