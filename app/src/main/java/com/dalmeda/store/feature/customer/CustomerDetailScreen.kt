package com.dalmeda.store.feature.customer

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dalmeda.store.R
import com.dalmeda.store.core.time.TimeFormat
import com.dalmeda.store.data.customer.Customer
import com.dalmeda.store.di.AppViewModelProvider
import com.dalmeda.store.ui.components.AppTopBar
import com.dalmeda.store.ui.components.CustomerAvatar
import com.dalmeda.store.ui.components.EmptyState
import java.time.ZoneId

/**
 * Customer profile. Phase 3 adds the balance summary, "Give credit" /
 * "Receive payment" buttons and the statement-style transaction history.
 */
@Composable
fun CustomerDetailScreen(
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    viewModel: CustomerDetailViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val customer = (state as? CustomerDetailUiState.Loaded)?.customer
    var menuOpen by remember { mutableStateOf(false) }
    var confirmArchive by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            AppTopBar(
                title = customer?.name.orEmpty(),
                onBack = onBack,
                actions = {
                    if (customer != null) {
                        IconButton(onClick = { onEdit(customer.id) }) {
                            Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.action_edit))
                        }
                        if (!customer.archived) {
                            Box {
                                IconButton(onClick = { menuOpen = true }) {
                                    Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.cd_more_options))
                                }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.action_archive)) },
                                        onClick = {
                                            menuOpen = false
                                            confirmArchive = true
                                        },
                                    )
                                }
                            }
                        }
                    }
                },
            )
        },
    ) { padding ->
        when (val s = state) {
            CustomerDetailUiState.Loading -> Unit
            CustomerDetailUiState.NotFound -> EmptyState(
                icon = Icons.Filled.Person,
                title = stringResource(R.string.customer_not_found),
                body = stringResource(R.string.customer_not_found_body),
                modifier = Modifier.padding(padding),
            )
            is CustomerDetailUiState.Loaded -> CustomerProfile(
                customer = s.customer,
                onRestore = viewModel::restore,
                modifier = Modifier.padding(padding),
            )
        }
    }

    if (confirmArchive && customer != null) {
        AlertDialog(
            onDismissRequest = { confirmArchive = false },
            title = { Text(stringResource(R.string.archive_title, customer.name)) },
            text = { Text(stringResource(R.string.archive_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmArchive = false
                    viewModel.archive()
                }) { Text(stringResource(R.string.archive_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmArchive = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun CustomerProfile(customer: Customer, onRestore: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val dialerUnavailable = stringResource(R.string.dialer_unavailable)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (customer.archived) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.archived_banner),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onRestore) { Text(stringResource(R.string.action_restore)) }
                }
            }
        }

        // Header
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CustomerAvatar(initials = customer.initials, photoFile = customer.photoFile, size = 96.dp, colorKey = customer.id)
            Text(customer.name, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Text(
                stringResource(R.string.customer_since, TimeFormat.date(customer.createdAt, ZoneId.systemDefault())),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Contact
        Text(
            stringResource(R.string.section_contact),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp),
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.field_phone), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(customer.phoneDisplay ?: stringResource(R.string.customer_no_phone), style = MaterialTheme.typography.bodyLarge)
                    }
                    val phone = customer.phone
                    if (phone != null) {
                        FilledTonalButton(onClick = {
                            try {
                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                            } catch (e: ActivityNotFoundException) {
                                Toast.makeText(context, dialerUnavailable, Toast.LENGTH_SHORT).show()
                            }
                        }) {
                            Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                            Text(stringResource(R.string.action_call))
                        }
                    }
                }
                customer.address?.let {
                    HorizontalDivider()
                    LabeledValue(stringResource(R.string.field_address), it)
                }
                customer.notes?.let {
                    HorizontalDivider()
                    LabeledValue(stringResource(R.string.field_notes), it)
                }
            }
        }
    }
}

@Composable
private fun LabeledValue(label: String, value: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}
