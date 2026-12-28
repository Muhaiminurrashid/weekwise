package com.weekwise.app.presentation.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.weekwise.app.presentation.components.WeekWiseMotion
import com.weekwise.app.presentation.components.rememberReducedMotion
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
import com.weekwise.app.presentation.theme.LocalHasCustomBackground
import com.weekwise.app.presentation.theme.cardBorderColor
import com.weekwise.app.presentation.theme.screenContainerColor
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
    BottomNavItem(Screen.Transactions, "Transactions", Icons.AutoMirrored.Rounded.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong),
    BottomNavItem(Screen.Savings, "Savings", Icons.Rounded.Savings, Icons.Outlined.Savings),
    BottomNavItem(Screen.Insights, "Insights", Icons.Rounded.Insights, Icons.Outlined.Insights)
)

private val topLevelRoutes = setOf(
    Screen.Home.route,
    Screen.Transactions.route,
    Screen.Savings.route,
    Screen.Insights.route
)

private val modalRoutes = setOf(
    Screen.AddExpense.route,
    Screen.AddIncome.route,
    Screen.AddSavingsTransaction.route,
    Screen.NewBudgetCycleSetup.route
)

@Composable
fun WeekWiseNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val hasCustomBackground = LocalHasCustomBackground.current
    val reducedMotion = rememberReducedMotion()

    val showBottomBar = currentRoute in topLevelRoutes

    Scaffold(
        containerColor = screenContainerColor(),
        contentColor = MaterialTheme.colorScheme.onBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            AnimatedVisibility(
                visible = showBottomBar,
                enter = if (reducedMotion) fadeIn(tween(0))
                else slideInVertically(tween(WeekWiseMotion.TAB_FADE_MS)) { it / 2 } + fadeIn(tween(WeekWiseMotion.TAB_FADE_MS)),
                exit = if (reducedMotion) fadeOut(tween(0))
                else slideOutVertically(tween(WeekWiseMotion.TAB_FADE_MS)) { it / 2 } + fadeOut(tween(WeekWiseMotion.TAB_FADE_MS))
            ) {
                MinimalFloatingBottomBar(
                    currentRoute = currentRoute,
                    hasCustomBackground = hasCustomBackground,
                    reducedMotion = reducedMotion,
                    onSelect = { screen ->
                        navController.navigate(screen.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            NavHost(
                navController = navController,
                startDestination = Screen.Splash.route,
                enterTransition = {
                    val target = targetState.destination.route
                    when {
                        reducedMotion -> fadeIn(tween(0))
                        target in modalRoutes -> slideInVertically(tween(WeekWiseMotion.MODAL_MS)) { it / 10 } + fadeIn(tween(WeekWiseMotion.MODAL_MS))
                        target in topLevelRoutes -> fadeIn(tween(WeekWiseMotion.TAB_FADE_MS))
                        else -> slideInHorizontally(tween(WeekWiseMotion.DRILL_MS)) { it / 12 } + fadeIn(tween(WeekWiseMotion.DRILL_MS))
                    }
                },
                exitTransition = {
                    val target = targetState.destination.route
                    when {
                        reducedMotion -> fadeOut(tween(0))
                        target in modalRoutes -> fadeOut(tween(WeekWiseMotion.TAB_FADE_MS))
                        target in topLevelRoutes -> fadeOut(tween(WeekWiseMotion.TAB_FADE_MS))
                        else -> slideOutHorizontally(tween(WeekWiseMotion.DRILL_MS)) { -it / 16 } + fadeOut(tween(WeekWiseMotion.TAB_FADE_MS))
                    }
                },
                popEnterTransition = {
                    when {
                        reducedMotion -> fadeIn(tween(0))
                        initialState.destination.route in modalRoutes -> fadeIn(tween(WeekWiseMotion.TAB_FADE_MS))
                        else -> slideInHorizontally(tween(WeekWiseMotion.DRILL_MS)) { -it / 12 } + fadeIn(tween(WeekWiseMotion.DRILL_MS))
                    }
                },
                popExitTransition = {
                    when {
                        reducedMotion -> fadeOut(tween(0))
                        initialState.destination.route in modalRoutes -> slideOutVertically(tween(WeekWiseMotion.MODAL_MS)) { it / 10 } + fadeOut(tween(WeekWiseMotion.MODAL_MS))
                        else -> slideOutHorizontally(tween(WeekWiseMotion.DRILL_MS)) { it / 12 } + fadeOut(tween(WeekWiseMotion.DRILL_MS))
                    }
                }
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
                        onAddExpense = { navController.navigate(Screen.AddExpense.createRoute()) },
                        onAddIncome = { navController.navigate(Screen.AddIncome.createRoute()) }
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

@Composable
private fun MinimalFloatingBottomBar(
    currentRoute: String?,
    hasCustomBackground: Boolean,
    reducedMotion: Boolean,
    onSelect: (Screen) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val barBg = if (hasCustomBackground) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.90f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (hasCustomBackground) Color.Transparent
                else MaterialTheme.colorScheme.background
            )
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = barBg,
            border = BorderStroke(0.75.dp, cardBorderColor()),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                bottomNavItems.forEach { item ->
                    val selected = currentRoute == item.screen.route
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                        } else {
                            Color.Transparent
                        },
                        animationSpec = if (reducedMotion) tween(0) else tween(200),
                        label = "navPill_${item.label}"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = if (reducedMotion) tween(0) else tween(200),
                        label = "navTint_${item.label}"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.12f else 1f,
                        animationSpec = if (reducedMotion) tween(0) else spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "navScale_${item.label}"
                    )

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .drawBehind { drawRect(pillColor) }
                            .selectable(
                                selected = selected,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Tab,
                                onClick = {
                                    if (!selected) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onSelect(item.screen)
                                }
                            )
                            .padding(vertical = 5.dp, horizontal = 4.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier
                                    .size(19.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                            )
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = contentColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
