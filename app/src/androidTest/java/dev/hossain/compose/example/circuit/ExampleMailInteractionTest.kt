package dev.hossain.compose.example.circuit

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import com.google.common.truth.Truth.assertThat
import dev.hossain.compose.example.data.model.Email
import dev.hossain.compose.example.ui.theme.CircuitAppTheme
import org.junit.Rule
import org.junit.Test

class ExampleMailInteractionTest {
    @get:Rule val compose = createComposeRule()

    private val email = Email("id", "Meeting", "Notes", "Alice", "alice@example.com", listOf("me@example.com"), "Today", "unread")

    @Test
    fun invalidRecipientAndDiscardProtection() {
        val events = mutableListOf<ComposeEmailScreen.Event>()
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            CircuitAppTheme {
                ComposeEmailContent(
                    ComposeEmailScreen.State.Success("invalid", "Hello", "Text", false, hasChanges = true, eventSink = events::add),
                )
            }
        }
        compose.onNodeWithText("Send").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Back").performClick()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Keep editing").performClick()
        compose.runOnIdle { assertThat(events).isEmpty() }
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Discard").performClick()
        compose.runOnIdle { assertThat(events).containsExactly(ComposeEmailScreen.Event.OnBack) }
    }

    @Test
    fun undoRestoresDraftWithoutDeletingIt() {
        val events = mutableListOf<InboxScreen.Event>()
        compose.setContent {
            CircuitAppTheme {
                Inbox(InboxScreen.State.Success(listOf(email), ScreenTab.DRAFTS, eventSink = events::add))
            }
        }
        compose.onNodeWithContentDescription("Delete draft").performClick()
        compose.onNodeWithText("Undo").performClick()
        compose.onNodeWithContentDescription("Delete draft").assertExists()
        compose.runOnIdle { assertThat(events).isEmpty() }
    }

    @Test
    fun unreadStatusAtLargeFontScale() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                CircuitAppTheme { ExpressiveEmailItem(email, onClick = {}) }
            }
        }
        compose.onNodeWithText("Meeting").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Unread"))
    }

    @Test
    fun sentMessageOpens() {
        val events = mutableListOf<InboxScreen.Event>()
        compose.setContent {
            CircuitAppTheme {
                SentListContent(InboxScreen.State.Success(listOf(email), ScreenTab.SENT, eventSink = events::add))
            }
        }
        compose.onNodeWithText("Meeting").performClick()
        compose.runOnIdle { assertThat(events).containsExactly(InboxScreen.Event.EmailClicked("id")) }
    }
}
