package com.dalmeda.store.feature.entry

import androidx.compose.foundation.layout.BoxWithConstraints
import android.widget.Toast
import com.dalmeda.store.core.money.Money
import com.dalmeda.store.ui.i18n.appString
import android.app.DatePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dalmeda.store.R
import com.dalmeda.store.data.ledger.Quantity
import com.dalmeda.store.core.time.TimeFormat
import com.dalmeda.store.data.customer.CustomerSummary
import com.dalmeda.store.data.ledger.EntryRules
import com.dalmeda.store.data.ledger.EntryType
import com.dalmeda.store.di.AppViewModelProvider
import com.dalmeda.store.ui.components.AppTopBar
import com.dalmeda.store.ui.components.BalanceLabel
import com.dalmeda.store.ui.components.CustomerAvatar
import com.dalmeda.store.ui.components.EmptyState
import com.dalmeda.store.ui.components.SearchField
import com.dalmeda.store.ui.theme.AmountTextStyle
import com.dalmeda.store.ui.theme.AppTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Give credit / Receive payment / Correct an entry.
 * Fast path: customer is preselected, amount field has focus, type amount, tap Save.
 */
@Composable
fun EntryScreen(
    onDone: () -> Unit,
    onAddCustomer: (String) -> Unit,
    viewModel: EntryViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state = viewModel.state
    var showPicker by rememberSaveable { mutableStateOf(false) }
    var customName by rememberSaveable { mutableStateOf<String?>(null) }
    var customBarcode by rememberSaveable { mutableStateOf<String?>(null) }
    val barcode = rememberBarcodeActions(
        lookup = viewModel::onBarcode,
        onAddNew = { code -> customBarcode = code; customName = "" },
    )
    val addedContext = LocalContext.current
    val addedText = viewModel.customerAddedName?.let { appString(R.string.customer_added_toast, it) }
    LaunchedEffect(addedText) {
        if (addedText != null) {
            Toast.makeText(addedContext, addedText, Toast.LENGTH_LONG).show()
            viewModel.clearCustomerAdded()
        }
    }

    LaunchedEffect(state.saved) {
        if (state.saved) onDone()
    }

    val title = appString(
        when {
            state.isCorrection -> R.string.entry_correct_title
            state.type == EntryType.PAYMENT -> R.string.entry_receive_payment
            else -> R.string.entry_give_credit
        }
    )

    val customerQuery by viewModel.customerQuery.collectAsStateWithLifecycle()
    val customerResults by viewModel.customerResults.collectAsStateWithLifecycle()
    val problem = state.problem
    Scaffold(topBar = { AppTopBar(title = title, onBack = onDone) }) { padding ->
        when {
            problem != null -> EmptyState(
                icon = Icons.Filled.Person,
                title = appString(
                    when (problem) {
                        EntryProblem.ALREADY_REVERSED -> R.string.entry_problem_reversed
                        EntryProblem.ENTRY_NOT_FOUND -> R.string.entry_problem_not_found
                        EntryProblem.CUSTOMER_NOT_FOUND -> R.string.customer_not_found
                    }
                ),
                body = "",
                modifier = Modifier.padding(padding),
            )
            state.isLoading -> Unit
            state.customer == null -> CustomerPicker(
                query = customerQuery,
                onQueryChange = viewModel::onCustomerQueryChange,
                results = customerResults,
                onSelect = viewModel::selectCustomer,
                showError = state.customerError,
                onAddCustomer = onAddCustomer,
                onQuickAdd = viewModel::quickAddCustomer,
                modifier = Modifier.padding(padding),
            )
            else -> BoxWithConstraints(Modifier.padding(padding).fillMaxSize()) {
                EntryForm(
                    state = state,
                    viewModel = viewModel,
                    onOpenPicker = { showPicker = true },
                )
                val query by viewModel.productQuery.collectAsStateWithLifecycle()
                val category by viewModel.productCategory.collectAsStateWithLifecycle()
                val categories by viewModel.categories.collectAsStateWithLifecycle()
                val products by viewModel.productResults.collectAsStateWithLifecycle()
                ProductPickerPanel(
                    visible = showPicker,
                    containerHeight = maxHeight,
                    partialHeight = maxHeight * 0.55f,
                    query = query,
                    onQueryChange = viewModel::onProductQueryChange,
                    categories = categories,
                    selectedCategory = category,
                    onCategoryChange = viewModel::onProductCategoryChange,
                    products = products,
                    addedQuantities = state.items.addedQuantities(),
                    onPick = { product, milli -> viewModel.addProduct(product, milli) },
                    onAddCustom = { customName = it },
                    onBarcode = barcode.submit,
                    onScan = barcode.scan,
                    onDismiss = { showPicker = false },
                )
            }
        }
    }

    customName?.let { initial ->
        CustomItemDialog(
            initialName = initial,
            onSubmit = { n, q, pr -> viewModel.addCustomItem(n, q, pr, customBarcode.orEmpty()) },
            onAdded = { item -> viewModel.onCustomItemAdded(item); customName = null; customBarcode = null },
            onDismiss = { customName = null; customBarcode = null },
            barcode = customBarcode,
        )
    }

    if (state.warnings.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = viewModel::dismissWarnings,
            title = { Text(appString(R.string.warn_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.warnings.forEach { w ->
                        Text(
                            when (w) {
                                is EntryRules.Warning.Overpayment ->
                                    if (w.outstanding.isZero) appString(R.string.warn_overpay_nothing_due, w.advance.format())
                                    else appString(R.string.warn_overpay, w.outstanding.format(), w.advance.format())
                                is EntryRules.Warning.LargeAmount -> appString(R.string.warn_large, w.amount.format())
                            }
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { viewModel.save(confirmed = true) }) { Text(appString(R.string.dup_save_anyway)) } },
            dismissButton = { TextButton(onClick = viewModel::dismissWarnings) { Text(appString(R.string.action_cancel)) } },
        )
    }

    if (state.saveError) {
        AlertDialog(
            onDismissRequest = viewModel::dismissSaveError,
            text = { Text(appString(R.string.error_save_failed)) },
            confirmButton = { TextButton(onClick = viewModel::dismissSaveError) { Text("OK") } },
        )
    }
}

@Composable
fun CustomerPicker(
    query: String,
    onQueryChange: (String) -> Unit,
    results: List<CustomerSummary>,
    onSelect: (CustomerSummary) -> Unit,
    showError: Boolean,
    onAddCustomer: (String) -> Unit,
    onQuickAdd: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = remember { FocusRequester() }
    val typed = query.trim()
    // Enter creates a customer only when nothing matches the typed name, so the wrong person is never picked.
    val canQuickAdd = typed.any { it.isLetter() } && results.isEmpty()

    Column(
        modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        Text(
            appString(R.string.entry_pick_customer),
            style = MaterialTheme.typography.titleMedium,
            color = if (showError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
        )
        SearchField(
            query = query,
            onQueryChange = onQueryChange,
            placeholder = appString(R.string.search_customers_hint),
            onSearch = { if (canQuickAdd) onQuickAdd(typed) },
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .focusRequester(focus),
        )
        LaunchedEffect(Unit) { focus.requestFocus() }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            results.take(50).forEach { summary ->
                PickerRow(summary, onClick = { onSelect(summary) })
                HorizontalDivider(Modifier.padding(start = 72.dp))
            }
            if (typed.any { it.isLetter() }) {
                TextButton(onClick = { onQuickAdd(typed) }, modifier = Modifier.padding(horizontal = 8.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(appString(R.string.customer_quick_add, typed))
                }
            }
            TextButton(onClick = { onAddCustomer(typed) }, modifier = Modifier.padding(horizontal = 8.dp)) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(appString(R.string.customer_add))
            }
        }
    }
}

@Composable
private fun PickerRow(summary: CustomerSummary, onClick: () -> Unit) {
    val c = summary.customer
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        CustomerAvatar(initials = c.initials, photoFile = c.photoFile, size = 40.dp, colorKey = c.id)
        Column(Modifier.weight(1f)) {
            Text(c.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            c.phoneDisplay?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        if (!summary.balance.isZero) BalanceLabel(summary.balance)
    }
}

@Composable
private fun EntryForm(
    state: EntryUiState,
    viewModel: EntryViewModel,
    onOpenPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ledger = AppTheme.ledger
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val isCredit = state.type == EntryType.CREDIT
    val accent = if (isCredit) ledger.credit else ledger.payment
    val customer = state.customer ?: return
    val amountFocus = remember { FocusRequester() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Customer
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CustomerAvatar(initials = customer.initials, photoFile = customer.photoFile, size = 44.dp, colorKey = customer.id)
                Column(Modifier.weight(1f)) {
                    Text(customer.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BalanceLabel(state.balanceBefore)
                }
                if (!state.isCorrection) {
                    TextButton(onClick = viewModel::clearCustomer) { Text(appString(R.string.action_change)) }
                }
            }
        }

        // Credit / Payment toggle
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TypeButton(
                text = appString(R.string.entry_type_credit),
                selected = isCredit,
                color = ledger.credit,
                onClick = { viewModel.setType(EntryType.CREDIT) },
                modifier = Modifier.weight(1f),
            )
            TypeButton(
                text = appString(R.string.entry_type_payment),
                selected = !isCredit,
                color = ledger.payment,
                onClick = { viewModel.setType(EntryType.PAYMENT) },
                modifier = Modifier.weight(1f),
            )
        }

        // Products (credit only)
        if (isCredit) {
            if (state.items.isNotEmpty()) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Column(Modifier.padding(vertical = 4.dp)) {
                        state.items.forEach { item ->
                            ItemRow(
                                item = item,
                                onStep = { up -> viewModel.stepQuantity(item.key, up) },
                                onQuantityChange = { viewModel.setQuantityText(item.key, it) },
                                onRemove = { viewModel.removeItem(item.key) },
                                onSetPrice = { viewModel.setManualPrice(item.key, it) },
                                onResetPrice = { viewModel.resetPrice(item.key) },
                            )
                        }
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(appString(R.string.entry_items_total), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Text(state.itemsTotal.format(), style = AmountTextStyle.copy(fontSize = 20.sp), color = accent)
                        }
                        val saved = Money.sum(state.items.map { it.discount })
                        if (saved.isPositive) {
                            Text(
                                appString(R.string.bill_you_saved, saved.format()),
                                style = MaterialTheme.typography.labelLarge,
                                color = AppTheme.ledger.payment,
                                modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
                            )
                        }
                    }
                }
                if (state.itemsError) {
                    Text(appString(R.string.error_quantity), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
            OutlinedButton(onClick = onOpenPicker, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(appString(if (state.items.isEmpty()) R.string.entry_add_products else R.string.entry_add_more_products))
            }
        }

        // Amount (hidden when products decide the total)
        if (!state.usesItems) {
            OutlinedTextField(
                value = state.amountText,
                onValueChange = viewModel::onAmountChange,
                label = { Text(appString(R.string.field_amount)) },
                prefix = { Text("₹ ", style = AmountTextStyle.copy(fontSize = 26.sp)) },
                textStyle = AmountTextStyle.copy(fontSize = 26.sp, fontWeight = FontWeight.Bold, color = accent),
                isError = state.amountError != null,
                supportingText = { state.amountError?.let { Text(amountErrorText(it)) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(amountFocus),
            )
            LaunchedEffect(customer.id) {
                if (!state.isCorrection) amountFocus.requestFocus()
            }
        } else if (state.amountError != null) {
            Text(amountErrorText(state.amountError), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }

        OutlinedTextField(
            value = state.note,
            onValueChange = viewModel::onNoteChange,
            label = { Text(appString(if (isCredit) R.string.field_note_credit else R.string.field_note_payment)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
        )

        // Date (back-dating supported for copying the old notebook)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(appString(R.string.field_date), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(TimeFormat.dateTime(state.occurredAt, zone), style = MaterialTheme.typography.bodyLarge)
                if (state.dateError) Text(appString(R.string.error_future_date), color = MaterialTheme.colorScheme.error)
            }
            TextButton(onClick = {
                val d = Instant.ofEpochMilli(state.occurredAt).atZone(zone).toLocalDate()
                DatePickerDialog(context, { _, y, m, day -> viewModel.setDate(LocalDate.of(y, m + 1, day)) }, d.year, d.monthValue - 1, d.dayOfMonth)
                    .apply { datePicker.maxDate = System.currentTimeMillis() }
                    .show()
            }) { Text(appString(R.string.action_change_date)) }
        }

        if (state.isCorrection) {
            OutlinedTextField(
                value = state.reason,
                onValueChange = viewModel::onReasonChange,
                label = { Text(appString(R.string.field_reason)) },
                isError = state.reasonError,
                supportingText = {
                    Text(appString(if (state.reasonError) R.string.error_reason_required else R.string.correction_help))
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        val amount = state.effectiveAmount
        Button(
            onClick = { viewModel.save() },
            enabled = !state.isSaving,
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
        ) {
            if (state.isSaving) {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = Color.White)
            } else {
                Text(
                    when {
                        amount == null -> appString(R.string.action_save)
                        isCredit -> appString(R.string.entry_save_credit, amount.format())
                        else -> appString(R.string.entry_save_payment, amount.format())
                    },
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun TypeButton(text: String, selected: Boolean, color: Color, onClick: () -> Unit, modifier: Modifier) {
    if (selected) {
        Button(
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
            modifier = modifier.height(48.dp),
        ) { Text(text) }
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier.height(48.dp)) { Text(text, color = color) }
    }
}

/** One product line with − / + buttons and a quantity box. Used by the entry and billing screens. */
@Composable
fun ItemRow(
    item: DraftItem,
    onStep: (up: Boolean) -> Unit,
    onQuantityChange: (String) -> Unit,
    onRemove: () -> Unit,
    onSetPrice: (Money) -> Unit,
    onResetPrice: () -> Unit,
) {
    var editingPrice by remember { mutableStateOf(false) }
    if (editingPrice) {
        PriceEditDialog(
            item = item,
            onSet = { editingPrice = false; onSetPrice(it) },
            onReset = { editingPrice = false; onResetPrice() },
            onDismiss = { editingPrice = false },
        )
    }
    Column {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(item.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(
                modifier = Modifier.clickable { editingPrice = true },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val per = item.unit?.let { " / $it" } ?: ""
                if (item.discount.isPositive) {
                    Text(
                        item.list.format() + per,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textDecoration = TextDecoration.LineThrough,
                    )
                }
                Text(
                    item.unitPrice.format() + per + (item.lineTotal?.let { "  =  ${it.format()}" } ?: ""),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (item.discount.isPositive) {
                Text(
                    appString(R.string.price_saved_tag, item.discount.format()),
                    style = MaterialTheme.typography.labelMedium,
                    color = AppTheme.ledger.payment,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        TextButton(onClick = { onStep(false) }, modifier = Modifier.width(40.dp)) { Text("−", fontSize = 20.sp) }
        OutlinedTextField(
            value = item.quantityText,
            onValueChange = onQuantityChange,
            singleLine = true,
            isError = item.quantityMilli == null,
            textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.Center),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            suffix = if (item.quantityText.all { it.isDigit() || it == '.' } && item.unit != null) {
                { Text(item.unit, style = MaterialTheme.typography.bodySmall) }
            } else null,
            modifier = Modifier.width(112.dp),
        )
        TextButton(onClick = { onStep(true) }, modifier = Modifier.width(40.dp)) { Text("+", fontSize = 20.sp) }
        IconButton(onClick = onRemove) {
            Icon(Icons.Filled.Close, contentDescription = appString(R.string.action_remove))
        }
    }
    QuickQuantityChips(unit = item.unit, onPick = { onQuantityChange(Quantity.format(it)) })
    }
}

@Composable
private fun amountErrorText(error: EntryRules.AmountError): String = when (error) {
    EntryRules.AmountError.REQUIRED -> appString(R.string.error_amount_required)
    EntryRules.AmountError.INVALID -> appString(R.string.error_amount_invalid)
    EntryRules.AmountError.ZERO -> appString(R.string.error_amount_zero)
    EntryRules.AmountError.TOO_LARGE -> appString(R.string.error_amount_large)
}
