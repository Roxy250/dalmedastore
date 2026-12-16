package com.dalmeda.store.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navigation
import com.dalmeda.store.feature.billing.BillViewScreen
import com.dalmeda.store.feature.billing.BillingHomeScreen
import com.dalmeda.store.feature.billing.NewBillScreen
import com.dalmeda.store.feature.customer.AddEditCustomerScreen
import com.dalmeda.store.feature.customer.CustomerDetailScreen
import com.dalmeda.store.feature.entry.EntryScreen
import com.dalmeda.store.feature.ledger.LedgerHomeScreen
import com.dalmeda.store.feature.pricelist.PriceListScreen
import com.dalmeda.store.feature.reports.ReportsScreen
import com.dalmeda.store.feature.settings.SettingsScreen

@Composable
fun AppNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = LedgerGraph,
        modifier = modifier,
    ) {
        navigation<LedgerGraph>(startDestination = LedgerHomeRoute) {
            composable<LedgerHomeRoute> {
                LedgerHomeScreen(
                    onNewEntry = { navController.navigate(EntryRoute()) },
                    onAddCustomer = { navController.navigate(AddEditCustomerRoute()) },
                    onOpenCustomer = { id -> navController.navigate(CustomerDetailRoute(id)) },
                    onOpenReports = { navController.navigate(ReportsRoute) },
                )
            }
            composable<CustomerDetailRoute> {
                CustomerDetailScreen(
                    onBack = { navController.popBackStack() },
                    onEdit = { id -> navController.navigate(AddEditCustomerRoute(id)) },
                    onNewEntry = { id, type -> navController.navigate(EntryRoute(customerId = id, type = type.name)) },
                    onCorrectEntry = { id, entryId, type ->
                        navController.navigate(EntryRoute(customerId = id, type = type.name, correctsEntryId = entryId))
                    },
                )
            }
            composable<EntryRoute> {
                EntryScreen(
                    onDone = { navController.popBackStack() },
                    onAddCustomer = { typed ->
                        // Leave the empty entry form; the new customer's page has Give credit / Receive payment.
                        navController.navigate(AddEditCustomerRoute(prefill = typed.ifBlank { null })) {
                            popUpTo<EntryRoute> { inclusive = true }
                        }
                    },
                )
            }
            composable<ReportsRoute> {
                ReportsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenCustomer = { id -> navController.navigate(CustomerDetailRoute(id)) },
                )
            }
            composable<AddEditCustomerRoute> {
                AddEditCustomerScreen(
                    onBack = { navController.popBackStack() },
                    onSaved = { id, isNew ->
                        if (isNew) {
                            // Replace the form with the new customer's profile, so Back returns to the list.
                            navController.navigate(CustomerDetailRoute(id)) {
                                popUpTo<AddEditCustomerRoute> { inclusive = true }
                            }
                        } else {
                            navController.popBackStack()
                        }
                    },
                    onOpenExisting = { id ->
                        navController.navigate(CustomerDetailRoute(id)) {
                            popUpTo<AddEditCustomerRoute> { inclusive = true }
                        }
                    },
                )
            }
        }
        navigation<PriceListGraph>(startDestination = PriceListRoute) {
            composable<PriceListRoute> { PriceListScreen() }
        }
        navigation<BillingGraph>(startDestination = BillingHomeRoute) {
            composable<BillingHomeRoute> {
                BillingHomeScreen(
                    onNewBill = { navController.navigate(NewBillRoute()) },
                    onOpenBill = { id -> navController.navigate(BillViewRoute(id)) },
                )
            }
            composable<NewBillRoute> {
                NewBillScreen(
                    onBack = { navController.popBackStack() },
                    onGenerated = { id, wasEdit ->
                        // Replace the form with the saved bill, so Back returns to the bills list.
                        // After an edit the old (now out of date) bill screen is replaced as well.
                        navController.navigate(BillViewRoute(id, autoShare = true)) {
                            if (wasEdit) popUpTo<BillViewRoute> { inclusive = true }
                            else popUpTo<NewBillRoute> { inclusive = true }
                        }
                    },
                    onAddCustomer = { typed ->
                        navController.navigate(AddEditCustomerRoute(prefill = typed.ifBlank { null })) {
                            popUpTo<NewBillRoute> { inclusive = true }
                        }
                    },
                )
            }
            composable<BillViewRoute> {
                BillViewScreen(
                    onBack = { navController.popBackStack() },
                    onEdit = { id -> navController.navigate(NewBillRoute(editBillId = id)) },
                )
            }
        }
        navigation<SettingsGraph>(startDestination = SettingsRoute) {
            composable<SettingsRoute> { SettingsScreen() }
        }
    }
}

/**
 * Switch tabs the standard way: keep one copy of each tab, save its back
 * stack when leaving and restore it when returning. Re-tapping the current
 * tab pops it back to its start screen.
 */
fun NavHostController.navigateToTopLevel(destination: TopLevelDestination, alreadySelected: Boolean) {
    if (alreadySelected) {
        popBackStack(destination.startRoute, inclusive = false)
        return
    }
    navigate(destination.graph) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
