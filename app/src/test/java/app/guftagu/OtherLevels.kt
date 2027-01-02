package app.guftagu

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeTestRule

/** Speaking keeps the levels other than the learner's behind one shut fold; a test that wants something from one of them opens it first. */
internal fun ComposeTestRule.openOtherLevels() {
    val shut = onAllNodesWithTag("fold_shut")
    if (shut.fetchSemanticsNodes().isNotEmpty()) { shut.onFirst().run { runCatching { performScrollTo() }; performClick() }; waitForIdle() }
}
