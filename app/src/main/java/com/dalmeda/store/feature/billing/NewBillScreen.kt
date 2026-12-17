package com.dalmeda.store.feature.billing

import com.dalmeda.store.feature.entry.rememberBarcodeActions
import androidx.compose.runtime.remember
import com.dalmeda.store.feature.entry.partialPanelHeight
import com.dalmeda.store.feature.entry.ProductPickerPanel
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import com.dalmeda.store.ui.theme.AppTheme
import com.dalmeda.store.core.money.Money
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dalmeda.store.R
import com.dalmeda.store.data.ledger.EntryRules
import com.dalmeda.store.di.AppViewModelProvider
import com.dalmeda.store.feature.entry.CustomItemDialog
import com.dalmeda.store.feature.entry.CustomerPicker
import com.dalmeda.store.feature.entry.ItemRow
import com.dalmeda.store.feature.entry.addedQuantities
import com.dalmeda.store.ui.components.AppTopBar
import com.dalmeda.store.ui.components.BalanceLabel
import com.dalmeda.store.ui.components.CustomerAvatar
import com.dalmeda.store.ui.i18n.appString
import com.dalmeda.store.ui.theme.AmountTextStyle
import java.time.ZoneId

/**
 * Make a bill: pick the customer, add products and quantities, check the total,
 * then Generate & Share PDF. Nothing is sent anywhere until the person picks an app in the share sheet.
 */
@Composable
fun NewBillScreen(
    onBack: () -> Unit,
    onGenerated: (billId: String, wasEdit: Boolean) -> Unit,
    onAddCustomer: (String) -> Unit,
    viewModel: NewBillViewModel = viewModel(factory = AppViewModelProvider.Factory),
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
    var autoOpened by rememberSaveable { mutableStateOf(false) }
    var askDiscard by rememberSaveable { mutableStateOf(false) }
    // Leaving with items on the bill asks first, so a stray back tap doesn't lose them.
    val leave: () -> Unit = { if (state.items.isNotEmpty() && !state.isSaving) { askDiscard = true } else { onBack() } }
    BackHandler(enabled = state.items.isNotEmpty() && !state.isSaving) { askDiscard = true }
    val customerQuery by viewModel.customerQuery.collectAsStateWithLifecycle()
    val customerResults by viewModel.customerResults.collectAsStateWithLifecycle()

    // Once the customer is chosen, go straight to picking products: that is always the next step.
    val focusManager = LocalFocusManager.current
    LaunchedEffect(state.customer?.id, state.isLoading) {
        if (state.customer != null && state.items.isEmpty() && !autoOpened) {
            autoOpened = true
            // Let the keyboard close and the bill form settle first, so the two animations don't fight.
            focusManager.clearFocus()
            delay(320)
            showPicker = true
        }
    }

    LaunchedEffect(state.createdBillId) {
        state.createdBillId?.let { onGenerated(it, state.isEditing) }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = if (state.isEditing) appString(R.string.bill_edit_title, state.editingLabel) else appString(R.string.bill_new),
                onBack = leave,
            )
        },
        bottomBar = { if (state.customer != null) BillBottomBar(state, onGenerate = { viewModel.generate(ZoneId.systemDefault()) }) },
    ) { padding ->
        when {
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
            else -> {
                var anchorBottomPx by remember { mutableIntStateOf(-1) }
                var containerTopPx by remember { mutableIntStateOf(0) }
                BoxWithConstraints(
                    Modifier
                        .padding(padding)
                        .fillMaxSize()
                        .onGloballyPositioned { containerTopPx = it.boundsInRoot().top.toInt() },
                ) {
                    BillForm(
                        state, viewModel,
                        onOpenPicker = { showPicker = true },
                        onCreditAnchor = { anchorBottomPx = it },
                    )
                    val query by viewModel.productQuery.collectAsStateWithLifecycle()
                    val category by viewModel.productCategory.collectAsStateWithLifecycle()
                    val categories by viewModel.categories.collectAsStateWithLifecycle()
                    val products by viewModel.productResults.collectAsStateWithLifecycle()
                    ProductPickerPanel(
                        visible = showPicker,
                        containerHeight = maxHeight,
                        partialHeight = partialPanelHeight(maxHeight, anchorBottomPx, containerTopPx),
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

    if (askDiscard) {
        AlertDialog(
            onDismissRequest = { askDiscard = false },
            title = { Text(appString(R.string.bill_discard_title)) },
            text = { Text(appString(R.string.bill_discard_body)) },
            confirmButton = { TextButton(onClick = { askDiscard = false; onBack() }) { Text(appString(R.string.bill_discard_confirm)) } },
            dismissButton = { TextButton(onClick = { askDiscard = false }) { Text(appString(R.string.bill_keep_editing)) } },
        )
    }

    if (state.saveError) {
        AlertDialog(
            onDismissRequest = viewModel::dismissSaveError,
            text = { Text(appString(R.string.bill_save_error)) },
            confirmButton = { TextButton(onClick = viewModel::dismissSaveError) { Text("OK") } },
        )
    }
}

@Composable
private fun BillForm(
    state: NewBillUiState,
    viewModel: NewBillViewModel,
    onOpenPicker: () -> Unit,
    onCreditAnchor: (bottomRootPx: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val customer = state.customer ?: return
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
                if (!state.isEditing) {
                    TextButton(onClick = viewModel::clearCustomer) { Text(appString(R.string.action_change)) }
                }
            }
        }

        // Items
        if (state.items.isEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Text(
                    appString(R.string.bill_empty_items),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        } else {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    Text(
                        appString(R.string.bill_items_header, state.items.size),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 2.dp),
                    )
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
                        Text(state.total.format(), style = AmountTextStyle.copy(fontSize = 22.sp))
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
            Text(
                appString(R.string.bill_qty_tip),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.quantityError) {
            Text(appString(R.string.error_quantity), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
        if (state.itemsMissing) {
            Text(appString(R.string.bill_error_no_items), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
        state.totalError?.let {
            Text(
                appString(if (it == EntryRules.AmountError.TOO_LARGE) R.string.error_amount_large else R.string.error_amount_zero),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        OutlinedButton(onClick = onOpenPicker, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(appString(if (state.items.isEmpty()) R.string.entry_add_products else R.string.entry_add_more_products))
        }

        // Add to credit? (A saved bill keeps the choice it was made with.)
        if (state.isEditing) {
            Text(
                appString(if (state.addToCredit) R.string.bill_edit_note_credit else R.string.bill_edit_note_plain),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.onGloballyPositioned { onCreditAnchor(it.boundsInRoot().bottom.toInt()) },
            )
        } else Card(
            modifier = Modifier.onGloballyPositioned { onCreditAnchor(it.boundsInRoot().bottom.toInt()) },
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(appString(R.string.bill_add_to_credit, customer.name), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        if (state.addToCredit) appString(R.string.bill_add_to_credit_on, state.total.format())
                        else appString(R.string.bill_add_to_credit_off),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = state.addToCredit, onCheckedChange = viewModel::setAddToCredit)
            }
        }

    }
}

/** Always visible: the total and the main action, so nothing needs scrolling to find. */
@Composable
private fun BillBottomBar(state: NewBillUiState, onGenerate: () -> Unit) {
    Surface(tonalElevation = 3.dp, shadowElevation = 6.dp) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.items.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        appString(R.string.entry_items_total) + " · " + appString(R.string.bill_items_header, state.items.size),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(state.total.format(), style = AmountTextStyle.copy(fontSize = 24.sp))
                }
            }
            Button(
                onClick = onGenerate,
                enabled = !state.isSaving && state.items.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text(appString(if (state.isEditing) R.string.bill_save_changes else R.string.bill_generate_share), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
