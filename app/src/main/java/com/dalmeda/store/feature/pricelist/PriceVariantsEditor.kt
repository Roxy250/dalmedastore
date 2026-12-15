package com.dalmeda.store.feature.pricelist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dalmeda.store.R
import com.dalmeda.store.data.product.ProductRules
import com.dalmeda.store.data.product.TierInput
import com.dalmeda.store.ui.i18n.appString

/** Other prices of the same item as removable chips (₹20 ✕  ₹35 ✕), plus a box to add one more. */
@Composable
fun ExtraPricesEditor(form: ProductForm, viewModel: PriceListViewModel) {
    var typed by remember { mutableStateOf("") }
    var bad by remember { mutableStateOf(false) }
    val prices = (ProductRules.parseExtraPrices(form.extraPrices, null) ?: emptyList())
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(appString(R.string.field_extra_prices), style = MaterialTheme.typography.labelLarge)
        if (prices.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                prices.forEach { p ->
                    InputChip(
                        selected = false,
                        onClick = { viewModel.removeExtraPrice(p.toPlainString()) },
                        label = { Text(p.format()) },
                        trailingIcon = { Icon(Icons.Filled.Close, contentDescription = appString(R.string.action_remove)) },
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = typed,
                onValueChange = { v -> typed = v.filter { c -> c.isDigit() || c == '.' }.take(10); bad = false },
                prefix = { Text("₹ ") },
                placeholder = { Text(appString(R.string.field_extra_prices_help)) },
                isError = bad || form.errors.extraPrices,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { if (typed.isNotBlank()) { if (viewModel.addExtraPrice(typed)) typed = "" else bad = true } }) {
                Icon(Icons.Filled.Add, contentDescription = appString(R.string.price_add))
            }
        }
        if (bad || form.errors.extraPrices) {
            Text(appString(R.string.error_extra_prices), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

/** Optional bulk prices for the usual price: "from 3 kg → ₹48 per kg". */
@Composable
fun BulkTiersEditor(form: ProductForm, viewModel: PriceListViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(appString(R.string.bulk_title), style = MaterialTheme.typography.labelLarge)
        Text(
            appString(R.string.bulk_help),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        form.tiers.forEachIndexed { i, row ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = row.quantity,
                    onValueChange = { v -> viewModel.changeTierRow(i, row.copy(quantity = v.filter { c -> c.isDigit() || c == '.' }.take(8))) },
                    label = { Text(appString(R.string.bulk_from)) },
                    suffix = { Text(form.unit.ifBlank { "" }) },
                    isError = form.errors.tiers,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = row.price,
                    onValueChange = { v -> viewModel.changeTierRow(i, row.copy(price = v.filter { c -> c.isDigit() || c == '.' }.take(10))) },
                    label = { Text(appString(R.string.bulk_price)) },
                    prefix = { Text("₹") },
                    isError = form.errors.tiers,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { viewModel.removeTierRow(i) }) {
                    Icon(Icons.Filled.Close, contentDescription = appString(R.string.action_remove))
                }
            }
        }
        if (form.errors.tiers) {
            Text(appString(R.string.error_bulk), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        if (form.tiers.size < ProductRules.MAX_TIERS) {
            TextButton(onClick = viewModel::addTierRow) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text(appString(R.string.bulk_add), modifier = Modifier.padding(start = 6.dp))
            }
        }
    }
}
