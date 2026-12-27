package com.weekwise.app.presentation.navigation

sealed class Screen(val route: String) {
    data object Splash : Screen("splash")
    data object Onboarding : Screen("onboarding")
    data object InitialBudgetSetup : Screen("initial_budget_setup")

    // Bottom Navigation Tabs
    data object Home : Screen("home")
    data object Transactions : Screen("transactions")
    data object Savings : Screen("savings")
    data object Insights : Screen("insights")

    // Secondary / Detail Screens
    data object AddExpense : Screen("add_expense?transactionId={transactionId}") {
        fun createRoute(transactionId: Long? = null): String =
            if (transactionId != null) "add_expense?transactionId=$transactionId" else "add_expense"
    }

    data object AddIncome : Screen("add_income?transactionId={transactionId}") {
        fun createRoute(transactionId: Long? = null): String =
            if (transactionId != null) "add_income?transactionId=$transactionId" else "add_income"
    }

    data object TransactionDetails : Screen("transaction_details/{transactionId}") {
        fun createRoute(transactionId: Long): String = "transaction_details/$transactionId"
    }

    data object SavingsGoalDetails : Screen("savings_goal_details/{accountId}") {
        fun createRoute(accountId: Long): String = "savings_goal_details/$accountId"
    }

    data object AddSavingsTransaction : Screen("add_savings_tx/{accountId}/{isWithdrawal}") {
        fun createRoute(accountId: Long, isWithdrawal: Boolean = false): String =
            "add_savings_tx/$accountId/$isWithdrawal"
    }

    data object WeeklyReport : Screen("weekly_report?cycleId={cycleId}") {
        fun createRoute(cycleId: Long? = null): String =
            if (cycleId != null) "weekly_report?cycleId=$cycleId" else "weekly_report"
    }

    data object BudgetCycleManagement : Screen("budget_cycles")
    data object NewBudgetCycleSetup : Screen("new_budget_cycle?previousCycleId={previousCycleId}") {
        fun createRoute(previousCycleId: Long? = null): String =
            if (previousCycleId != null) "new_budget_cycle?previousCycleId=$previousCycleId" else "new_budget_cycle"
    }

    data object CategoryManagement : Screen("category_management")
    data object Settings : Screen("settings")
    data object ThemeSelection : Screen("theme_selection")
}
