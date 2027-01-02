package dev.hossain.compose.example

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.slack.circuit.foundation.Circuit
import com.slack.circuit.foundation.CircuitCompositionLocals
import com.slack.circuit.foundation.NavigableCircuitContent
import com.slack.circuit.foundation.navstack.rememberSaveableNavStack
import com.slack.circuit.foundation.rememberCircuitNavigator
import com.slack.circuit.overlay.ContentWithOverlays
import com.slack.circuit.sharedelements.SharedElementTransitionLayout
import com.slack.circuitx.gesturenavigation.GestureNavigationDecorationFactory
import dev.hossain.compose.example.circuit.InboxScreen
import dev.hossain.compose.example.data.preferences.ThemeMode
import dev.hossain.compose.example.data.preferences.UserPreferencesRepository
import dev.hossain.compose.example.ui.theme.CircuitAppTheme
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.android.ActivityKey

/**
 * Main activity for the application, demonstrating Metro constructor injection for Activities.
 *
 * This Activity is injected via constructor using Metro DI, enabled by `metrox-android`'s
 * `MetroAppComponentFactory`.
 *
 * Key Metro features demonstrated:
 * - [ActivityKey]: Map key annotation with implicit class key for multibinding
 * - [ContributesIntoMap]: Contributes this Activity to the multibinding map
 * - [@Inject][dev.zacsweers.metro.Inject]: Marks this class for constructor injection (implicit with `@ContributesIntoMap`)
 * - [binding]: Type-safe binding helper for specifying the bound type
 *
 * The Activity receives its dependencies ([Circuit]) through constructor injection,
 * which is more testable and type-safe than field injection.
 *
 * See https://zacsweers.github.io/metro/latest/injection-types/#constructor-injection for constructor injection.
 * See https://zacsweers.github.io/metro/latest/bindings/#multibindings for multibindings.
 * See https://zacsweers.github.io/metro/latest/aggregation/ for contribution.
 *
 * Note: [@Inject][dev.zacsweers.metro.Inject] is now implicit when using [@ContributesIntoMap][ContributesIntoMap]
 * as of Metro 0.10.0 with `contributesAsInject` enabled by default.
 */
@ActivityKey
@ContributesIntoMap(AppScope::class, binding = binding<Activity>())
class MainActivity(
    private val circuit: Circuit,
    private val userPreferencesRepository: UserPreferencesRepository,
) : ComponentActivity() {
    @OptIn(ExperimentalSharedTransitionApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        super.onCreate(savedInstanceState)

        setContent {
            val themeMode by userPreferencesRepository.themeMode.collectAsState(initial = ThemeMode.SYSTEM)
            val darkTheme =
                when (themeMode) {
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                    ThemeMode.SYSTEM -> isSystemInDarkTheme()
                }

            CircuitAppTheme(darkTheme = darkTheme) {
                // See https://slackhq.github.io/circuit/circuit-content/
                CircuitCompositionLocals(circuit) {
                    // See https://slackhq.github.io/circuit/navigation/
                    val navStack = rememberSaveableNavStack(root = InboxScreen)
                    val navigator = rememberCircuitNavigator(navStack)

                    // See https://slackhq.github.io/circuit/shared-elements/
                    CompositionLocalProvider(
                        LocalShowMessage provides { message -> Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show() },
                    ) {
                        SharedElementTransitionLayout {
                            // See https://slackhq.github.io/circuit/overlays/
                            ContentWithOverlays {
                                NavigableCircuitContent(
                                    navigator = navigator,
                                    navStack = navStack,
                                    decoratorFactory =
                                        remember {
                                            GestureNavigationDecorationFactory()
                                        },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal val LocalShowMessage = staticCompositionLocalOf<(Int) -> Unit> { {} }
