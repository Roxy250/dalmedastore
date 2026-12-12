package com.dalmeda.store.feature.ledger

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dalmeda.store.R
import com.dalmeda.store.core.money.Money
import com.dalmeda.store.ui.components.AmountKind
import com.dalmeda.store.ui.components.AmountText
import com.dalmeda.store.ui.components.AppTopBar
import com.dalmeda.store.ui.components.EmptyState
import com.dalmeda.store.ui.theme.DAlmedaTheme

/**
 * Home tab. Phase 1: empty state plus the colour key staff will see on
 * every ledger screen. Phase 2 adds the customer list, search and the
 * "Add customer" button; Phase 3 adds today's summary and quick entry.
 */
@Composable
fun LedgerHomeScreen() {
    Scaffold(topBar = { AppTopBar(title = stringResource(R.string.app_name)) }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            EmptyState(
                icon = Icons.Filled.Person,
                title = stringResource(R.string.ledger_empty_title),
                body = stringResource(R.string.ledger_empty_body),
            )
            LedgerColourKey()
        }
    }
}

@Composable
private fun LedgerColourKey() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("How amounts are shown", style = MaterialTheme.typography.titleMedium)
            KeyRow(stringResource(R.string.label_credit)) { AmountText(Money.ofRupees(300), AmountKind.CREDIT) }
            KeyRow(stringResource(R.string.label_payment)) { AmountText(Money.ofRupees(200), AmountKind.PAYMENT) }
        }
    }
}

@Composable
private fun KeyRow(label: String, amount: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        amount()
    }
}

@Preview(showBackground = true)
@Composable
private fun LedgerHomePreview() {
    DAlmedaTheme { LedgerHomeScreen() }
}
