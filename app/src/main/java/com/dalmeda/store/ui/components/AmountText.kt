package com.dalmeda.store.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.dalmeda.store.R
import com.dalmeda.store.core.money.Money
import com.dalmeda.store.ui.theme.AmountTextStyle
import com.dalmeda.store.ui.theme.AppTheme

/** What an amount means, which decides its colour and sign. */
enum class AmountKind { CREDIT, PAYMENT, NEUTRAL }

/**
 * A single transaction amount. Credit shows as "+₹300" in red,
 * payment as "−₹200" in green, so the two can never be confused.
 */
@Composable
fun AmountText(
    amount: Money,
    kind: AmountKind,
    modifier: Modifier = Modifier,
    style: TextStyle = AmountTextStyle,
) {
    val ledger = AppTheme.ledger
    val (prefix, color) = when (kind) {
        AmountKind.CREDIT -> "+" to ledger.credit
        AmountKind.PAYMENT -> "−" to ledger.payment   // true minus sign
        AmountKind.NEUTRAL -> "" to MaterialTheme.colorScheme.onSurface
    }
    Text(text = prefix + amount.abs().format(), color = color, style = style, modifier = modifier)
}

/**
 * A customer's running balance as a tinted label:
 *   positive -> "Outstanding ₹600" (credit colours)
 *   negative -> "Advance ₹100"     (payment colours; customer overpaid)
 *   zero     -> "Settled"
 */
@Composable
fun BalanceLabel(balance: Money, modifier: Modifier = Modifier) {
    val ledger = AppTheme.ledger
    val (text, fg, bg) = when {
        balance.isPositive -> Triple(
            "${stringResource(R.string.label_outstanding)} ${balance.format()}", ledger.credit, ledger.creditContainer,
        )
        balance.isNegative -> Triple(
            "${stringResource(R.string.label_advance)} ${balance.abs().format()}", ledger.payment, ledger.paymentContainer,
        )
        else -> Triple(
            stringResource(R.string.label_settled),
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.surfaceVariant,
        )
    }
    Text(
        text = text,
        color = fg,
        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        modifier = modifier
            .background(bg, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}
