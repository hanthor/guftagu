package app.guftagu

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Feedback
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Active screen's public feedback target, or null on private/nurturer screens. */
val LocalFeedbackTarget = compositionLocalOf<FeedbackTarget?> { null }

/** The activity that the page on screen belongs to, by [RoadItem.id], so that feedback about it can begin with a vote. */
val LocalActivity = compositionLocalOf<String?> { null }

/** Compact voluntary feedback overlay with quick tags and optional free-form text (kept in-tree to avoid Popup+TextField bugs). */
@OptIn(ExperimentalLayoutApi::class, ExperimentalComposeUiApi::class)
@Composable fun FeedbackOverlay(
    env: Env,
    target: FeedbackTarget,
    onDismiss: () -> Unit,
    onSent: () -> Unit,
) {
    val selected = remember { mutableStateListOf<String>() }
    var noteText by rememberSaveable(target.kind, target.target) { mutableStateOf("") }
    val showLabel = target.label.isNotBlank() && (!env.settings.urduOnly || !Regex("[A-Za-z]").containsMatchIn(target.label))
    val canSend = selected.isNotEmpty() || noteText.trim().isNotEmpty()

    BackHandler(onBack = onDismiss)
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize()
                .background(Color.Black.copy(alpha = 0.5f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .imePadding(),
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(tr("Send feedback"), style = MaterialTheme.typography.headlineSmall)
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LocalActivity.current?.takeIf { target.kind != "word" }?.let { Text(tr("Should we keep this activity?"), style = MaterialTheme.typography.titleSmall); Ballot(env, it, bare = true); HorizontalDivider() }
                    if (showLabel) Text(target.label, style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        FeedbackTag.entries.forEach { tag ->
                            val isOn = tag.wire in selected
                            FilterChip(
                                selected = isOn,
                                onClick = {
                                    if (isOn) selected.remove(tag.wire)
                                    else if (selected.size < FeedbackNote.MAX_TAGS) selected.add(tag.wire)
                                },
                                label = { Text(tr(tag.label)) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { if (it.length <= FeedbackNote.MAX_NOTE) noteText = it },
                        label = { Text(tr("Anything else? (optional)")) },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Quiet("Sent without your name or account. Leave out anything personal.")
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(tr("Cancel")) }
                    TextButton(
                        enabled = canSend,
                        onClick = {
                            val appCode = if (!env.settings.urduOnly) "en" else if (env.settings.appInHi) "hi" else "ur"
                            val note = FeedbackNote(
                                kind = target.kind,
                                target = target.target,
                                tags = selected.toList(),
                                note = noteText,
                                phase = env.settings.effectivePhase,
                                spectrum = env.settings.effectiveSpectrum,
                                app = appCode,
                                surface = "android",
                            )
                            if (env.post.sendFeedback(note)) onSent()
                            onDismiss()
                        },
                    ) { Text(tr("Send")) }
                }
            }
        }
    }
}

/** Subtle top-bar icon button opening [FeedbackOverlay] at the enclosing screen root. */
@Composable fun FeedbackIconButton(onClick: () -> Unit) {
    IconButton(onClick) {
        Icon(Icons.Outlined.Feedback, contentDescription = tr("Send feedback"))
    }
}
