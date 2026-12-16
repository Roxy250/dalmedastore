package com.dalmeda.store.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import com.dalmeda.store.R
import kotlinx.serialization.Serializable

/*
 * Type-safe navigation routes (Navigation Compose 2.8+).
 *
 * Each bottom tab owns a nested graph so its back stack is kept when the
 * user switches tabs. Detail screens are added inside the matching graph:
 *   Ledger tab: CustomerDetailRoute, AddEditCustomerRoute, EntryRoute, ReportsRoute
 *   Price list: products are edited in dialogs, no extra routes
 *   Billing tab: NewBillRoute, BillViewRoute
 */

// Graphs (one per tab)
@Serializable object LedgerGraph
@Serializable object PriceListGraph
@Serializable object BillingGraph
@Serializable object SettingsGraph

// Tab start screens
@Serializable object LedgerHomeRoute
@Serializable object PriceListRoute
@Serializable object BillingHomeRoute
@Serializable object SettingsRoute

// Customer screens (inside LedgerGraph)
@Serializable data class CustomerDetailRoute(val customerId: String)
/** [customerId] null = register a new customer. */
/** [prefill]: text typed in a customer search; goes into the name (or the mobile box if it is only digits). */
@Serializable data class AddEditCustomerRoute(val customerId: String? = null, val prefill: String? = null)

/**
 * Give credit / receive payment.
 * [customerId] null = pick the customer on the form. [type] is "CREDIT" or "PAYMENT".
 * [correctsEntryId] set = correct that entry (reverse + replace, reason required).
 */
@Serializable data class EntryRoute(
    val customerId: String? = null,
    val type: String = "CREDIT",
    val correctsEntryId: String? = null,
)

@Serializable object ReportsRoute

// Billing screens (inside BillingGraph)
/** Make a new bill ([customerId] null = pick the customer on the form), or change the items of a saved one ([editBillId]). */
@Serializable data class NewBillRoute(val customerId: String? = null, val editBillId: String? = null)

/** A saved bill. [autoShare] = open the share sheet once, right after the bill was generated. */
@Serializable data class BillViewRoute(val billId: String, val autoShare: Boolean = false)

enum class TopLevelDestination(
    val graph: Any,
    val startRoute: Any,
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    /** True if [NavDestination] is this tab's graph. */
    val isGraph: (NavDestination) -> Boolean,
    /** True if [NavDestination] is this tab's start screen (where the bottom bar shows). */
    val isStart: (NavDestination) -> Boolean,
) {
    LEDGER(
        LedgerGraph, LedgerHomeRoute, R.string.nav_ledger,
        Icons.Filled.Home, Icons.Outlined.Home,
        isGraph = { it.hasRoute<LedgerGraph>() }, isStart = { it.hasRoute<LedgerHomeRoute>() },
    ),
    PRICE_LIST(
        PriceListGraph, PriceListRoute, R.string.nav_price_list,
        Icons.AutoMirrored.Filled.List, Icons.AutoMirrored.Outlined.List,
        isGraph = { it.hasRoute<PriceListGraph>() }, isStart = { it.hasRoute<PriceListRoute>() },
    ),
    BILLING(
        BillingGraph, BillingHomeRoute, R.string.nav_billing,
        Icons.Filled.ShoppingCart, Icons.Outlined.ShoppingCart,
        isGraph = { it.hasRoute<BillingGraph>() }, isStart = { it.hasRoute<BillingHomeRoute>() },
    ),
    SETTINGS(
        SettingsGraph, SettingsRoute, R.string.nav_settings,
        Icons.Filled.Settings, Icons.Outlined.Settings,
        isGraph = { it.hasRoute<SettingsGraph>() }, isStart = { it.hasRoute<SettingsRoute>() },
    ),
}
