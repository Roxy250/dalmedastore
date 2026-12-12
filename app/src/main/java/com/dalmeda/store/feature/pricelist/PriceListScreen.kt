package com.dalmeda.store.feature.pricelist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.res.stringResource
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
    var menuOpen by remember { mutableStateOf(false) }
    var manageCategories by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            AppTopBar(
                title = stringResource(R.string.price_list_title),
                actions = {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.cd_more))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.categories_manage)) },
                            onClick = { menuOpen = false; manageCategories = true },
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = viewModel::startAdd,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.product_add)) },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            SearchField(
                query = query,
                onQueryChange = viewModel::onQueryChange,
                placeholder = stringResource(R.string.search_products_hint),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            if (categories.isNotEmpty()) {
                CategoryChips(categories, selected, viewModel::selectCategory)
            }
            val list = products
            when {
                list == null -> Unit
                list.isEmpty() -> EmptyState(
                    icon = Icons.Filled.ShoppingCart,
                    title = stringResource(
                        if (query.isNotBlank() || selected != null) R.string.products_none_found else R.string.products_empty_title
                    ),
                    body = if (query.isNotBlank() || selected != null) "" else stringResource(R.string.products_empty_body),
                )
                else -> {
                    val categoryNames = categories.associate { it.id to it.name }
                    LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                        items(list, key = { it.id }) { product ->
                            ProductRow(
                                product = product,
                                categoryName = if (selected == null) product.categoryId?.let(categoryNames::get) else null,
                                onClick = { viewModel.startEdit(product) },
                            )
                            HorizontalDivider(Modifier.padding(start = 16.dp))
                        }
                    }
                }
            }
        }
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
            text = { Text(stringResource(R.string.error_action_failed)) },
            confirmButton = { TextButton(onClick = viewModel::dismissActionFailed) { Text(stringResource(R.string.action_close)) } },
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
        FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text(stringResource(R.string.filter_all)) })
        categories.forEach { c ->
            FilterChip(selected = selected == c.id, onClick = { onSelect(c.id) }, label = { Text(c.name) })
        }
    }
}

@Composable
private fun ProductRow(product: Product, categoryName: String?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(product.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (categoryName != null) {
                Text(categoryName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(
            product.price.format() + (product.unit?.let { " / $it" } ?: ""),
            style = AmountTextStyle,
        )
    }
}

@Composable
private fun ProductDialog(form: ProductForm, categories: List<Category>, viewModel: PriceListViewModel) {
    var confirmRemove by remember(form.id) { mutableStateOf(false) }
    var categoryMenu by remember { mutableStateOf(false) }

    if (confirmRemove && form.id != null) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text(stringResource(R.string.product_remove_title)) },
            text = { Text(stringResource(R.string.product_remove_body, form.name)) },
            confirmButton = { TextButton(onClick = { viewModel.removeProduct(form.id) }) { Text(stringResource(R.string.action_remove)) } },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
        return
    }

    AlertDialog(
        onDismissRequest = viewModel::cancelForm,
        title = { Text(stringResource(if (form.id == null) R.string.product_add else R.string.product_edit)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = form.name,
                    onValueChange = { v -> viewModel.updateForm { it.copy(name = v.take(ProductRules.MAX_NAME + 5)) } },
                    label = { Text(stringResource(R.string.field_product_name)) },
                    isError = form.errors.name != null,
                    supportingText = {
                        form.errors.name?.let {
                            Text(
                                stringResource(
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
                    label = { Text(stringResource(R.string.field_price)) },
                    prefix = { Text("₹ ") },
                    isError = form.errors.price != null,
                    supportingText = {
                        form.errors.price?.let {
                            Text(
                                stringResource(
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
                OutlinedTextField(
                    value = form.unit,
                    onValueChange = { v -> viewModel.updateForm { it.copy(unit = v.take(ProductRules.MAX_UNIT)) } },
                    label = { Text(stringResource(R.string.field_unit)) },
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
                // Category
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.field_category), modifier = Modifier.weight(1f))
                    Column {
                        TextButton(onClick = { categoryMenu = true }) {
                            Text(categories.firstOrNull { it.id == form.categoryId }?.name ?: stringResource(R.string.category_none))
                        }
                        DropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.category_none)) },
                                onClick = { categoryMenu = false; viewModel.updateForm { it.copy(categoryId = null) } },
                            )
                            categories.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text(c.name) },
                                    onClick = { categoryMenu = false; viewModel.updateForm { it.copy(categoryId = c.id) } },
                                )
                            }
                        }
                    }
                }
                if (form.id != null) {
                    TextButton(onClick = { confirmRemove = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text(" " + stringResource(R.string.product_remove_title), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = viewModel::saveForm, enabled = !form.isSaving) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = viewModel::cancelForm) { Text(stringResource(R.string.action_cancel)) } },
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
            title = { Text(stringResource(R.string.category_remove_title)) },
            text = { Text(stringResource(R.string.category_remove_body, target.name)) },
            confirmButton = {
                TextButton(onClick = { viewModel.removeCategory(target.id); removing = null }) { Text(stringResource(R.string.action_remove)) }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
        return
    }

    val edit = editing
    if (edit != null) {
        val done = { editing = null; text = "" }
        AlertDialog(
            onDismissRequest = { viewModel.clearCategoryError(); done() },
            title = { Text(stringResource(if (edit.isEmpty()) R.string.category_add else R.string.category_rename)) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(ProductRules.MAX_CATEGORY); viewModel.clearCategoryError() },
                    label = { Text(stringResource(R.string.field_category_name)) },
                    isError = viewModel.categoryError != null,
                    supportingText = {
                        when (viewModel.categoryError) {
                            CategoryError.INVALID -> Text(stringResource(R.string.error_name_required))
                            CategoryError.DUPLICATE -> Text(stringResource(R.string.error_category_duplicate))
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
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = { TextButton(onClick = { viewModel.clearCategoryError(); done() }) { Text(stringResource(R.string.action_cancel)) } },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.categories_manage)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (categories.isEmpty()) {
                    Text(stringResource(R.string.categories_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                categories.forEach { c ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(c.name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        IconButton(onClick = { text = c.name; editing = c.id }) {
                            Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.category_rename))
                        }
                        IconButton(onClick = { removing = c }) {
                            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_remove))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { text = ""; editing = "" }) { Text(stringResource(R.string.category_add)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}
