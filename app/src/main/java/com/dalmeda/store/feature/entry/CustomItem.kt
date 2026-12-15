package com.dalmeda.store.feature.entry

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
 * Builds a bill/credit line for something that is not in the Price List (name, price, optional unit, quantity).
 * With [saveToList] it is also kept in the Price List and the line points at that product, so it shows up in the
 * picker as added. A name that is already there gets this price as one more price instead of a duplicate.
 */
suspend fun buildCustomItem(
    products: ProductRepository,
    name: String,
    priceText: String,
    unit: String?,
    quantityText: String,
    saveToList: Boolean,
): CustomItemResult {
    val input = ProductInput(name, priceText, unit.orEmpty(), null)
    val (valid, errors) = ProductRules.validate(input)
    val quantityMilli = Quantity.parseWithUnit(quantityText.ifBlank { "1" }, valid?.unit)
    if (valid == null || quantityMilli == null) {
        return CustomItemResult.Invalid(errors, badQuantity = quantityMilli == null)
    }
    var productId: String? = null
    if (saveToList) {
        when (val saved = products.saveOrAddPrice(input)) {
            is ProductSaveResult.Invalid -> return CustomItemResult.Invalid(saved.errors, badQuantity = false)
            is ProductSaveResult.Saved -> productId = saved.id
        }
    }
    return CustomItemResult.Added(
        DraftItem(
            key = UUID.randomUUID().toString(),
            productId = productId,
            name = valid.name,
            unit = valid.unit,
            unitPrice = valid.price,
            quantityText = Quantity.format(quantityMilli),
        )
    )
}

/** "Item not in the list": name, price, unit, quantity, and whether to also keep it in the Price List. */
@Composable
fun CustomItemDialog(
    initialName: String,
    canSaveToList: Boolean,
    onSubmit: suspend (name: String, price: String, unit: String?, quantity: String, save: Boolean) -> CustomItemResult,
    onAdded: (DraftItem) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var price by rememberSaveable { mutableStateOf("") }
    var unit by rememberSaveable { mutableStateOf<String?>(null) }
    var quantity by rememberSaveable { mutableStateOf("1") }
    var save by rememberSaveable { mutableStateOf(true) }
    var errors by remember { mutableStateOf<ProductErrors?>(null) }
    var badQuantity by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(appString(R.string.custom_item_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(ProductRules.MAX_NAME + 5); errors = null },
                    label = { Text(appString(R.string.field_product_name)) },
                    isError = errors?.name != null,
                    supportingText = {
                        when (errors?.name) {
                            ProductNameError.REQUIRED -> Text(appString(R.string.error_name_required))
                            ProductNameError.TOO_LONG -> Text(appString(R.string.error_name_too_long))
                            ProductNameError.DUPLICATE -> Text(appString(R.string.custom_item_duplicate))
                            null -> Unit
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = price,
                    onValueChange = { price = it.filter { c -> c.isDigit() || c == '.' }.take(10); errors = null },
                    label = { Text(appString(R.string.custom_item_price)) },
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
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(appString(R.string.custom_item_unit), style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProductRules.COMMON_UNITS.forEach { u ->
                        FilterChip(selected = unit == u, onClick = { unit = if (unit == u) null else u; badQuantity = false }, label = { Text(u) })
                    }
                }
                OutlinedTextField(
                    value = quantity,
                    onValueChange = { quantity = it.filter { c -> c.isDigit() || c == '.' || c.lowercaseChar() in "kgml " }.take(12); badQuantity = false },
                    label = { Text(appString(R.string.custom_item_quantity)) },
                    isError = badQuantity,
                    supportingText = { if (badQuantity) Text(appString(R.string.error_quantity)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (canSaveToList) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = save, onCheckedChange = { save = it })
                        Text(appString(R.string.custom_item_save), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !working,
                onClick = {
                    working = true
                    scope.launch {
                        when (val r = onSubmit(name, price, unit, quantity, save && canSaveToList)) {
                            is CustomItemResult.Added -> onAdded(r.item)
                            is CustomItemResult.Invalid -> {
                                errors = r.errors
                                badQuantity = r.badQuantity
                                working = false
                            }
                        }
                    }
                },
            ) { Text(appString(R.string.custom_item_add)) }
        },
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

/** "Which price?" for an item that is sold at more than one price (₹10 soap, ₹35 soap). */
@Composable
fun PriceChoiceDialog(
    product: Product,
    onChosen: (Money) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(product.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(appString(R.string.price_dialog_title), style = MaterialTheme.typography.titleSmall)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    product.allPrices.forEach { price ->
                        AssistChip(
                            onClick = { onChosen(price) },
                            label = { Text(price.format() + (product.unit?.let { " / $it" } ?: ""), style = MaterialTheme.typography.titleMedium) },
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
