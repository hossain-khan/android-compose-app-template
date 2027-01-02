package dev.hossain.compose.example.circuit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.CircuitUiEvent
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import dev.hossain.compose.example.LocalShowMessage
import dev.hossain.compose.example.R
import dev.hossain.compose.example.data.ExampleEmailValidator
import dev.hossain.compose.example.data.repository.EmailRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable

/** Screen for composing a new email or editing an existing draft. */
@Serializable
@CircuitSerializable(AppScope::class)
data class ComposeEmailScreen(
    val draftId: String? = null,
    val replyTo: String = "",
    val replySubject: String = "",
) : Screen {
    // See https://slackhq.github.io/circuit/states-and-events/
    @Stable
    sealed interface State : CircuitUiState {
        data object Loading : State

        data class Success(
            val to: String,
            val subject: String,
            val body: String,
            val isSaving: Boolean,
            val errorMessage: Int? = null,
            val hasChanges: Boolean = false,
            val eventSink: (Event) -> Unit,
        ) : State

        data class Error(
            val message: Int,
            val eventSink: (Event) -> Unit,
        ) : State
    }

    @Immutable
    sealed interface Event : CircuitUiEvent {
        data class OnToChanged(
            val to: String,
        ) : Event

        data class OnSubjectChanged(
            val subject: String,
        ) : Event

        data class OnBodyChanged(
            val body: String,
        ) : Event

        data object OnSaveDraft : Event

        data object OnSend : Event

        data object OnBack : Event
    }
}

/** Represents a pending async action triggered from the compose screen. */
private enum class PendingAction { SAVE_DRAFT, SEND }

@AssistedInject
class ComposeEmailPresenter(
    @Assisted private val navigator: Navigator,
    @Assisted private val screen: ComposeEmailScreen,
    private val emailRepository: EmailRepository,
) : Presenter<ComposeEmailScreen.State> {
    @Composable
    override fun present(): ComposeEmailScreen.State {
        val feedback = LocalShowMessage.current
        var to by rememberSaveable { mutableStateOf(screen.replyTo) }
        var subject by rememberSaveable { mutableStateOf(screen.replySubject) }
        var body by rememberSaveable { mutableStateOf("") }
        var isSaving by retain { mutableStateOf(false) }
        var isLoading by rememberSaveable { mutableStateOf(screen.draftId != null) }
        var loadError by rememberSaveable { mutableStateOf<Int?>(null) }
        var actionError by retain { mutableStateOf<Int?>(null) }
        var original by rememberSaveable { mutableStateOf(listOf(screen.replyTo, screen.replySubject, "")) }
        var pendingAction by retain { mutableStateOf<PendingAction?>(null) }

        // Load the draft if editing an existing one
        LaunchedEffect(screen.draftId) {
            if (screen.draftId != null && isLoading) {
                isLoading = true
                loadError = null
                try {
                    val drafts = emailRepository.getDraftEmails()
                    val draft = drafts.find { it.id == screen.draftId }
                    if (draft != null) {
                        to = draft.recipients.joinToString(", ")
                        subject = draft.subject
                        body = draft.body
                        original = listOf(to, subject, body)
                    } else {
                        loadError = R.string.draft_missing
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    loadError = R.string.load_failed
                } finally {
                    isLoading = false
                }
            }
        }

        // Execute pending save/send actions
        LaunchedEffect(pendingAction) {
            val action = pendingAction ?: return@LaunchedEffect
            try {
                when (action) {
                    PendingAction.SAVE_DRAFT -> emailRepository.saveDraft(to, subject, body, screen.draftId)
                    PendingAction.SEND -> emailRepository.sendEmail(to, subject, body, screen.draftId)
                }
                feedback(if (action == PendingAction.SEND) R.string.sent_success else R.string.saved)
                navigator.pop()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                actionError = if (action == PendingAction.SEND) R.string.send_failed else R.string.save_failed
            } finally {
                isSaving = false
                pendingAction = null
            }
        }

        val eventSink: (ComposeEmailScreen.Event) -> Unit = eventSink@{ event ->
            if (isSaving) return@eventSink
            when (event) {
                is ComposeEmailScreen.Event.OnToChanged -> {
                    to = event.to
                    actionError = null
                }

                is ComposeEmailScreen.Event.OnSubjectChanged -> {
                    subject = event.subject
                    actionError = null
                }

                is ComposeEmailScreen.Event.OnBodyChanged -> {
                    body = event.body
                    actionError = null
                }

                ComposeEmailScreen.Event.OnBack -> {
                    navigator.pop()
                }

                ComposeEmailScreen.Event.OnSaveDraft -> {
                    isSaving = true
                    pendingAction = PendingAction.SAVE_DRAFT
                }

                ComposeEmailScreen.Event.OnSend -> {
                    if (!ExampleEmailValidator.validRecipients(to)) return@eventSink
                    isSaving = true
                    pendingAction = PendingAction.SEND
                }
            }
        }

        return when {
            isLoading -> {
                ComposeEmailScreen.State.Loading
            }

            loadError != null -> {
                ComposeEmailScreen.State.Error(
                    message = loadError!!,
                    eventSink = eventSink,
                )
            }

            else -> {
                ComposeEmailScreen.State.Success(
                    to = to,
                    subject = subject,
                    body = body,
                    isSaving = isSaving,
                    errorMessage = actionError,
                    hasChanges = original != listOf(to, subject, body),
                    eventSink = eventSink,
                )
            }
        }
    }

    @CircuitInject(ComposeEmailScreen::class, AppScope::class)
    @AssistedFactory
    fun interface Factory {
        fun create(
            navigator: Navigator,
            screen: ComposeEmailScreen,
        ): ComposeEmailPresenter
    }
}

@CircuitInject(ComposeEmailScreen::class, AppScope::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComposeEmailContent(
    state: ComposeEmailScreen.State,
    modifier: Modifier = Modifier,
) {
    when (state) {
        is ComposeEmailScreen.State.Loading -> {
            Box(
                modifier =
                    modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        }

        is ComposeEmailScreen.State.Error -> {
            Box(
                modifier =
                    modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(state.message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.padding(16.dp),
                    )
                    Button(onClick = { state.eventSink(ComposeEmailScreen.Event.OnBack) }) {
                        Text(stringResource(R.string.mail_go_back))
                    }
                }
            }
        }

        is ComposeEmailScreen.State.Success -> {
            val validRecipients = ExampleEmailValidator.validRecipients(state.to)
            var confirmDiscard by rememberSaveable { mutableStateOf(false) }

            fun goBack() {
                if (state.isSaving) return
                if (state.hasChanges) confirmDiscard = true else state.eventSink(ComposeEmailScreen.Event.OnBack)
            }
            BackHandler(enabled = state.hasChanges || state.isSaving) { goBack() }
            if (confirmDiscard) {
                AlertDialog(
                    onDismissRequest = { confirmDiscard = false },
                    title = { Text(stringResource(R.string.discard_changes)) },
                    confirmButton = {
                        TextButton(onClick = { state.eventSink(ComposeEmailScreen.Event.OnBack) }) {
                            Text(stringResource(R.string.discard))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { confirmDiscard = false }) { Text(stringResource(R.string.keep_editing)) }
                    },
                )
            }
            val gradientTopColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.14f)
            val surfaceColor = MaterialTheme.colorScheme.surface
            Box(
                modifier =
                    modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops =
                                    arrayOf(
                                        0.0f to gradientTopColor,
                                        0.3f to surfaceColor,
                                    ),
                            ),
                        ),
            ) {
                Scaffold(
                    containerColor = Color.Transparent,
                    topBar = {
                        CenterAlignedTopAppBar(
                            title = { Text(stringResource(R.string.mail_compose_email)) },
                            colors =
                                TopAppBarDefaults.topAppBarColors(
                                    containerColor = Color.Transparent,
                                ),
                            navigationIcon = {
                                IconButton(onClick = ::goBack, enabled = !state.isSaving) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.arrow_back_24dp),
                                        contentDescription = stringResource(R.string.mail_back),
                                    )
                                }
                            },
                        )
                    },
                ) { innerPadding ->
                    val focusManager = LocalFocusManager.current

                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .consumeWindowInsets(innerPadding),
                    ) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .imePadding()
                                    .verticalScroll(rememberScrollState())
                                    .padding(16.dp),
                        ) {
                            OutlinedTextField(
                                value = state.to,
                                isError = state.to.isNotBlank() && !validRecipients,
                                supportingText = {
                                    if (!validRecipients) Text(stringResource(R.string.recipient_hint))
                                },
                                onValueChange = { state.eventSink(ComposeEmailScreen.Event.OnToChanged(it)) },
                                label = { Text(stringResource(R.string.mail_to)) },
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(id = R.drawable.baseline_person_24),
                                        contentDescription = null,
                                    )
                                },
                                keyboardOptions =
                                    KeyboardOptions(
                                        keyboardType = KeyboardType.Email,
                                        imeAction = ImeAction.Next,
                                    ),
                                keyboardActions =
                                    KeyboardActions(
                                        onNext = { focusManager.moveFocus(FocusDirection.Down) },
                                    ),
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !state.isSaving,
                                singleLine = true,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = state.subject,
                                onValueChange = { state.eventSink(ComposeEmailScreen.Event.OnSubjectChanged(it)) },
                                label = { Text(stringResource(R.string.mail_subject)) },
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(id = R.drawable.edit_24dp),
                                        contentDescription = null,
                                    )
                                },
                                keyboardOptions =
                                    KeyboardOptions(
                                        keyboardType = KeyboardType.Text,
                                        capitalization = KeyboardCapitalization.Sentences,
                                        imeAction = ImeAction.Next,
                                    ),
                                keyboardActions =
                                    KeyboardActions(
                                        onNext = { focusManager.moveFocus(FocusDirection.Down) },
                                    ),
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !state.isSaving,
                                singleLine = true,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = state.body,
                                onValueChange = { state.eventSink(ComposeEmailScreen.Event.OnBodyChanged(it)) },
                                label = { Text(stringResource(R.string.mail_body)) },
                                keyboardOptions =
                                    KeyboardOptions(
                                        keyboardType = KeyboardType.Text,
                                        capitalization = KeyboardCapitalization.Sentences,
                                    ),
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .height(200.dp),
                                enabled = !state.isSaving,
                                maxLines = 10,
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            if (state.errorMessage != null) {
                                Text(
                                    text = stringResource(state.errorMessage),
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.padding(bottom = 16.dp),
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { state.eventSink(ComposeEmailScreen.Event.OnSaveDraft) },
                                    modifier = Modifier.weight(1f),
                                    enabled = !state.isSaving,
                                ) {
                                    Text(stringResource(R.string.mail_save_draft))
                                }
                                Spacer(modifier = Modifier.padding(horizontal = 8.dp))
                                Button(
                                    onClick = { state.eventSink(ComposeEmailScreen.Event.OnSend) },
                                    modifier = Modifier.weight(1f),
                                    enabled = validRecipients && !state.isSaving,
                                ) {
                                    Text(stringResource(R.string.mail_send))
                                }
                            }
                        }

                        if (state.isSaving) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                }
            }
        }
    }
}
