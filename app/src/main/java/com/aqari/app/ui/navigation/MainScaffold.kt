package com.aqari.app.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.aqari.app.ui.auth.AuthViewModel
import com.aqari.app.ui.auth.ChangePinScreen
import com.aqari.app.ui.apartment.ApartmentScreen
import com.aqari.app.ui.apartment.LeaseFormScreen
import com.aqari.app.ui.dashboard.DashboardScreen
import com.aqari.app.ui.properties.BuildingDetailScreen
import com.aqari.app.ui.properties.PropertiesScreen
import com.aqari.app.ui.settings.SettingsScreen
import com.aqari.app.ui.finance.FinanceScreen
import com.aqari.app.ui.theme.Gold
import com.aqari.app.ui.theme.Navy
import com.aqari.app.ui.theme.NavyLight

object Routes {
    const val DASHBOARD = "dashboard"
    const val PROPERTIES = "properties"
    const val BUILDING = "building/{buildingId}"
    const val APARTMENT = "apartment/{apartmentId}"
    const val LEASE_FORM = "lease_form/{apartmentId}"
    const val SETTINGS = "settings"
    const val FINANCE = "finance"
    const val CHANGE_PIN = "change_pin"
}

private data class NavItem(val route: String, val label: String, val icon: ImageVector)

private val navItems = listOf(
    NavItem(Routes.DASHBOARD, "الرئيسية", Icons.Filled.Home),
    NavItem(Routes.PROPERTIES, "العقارات", Icons.Filled.Apartment),
    NavItem(Routes.FINANCE, "الخزنة", Icons.Filled.AccountBalanceWallet),
    NavItem(Routes.SETTINGS, "الإعدادات", Icons.Filled.Settings)
)

@Composable
fun MainScaffold(authVm: AuthViewModel) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val current = entry?.destination?.route

    Scaffold(
        containerColor = Navy,
        bottomBar = {
            if (current != Routes.CHANGE_PIN && current != Routes.LEASE_FORM) {
                NavigationBar(containerColor = NavyLight) {
                    navItems.forEach { item ->
                        NavigationBarItem(
                            selected = current == item.route ||
                                (item.route == Routes.PROPERTIES &&
                                    (current == Routes.BUILDING || current == Routes.APARTMENT)),
                            onClick = {
                                nav.navigate(item.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Navy,
                                selectedTextColor = Gold,
                                indicatorColor = Gold,
                                unselectedIconColor = com.aqari.app.ui.theme.Muted,
                                unselectedTextColor = com.aqari.app.ui.theme.Muted
                            )
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Routes.DASHBOARD,
            modifier = Modifier.padding(padding),
            enterTransition = { fadeIn(tween(240)) + slideInVertically(tween(240)) { it / 24 } },
            exitTransition = { fadeOut(tween(120)) },
            popEnterTransition = { fadeIn(tween(240)) },
            popExitTransition = { fadeOut(tween(120)) + slideOutVertically(tween(120)) { it / 24 } }
        ) {
            composable(Routes.DASHBOARD) { DashboardScreen() }
            composable(Routes.PROPERTIES) {
                PropertiesScreen(onOpenBuilding = { id -> nav.navigate("building/$id") })
            }
            composable(
                Routes.BUILDING,
                arguments = listOf(navArgument("buildingId") { type = NavType.LongType })
            ) {
                BuildingDetailScreen(
                    onBack = { nav.popBackStack() },
                    onOpenApartment = { id -> nav.navigate("apartment/$id") }
                )
            }
            composable(
                Routes.APARTMENT,
                arguments = listOf(navArgument("apartmentId") { type = NavType.LongType })
            ) { backStack ->
                val id = backStack.arguments?.getLong("apartmentId") ?: 0L
                ApartmentScreen(
                    onBack = { nav.popBackStack() },
                    onEditLease = { nav.navigate("lease_form/$id") }
                )
            }
            composable(
                Routes.LEASE_FORM,
                arguments = listOf(navArgument("apartmentId") { type = NavType.LongType })
            ) {
                LeaseFormScreen(onDone = { nav.popBackStack() })
            }
            composable(Routes.FINANCE) { FinanceScreen(onOpenApartment = { id -> nav.navigate("apartment/$id") }) }
            composable(Routes.SETTINGS) {
                SettingsScreen(authVm, onChangePin = { nav.navigate(Routes.CHANGE_PIN) })
            }
            composable(Routes.CHANGE_PIN) {
                ChangePinScreen(authVm, onDone = { nav.popBackStack() })
            }
        }
    }
}
