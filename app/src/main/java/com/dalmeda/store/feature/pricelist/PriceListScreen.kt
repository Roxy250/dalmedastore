package com.dalmeda.store.feature.pricelist

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.dalmeda.store.R
import com.dalmeda.store.ui.components.AppTopBar
import com.dalmeda.store.ui.components.EmptyState
import com.dalmeda.store.ui.theme.DAlmedaTheme

/** Price List tab. Phase 4 replaces the empty state with categories, products and search. */
@Composable
fun PriceListScreen() {
    Scaffold(topBar = { AppTopBar(title = stringResource(R.string.price_list_title)) }) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center,
        ) {
            EmptyState(
                icon = Icons.Filled.ShoppingCart,
                title = stringResource(R.string.price_list_empty_title),
                body = stringResource(R.string.price_list_empty_body),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PriceListPreview() {
    DAlmedaTheme { PriceListScreen() }
}
