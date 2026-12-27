package com.weekwise.app.presentation.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.weekwise.app.presentation.cycles.BudgetCycleManagementScreen
import com.weekwise.app.presentation.cycles.NewBudgetCycleSetupScreen
import com.weekwise.app.presentation.dashboard.HomeDashboardScreen
import com.weekwise.app.presentation.insights.InsightsDashboardScreen
import com.weekwise.app.presentation.insights.WeeklyReportScreen
import com.weekwise.app.presentation.onboarding.InitialBudgetSetupScreen
import com.weekwise.app.presentation.onboarding.OnboardingScreen
import com.weekwise.app.presentation.onboarding.OnboardingViewModel
import com.weekwise.app.presentation.savings.AddSavingsTransactionScreen
import com.weekwise.app.presentation.savings.SavingsDashboardScreen
import com.weekwise.app.presentation.savings.SavingsGoalDetailsScreen
import com.weekwise.app.presentation.settings.CategoryManagementScreen
import com.weekwise.app.presentation.settings.SettingsScreen
import com.weekwise.app.presentation.settings.ThemeSelectionScreen
import com.weekwise.app.presentation.splash.SplashScreen
import com.weekwise.app.presentation.theme.LocalExtraColors
import com.weekwise.app.presentation.theme.LocalHasCustomBackground
import com.weekwise.app.presentation.transactions.AddExpenseScreen
import com.weekwise.app.presentation.transactions.AddIncomeScreen
import com.weekwise.app.presentation.transactions.TransactionDetailsScreen
import com.weekwise.app.presentation.transactions.TransactionHistoryScreen

private data class BottomNavItem(
    val screen: Screen,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val bottomNavItems = listOf(
    BottomNavItem(Screen.Home, "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    BottomNavItem(Screen.Transactions, "Transactions", Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong),
    BottomNavItem(Screen.Savings, "Savings", Icons.Rounded.Savings, Icons.Outlined.Savings),
    BottomNavItem(Screen.Insights, "Insights", Icons.Rounded.Insights, Icons.Outlined.Insights)
)

@Composable
fun WeekWiseNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val extra = LocalExtraColors.current
    val hasCustomBackground = LocalHasCustomBackground.current

    val showBottomBar = currentRoute in setOf(
        Screen.Home.route,
        Screen.Transactions.route,
        Screen.Savings.route,
        Screen.Insights.route
    )

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                Column {
                    HorizontalDivider(thickness = 0.5.dp, color = extra.cardBorder.copy(alpha = 0.5f))
                    NavigationBar(
                        containerColor = if (hasCustomBackground) {
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        tonalElevation = 0.dp
                    ) {
                        bottomNavItems.forEach { item ->
                            val selected = currentRoute == item.screen.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(item.screen.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = item.label,
                                        maxLines = 1,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = Screen.Splash.route
            ) {
                composable(Screen.Splash.route) {
                    SplashScreen(
                        onNavigateToOnboarding = {
                            navController.navigate(Screen.Onboarding.route) {
                                popUpTo(Screen.Splash.route) { inclusive = true }
                            }
                        },
                        onNavigateToHome = {
                            navController.navigate(Screen.Home.route) {
                                popUpTo(Screen.Splash.route) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Screen.Onboarding.route) { entry ->
                    val vm: OnboardingViewModel = hiltViewModel(entry)
                    OnboardingScreen(
                        viewModel = vm,
                        onContinueToBudgetSetup = {
                            navController.navigate(Screen.InitialBudgetSetup.route)
                        }
                    )
                }

                composable(Screen.InitialBudgetSetup.route) { entry ->
                    val parentEntry = remember(entry) {
                        navController.getBackStackEntry(Screen.Onboarding.route)
                    }
                    val vm: OnboardingViewModel = hiltViewModel(parentEntry)
                    InitialBudgetSetupScreen(
                        viewModel = vm,
                        onBack = { navController.popBackStack() },
                        onSetupCompleted = {
                            navController.navigate(Screen.Home.route) {
                                popUpTo(Screen.Onboarding.route) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Screen.Home.route) {
                    HomeDashboardScreen(
                        onAddExpense = { navController.navigate(Screen.AddExpense.createRoute()) },
                        onAddIncome = { navController.navigate(Screen.AddIncome.createRoute()) },
                        onViewAllTransactions = {
                            navController.navigate(Screen.Transactions.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onTransactionClick = { id ->
                            navController.navigate(Screen.TransactionDetails.createRoute(id))
                        },
                        onManageCycles = {
                            navController.navigate(Screen.BudgetCycleManagement.route)
                        },
                        onStartNewCycle = { prevId ->
                            navController.navigate(Screen.NewBudgetCycleSetup.createRoute(prevId))
                        },
                        onOpenSettings = {
                            navController.navigate(Screen.Settings.route)
                        }
                    )
                }

                composable(Screen.Transactions.route) {
                    TransactionHistoryScreen(
                        onTransactionClick = { id ->
                            navController.navigate(Screen.TransactionDetails.createRoute(id))
                        },
                        onAddExpense = { navController.navigate(Screen.AddExpense.createRoute()) }
                    )
                }

                composable(Screen.Savings.route) {
                    SavingsDashboardScreen(
                        onGoalClick = { accountId ->
                            navController.navigate(Screen.SavingsGoalDetails.createRoute(accountId))
                        },
                        onAddSavingsTransaction = { accountId, isWithdrawal ->
                            navController.navigate(
                                Screen.AddSavingsTransaction.createRoute(accountId, isWithdrawal)
                            )
                        }
                    )
                }

                composable(Screen.Insights.route) {
                    InsightsDashboardScreen(
                        onOpenWeeklyReport = { cycleId ->
                            navController.navigate(Screen.WeeklyReport.createRoute(cycleId))
                        }
                    )
                }

                composable(
                    route = Screen.AddExpense.route,
                    arguments = listOf(
                        navArgument("transactionId") {
                            type = NavType.LongType
                            defaultValue = -1L
                        }
                    )
                ) { entry ->
                    val txId = entry.arguments?.getLong("transactionId")?.takeIf { it > 0L }
                    AddExpenseScreen(
                        transactionId = txId,
                        onBack = { navController.popBackStack() },
                        onSaved = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Screen.AddIncome.route,
                    arguments = listOf(
                        navArgument("transactionId") {
                            type = NavType.LongType
                            defaultValue = -1L
                        }
                    )
                ) { entry ->
                    val txId = entry.arguments?.getLong("transactionId")?.takeIf { it > 0L }
                    AddIncomeScreen(
                        transactionId = txId,
                        onBack = { navController.popBackStack() },
                        onSaved = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Screen.TransactionDetails.route,
                    arguments = listOf(navArgument("transactionId") { type = NavType.LongType })
                ) { entry ->
                    val txId = entry.arguments?.getLong("transactionId") ?: 0L
                    TransactionDetailsScreen(
                        transactionId = txId,
                        onBack = { navController.popBackStack() },
                        onEditExpense = { id ->
                            navController.navigate(Screen.AddExpense.createRoute(id))
                        },
                        onEditIncome = { id ->
                            navController.navigate(Screen.AddIncome.createRoute(id))
                        }
                    )
                }

                composable(
                    route = Screen.SavingsGoalDetails.route,
                    arguments = listOf(navArgument("accountId") { type = NavType.LongType })
                ) { entry ->
                    val accountId = entry.arguments?.getLong("accountId") ?: 0L
                    SavingsGoalDetailsScreen(
                        accountId = accountId,
                        onBack = { navController.popBackStack() },
                        onAddTransaction = { accId, isWithdrawal ->
                            navController.navigate(
                                Screen.AddSavingsTransaction.createRoute(accId, isWithdrawal)
                            )
                        }
                    )
                }

                composable(
                    route = Screen.AddSavingsTransaction.route,
                    arguments = listOf(
                        navArgument("accountId") { type = NavType.LongType },
                        navArgument("isWithdrawal") { type = NavType.BoolType }
                    )
                ) { entry ->
                    val accountId = entry.arguments?.getLong("accountId") ?: 0L
                    val isWithdrawal = entry.arguments?.getBoolean("isWithdrawal") ?: false
                    AddSavingsTransactionScreen(
                        accountId = accountId,
                        isWithdrawal = isWithdrawal,
                        onBack = { navController.popBackStack() },
                        onSaved = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Screen.WeeklyReport.route,
                    arguments = listOf(
                        navArgument("cycleId") {
                            type = NavType.LongType
                            defaultValue = -1L
                        }
                    )
                ) { entry ->
                    val cycleId = entry.arguments?.getLong("cycleId")?.takeIf { it > 0L }
                    WeeklyReportScreen(
                        cycleId = cycleId,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Screen.BudgetCycleManagement.route) {
                    BudgetCycleManagementScreen(
                        onBack = { navController.popBackStack() },
                        onCycleClick = { cycleId ->
                            navController.navigate(Screen.WeeklyReport.createRoute(cycleId))
                        },
                        onStartNewCycle = { prevId ->
                            navController.navigate(Screen.NewBudgetCycleSetup.createRoute(prevId))
                        }
                    )
                }

                composable(
                    route = Screen.NewBudgetCycleSetup.route,
                    arguments = listOf(
                        navArgument("previousCycleId") {
                            type = NavType.LongType
                            defaultValue = -1L
                        }
                    )
                ) { entry ->
                    val prevId = entry.arguments?.getLong("previousCycleId")?.takeIf { it > 0L }
                    NewBudgetCycleSetupScreen(
                        previousCycleId = prevId,
                        onBack = { navController.popBackStack() },
                        onCreated = {
                            navController.popBackStack(Screen.Home.route, inclusive = false)
                        }
                    )
                }

                composable(Screen.Settings.route) {
                    SettingsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenCategories = { navController.navigate(Screen.CategoryManagement.route) },
                        onOpenThemeSelection = { navController.navigate(Screen.ThemeSelection.route) },
                        onDataReset = {
                            navController.navigate(Screen.Onboarding.route) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Screen.CategoryManagement.route) {
                    CategoryManagementScreen(onBack = { navController.popBackStack() })
                }

                composable(Screen.ThemeSelection.route) {
                    ThemeSelectionScreen(onBack = { navController.popBackStack() })
                }
            }
        }
    }
}
