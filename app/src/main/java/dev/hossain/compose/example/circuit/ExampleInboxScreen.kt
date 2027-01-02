package dev.hossain.compose.example.circuit

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffold
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.overlay.OverlayEffect
import com.slack.circuit.runtime.CircuitUiEvent
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import dev.hossain.compose.example.R
import dev.hossain.compose.example.circuit.overlay.AppInfoOverlay
import dev.hossain.compose.example.data.AppVersionService
import dev.hossain.compose.example.data.model.Email
import dev.hossain.compose.example.data.network.NetworkMonitor
import dev.hossain.compose.example.data.preferences.ThemeMode
import dev.hossain.compose.example.data.preferences.UserPreferencesRepository
import dev.hossain.compose.example.data.repository.EmailRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/** Standalone enum defining tabs in the unified email navigation container. */
enum class ScreenTab {
    INBOX,
    DRAFTS,
    SENT,
}

@Serializable
@CircuitSerializable(AppScope::class)
data object InboxScreen : Screen {
    @Stable
    sealed interface State : CircuitUiState {
        data object Loading : State

        data class Success(
            val emails: List<Email>,
            val selectedTab: ScreenTab,
            val showAppInfo: Boolean = false,
            val isRefreshing: Boolean = false,
            val searchQuery: String = "",
            val showUnreadOnly: Boolean = false,
            val themeMode: ThemeMode = ThemeMode.SYSTEM,
            val isOnline: Boolean = true,
            val actionFailed: Boolean = false,
            val allEmails: List<Email> = emails,
            val eventSink: (Event) -> Unit,
        ) : State

        data class Error(
            val message: Int,
            val eventSink: (Event) -> Unit,
        ) : State
    }

    @Immutable
    sealed interface Event : CircuitUiEvent {
        data class EmailClicked(
            val emailId: String,
        ) : Event

        data class DraftClicked(
            val draftId: String,
        ) : Event

        data class DeleteDraft(
            val draftId: String,
        ) : Event

        data class TabSelected(
            val tab: ScreenTab,
        ) : Event

        data object InfoClicked : Event

        data object InfoDismissed : Event

        data object Retry : Event

        data class Reply(
            val email: Email,
        ) : Event

        data object OnNewEmail : Event

        data object OnRefresh : Event

        data class OnSearchQueryChanged(
            val query: String,
        ) : Event

        data class OnToggleUnreadFilter(
            val unreadOnly: Boolean,
        ) : Event

        data class OnSetThemeMode(
            val themeMode: ThemeMode,
        ) : Event

        data class OnToggleReadStatus(
            val emailId: String,
            val isRead: Boolean? = null,
        ) : Event

        data object OnResetDemoData : Event

        data object FailureShown : Event
    }
}

@AssistedInject
class InboxPresenter(
    @Assisted private val navigator: Navigator,
    private val emailRepository: EmailRepository,
    private val appVersionService: AppVersionService,
    private val networkMonitor: NetworkMonitor,
    private val userPreferencesRepository: UserPreferencesRepository,
) : Presenter<InboxScreen.State> {
    @Composable
    override fun present(): InboxScreen.State {
        var emails by retain { mutableStateOf<List<Email>?>(null) }
        var selectedTab by rememberSaveable { mutableStateOf(ScreenTab.INBOX) }
        var errorMessage by retain { mutableStateOf<Int?>(null) }
        var showAppInfo by retain { mutableStateOf(false) }
        var isRefreshing by retain { mutableStateOf(false) }
        var searchQuery by rememberSaveable { mutableStateOf("") }
        var retryTrigger by retain { mutableIntStateOf(0) }
        var actionFailed by retain { mutableStateOf(false) }

        val isOnline by networkMonitor.isOnline.collectAsState(initial = true)
        val showUnreadOnly by userPreferencesRepository.showUnreadOnly.collectAsState(initial = false)
        val themeMode by userPreferencesRepository.themeMode.collectAsState(initial = ThemeMode.SYSTEM)
        val scope = rememberCoroutineScope()

        var lastSelectedTab by retain { mutableStateOf(ScreenTab.INBOX) }
        var lastRetryTrigger by retain { mutableIntStateOf(0) }
        if (selectedTab != lastSelectedTab || retryTrigger != lastRetryTrigger) {
            if (selectedTab != lastSelectedTab || !isRefreshing) {
                emails = null
            }
            lastSelectedTab = selectedTab
            lastRetryTrigger = retryTrigger
        }

        LaunchedEffect(selectedTab, retryTrigger) {
            if (!isRefreshing) {
                emails = null
            }
            errorMessage = null
            try {
                emails =
                    when (selectedTab) {
                        ScreenTab.INBOX -> emailRepository.getInboxEmails()
                        ScreenTab.DRAFTS -> emailRepository.getDraftEmails()
                        ScreenTab.SENT -> emailRepository.getSentEmails()
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (emails == null) {
                    errorMessage = R.string.load_failed
                } else {
                    actionFailed = true
                }
            } finally {
                isRefreshing = false
            }
        }

        LaunchedEffect(emailRepository) {
            emailRepository.updates.collect {
                isRefreshing = true
                retryTrigger++
            }
        }

        fun runAction(action: suspend () -> Boolean) {
            scope.launch {
                try {
                    if (!action()) actionFailed = true
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    actionFailed = true
                }
            }
        }

        val eventSink: (InboxScreen.Event) -> Unit = { event ->
            when (event) {
                is InboxScreen.Event.EmailClicked -> {
                    navigator.goTo(DetailScreen(event.emailId, sent = selectedTab == ScreenTab.SENT))
                }

                is InboxScreen.Event.DraftClicked -> {
                    navigator.goTo(ComposeEmailScreen(draftId = event.draftId))
                }

                is InboxScreen.Event.DeleteDraft -> {
                    if (selectedTab == ScreenTab.DRAFTS) emails = emails?.filter { it.id != event.draftId }
                    runAction {
                        var deleted = false
                        try {
                            deleted = emailRepository.deleteDraft(event.draftId)
                            deleted
                        } finally {
                            if (!deleted) retryTrigger++
                        }
                    }
                }

                is InboxScreen.Event.TabSelected -> {
                    selectedTab = event.tab
                }

                InboxScreen.Event.InfoClicked -> {
                    showAppInfo = true
                }

                InboxScreen.Event.InfoDismissed -> {
                    showAppInfo = false
                }

                InboxScreen.Event.Retry -> {
                    retryTrigger++
                }

                is InboxScreen.Event.Reply -> {
                    navigator.goTo(event.email.replyScreen())
                }

                InboxScreen.Event.OnNewEmail -> {
                    navigator.goTo(ComposeEmailScreen())
                }

                InboxScreen.Event.OnRefresh -> {
                    isRefreshing = true
                    retryTrigger++
                }

                is InboxScreen.Event.OnSearchQueryChanged -> {
                    searchQuery = event.query
                }

                is InboxScreen.Event.OnToggleUnreadFilter -> {
                    scope.launch {
                        userPreferencesRepository.setShowUnreadOnly(event.unreadOnly)
                    }
                }

                is InboxScreen.Event.OnSetThemeMode -> {
                    scope.launch {
                        userPreferencesRepository.setThemeMode(event.themeMode)
                    }
                }

                is InboxScreen.Event.OnToggleReadStatus -> {
                    runAction {
                        emailRepository.updateEmailReadStatus(event.emailId, event.isRead)
                        true
                    }
                }

                InboxScreen.Event.OnResetDemoData -> {
                    runAction { emailRepository.resetDemoData() }
                }

                InboxScreen.Event.FailureShown -> {
                    actionFailed = false
                }
            }
        }

        val filteredEmails =
            emails?.filter { email ->
                val matchesSearch =
                    selectedTab != ScreenTab.INBOX || searchQuery.isBlank() ||
                        email.subject.contains(searchQuery, ignoreCase = true) ||
                        email.sender.contains(searchQuery, ignoreCase = true) ||
                        email.body.contains(searchQuery, ignoreCase = true)
                val matchesUnread =
                    selectedTab != ScreenTab.INBOX || !showUnreadOnly || !email.isRead
                matchesSearch && matchesUnread
            }

        return when {
            errorMessage != null -> {
                InboxScreen.State.Error(errorMessage!!, eventSink)
            }

            filteredEmails != null -> {
                InboxScreen.State.Success(
                    emails = filteredEmails,
                    allEmails = emails.orEmpty(),
                    selectedTab = selectedTab,
                    showAppInfo = showAppInfo,
                    isRefreshing = isRefreshing,
                    searchQuery = searchQuery,
                    showUnreadOnly = showUnreadOnly,
                    themeMode = themeMode,
                    isOnline = isOnline,
                    actionFailed = actionFailed,
                    eventSink = eventSink,
                )
            }

            else -> {
                InboxScreen.State.Loading
            }
        }
    }

    @CircuitInject(InboxScreen::class, AppScope::class)
    @AssistedFactory
    fun interface Factory {
        fun create(navigator: Navigator): InboxPresenter
    }
}

@CircuitInject(screen = InboxScreen::class, scope = AppScope::class)
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3AdaptiveApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Inbox(
    state: InboxScreen.State,
    modifier: Modifier = Modifier,
) {
    val inboxScroll = rememberLazyListState()
    val draftsScroll = rememberLazyListState()
    val sentScroll = rememberLazyListState()
    val messages = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val removed = stringResource(R.string.deleted)
    val undo = stringResource(R.string.undo)
    val failed = stringResource(R.string.failed)
    var hidden by remember { mutableStateOf(emptySet<String>()) }
    Box(Modifier.fillMaxSize()) {
        when (state) {
            is InboxScreen.State.Loading -> {
                Box(
                    modifier =
                        modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center,
                ) {
                    ExpressiveLoadingIndicator()
                }
            }

            is InboxScreen.State.Error -> {
                Box(
                    modifier =
                        modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(state.message),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.padding(16.dp),
                        )
                        Button(onClick = { state.eventSink(InboxScreen.Event.Retry) }) {
                            Text(stringResource(R.string.mail_retry))
                        }
                    }
                }
            }

            is InboxScreen.State.Success -> {
                LaunchedEffect(state.actionFailed) {
                    if (state.actionFailed) {
                        scope.launch { messages.showSnackbar(failed) }
                        state.eventSink(InboxScreen.Event.FailureShown)
                    }
                }
                if (state.showAppInfo) {
                    OverlayEffect {
                        show(
                            AppInfoOverlay(
                                currentThemeMode = state.themeMode,
                                onThemeModeSelected = { themeMode ->
                                    state.eventSink(InboxScreen.Event.OnSetThemeMode(themeMode))
                                },
                                onResetDemoData = {
                                    state.eventSink(InboxScreen.Event.OnResetDemoData)
                                },
                            ),
                        )
                        state.eventSink(InboxScreen.Event.InfoDismissed)
                    }
                }

                NavigationSuiteScaffold(
                    modifier = modifier,
                    navigationSuiteItems = {
                        item(
                            selected = state.selectedTab == ScreenTab.INBOX,
                            onClick = { state.eventSink(InboxScreen.Event.TabSelected(ScreenTab.INBOX)) },
                            icon = {
                                Icon(
                                    painter = painterResource(id = R.drawable.email_24dp),
                                    contentDescription = null,
                                )
                            },
                            label = { Text(stringResource(R.string.mail_inbox)) },
                        )
                        item(
                            selected = state.selectedTab == ScreenTab.DRAFTS,
                            onClick = { state.eventSink(InboxScreen.Event.TabSelected(ScreenTab.DRAFTS)) },
                            icon = {
                                Icon(
                                    painter = painterResource(id = R.drawable.edit_24dp),
                                    contentDescription = null,
                                )
                            },
                            label = { Text(stringResource(R.string.mail_drafts)) },
                        )
                        item(
                            selected = state.selectedTab == ScreenTab.SENT,
                            onClick = { state.eventSink(InboxScreen.Event.TabSelected(ScreenTab.SENT)) },
                            icon = {
                                Icon(
                                    painter = painterResource(id = R.drawable.send_24dp),
                                    contentDescription = null,
                                )
                            },
                            label = { Text(stringResource(R.string.mail_sent)) },
                        )
                    },
                ) {
                    val windowAdaptiveInfo = currentWindowAdaptiveInfoV2()
                    val isWideScreen = windowAdaptiveInfo.windowSizeClass.isWidthAtLeastBreakpoint(840)

                    if (isWideScreen && state.selectedTab == ScreenTab.INBOX) {
                        val navigator = rememberListDetailPaneScaffoldNavigator<String>()

                        var selectedId by rememberSaveable { mutableStateOf<String?>(null) }

                        fun closeDetail() {
                            selectedId = null
                        }
                        BackHandler(enabled = selectedId != null) { closeDetail() }
                        ListDetailPaneScaffold(
                            directive = navigator.scaffoldDirective,
                            value = navigator.scaffoldValue,
                            listPane = {
                                InboxListContent(
                                    scroll = inboxScroll,
                                    state = state,
                                    isWideScreen = true,
                                    onEmailClicked = { emailId ->
                                        if (state.emails.any { it.id == emailId && !it.isRead }) {
                                            state.eventSink(InboxScreen.Event.OnToggleReadStatus(emailId, true))
                                        }
                                        selectedId = emailId
                                    },
                                    modifier = Modifier.statusBarsPadding(),
                                )
                            },
                            detailPane = {
                                val message = state.allEmails.find { it.id == selectedId }
                                if (message != null) {
                                    androidx.compose.runtime.key(message.id) {
                                        EmailDetailContent(
                                            DetailScreen.State.Success(message) { action ->
                                                when (action) {
                                                    DetailScreen.Event.BackClicked -> closeDetail()
                                                    DetailScreen.Event.ComposeClicked -> state.eventSink(InboxScreen.Event.OnNewEmail)
                                                    DetailScreen.Event.ReplyClicked -> state.eventSink(InboxScreen.Event.Reply(message))
                                                    DetailScreen.Event.Retry -> state.eventSink(InboxScreen.Event.Retry)
                                                }
                                            },
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.mail_select_an_email_to_read),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            },
                        )
                    } else {
                        val gradientTopColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.16f)
                        val surfaceColor = MaterialTheme.colorScheme.surface
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colorStops =
                                                arrayOf(
                                                    0.0f to gradientTopColor,
                                                    0.35f to surfaceColor,
                                                ),
                                        ),
                                    ),
                        ) {
                            Scaffold(
                                containerColor = Color.Transparent,
                                topBar = {
                                    CenterAlignedTopAppBar(
                                        title = {
                                            Text(
                                                text =
                                                    when (state.selectedTab) {
                                                        ScreenTab.INBOX -> stringResource(R.string.mail_inbox)
                                                        ScreenTab.DRAFTS -> stringResource(R.string.mail_drafts)
                                                        ScreenTab.SENT -> stringResource(R.string.mail_sent)
                                                    },
                                                style = MaterialTheme.typography.titleLarge,
                                            )
                                        },
                                        colors =
                                            TopAppBarDefaults.topAppBarColors(
                                                containerColor = Color.Transparent,
                                                scrolledContainerColor =
                                                    MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.9f),
                                            ),
                                        actions = {
                                            if (state.selectedTab == ScreenTab.INBOX) {
                                                IconButton(
                                                    onClick = { state.eventSink(InboxScreen.Event.InfoClicked) },
                                                ) {
                                                    Icon(
                                                        painter = painterResource(id = R.drawable.baseline_info_24),
                                                        contentDescription = stringResource(R.string.mail_app_info),
                                                    )
                                                }
                                            }
                                        },
                                    )
                                },
                                floatingActionButton = {
                                    if (state.selectedTab != ScreenTab.SENT) {
                                        FloatingActionButton(
                                            onClick = { state.eventSink(InboxScreen.Event.OnNewEmail) },
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        ) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.add_24dp),
                                                contentDescription = stringResource(R.string.mail_new_email),
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            )
                                        }
                                    }
                                },
                            ) { innerPadding ->
                                Box(
                                    modifier =
                                        Modifier
                                            .padding(innerPadding)
                                            .consumeWindowInsets(innerPadding),
                                ) {
                                    when (state.selectedTab) {
                                        ScreenTab.INBOX -> {
                                            InboxListContent(
                                                scroll = inboxScroll,
                                                state = state,
                                                isWideScreen = false,
                                                onEmailClicked = { emailId ->
                                                    state.eventSink(InboxScreen.Event.EmailClicked(emailId))
                                                },
                                            )
                                        }

                                        ScreenTab.DRAFTS -> {
                                            DraftsListContent(
                                                scroll = draftsScroll,
                                                state = state.copy(emails = state.emails.filterNot { it.id in hidden }),
                                                onDraftClicked = { draftId ->
                                                    state.eventSink(InboxScreen.Event.DraftClicked(draftId))
                                                },
                                                onDelete = { draftId ->
                                                    hidden = hidden + draftId
                                                    scope.launch {
                                                        val result = messages.showSnackbar(removed, undo, duration = SnackbarDuration.Short)
                                                        if (result == SnackbarResult.Dismissed) {
                                                            state.eventSink(InboxScreen.Event.DeleteDraft(draftId))
                                                        }
                                                        hidden = hidden - draftId
                                                    }
                                                },
                                            )
                                        }

                                        ScreenTab.SENT -> {
                                            SentListContent(scroll = sentScroll, state = state)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(messages, modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 88.dp))
    }
}

@Composable
fun ExpressiveLoadingIndicator(modifier: Modifier = Modifier) {
    val loading = stringResource(R.string.loading_mail)
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LinearWavyProgressIndicator(
            modifier =
                Modifier
                    .semantics { stateDescription = loading }
                    .fillMaxWidth(0.6f)
                    .height(10.dp),
        )
    }
}

@Composable
fun OfflineBanner(
    isOnline: Boolean,
    modifier: Modifier = Modifier,
    message: String = stringResource(R.string.mail_you_are_currently_offline),
) {
    AnimatedVisibility(
        visible = !isOnline,
        modifier = modifier,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.baseline_info_24),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }
}

@Composable
fun SearchAndFilterHeader(
    searchQuery: String,
    onSearchQueryChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = stringResource(R.string.mail_search_emails),
    filters: (@Composable () -> Unit)? = null,
) {
    Column(modifier = modifier) {
        TextField(
            value = searchQuery,
            onValueChange = onSearchQueryChanged,
            placeholder = { Text(placeholder) },
            leadingIcon = {
                Icon(
                    painter = painterResource(id = R.drawable.search_24dp),
                    contentDescription = null,
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChanged("") }) {
                        Icon(
                            painter = painterResource(id = R.drawable.close_24dp),
                            contentDescription = stringResource(R.string.mail_clear),
                        )
                    }
                }
            },
            singleLine = true,
            shape = CircleShape,
            colors =
                TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                ),
            modifier = Modifier.fillMaxWidth(),
        )
        if (filters != null) {
            Spacer(modifier = Modifier.height(8.dp))
            filters()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxListContent(
    state: InboxScreen.State.Success,
    isWideScreen: Boolean,
    onEmailClicked: (String) -> Unit,
    modifier: Modifier = Modifier,
    scroll: LazyListState = rememberLazyListState(),
) {
    var selection by remember(state.searchQuery, state.showUnreadOnly) { mutableStateOf(emptySet<String>()) }
    val selectedIds = remember(selection, state.emails) { selection.intersect(state.emails.map { it.id }.toSet()) }
    BackHandler(enabled = selectedIds.isNotEmpty()) { selection = emptySet() }
    val haptics = LocalHapticFeedback.current

    fun toggleSelection(id: String) {
        selection = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    fun markSelection(read: Boolean) {
        selectedIds.forEach { state.eventSink(InboxScreen.Event.OnToggleReadStatus(it, read)) }
        selection = emptySet()
    }
    Column(modifier = modifier.fillMaxSize()) {
        OfflineBanner(isOnline = state.isOnline)
        if (selectedIds.isNotEmpty()) {
            FlowRow(modifier = Modifier.padding(horizontal = 12.dp)) {
                Text(stringResource(R.string.selected_count, selectedIds.size), modifier = Modifier.padding(12.dp))
                TextButton(onClick = { markSelection(true) }) { Text(stringResource(R.string.mark_read)) }
                TextButton(onClick = { markSelection(false) }) { Text(stringResource(R.string.mark_unread)) }
                TextButton(onClick = { selection = emptySet() }) { Text(stringResource(R.string.clear_selection)) }
            }
        } else {
            SearchAndFilterHeader(
                searchQuery = state.searchQuery,
                onSearchQueryChanged = { state.eventSink(InboxScreen.Event.OnSearchQueryChanged(it)) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                filters = {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isWideScreen) {
                            TextButton(onClick = { state.eventSink(InboxScreen.Event.OnNewEmail) }) {
                                Text(stringResource(R.string.mail_compose))
                            }
                            TextButton(onClick = { state.eventSink(InboxScreen.Event.InfoClicked) }) {
                                Text(stringResource(R.string.mail_app_info))
                            }
                        }
                        FilterChip(
                            selected = state.showUnreadOnly,
                            onClick = { state.eventSink(InboxScreen.Event.OnToggleUnreadFilter(!state.showUnreadOnly)) },
                            label = { Text(stringResource(R.string.mail_unread_only)) },
                        )
                    }
                },
            )
        }
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { state.eventSink(InboxScreen.Event.OnRefresh) },
            modifier = Modifier.fillMaxSize(),
        ) {
            if (state.emails.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    val emptyMessage =
                        if (state.showUnreadOnly || state.searchQuery.isNotBlank()) {
                            R.string.mail_no_matching_emails
                        } else {
                            R.string.no_messages
                        }
                    Text(stringResource(emptyMessage), style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                LazyColumn(
                    state = scroll,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding =
                        if (isWideScreen) {
                            val navBars = WindowInsets.navigationBars.asPaddingValues()
                            PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 9.dp,
                                bottom = navBars.calculateBottomPadding() + 21.dp,
                            )
                        } else {
                            PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 9.dp,
                                bottom = 93.dp,
                            )
                        },
                ) {
                    items(state.emails, key = { it.id }) { email ->
                        val swipe = rememberSwipeToDismissBoxState()
                        val scope = rememberCoroutineScope()
                        val label = stringResource(if (email.isRead) R.string.mark_unread else R.string.mark_read)

                        fun toggleRead() {
                            state.eventSink(InboxScreen.Event.OnToggleReadStatus(email.id, !email.isRead))
                        }
                        SwipeToDismissBox(
                            state = swipe,
                            modifier = Modifier.animateItem(),
                            gesturesEnabled = selectedIds.isEmpty(),
                            backgroundContent = {
                                Box(
                                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.secondaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        label,
                                        modifier = Modifier.clearAndSetSemantics {},
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                            },
                            onDismiss = {
                                toggleRead()
                                scope.launch { swipe.reset() }
                            },
                        ) {
                            ExpressiveEmailItem(
                                email = email,
                                onClick = {
                                    if (selectedIds.isEmpty()) onEmailClicked(email.id) else toggleSelection(email.id)
                                },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    toggleSelection(email.id)
                                },
                                modifier =
                                    Modifier.semantics {
                                        selected = email.id in selectedIds
                                        customActions =
                                            listOf(
                                                CustomAccessibilityAction(label) {
                                                    toggleRead()
                                                    true
                                                },
                                            )
                                    },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DraftsListContent(
    state: InboxScreen.State.Success,
    onDraftClicked: (String) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
    scroll: LazyListState = rememberLazyListState(),
) {
    if (state.emails.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.mail_no_drafts), style = MaterialTheme.typography.bodyMedium)
        }
    } else {
        LazyColumn(
            state = scroll,
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 5.dp),
        ) {
            items(state.emails, key = { it.id }) { draft ->
                ExpressiveDraftItem(
                    draft = draft,
                    onClick = { onDraftClicked(draft.id) },
                    onDelete = { onDelete(draft.id) },
                )
            }
        }
    }
}

@Composable
fun SentListContent(
    state: InboxScreen.State.Success,
    modifier: Modifier = Modifier,
    scroll: LazyListState = rememberLazyListState(),
) {
    if (state.emails.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.mail_no_sent_emails), style = MaterialTheme.typography.bodyMedium)
        }
    } else {
        LazyColumn(
            state = scroll,
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 5.dp),
        ) {
            items(state.emails, key = { it.id }) { email ->
                ExpressiveEmailItem(
                    email = email,
                    onClick = { state.eventSink(InboxScreen.Event.EmailClicked(email.id)) },
                )
            }
        }
    }
}

@Composable
fun ExpressiveEmailItem(
    email: Email,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    val status = stringResource(if (email.isRead) R.string.read else R.string.unread)
    androidx.compose.material3.Card(
        modifier =
            modifier.fillMaxWidth().semantics { stateDescription = status }.combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
                onLongClickLabel = stringResource(R.string.select_mail),
            ),
        shape = MaterialTheme.shapes.large,
        border =
            BorderStroke(
                width = 1.dp,
                color =
                    if (!email.isRead) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    },
            ),
        colors =
            androidx.compose.material3.CardDefaults.cardColors(
                containerColor =
                    if (!email.isRead) {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
            ),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(40.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(
                            if (!email.isRead) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = email.sender.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color =
                        if (!email.isRead) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (!email.isRead) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(8.dp)
                                        .clip(androidx.compose.foundation.shape.CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                            )
                        }
                        Text(
                            text = email.sender,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight =
                                if (!email.isRead) {
                                    androidx.compose.ui.text.font.FontWeight.Bold
                                } else {
                                    androidx.compose.ui.text.font.FontWeight.Medium
                                },
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = email.timestamp,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = email.subject,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight =
                        if (!email.isRead) {
                            androidx.compose.ui.text.font.FontWeight.Bold
                        } else {
                            androidx.compose.ui.text.font.FontWeight.Normal
                        },
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = email.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun ExpressiveDraftItem(
    draft: Email,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    androidx.compose.material3.Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        border =
            BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
            ),
        colors =
            androidx.compose.material3.CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = draft.subject.ifBlank { stringResource(R.string.mail_no_subject) },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                )
                if (draft.recipients.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.mail_recipients, draft.recipients.joinToString(", ")),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = draft.timestamp,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    painter = painterResource(id = R.drawable.delete_24dp),
                    contentDescription = stringResource(R.string.mail_delete_draft),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
