package com.dalmeda.store.feature.entry

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dalmeda.store.R
import com.dalmeda.store.data.ledger.Quantity
import com.dalmeda.store.data.product.Category
import com.dalmeda.store.data.product.Product
import com.dalmeda.store.ui.components.SearchField
import com.dalmeda.store.ui.theme.AmountTextStyle
import com.dalmeda.store.ui.theme.AppTheme

/**
 * Bottom sheet for picking products while giving credit. Each tap adds one;
 * the sheet stays open so several products can be added quickly.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductPickerSheet(
    query: String,
    onQueryChange: (String) -> Unit,
    categories: List<Category>,
    selectedCategory: String?,
    onCategoryChange: (String?) -> Unit,
    products: List<Product>,
    addedQuantities: Map<String, Long>,
    onPick: (Product) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.picker_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Button(onClick = onDismiss) { Text(stringResource(R.string.action_done)) }
            }
            SearchField(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = stringResource(R.string.search_products_hint),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            if (categories.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterChip(selected = selectedCategory == null, onClick = { onCategoryChange(null) }, label = { Text(stringResource(R.string.filter_all)) })
                    }
                    items(categories, key = { it.id }) { c ->
                        FilterChip(selected = selectedCategory == c.id, onClick = { onCategoryChange(c.id) }, label = { Text(c.name) })
                    }
                }
            }
            if (products.isEmpty()) {
                Text(
                    stringResource(R.string.picker_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
            }
            LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(products, key = { it.id }) { p ->
                    val added = addedQuantities[p.id]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(p) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.bodyLarge)
                            if (added != null) {
                                Text(
                                    stringResource(R.string.picker_added, Quantity.format(added)),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AppTheme.ledger.payment,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        Text(
                            p.price.format() + (p.unit?.let { " / $it" } ?: ""),
                            style = AmountTextStyle,
                        )
                    }
                    HorizontalDivider(Modifier.padding(start = 16.dp))
                }
            }
        }
    }
}
