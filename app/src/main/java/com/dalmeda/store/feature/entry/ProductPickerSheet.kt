package com.dalmeda.store.feature.entry

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dalmeda.store.R
import com.dalmeda.store.data.ledger.Quantity
import com.dalmeda.store.data.product.Barcode
import com.dalmeda.store.data.product.Category
import com.dalmeda.store.data.product.Product
import com.dalmeda.store.ui.components.SearchField
import com.dalmeda.store.ui.i18n.appString
import com.dalmeda.store.ui.theme.AmountTextStyle
import com.dalmeda.store.ui.theme.AppTheme

/**
 * How tall the product panel is when it first opens: from the bottom of the screen up to just under the
 * [anchorBottomPx] (the "add this bill to credit" card). Kept between 35% and 65% of the screen so it is
 * always usable, whatever the bill looks like. Falls back to half the screen when the anchor is unknown.
 */
@Composable
fun partialPanelHeight(containerHeight: Dp, anchorBottomPx: Int, containerTopPx: Int): Dp {
    val density = LocalDensity.current
    val min = containerHeight * 0.35f
    val max = containerHeight * 0.65f
    if (anchorBottomPx < 0) return containerHeight * 0.5f
    val topDp = with(density) { ((anchorBottomPx - containerTopPx).coerceAtLeast(0)).toDp() } + 8.dp
    return (containerHeight - topDp).coerceIn(min, max)
}

/**
 * Product picker that rises from the bottom and stops at [partialHeight], so the bill stays visible above it.
 * It goes full height when the search box is tapped or the panel is swiped up, and back down on a swipe down.
 * Each tap on a product adds one and the panel stays as it is, so several products can be added quickly.
 */
@Composable
fun BoxScope.ProductPickerPanel(
    visible: Boolean,
    containerHeight: Dp,
    partialHeight: Dp,
    query: String,
    onQueryChange: (String) -> Unit,
    categories: List<Category>,
    selectedCategory: String?,
    onCategoryChange: (String?) -> Unit,
    products: List<Product>,
    addedQuantities: Map<String, Long>,
    onPick: (Product, quantityMilli: Long) -> Unit,
    onAddCustom: (initialName: String) -> Unit,
    /** A typed or Bluetooth/USB-scanned barcode (Enter in the search box), or one read by the camera. */
    onBarcode: (String) -> Unit,
    /** Opens the camera scanner. */
    onScan: () -> Unit,
    onDismiss: () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = Modifier.align(Alignment.BottomCenter),
        enter = slideInVertically(tween(320)) { it } + fadeIn(tween(200)),
        exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(160)),
    ) {
        var expanded by rememberSaveable { mutableStateOf(false) }
        val height by animateDpAsState(if (expanded) containerHeight else partialHeight, tween(260), label = "panelHeight")
        BackHandler(enabled = visible) { if (expanded) expanded = false else onDismiss() }

        // Swiping the list upwards while the panel is half-open opens it fully first.
        val listScroll = remember {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (!expanded && available.y < -4f) expanded = true
                    return Offset.Zero
                }
            }
        }

        // Several products can be picked: ask "which price?" / "how much?" first when needed.
        var choosingPrice by remember { mutableStateOf<Product?>(null) }
        var askingFor by remember { mutableStateOf<Product?>(null) }
        fun chosen(product: Product) {
            if (Quantity.isMeasured(product.unit)) askingFor = product else onPick(product, Quantity.ONE)
        }
        choosingPrice?.let { product ->
            PriceChoiceDialog(
                product = product,
                onChosen = { variant ->
                    choosingPrice = null
                    chosen(product.forVariant(variant))
                },
                onDismiss = { choosingPrice = null },
            )
        }
        askingFor?.let { product ->
            QuantityDialog(
                product = product,
                onChosen = { milli -> onPick(product, milli); askingFor = null },
                onDismiss = { askingFor = null },
            )
        }

        Surface(
            modifier = Modifier
                .imePadding()
                .fillMaxWidth()
                .height(height),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            tonalElevation = 6.dp,
            shadowElevation = 16.dp,
        ) {
            Column(Modifier.fillMaxWidth()) {
                // Header: the drag handle and title. Swipe up = full screen, swipe down = back / close.
                Column(
                    Modifier.pointerInput(Unit) {
                        var drag = 0f
                        detectVerticalDragGestures(
                            onDragStart = { drag = 0f },
                            onDragEnd = {
                                if (drag < -50f) expanded = true
                                else if (drag > 50f) { if (expanded) expanded = false else onDismiss() }
                            },
                            onDragCancel = { drag = 0f },
                        ) { change, dy ->
                            change.consume()
                            drag += dy
                        }
                    },
                ) {
                    Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.outlineVariant),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(appString(R.string.picker_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                        Button(onClick = onDismiss) { Text(appString(R.string.action_done)) }
                    }
                }
                SearchField(
                    query = query,
                    onQueryChange = onQueryChange,
                    placeholder = appString(R.string.search_products_hint),
                    // Enter on a name that matches nothing: add it as a quick item.
                    onSearch = {
                        when {
                            Barcode.looksLikeBarcode(query) -> onBarcode(query)
                            products.isEmpty() && query.any { it.isLetter() } -> onAddCustom(query.trim())
                        }
                    },
                    onScan = onScan,
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .onFocusChanged { if (it.isFocused) expanded = true },
                )
                if (categories.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item {
                            FilterChip(selected = selectedCategory == null, onClick = { onCategoryChange(null) }, label = { Text(appString(R.string.filter_all)) })
                        }
                        items(categories, key = { it.id }) { c ->
                            FilterChip(selected = selectedCategory == c.id, onClick = { onCategoryChange(c.id) }, label = { Text(c.name) })
                        }
                    }
                }
                // Always available: something the customer wants that is not in the Price List yet.
                OutlinedButton(
                    onClick = { onAddCustom(query.trim()) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (query.isBlank()) appString(R.string.picker_add_custom)
                        else appString(R.string.picker_add_custom_named, query.trim())
                    )
                }
                if (products.isEmpty()) {
                    Text(
                        appString(R.string.picker_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp),
                    )
                }
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .nestedScroll(listScroll),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(products, key = { it.id }) { p ->
                        val added = addedQuantities[p.id]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (p.hasSeveralVariants) choosingPrice = p
                                    else chosen(p.variants.firstOrNull()?.let { v -> p.forVariant(v) } ?: p)
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(p.name, style = MaterialTheme.typography.bodyLarge)
                                if (added != null) {
                                    Text(
                                        appString(R.string.picker_added, Quantity.format(added)),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = AppTheme.ledger.payment,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                            Text(
                                p.variants.ifEmpty { listOf(null) }.joinToString(" · ") { v -> (v?.price ?: p.price).format() } + (p.unit?.let { " / $it" } ?: ""),
                                style = AmountTextStyle,
                            )
                        }
                        HorizontalDivider(Modifier.padding(start = 16.dp))
                    }
                }
            }
        }
    }
}
