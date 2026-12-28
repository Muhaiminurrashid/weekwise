# WeekWise

An offline-first native Android personal weekly financial manager built with **Kotlin**, **Jetpack Compose**, and **Material 3**.

WeekWise helps you allocate savings from your weekly income first, then manage the remaining spending budget across a flexible budget cycle (1–365 days) with a dynamically recalculated daily spending target.

---

## Key Features

- **Savings-First Weekly Budgeting**: Set your cycle income and allocate savings upfront; WeekWise calculates your remaining spending budget and dynamically adjusts your recommended daily budget as you spend.
- **Flexible Budget Cycles & Rollovers**: Run 7-day weekly cycles or custom durations (1–365 days). When a cycle ends, choose to **Carry Forward** leftover funds, **Add to Savings**, or **Keep Separate**.
- **Transactions & Split Income**: Log expenses and additional income with categories, payment methods, notes, search/date filters, and swipe-to-delete with Undo. Split extra income between spending and savings goals without double counting.
- **Derived Savings Goals**: Track multiple savings goals whose balances are derived directly from `ALLOCATION`, `DEPOSIT`, `ROLLOVER`, and `WITHDRAWAL` records.
- **Insights & Weekly Reports**: View budget health, spending pace, category breakdowns, and weekly summary reports.
- **Personalization**: Multiple Material 3 color palettes, Light / Dark / AMOLED modes, customizable corner & font styles, and optional custom image/GIF backgrounds.
- **Notifications**: Configurable daily check-in reminders, budget pace alerts, and weekly report notifications via WorkManager.
- **Offline-First & Portable**: All data stays locally on-device in Room + DataStore. Export/restore full JSON backups via Storage Access Framework (SAF) or export transactions to CSV.

---

## Tech Stack & Architecture

- **Language / UI**: Kotlin, Jetpack Compose, Material 3 (`minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`, JVM 17)
- **Architecture**: MVVM + Clean separation (`core/`, `data/`, `domain/`, `presentation/`)
- **Database**: Room (`WeekWiseDatabase`) with KSP schema export (`app/schemas/`) and tested migrations
- **Preferences**: Jetpack DataStore (`UserPreferencesDataStore`)
- **Dependency Injection**: Hilt + Hilt WorkManager
- **Background Work**: WorkManager (`ReminderWorker`, `ReminderScheduler`)
- **Media**: Coil (local image & GIF background rendering)
- **Testing**: JUnit 4, Google Truth, Coroutines Test, Robolectric, Room Testing

### Monetary & Data Integrity Invariants
- All monetary values are stored and calculated in **minor units (`Long`)** — never `Float` or `Double`.
- All cycle metrics go through `FinancialCalculator` as the single source of truth.
- Multi-table operations (rollovers, income splits, withdrawals, backup/restore, reset) run inside `database.withTransaction`.

---

## Getting Started

### Prerequisites
- Android Studio (Ladybug or newer) / JDK 17
- Android SDK 35

### Build & Test
```bash
# Run unit tests
./gradlew testDebugUnitTest

# Run Android Lint
./gradlew lintDebug

# Build debug APK
./gradlew assembleDebug

# Build release APK (R8 + resource shrinking enabled)
./gradlew assembleRelease
```

### Release Signing (Optional)
To build a signed release APK or App Bundle, create a git-ignored `keystore.properties` file in the project root (or set `WEEKWISE_KEYSTORE_PATH`, `WEEKWISE_KEYSTORE_PASSWORD`, `WEEKWISE_KEY_ALIAS`, `WEEKWISE_KEY_PASSWORD`):

```properties
storeFile=/path/to/your-release.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=YOUR_KEY_ALIAS
keyPassword=YOUR_KEY_PASSWORD
```

Then run:
```bash
./gradlew assembleRelease
# or for Google Play App Bundle:
./gradlew bundleRelease
```

---

## License

This project is licensed under the [MIT License](LICENSE).
