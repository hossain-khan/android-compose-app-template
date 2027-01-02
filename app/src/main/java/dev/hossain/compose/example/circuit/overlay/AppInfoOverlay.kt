package dev.hossain.compose.example.circuit.overlay

// -------------------------------------------------------------------------------------
//
// THIS IS AN EXAMPLE FILE WITH CIRCUIT OVERLAYS EXAMPLE
// Read more about it at: https://slackhq.github.io/circuit/overlays/
//
// You should delete this file and create your own screens with presenters.
//
//  -------------------------------------------------------------------------------------

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.slack.circuitx.overlays.BottomSheetOverlay
import dev.hossain.compose.example.BuildConfig
import dev.hossain.compose.example.R
import dev.hossain.compose.example.data.preferences.ThemeMode

/**
 * App information overlay that shows as a bottom sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Suppress("FunctionName")
fun AppInfoOverlay(
    currentThemeMode: ThemeMode = ThemeMode.SYSTEM,
    onThemeModeSelected: (ThemeMode) -> Unit = {},
    onResetDemoData: () -> Unit = {},
    onDismiss: () -> Unit = {},
): BottomSheetOverlay<Unit, Unit> =
    BottomSheetOverlay(
        model = Unit,
        onDismiss = {
            onDismiss()
        },
    ) { _, overlayNavigator ->
        AppInfoContent(
            currentThemeMode = currentThemeMode,
            onThemeModeSelected = onThemeModeSelected,
            onResetDemoData = onResetDemoData,
            onDismiss = { overlayNavigator.finish(Unit) },
        )
    }

@Composable
private fun AppInfoContent(
    currentThemeMode: ThemeMode,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onResetDemoData: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                painter = painterResource(id = R.drawable.baseline_info_24),
                contentDescription = stringResource(R.string.mail_app_info),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.mail_app_information),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        InfoRow(label = stringResource(R.string.mail_app_name), value = stringResource(R.string.app_name))
        InfoRow(label = stringResource(R.string.mail_version), value = BuildConfig.VERSION_NAME)
        InfoRow(label = stringResource(R.string.mail_package), value = BuildConfig.APPLICATION_ID)
        InfoRow(label = stringResource(R.string.mail_built_type), value = BuildConfig.BUILD_TYPE)
        InfoRow(label = stringResource(R.string.mail_framework), value = "Circuit + Compose + Metro")

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.mail_theme_preference_datastore),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = currentThemeMode == ThemeMode.SYSTEM,
                onClick = { onThemeModeSelected(ThemeMode.SYSTEM) },
                label = { Text(stringResource(R.string.mail_system)) },
            )
            FilterChip(
                selected = currentThemeMode == ThemeMode.LIGHT,
                onClick = { onThemeModeSelected(ThemeMode.LIGHT) },
                label = { Text(stringResource(R.string.mail_light)) },
            )
            FilterChip(
                selected = currentThemeMode == ThemeMode.DARK,
                onClick = { onThemeModeSelected(ThemeMode.DARK) },
                label = { Text(stringResource(R.string.mail_dark)) },
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        val confirmingReset = rememberSaveable { mutableStateOf(false) }
        if (confirmingReset.value) {
            AlertDialog(
                onDismissRequest = { confirmingReset.value = false },
                title = { Text(stringResource(R.string.reset_title)) },
                text = { Text(stringResource(R.string.reset_body)) },
                confirmButton = {
                    TextButton(onClick = {
                        confirmingReset.value = false
                        onResetDemoData()
                        onDismiss()
                    }) { Text(stringResource(R.string.reset)) }
                },
                dismissButton = {
                    TextButton(onClick = { confirmingReset.value = false }) { Text(stringResource(R.string.cancel)) }
                },
            )
        }
        androidx.compose.material3.OutlinedButton(
            onClick = { confirmingReset.value = true },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.mail_reset_demo_emails))
        }

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.mail_close))
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
