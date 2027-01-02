package dev.hossain.compose.example.circuit

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.Density
import com.google.common.truth.Truth.assertThat
import dev.hossain.compose.example.R
import dev.hossain.compose.example.data.model.Email
import dev.hossain.compose.example.ui.theme.CircuitAppTheme
import org.junit.Rule
import org.junit.Test

class ExampleMailInteractionTest {
    @get:Rule val compose = createComposeRule()

    private val email = Email("id", "Meeting", "Notes", "Alice", "alice@example.com", listOf("me@example.com"), "Today", "unread")

    @Test
    fun detailScreenHasOneBackActionAndDistinctReplyAndComposeActions() {
        val events = mutableListOf<DetailScreen.Event>()
        compose.setContent {
            CircuitAppTheme { EmailDetailContent(DetailScreen.State.Success(email, events::add)) }
        }
        compose.onNodeWithContentDescription("Reply").performClick()
        compose.onNodeWithContentDescription("Compose").performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.runOnIdle {
            assertThat(events)
                .containsExactly(
                    DetailScreen.Event.ReplyClicked,
                    DetailScreen.Event.ComposeClicked,
                    DetailScreen.Event.BackClicked,
                ).inOrder()
        }
    }

    @Test
    fun failedSendPreservesEditableDraftAndAllowsRetry() {
        val events = mutableListOf<ComposeEmailScreen.Event>()
        compose.setContent {
            CircuitAppTheme {
                ComposeEmailContent(
                    ComposeEmailScreen.State.Success(
                        to = "recipient@example.com",
                        subject = "Meeting",
                        body = "Preserved text",
                        isSaving = false,
                        errorMessage = R.string.send_failed,
                        eventSink = events::add,
                    ),
                )
            }
        }
        compose.onNodeWithText("Preserved text").assertExists()
        compose.onNodeWithText("Could not send", substring = true).assertExists()
        compose.onNodeWithText("Save Draft").performScrollTo().performClick()
        compose.onNodeWithText("Send").performScrollTo().performClick()
        compose.runOnIdle {
            assertThat(events).containsExactly(ComposeEmailScreen.Event.OnSaveDraft, ComposeEmailScreen.Event.OnSend).inOrder()
        }
    }

    @Test
    fun retryAfterMailboxLoadFailure() {
        val events = mutableListOf<InboxScreen.Event>()
        compose.setContent {
            CircuitAppTheme { Inbox(InboxScreen.State.Error(R.string.load_failed, events::add)) }
        }
        compose.onNodeWithText("Retry").performClick()
        compose.runOnIdle { assertThat(events).containsExactly(InboxScreen.Event.Retry) }
    }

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

    private fun renderInbox(wide: Boolean = false): List<InboxScreen.Event> {
        val events = mutableListOf<InboxScreen.Event>()
        compose.setContent {
            CircuitAppTheme {
                InboxListContent(
                    state = InboxScreen.State.Success(listOf(email), ScreenTab.INBOX, eventSink = events::add),
                    isWideScreen = wide,
                    onEmailClicked = { events.add(InboxScreen.Event.EmailClicked(it)) },
                )
            }
        }
        return events
    }

    @Test
    fun mailboxOpensMessageAtCurrentWindowSize() {
        val events = mutableListOf<InboxScreen.Event>()
        compose.setContent {
            CircuitAppTheme {
                Inbox(InboxScreen.State.Success(listOf(email), ScreenTab.INBOX, eventSink = events::add))
            }
        }
        compose.onNodeWithText("Meeting").performClick()
        compose.waitForIdle()
        if (events.contains(InboxScreen.Event.EmailClicked("id"))) {
            compose.runOnIdle { assertThat(events).containsExactly(InboxScreen.Event.EmailClicked("id")) }
        } else {
            compose.onNodeWithContentDescription("Reply").performClick()
            compose.runOnIdle { assertThat(events).contains(InboxScreen.Event.Reply(email)) }
        }
    }

    @Test
    fun wideInboxActionsAndFilter() {
        val events = renderInbox(wide = true)
        compose.onNodeWithText("Compose").performClick()
        compose.onNodeWithText("App Info").performClick()
        compose.onNodeWithText("Unread only").performClick()
        compose.onNodeWithText("Search emails...").performTextInput("a")
        compose.runOnIdle {
            assertThat(events).containsAtLeast(
                InboxScreen.Event.OnNewEmail,
                InboxScreen.Event.InfoClicked,
                InboxScreen.Event.OnToggleUnreadFilter(true),
                InboxScreen.Event.OnSearchQueryChanged("a"),
            )
        }
    }

    @Test
    fun swipeMarksMessageReadOnce() {
        val events = renderInbox()
        compose.onNodeWithText("Meeting").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        compose.runOnIdle { assertThat(events).containsExactly(InboxScreen.Event.OnToggleReadStatus("id", true)) }
    }

    @Test
    fun longPressSelectsWithoutOpening() {
        val events = renderInbox()
        compose.onNodeWithText("Meeting").performTouchInput { longClick() }
        compose.onNodeWithText("Mark read").performClick()
        compose.runOnIdle { assertThat(events).containsExactly(InboxScreen.Event.OnToggleReadStatus("id", true)) }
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
