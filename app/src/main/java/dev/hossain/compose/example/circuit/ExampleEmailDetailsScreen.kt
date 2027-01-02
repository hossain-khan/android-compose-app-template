package dev.hossain.compose.example.circuit

// -------------------------------------------------------------------------------------
//
// THIS IS AN EXAMPLE FILE WITH CIRCUIT SCREENS AND PRESENTERS
// Example content is taken from https://slackhq.github.io/circuit/tutorial/
//
// You should delete this file and create your own screens with presenters.
//
//  -------------------------------------------------------------------------------------

import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.CircuitUiEvent
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import dev.hossain.compose.example.R
import dev.hossain.compose.example.data.ExampleEmailValidator
import dev.hossain.compose.example.data.model.Email
import dev.hossain.compose.example.data.repository.EmailRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable

// See https://slackhq.github.io/circuit/screen/
@Serializable
@CircuitSerializable(AppScope::class)
data class DetailScreen(
    val emailId: String,
    val sent: Boolean = false,
) : Screen {
    // See https://slackhq.github.io/circuit/states-and-events/
    @Stable
    sealed interface State : CircuitUiState {
        data object Loading : State

        data class Success(
            val email: Email,
            val eventSink: (Event) -> Unit,
        ) : State

        data class Error(
            val message: Int,
            val eventSink: (Event) -> Unit,
        ) : State
    }

    @Immutable
    sealed interface Event : CircuitUiEvent {
        data object BackClicked : Event

        data object ReplyClicked : Event

        data object ComposeClicked : Event

        data object Retry : Event
    }
}

// See https://slackhq.github.io/circuit/presenter/
@AssistedInject
class DetailPresenter(
    @Assisted private val navigator: Navigator,
    @Assisted private val screen: DetailScreen,
    private val emailRepository: EmailRepository,
    private val exampleEmailValidator: ExampleEmailValidator,
) : Presenter<DetailScreen.State> {
    @Composable
    override fun present(): DetailScreen.State {
        var email by retain { mutableStateOf<Email?>(null) }
        var errorMessage by retain { mutableStateOf<Int?>(null) }
        var retryTrigger by retain { mutableIntStateOf(0) }

        LaunchedEffect(retryTrigger) {
            email = null
            errorMessage = null
            try {
                val loadedEmail =
                    if (screen.sent) {
                        emailRepository.getSentEmails().find { it.id == screen.emailId }
                    } else {
                        emailRepository.getEmail(screen.emailId)
                    }
                email = loadedEmail
                if (loadedEmail == null) {
                    errorMessage = R.string.email_missing
                } else if (!screen.sent && !loadedEmail.isRead) {
                    try {
                        email = emailRepository.updateEmailReadStatus(screen.emailId, isRead = true)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = R.string.load_failed
            }
        }

        val eventSink: (DetailScreen.Event) -> Unit = { event ->
            when (event) {
                DetailScreen.Event.BackClicked -> {
                    navigator.pop()
                }

                DetailScreen.Event.ComposeClicked -> {
                    navigator.goTo(ComposeEmailScreen())
                }

                DetailScreen.Event.ReplyClicked -> {
                    email?.let { message ->
                        navigator.goTo(
                            ComposeEmailScreen(
                                replyTo = if (screen.sent) message.recipients.joinToString(", ") else message.senderEmail,
                                replySubject =
                                    if (message.subject.startsWith("Re:", ignoreCase = true)) {
                                        message.subject
                                    } else {
                                        "Re: ${message.subject}"
                                    },
                            ),
                        )
                    }
                }

                DetailScreen.Event.Retry -> {
                    retryTrigger++
                }
            }
        }

        // Example usage of the validator that is injected in this presenter
        email?.let {
            val allValidEmail = it.recipients.all { r -> exampleEmailValidator.isValidEmail(r) }
            Log.d("DetailPresenter", "Is ${it.recipients} valid: $allValidEmail")
        }

        return when {
            errorMessage != null -> DetailScreen.State.Error(errorMessage!!, eventSink)
            email != null -> DetailScreen.State.Success(email!!, eventSink)
            else -> DetailScreen.State.Loading
        }
    }

    @CircuitInject(DetailScreen::class, AppScope::class)
    @AssistedFactory
    fun interface Factory {
        fun create(
            navigator: Navigator,
            screen: DetailScreen,
        ): DetailPresenter
    }
}

@CircuitInject(DetailScreen::class, AppScope::class)
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EmailDetailContent(
    state: DetailScreen.State,
    modifier: Modifier = Modifier,
) {
    when (state) {
        is DetailScreen.State.Loading -> {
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

        is DetailScreen.State.Error -> {
            Scaffold(
                modifier = modifier,
                topBar = {
                    TopAppBar(
                        title = { Text(stringResource(R.string.mail_email)) },
                        navigationIcon = {
                            IconButton(onClick = { state.eventSink(DetailScreen.Event.BackClicked) }) {
                                Icon(
                                    painter = painterResource(id = R.drawable.arrow_back_24dp),
                                    contentDescription = stringResource(R.string.mail_back),
                                )
                            }
                        },
                    )
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(state.message),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.padding(16.dp),
                        )
                        Button(onClick = { state.eventSink(DetailScreen.Event.Retry) }) {
                            Text(stringResource(R.string.mail_retry))
                        }
                    }
                }
            }
        }

        is DetailScreen.State.Success -> {
            val email = state.email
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
                            title = { Text(email.subject, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            colors =
                                TopAppBarDefaults.topAppBarColors(
                                    containerColor = Color.Transparent,
                                ),
                            navigationIcon = {
                                IconButton(onClick = { state.eventSink(DetailScreen.Event.BackClicked) }) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.arrow_back_24dp),
                                        contentDescription = stringResource(R.string.mail_back),
                                    )
                                }
                            },
                        )
                    },
                ) { innerPadding ->
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .consumeWindowInsets(innerPadding),
                    ) {
                        Column(
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                        ) {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = email.sender.take(1).uppercase(),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = email.sender,
                                                modifier = Modifier.weight(1f),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = email.timestamp,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(
                                            text = stringResource(R.string.mail_recipients, email.recipients.joinToString(", ")),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(20.dp))
                            Text(
                                text = email.body,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        HorizontalFloatingToolbar(
                            modifier =
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .offset(y = -FloatingToolbarDefaults.ScreenOffset)
                                    .zIndex(1f),
                            expanded = true,
                            leadingContent = {
                                IconButton(onClick = { state.eventSink(DetailScreen.Event.BackClicked) }) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.arrow_back_24dp),
                                        contentDescription = stringResource(R.string.mail_back),
                                    )
                                }
                            },
                            trailingContent = {
                                IconButton(onClick = { state.eventSink(DetailScreen.Event.ComposeClicked) }) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.edit_24dp),
                                        contentDescription = stringResource(R.string.mail_compose),
                                    )
                                }
                            },
                            content = {
                                FilledIconButton(
                                    modifier = Modifier.width(64.dp),
                                    onClick = { state.eventSink(DetailScreen.Event.ReplyClicked) },
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.send_24dp),
                                        contentDescription = stringResource(R.string.mail_reply),
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

/** A simple email item to show in a list. */
@Composable
fun EmailItem(
    email: Email,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    Row(
        modifier.clickable(onClick = onClick).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Image(
            painter = painterResource(id = R.drawable.baseline_person_24),
            modifier =
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.tertiary)
                    .padding(4.dp),
            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onTertiary),
            contentDescription = null,
        )
        Column {
            Row {
                Text(
                    text = email.sender,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )

                Text(
                    text = email.timestamp,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.alpha(0.5f),
                )
            }

            Text(text = email.subject, style = MaterialTheme.typography.labelLarge)
            Text(
                text = email.body,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.alpha(0.5f),
            )
        }
    }
}
