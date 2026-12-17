package com.dalmeda.store.feature.pricelist

import com.dalmeda.store.data.product.Barcode
import com.dalmeda.store.ui.components.rememberBarcodeScanner
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import com.dalmeda.store.ui.i18n.appString
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.filled.Lock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dalmeda.store.R
import com.dalmeda.store.data.product.Category
import com.dalmeda.store.data.product.Product
import com.dalmeda.store.data.product.ProductNameError
import com.dalmeda.store.data.product.ProductPriceError
import com.dalmeda.store.data.product.ProductRules
import com.dalmeda.store.di.AppViewModelProvider
import com.dalmeda.store.ui.components.AppTopBar
import com.dalmeda.store.ui.components.EmptyState
import com.dalmeda.store.ui.components.SearchField
import com.dalmeda.store.ui.theme.AmountTextStyle

/** Price List tab: search, browse by category, add/edit/remove products. */
@Composable
fun PriceListScreen(
    viewModel: PriceListViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val selected by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val locked by viewModel.locked.collectAsStateWithLifecycle()
    var menuOpen by remember { mutableStateOf(false) }
    var manageCategories by rememberSaveable { mutableStateOf(false) }
    var confirmUnlock by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            AppTopBar(
                title = appString(R.string.price_list_title),
                actions = {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = appString(R.string.cd_more))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(appString(if (locked) R.string.lock_list_unlock else R.string.lock_list_lock)) },
                            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                if (locked) confirmUnlock = true else viewModel.setLocked(true)
                            },
                        )
                        if (!locked) {
                            DropdownMenuItem(
                                text = { Text(appString(R.string.categories_manage)) },
                                onClick = { menuOpen = false; manageCategories = true },
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            if (!locked) {
                ExtendedFloatingActionButton(
                    onClick = viewModel::startAdd,
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(appString(R.string.product_add)) },
                )
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            val searchScanner = rememberBarcodeScanner()
            val searchContext = LocalContext.current
            SearchField(
                query = query,
                onQueryChange = viewModel::onQueryChange,
                placeholder = appString(R.string.search_products_hint),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                onScan = {
                    searchScanner.scan(
                        onResult = { code -> viewModel.onQueryChange(Barcode.normalise(code).orEmpty()) },
                        onFailure = { Toast.makeText(searchContext, R.string.scan_failed, Toast.LENGTH_LONG).show() },
                    )
                },
            )
            if (categories.isNotEmpty()) {
                CategoryChips(categories, selected, viewModel::selectCategory)
            }
            val list = products
            when {
                list == null -> Unit
                list.isEmpty() -> EmptyState(
                    icon = Icons.Filled.ShoppingCart,
                    title = appString(
                        if (query.isNotBlank() || selected != null) R.string.products_none_found else R.string.products_empty_title
                    ),
                    body = if (query.isNotBlank() || selected != null) "" else appString(R.string.products_empty_body),
                )
                else -> {
                    val categoryNames = categories.associate { it.id to it.name }
                    LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                        items(list, key = { it.id }) { product ->
                            ProductRow(
                                product = product,
                                categoryName = if (selected == null) product.categoryId?.let(categoryNames::get) else null,
                                onClick = if (locked) null else ({ viewModel.startEdit(product) }),
                            )
                            HorizontalDivider(Modifier.padding(start = 16.dp))
                        }
                    }
                }
            }
        }
    }

    if (confirmUnlock) {
        AlertDialog(
            onDismissRequest = { confirmUnlock = false },
            title = { Text(appString(R.string.lock_list_unlock_title)) },
            text = { Text(appString(R.string.lock_list_unlock_body)) },
            confirmButton = { TextButton(onClick = { confirmUnlock = false; viewModel.setLocked(false) }) { Text(appString(R.string.lock_list_unlock)) } },
            dismissButton = { TextButton(onClick = { confirmUnlock = false }) { Text(appString(R.string.action_cancel)) } },
        )
    }

    viewModel.form?.let { form ->
        ProductDialog(form = form, categories = categories, viewModel = viewModel)
    }

    if (manageCategories) {
        CategoriesDialog(categories = categories, viewModel = viewModel, onDismiss = { manageCategories = false })
    }

    if (viewModel.actionFailed) {
        AlertDialog(
            onDismissRequest = viewModel::dismissActionFailed,
            text = { Text(appString(R.string.error_action_failed)) },
            confirmButton = { TextButton(onClick = viewModel::dismissActionFailed) { Text(appString(R.string.action_close)) } },
        )
    }
}

@Composable
fun CategoryChips(categories: List<Category>, selected: String?, onSelect: (String?) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text(appString(R.string.filter_all)) })
        categories.forEach { c ->
            FilterChip(selected = selected == c.id, onClick = { onSelect(c.id) }, label = { Text(c.name) })
        }
    }
}

@Composable
private fun ProductRow(product: Product, categoryName: String?, onClick: (() -> Unit)?) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = onClick != null, onClick = onClick ?: {})
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(product.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (categoryName != null) {
                Text(categoryName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                product.price.format() + (product.unit?.let { " / $it" } ?: ""),
                style = AmountTextStyle,
            )
            if (product.variants.size > 1) {
                Text(
                    appString(R.string.product_more_prices, product.variants.size - 1),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ProductDialog(form: ProductForm, categories: List<Category>, viewModel: PriceListViewModel) {
    var confirmRemove by remember(form.id) { mutableStateOf(false) }
    var categoryMenu by remember { mutableStateOf(false) }
    var newCategoryName by remember { mutableStateOf<String?>(null) }

    if (confirmRemove && form.id != null) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text(appString(R.string.product_remove_title)) },
            text = { Text(appString(R.string.product_remove_body, form.name)) },
            confirmButton = { TextButton(onClick = { viewModel.removeProduct(form.id) }) { Text(appString(R.string.action_remove)) } },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text(appString(R.string.action_cancel)) } },
        )
        return
    }

    newCategoryName?.let { typed ->
        val done = { viewModel.clearCategoryError(); newCategoryName = null }
        AlertDialog(
            onDismissRequest = done,
            title = { Text(appString(R.string.category_add)) },
            text = {
                OutlinedTextField(
                    value = typed,
                    onValueChange = { newCategoryName = it.take(ProductRules.MAX_CATEGORY); viewModel.clearCategoryError() },
                    label = { Text(appString(R.string.field_category_name)) },
                    isError = viewModel.categoryError != null,
                    supportingText = {
                        when (viewModel.categoryError) {
                            CategoryError.INVALID -> Text(appString(R.string.error_name_required))
                            CategoryError.DUPLICATE -> Text(appString(R.string.error_category_duplicate))
                            null -> Unit
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.addCategoryAndSelect(typed) { newCategoryName = null } }) { Text(appString(R.string.action_save)) }
            },
            dismissButton = { TextButton(onClick = done) { Text(appString(R.string.action_cancel)) } },
        )
    }

    AlertDialog(
        onDismissRequest = viewModel::cancelForm,
        title = { Text(appString(if (form.id == null) R.string.product_add else R.string.product_edit)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = form.name,
                    onValueChange = { v -> viewModel.updateForm { it.copy(name = v.take(ProductRules.MAX_NAME + 5)) } },
                    label = { Text(appString(R.string.field_product_name)) },
                    isError = form.errors.name != null,
                    supportingText = {
                        form.errors.name?.let {
                            Text(
                                appString(
                                    when (it) {
                                        ProductNameError.REQUIRED -> R.string.error_name_required
                                        ProductNameError.TOO_LONG -> R.string.error_name_too_long
                                        ProductNameError.DUPLICATE -> R.string.error_product_duplicate
                                    }
                                )
                            )
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = form.price,
                    onValueChange = { v -> viewModel.updateForm { it.copy(price = v.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(12)) } },
                    label = { Text(appString(R.string.field_price)) },
                    prefix = { Text("₹ ") },
                    isError = form.errors.price != null,
                    supportingText = {
                        form.errors.price?.let {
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
                val scanner = rememberBarcodeScanner()
                val scanContext = LocalContext.current
                VariantsEditor(form, viewModel, onScan = { index ->
                    scanner.scan(
                        onResult = { code -> viewModel.setBarcode(index, code) },
                        onFailure = { Toast.makeText(scanContext, R.string.scan_failed, Toast.LENGTH_LONG).show() },
                    )
                })
                OutlinedTextField(
                    value = form.unit,
                    onValueChange = { v -> viewModel.updateForm { it.copy(unit = v.take(ProductRules.MAX_UNIT)) } },
                    label = { Text(appString(R.string.field_unit)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ProductRules.COMMON_UNITS.forEach { u ->
                        FilterChip(
                            selected = form.unit == u,
                            onClick = { viewModel.updateForm { it.copy(unit = if (it.unit == u) "" else u) } },
                            label = { Text(u) },
                        )
                    }
                }
                BulkTiersEditor(form, viewModel)
                // Category
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(appString(R.string.field_category), modifier = Modifier.weight(1f))
                    Column {
                        TextButton(onClick = { categoryMenu = true }) {
                            Text(categories.firstOrNull { it.id == form.categoryId }?.name ?: appString(R.string.category_none))
                        }
                        DropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }) {
                            DropdownMenuItem(
                                text = { Text(appString(R.string.category_none)) },
                                onClick = { categoryMenu = false; viewModel.updateForm { it.copy(categoryId = null) } },
                            )
                            categories.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text(c.name) },
                                    onClick = { categoryMenu = false; viewModel.updateForm { it.copy(categoryId = c.id) } },
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(appString(R.string.category_add_new), color = MaterialTheme.colorScheme.primary) },
                                leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                onClick = { categoryMenu = false; newCategoryName = "" },
                            )
                        }
                    }
                }
                if (form.id != null) {
                    TextButton(onClick = { confirmRemove = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text(" " + appString(R.string.product_remove_title), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = viewModel::saveForm, enabled = !form.isSaving) { Text(appString(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = viewModel::cancelForm) { Text(appString(R.string.action_cancel)) } },
    )
}

@Composable
private fun CategoriesDialog(categories: List<Category>, viewModel: PriceListViewModel, onDismiss: () -> Unit) {
    // editing: null = list, "" = adding, id = renaming
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var text by rememberSaveable { mutableStateOf("") }
    var removing by remember { mutableStateOf<Category?>(null) }

    val target = removing
    if (target != null) {
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text(appString(R.string.category_remove_title)) },
            text = { Text(appString(R.string.category_remove_body, target.name)) },
            confirmButton = {
                TextButton(onClick = { viewModel.removeCategory(target.id); removing = null }) { Text(appString(R.string.action_remove)) }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text(appString(R.string.action_cancel)) } },
        )
        return
    }

    val edit = editing
    if (edit != null) {
        val done = { editing = null; text = "" }
        AlertDialog(
            onDismissRequest = { viewModel.clearCategoryError(); done() },
            title = { Text(appString(if (edit.isEmpty()) R.string.category_add else R.string.category_rename)) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(ProductRules.MAX_CATEGORY); viewModel.clearCategoryError() },
                    label = { Text(appString(R.string.field_category_name)) },
                    isError = viewModel.categoryError != null,
                    supportingText = {
                        when (viewModel.categoryError) {
                            CategoryError.INVALID -> Text(appString(R.string.error_name_required))
                            CategoryError.DUPLICATE -> Text(appString(R.string.error_category_duplicate))
                            null -> Unit
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (edit.isEmpty()) viewModel.addCategory(text, done) else viewModel.renameCategory(edit, text, done)
                }) { Text(appString(R.string.action_save)) }
            },
            dismissButton = { TextButton(onClick = { viewModel.clearCategoryError(); done() }) { Text(appString(R.string.action_cancel)) } },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(appString(R.string.categories_manage)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (categories.isEmpty()) {
                    Text(appString(R.string.categories_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                categories.forEach { c ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(c.name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        IconButton(onClick = { text = c.name; editing = c.id }) {
                            Icon(Icons.Filled.Edit, contentDescription = appString(R.string.category_rename))
                        }
                        IconButton(onClick = { removing = c }) {
                            Icon(Icons.Filled.Delete, contentDescription = appString(R.string.action_remove))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { text = ""; editing = "" }) { Text(appString(R.string.category_add)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(appString(R.string.action_close)) } },
    )
}
