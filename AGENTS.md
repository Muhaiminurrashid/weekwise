# AGENTS.md — WeekWise

Repository guidance for coding agents working in `/home/wise/Dev/financial`.

## Project Overview
**WeekWise** is an offline-first native Android personal weekly financial manager (`com.weekwise.app`).
Users allocate savings from weekly income first, then manage the remaining spending budget across a budget cycle with a dynamically recalculated recommended daily budget.

## Git Workflow
- **Always create a separate branch when editing code**: Never make code edits directly on `main`. Always create and switch to a new branch (e.g., `fix/...`, `feat/...`) before editing files.

## Tech Stack
- **Language / UI**: Kotlin, Jetpack Compose, Material 3 (`minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`, JVM `17`)
- **Architecture**: MVVM + Clean separation (`core/`, `data/`, `domain/`, `presentation/`)
- **Database**: Room (`WeekWiseDatabase` in `app/src/main/java/com/weekwise/app/data/database/`) with KSP schema export (`app/schemas/`)
- **Preferences**: Jetpack DataStore (`UserPreferencesDataStore`)
- **DI**: Hilt (`@HiltAndroidApp`, `@AndroidEntryPoint`, `@HiltViewModel`)
- **Async / Background**: Kotlin Coroutines, `StateFlow`, WorkManager (`ReminderWorker`, `ReminderScheduler`)
- **Build**: Gradle `8.11.1` Kotlin DSL with `gradle/libs.versions.toml`

## Build, Test & Install Commands
Run from `/home/wise/Dev/financial`:
- **Build debug APK**: `./gradlew assembleDebug`
- **Run unit tests**: `./gradlew testDebugUnitTest`
- **Build + unit tests**: `./gradlew testDebugUnitTest assembleDebug`
- **Install via ADB**:
  `/home/wise/Android/Sdk/platform-tools/adb install -r app/build/outputs/apk/debug/app-debug.apk`

*(Note: Android SDK path is configured in `local.properties` -> `/home/wise/Android/Sdk`.)*

## Core Architectural Rules & Invariants
1. **Monetary Precision**: Never use `Float` or `Double` for storing or summing money. All monetary amounts are stored as `Long` minor units (e.g., paisa/cents where `100` = `1.00`). Use `CurrencyFormatter` for formatting and parsing.
2. **Single Source of Truth for Calculations**: All cycle metrics (remaining spending budget, recommended daily budget, today's suggested spending, savings rate, projected spending, and `BudgetHealth`) must go through `domain/calculation/FinancialCalculator.kt`.
3. **Atomic Multi-Step Operations**: Operations touching multiple tables (cycle rollover in `CycleRolloverUseCase`, income allocation/splits in `RecordIncomeUseCase`, savings withdrawals in `SavingsRepository`, backup restore/reset in `BackupRepository`) must execute inside `database.withTransaction { ... }`.
4. **Derived Savings Balances**: `SavingsAccount` balances are derived from `SavingsTransactionEntity` rows (`ALLOCATION + DEPOSIT + ROLLOVER - WITHDRAWAL`), never stored as duplicate mutable counters.
5. **Cycle Rollover Integrity**: Never silently discard or double-count leftover funds when starting a new cycle (`CARRY_FORWARD` adds to `carryForwardMinor`; `ADD_TO_SAVINGS` inserts a `ROLLOVER` `SavingsTransactionEntity`; `KEEP_SEPARATE` leaves both untouched).

## Package Map (`app/src/main/java/com/weekwise/app/`)
- `core/util/` — `CurrencyFormatter`, `DateUtils`
- `data/entity/` — Room entities & relations (`BudgetCycleEntity`, `TransactionEntity`, `CategoryEntity`, `SavingsAccountEntity`, `SavingsTransactionEntity`, `IncomeSourceEntity`)
- `data/dao/` — Room DAOs
- `data/database/` — `WeekWiseDatabase`, `Converters`, `DatabaseSeeder`
- `data/preferences/` — `UserPreferencesDataStore`
- `data/repository/` — `BudgetRepository`, `TransactionRepository`, `SavingsRepository`, `CategoryRepository`, `BackupRepository`
- `data/notifications/` — `NotificationHelper`, `ReminderWorker`, `ReminderScheduler`
- `di/` — `DatabaseModule`
- `domain/model/` — `CycleMetrics`, `BudgetHealth`, `RolloverOption`, `InsightsSnapshot`, `WeeklyReportData`
- `domain/calculation/` — `FinancialCalculator`
- `domain/usecase/` — `CycleRolloverUseCase`, `RecordIncomeUseCase`, `RecordExpenseUseCase`
- `presentation/` — `theme/`, `components/`, `navigation/`, `splash/`, `onboarding/`, `dashboard/`, `transactions/`, `savings/`, `insights/`, `cycles/`, `settings/`

## Testing
- `app/src/test/java/com/weekwise/app/domain/calculation/FinancialCalculatorTest.kt` — Pure JVM unit tests for financial formulas and edge cases.
- `app/src/test/java/com/weekwise/app/data/WeekWiseDatabaseTest.kt` — Robolectric + in-memory Room tests for DAOs, income splits, rollovers, and savings withdrawal guards.
- Add or update unit tests whenever modifying `FinancialCalculator`, use cases, or Room DAOs.
