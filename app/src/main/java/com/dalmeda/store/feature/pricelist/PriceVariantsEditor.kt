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
import com.dalmeda.store.data.product.Barcode
import com.dalmeda.store.data.product.ProductRules
import com.dalmeda.store.ui.components.BarcodeIcon
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.dalmeda.store.data.product.TierInput
import com.dalmeda.store.ui.i18n.appString

/**
 * Variants of an item: the default one is the main price above (optionally with a label and barcode here),
 * further ones are rows of label, price and barcode, e.g. "Small ₹10", "Large ₹35".
 */
@Composable
fun VariantsEditor(form: ProductForm, viewModel: PriceListViewModel, onScan: (index: Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(appString(R.string.variants_title), style = MaterialTheme.typography.labelLarge)
        Text(
            appString(R.string.variants_help),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // Default variant: label and barcode (its price is the Price field above).
        VariantFields(
            title = appString(R.string.variant_default, form.price.ifBlank { "—" }),
            label = form.label, price = null, barcode = form.barcode,
            onLabel = { v -> viewModel.updateForm { it.copy(label = v.take(ProductRules.MAX_LABEL)) } },
            onPrice = null,
            onBarcode = { v -> viewModel.updateForm { it.copy(barcode = v.take(Barcode.MAX_LENGTH)) } },
            onScan = { onScan(-1) },
            onRemove = null,
            error = form.errors.variants,
        )
        form.variants.forEachIndexed { i, row ->
            VariantFields(
                title = appString(R.string.variant_n, i + 2),
                label = row.label, price = row.price, barcode = row.barcode,
                onLabel = { v -> viewModel.changeVariantRow(i, row.copy(label = v.take(ProductRules.MAX_LABEL))) },
                onPrice = { v -> viewModel.changeVariantRow(i, row.copy(price = v.filter { c -> c.isDigit() || c == '.' }.take(10))) },
                onBarcode = { v -> viewModel.changeVariantRow(i, row.copy(barcode = v.take(Barcode.MAX_LENGTH))) },
                onScan = { onScan(i) },
                onRemove = { viewModel.removeVariantRow(i) },
                error = form.errors.variants,
            )
        }
        if (form.errors.variants) {
            Text(appString(R.string.error_variants), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        form.errors.barcodeUsedBy?.let {
            Text(appString(R.string.error_barcode_used, it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        if (form.variants.size + 1 < ProductRules.MAX_VARIANTS) {
            TextButton(onClick = viewModel::addVariantRow) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text(appString(R.string.variant_add), modifier = Modifier.padding(start = 6.dp))
            }
        }
    }
}

@Composable
private fun VariantFields(
    title: String,
    label: String,
    price: String?,
    barcode: String,
    onLabel: (String) -> Unit,
    onPrice: ((String) -> Unit)?,
    onBarcode: (String) -> Unit,
    onScan: () -> Unit,
    onRemove: (() -> Unit)?,
    error: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
            if (onRemove != null) {
                IconButton(onClick = onRemove) { Icon(Icons.Filled.Close, contentDescription = appString(R.string.action_remove)) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = label,
                onValueChange = onLabel,
                label = { Text(appString(R.string.variant_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                modifier = Modifier.weight(1f),
            )
            if (price != null && onPrice != null) {
                OutlinedTextField(
                    value = price,
                    onValueChange = onPrice,
                    label = { Text(appString(R.string.field_price)) },
                    prefix = { Text("₹") },
                    isError = error && price.isBlank(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    modifier = Modifier.weight(0.8f),
                )
            }
        }
        OutlinedTextField(
            value = barcode,
            onValueChange = onBarcode,
            label = { Text(appString(R.string.variant_barcode)) },
            supportingText = {
                val code = Barcode.normalise(barcode)
                if (code != null && !Barcode.checkDigitOk(code)) Text(appString(R.string.barcode_check_warning))
            },
            trailingIcon = {
                IconButton(onClick = onScan) { Icon(BarcodeIcon, contentDescription = appString(R.string.scan_barcode)) }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )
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
