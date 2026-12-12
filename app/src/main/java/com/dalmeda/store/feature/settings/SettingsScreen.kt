package com.dalmeda.store.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dalmeda.store.BuildConfig
import com.dalmeda.store.R
import com.dalmeda.store.ui.components.AppTopBar
import com.dalmeda.store.ui.theme.AppTheme
import com.dalmeda.store.ui.theme.DAlmedaTheme

/**
 * Settings tab. Later phases add sections here:
 *   Phase 4: manage categories · Phase 6: backup, restore, export
 *   Phase 7: shop account and sync · Phase 8: PIN / biometric lock
 * The "Build status" card is for the trial period in the shop and is removed in Phase 8.
 */
@Composable
fun SettingsScreen() {
    Scaffold(topBar = { AppTopBar(title = stringResource(R.string.settings_title)) }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SettingsSection(stringResource(R.string.settings_section_about)) {
                InfoRow(stringResource(R.string.settings_app_version), BuildConfig.VERSION_NAME)
                HorizontalDivider()
                InfoRow(stringResource(R.string.settings_storage), stringResource(R.string.settings_storage_value))
            }
            SettingsSection(stringResource(R.string.settings_section_build)) {
                BuildPhase.entries.forEachIndexed { i, phase ->
                    if (i > 0) HorizontalDivider()
                    PhaseRow(phase)
                }
            }
        }
    }
}

/** Mirrors docs/PROGRESS.md. Update `done` as each phase ships. */
private enum class BuildPhase(val title: String, val done: Boolean) {
    P1("1 · App foundation & navigation", true),
    P2("2 · Customers", false),
    P3("3 · Credit ledger & payments", false),
    P4("4 · Price list", false),
    P5("5 · Dashboard & reports", false),
    P6("6 · Backup & export", false),
    P7("7 · Multi-device sync", false),
    P8("8 · App lock & polish", false),
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp),
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { content() }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PhaseRow(phase: BuildPhase) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (phase.done) Icons.Filled.CheckCircle else Icons.Outlined.Info,
            contentDescription = if (phase.done) "Done" else "Pending",
            tint = if (phase.done) AppTheme.ledger.payment else MaterialTheme.colorScheme.outline,
        )
        Text(phase.title, style = MaterialTheme.typography.bodyLarge)
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsPreview() {
    DAlmedaTheme { SettingsScreen() }
}
