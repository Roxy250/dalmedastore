package com.dalmeda.store.feature.entry

import com.dalmeda.store.data.product.Variant
import com.dalmeda.store.data.customer.CustomerName
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dalmeda.store.R
import com.dalmeda.store.core.money.Money
import com.dalmeda.store.data.ledger.Quantity
import com.dalmeda.store.data.product.Product
import com.dalmeda.store.data.product.ProductErrors
import com.dalmeda.store.data.product.ProductInput
import com.dalmeda.store.data.product.ProductNameError
import com.dalmeda.store.data.product.ProductPriceError
import com.dalmeda.store.data.product.ProductRepository
import com.dalmeda.store.data.product.ProductRules
import com.dalmeda.store.data.product.ProductSaveResult
import com.dalmeda.store.ui.i18n.appString
import kotlinx.coroutines.launch
import java.util.UUID

/** Result of adding an item that is not in the Price List. */
sealed interface CustomItemResult {
    data class Added(val item: DraftItem) : CustomItemResult
    data class Invalid(val errors: ProductErrors, val badQuantity: Boolean) : CustomItemResult
}

/**
 * Emergency quick item: just a name, a quantity label and the price the customer pays for the line.
 * Nothing is calculated. "Ginger", "100g", "10" becomes the bill line "Ginger 100g" at ₹10 (one line, one price),
 * and the same item is kept in the Price List at that price so it can be fixed properly later.
 */
suspend fun buildCustomItem(
    products: ProductRepository,
    name: String,
    quantityText: String,
    priceText: String,
    barcode: String = "",
): CustomItemResult {
    val qty = quantityText.trim()
    val label = when {
        qty.isEmpty() || qty == "1" -> ""
        qty.all { it.isDigit() || it == '.' } -> " × $qty"
        else -> " $qty"
    }
    val fullName = CustomerName.clean(name + label)
    val input = ProductInput(fullName, priceText, "", null, barcode = barcode)
    val (valid, errors) = ProductRules.validate(input)
    if (valid == null) return CustomItemResult.Invalid(errors, badQuantity = false)
    var productId: String? = null
    when (val saved = products.saveOrAddPrice(input)) {
        is ProductSaveResult.Invalid -> return CustomItemResult.Invalid(saved.errors, badQuantity = false)
        is ProductSaveResult.Saved -> productId = saved.id
    }
    return CustomItemResult.Added(
        DraftItem(
            key = UUID.randomUUID().toString(),
            productId = productId,
            name = valid.name,
            unit = null,
            unitPrice = valid.price,
            quantityText = Quantity.format(Quantity.ONE),
        )
    )
}

/** "Item not in the list": three boxes, nothing else. The item is added to the bill and kept in the Price List. */
@Composable
fun CustomItemDialog(
    initialName: String,
    onSubmit: suspend (name: String, quantity: String, price: String) -> CustomItemResult,
    onAdded: (DraftItem) -> Unit,
    onDismiss: () -> Unit,
    /** A scanned barcode that matched nothing; it is saved on the new item. */
    barcode: String? = null,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var quantity by rememberSaveable { mutableStateOf("") }
    var price by rememberSaveable { mutableStateOf("") }
    var errors by remember { mutableStateOf<ProductErrors?>(null) }
    var working by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val priceFocus = remember { FocusRequester() }
    val submit: () -> Unit = {
        if (!working) {
            working = true
            scope.launch {
                when (val r = onSubmit(name, quantity, price)) {
                    is CustomItemResult.Added -> onAdded(r.item)
                    is CustomItemResult.Invalid -> {
                        errors = r.errors
                        working = false
                    }
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(appString(R.string.custom_item_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (barcode != null) {
                    Text(appString(R.string.barcode_new_item, barcode), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                errors?.barcodeUsedBy?.let {
                    Text(appString(R.string.error_barcode_used, it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(ProductRules.MAX_NAME); errors = null },
                    label = { Text(appString(R.string.field_product_name)) },
                    isError = errors?.name != null,
                    supportingText = {
                        when (errors?.name) {
                            ProductNameError.REQUIRED -> Text(appString(R.string.error_name_required))
                            ProductNameError.TOO_LONG -> Text(appString(R.string.error_name_too_long))
                            else -> Unit
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = quantity,
                    onValueChange = { quantity = it.take(12) },
                    label = { Text(appString(R.string.quick_item_quantity)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = price,
                    onValueChange = { price = it.filter { c -> c.isDigit() || c == '.' }.take(10); errors = null },
                    label = { Text(appString(R.string.quick_item_price)) },
                    prefix = { Text("₹") },
                    isError = errors?.price != null,
                    supportingText = {
                        errors?.price?.let {
                            Text(
                                appString(
                                    when (it) {
                                        ProductPriceError.REQUIRED -> R.string.error_amount_required
                                        ProductPriceError.INVALID -> R.string.error_amount_invalid
                                        ProductPriceError.ZERO -> R.string.error_amount_zero
                                    }
                                )
                            )
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(priceFocus),
                )
            }
        },
        confirmButton = { TextButton(enabled = !working, onClick = submit) { Text(appString(R.string.custom_item_add)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(appString(R.string.action_cancel)) } },
    )
}

/** "How much?" for a product sold by weight or volume: one-tap amounts, or type 750g / 0.5. */
@Composable
fun QuantityDialog(
    product: Product,
    onChosen: (quantityMilli: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(product.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(appString(R.string.quantity_dialog_title), style = MaterialTheme.typography.titleSmall)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Quantity.quickPicks(product.unit).forEach { (label, milli) ->
                        AssistChip(onClick = { onChosen(milli) }, label = { Text(label) })
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter { c -> c.isDigit() || c == '.' || c.lowercaseChar() in "kgml " }.take(12); error = false },
                    label = { Text(appString(R.string.quantity_dialog_custom, product.unit.orEmpty())) },
                    isError = error,
                    supportingText = { if (error) Text(appString(R.string.error_quantity)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val milli = Quantity.parseWithUnit(text, product.unit)
                if (milli == null) error = true else onChosen(milli)
            }) { Text(appString(R.string.action_done)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(appString(R.string.action_cancel)) } },
    )
}

/** Quick amounts under a line whose product is sold by weight/volume (½ kg without typing). */
@Composable
fun QuickQuantityChips(unit: String?, onPick: (milli: Long) -> Unit, modifier: Modifier = Modifier) {
    val picks = Quantity.quickPicks(unit)
    if (picks.isEmpty()) return
    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .padding(start = 12.dp, end = 8.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        picks.forEach { (label, milli) -> AssistChip(onClick = { onPick(milli) }, label = { Text(label) }) }
    }
}

/** "Which one?" for an item sold in several variants (Lux Soap Small ₹10, Large ₹35). */
@Composable
fun PriceChoiceDialog(
    product: Product,
    onChosen: (Variant) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(product.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(appString(R.string.price_dialog_title), style = MaterialTheme.typography.titleSmall)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    product.variants.forEach { v ->
                        AssistChip(
                            onClick = { onChosen(v) },
                            label = {
                                val text = (if (v.label.isBlank()) "" else v.label + " ") + v.price.format() + (product.unit?.let { " / $it" } ?: "")
                                Text(text, style = MaterialTheme.typography.titleMedium)
                            },
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(appString(R.string.action_cancel)) } },
    )
}

/** Change the price of one line on this bill only. Shows the price-list price and can go back to it. */
@Composable
fun PriceEditDialog(
    item: DraftItem,
    onSet: (Money) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(item.unitPrice.toPlainString()) }
    var error by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(appString(R.string.price_edit_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(item.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    appString(R.string.price_edit_original, item.list.format() + (item.unit?.let { " / $it" } ?: "")),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter { c -> c.isDigit() || c == '.' }.take(10); error = false },
                    label = { Text(appString(R.string.price_edit_label)) },
                    prefix = { Text("₹") },
                    isError = error,
                    supportingText = { if (error) Text(appString(R.string.error_amount_invalid)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (item.manual || item.unitPrice != item.list) {
                    TextButton(onClick = onReset) { Text(appString(R.string.price_reset)) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val m = Money.parse(text)
                if (m == null || !m.isPositive) error = true else onSet(m)
            }) { Text(appString(R.string.action_done)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(appString(R.string.action_cancel)) } },
    )
}
