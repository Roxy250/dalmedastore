package com.dalmeda.store.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navigation
import com.dalmeda.store.feature.ledger.LedgerHomeScreen
import com.dalmeda.store.feature.pricelist.PriceListScreen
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
            composable<LedgerHomeRoute> { LedgerHomeScreen() }
        }
        navigation<PriceListGraph>(startDestination = PriceListRoute) {
            composable<PriceListRoute> { PriceListScreen() }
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
        // Pop to the tab's start screen (e.g. from a customer back to the list).
        popBackStack(destination.startRoute, inclusive = false)
        return
    }
    navigate(destination.graph) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
