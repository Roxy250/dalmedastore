package com.dalmeda.store.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dalmeda.store.R
import com.dalmeda.store.ui.i18n.ledgerString
import com.dalmeda.store.core.money.Money
import com.dalmeda.store.data.ledger.EntryType
import com.dalmeda.store.ui.theme.AmountTextStyle
import com.dalmeda.store.ui.theme.AppTheme

/**
 * One ledger line, used in the customer statement, reports and dashboard.
 * Credit: red, up arrow, "+₹". Payment: green, down arrow, "−₹".
 * A reversed entry is faded and struck through with a "Reversed" tag.
 */
@Composable
fun LedgerRow(
    type: EntryType,
    amount: Money,
    title: String,
    subtitle: String,
    reversed: Boolean,
    modifier: Modifier = Modifier,
    balanceAfter: Money? = null,
    onClick: (() -> Unit)? = null,
) {
    val ledger = AppTheme.ledger
    val isCredit = type == EntryType.CREDIT
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .alpha(if (reversed) 0.55f else 1f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier.size(36.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(shape = CircleShape, color = if (isCredit) ledger.creditContainer else ledger.paymentContainer) {
                Icon(
                    imageVector = if (isCredit) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    contentDescription = ledgerString(if (isCredit) R.string.label_credit else R.string.label_payment),
                    tint = if (isCredit) ledger.credit else ledger.payment,
                    modifier = Modifier.padding(6.dp),
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (reversed) TextDecoration.LineThrough else null,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (reversed) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    Text(
                        stringResource(R.string.entry_reversed_tag),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            AmountText(
                amount = amount,
                kind = if (isCredit) AmountKind.CREDIT else AmountKind.PAYMENT,
                style = AmountTextStyle.copy(textDecoration = if (reversed) TextDecoration.LineThrough else null),
            )
            if (balanceAfter != null) {
                Text(
                    stringResource(R.string.entry_balance_after, balanceAfter.format()),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Short description of what an entry was for: its note, or its items, or its type. */
@Composable
fun entryDescription(type: EntryType, note: String?, itemNames: List<String>, itemCount: Int = itemNames.size): String =
    when {
        itemNames.isNotEmpty() -> itemNames.joinToString(", ") + (note?.let { " · $it" } ?: "")
        itemCount > 0 -> stringResource(R.string.entry_items_count, itemCount) + (note?.let { " · $it" } ?: "")
        !note.isNullOrBlank() -> note
        type == EntryType.PAYMENT -> ledgerString(R.string.label_payment)
        else -> ledgerString(R.string.label_credit)
    }
