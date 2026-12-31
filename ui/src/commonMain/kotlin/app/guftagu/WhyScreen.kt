package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

/** Why the phone is about to ask for a permission, with one button to [go] on to its question. */
@Composable internal fun WhyScreen(why: String, go: () -> Unit, back: () -> Unit) {
    val way = LocalLayoutDirection.current
    Dialog(back, wholeScreen()) { CompositionLocalProvider(LocalLayoutDirection provides way) {
        Scaffold(bottomBar = { Column(Modifier.navigationBarsPadding().padding(16.dp)) { Primary("Continue", onClick = go) } }) { pad ->
            Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(24.dp)) {
                Text(tr(why), style = MaterialTheme.typography.headlineSmall)
            }
        }
    } }
}
