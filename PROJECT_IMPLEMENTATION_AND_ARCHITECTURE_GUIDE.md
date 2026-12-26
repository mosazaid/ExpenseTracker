# Mizani (`com.mousa.mizani`) Implementation and Architecture Guide

This document is the technical and business reference for the current app state through Room DB version **25** (December 2026).

## 1. Project Purpose (Business View)

ExpenseTracker helps a user manage personal money with:

- income and expense tracking by category and account (**Cash / Bank / Wallet**)
- transfer tracking between Cash and Bank
- **monthly wallet** (pocket money) moves scoped to the open salary month
- salary-cycle aware history (not only calendar month)
- reimbursement and debt tracking (**Lent vs Borrowed / Repayment**)
- **multi-item transaction splitting** across subcategories and individual debtors (`TransactionSplit`)
- **offline receipt attachments** with full image zoom viewer (`ReceiptStorageHelper`)
- **persistent category budgets** across month rollovers with visual progress bars
- **AI spending pacing analysis** (`SpendingPacingCalculator`) with daily burn rates and safe daily allowances
- **gamified financial health score** (`FinancialHealthScoreCard`) tracking savings, debt, and budget adherence
- **offline Islamic finance tools**: Zakah calculator with 85g gold Nisab comparison, 5 daily prayer times, and Qiblah compass
- **location intelligence** (`LocationHelper`) for GPS-based auto-currency and nearest preset cities
- category budgets with real-time in-app warnings and push alerts (at 85% and 100% capacity)
- **daily 9:00 PM expense reminder** with dual scheduling (**AlarmManager** + **WorkManager**)
- **configured recurring loans** with once-per-day bottom sheet reminders and salary preservation
- persistent **in-app notification center** (`app_alerts`) with real-time badge count on the top app bar
- **notification settings** with individual toggle controls for each alert channel
- **"More" hub navigation screen**: grouped tiles and rows (Everyday money, Plan and travel, Islamic, App)
- **time picker** support alongside date selection for exact timestamp logging
- **CSV import** and **styled CSV/PDF export** for backup/share
- **Arabic and English** UI with RTL layout support
- optional **biometric app lock** on launch and resume
- developer-style **database browser** for inspecting local data
- **interactive multi-charts and 3-month category comparison pie charts**
- **usage-based category sorting** and **subcategory filtering with "Other"**
- **3-decimal currency formatting** (`#,##0.000 JOD`) with thousands separator
- **distinct visual styling for category and date** in transaction history items
- **universal date formatting (`DateUtils`)** with standard format pattern constants and extensions

### Core business rules

1. **Two month modes**
   - `CALENDAR`: month is 1st to last day
   - `SALARY`: month starts at the latest salary-period anchor and ends before next anchor

2. **Account-aware balances**
   - balances computed separately for Cash and Bank (Wallet is separate monthly bucket)
   - transfer affects both Cash/Bank accounts
   - wallet moves affect Wallet + one liquid account (Cash or Bank)
   - opening balances are configurable; **Settings > Accounts and balances > Correct balance** recalibrates “money now” one account at a time via `BalanceCalculator.setCurrentBalance` and adds no transaction

3. **Wallet (salary month only)**
   - `WALLET_MOVE` increases/decreases period wallet balance
   - only the **open** salary month allows add/edit/delete of wallet moves
   - wallet balance **cannot go negative** (validated in `WalletViewModel`)

4. **Reimbursement & Debt Separation**
   - **Expense with Debt category (`debtType = LENT`)**: User gave money to someone. They owe the user.
   - **Income with Debt category (`debtType = BORROWED` or Repayment)**: User received money returning a loan, or user took a debt from someone.
   - Debts can be filtered by debtor name, settled with one-click actions, and carried across month rollovers.

5. **Configured Loans & Preserved Salary Balance**
   - Recurring loans (e.g., car payments, mortgages) are configured in `configured_loans`.
   - Each month, a payment record is generated in `monthly_loan_payments`.
   - On the first app open of a new month / salary period, a bottom sheet (`LoanReminderBottomSheet`) prompts once per day to record or dismiss payments without double-counting against base salary.

6. **Category Budget Limits & In-App Alerts**
   - Evaluated during transaction entry and in background jobs.
   - **85% limit reached**: Warning alert stored in DB and displayed via notification/banner.
   - **100% limit reached**: Critical alert stored in DB and displayed via notification/banner.
   - Alerts persist in `app_alerts` until dismissed (`isDismissed = 1`).

7. **Daily 9:00 PM Reminder**
   - Scheduled every day at 21:00 local time.
   - Queries database for expenses recorded on the current day; if count > 0, skips notification silently.
   - Dual-engine fallback: `AlarmManager` for immediate execution + `WorkManager` for guaranteed background execution.

8. **Salary period start**
   - salary income can set `startsNewPeriod = true`
   - optional `carriedForwardBalance` brings previous period net into the new month

9. **Budget period follows active month mode**
   - budget progress uses the same period bounds as History list filters

10. **Sub-description & Subcategories**
    - optional detail on income/expense (e.g. items bought at a store)
    - hierarchical subcategories linked to parent categories, with an "Other" option in filters for unassigned transactions

11. **Biometric app lock**
    - **off by default** (`UserPreferences.biometricLockEnabled`); the switch is on the Settings list
    - it cannot be turned on when the phone has no fingerprint or screen lock (`AppLockAvailability`); a restored backup cannot turn it on in that case either (`AppLockRestoreRule`)
    - `BiometricGate` wraps `MainScreen` in `MainActivity`
    - accepts **BIOMETRIC_STRONG** or **DEVICE_CREDENTIAL** (PIN/pattern)
    - on failure/cancel: lock screen + error message; no app content rendered
    - re-locks on `Lifecycle.Event.ON_STOP` (background)
    - `FLAG_SECURE` while locked (blocks screenshots)

## 2. Current Architecture

Android MVVM with Compose + Room + Hilt.

### 2.1 Layers & Package Layout (`com.mousa.mizani`)

- **Presentation** (`presentation/`):
  - `presentation/feature/<name>/`: feature-scoped Compose screens, ViewModels, feature components, and UI models (`add_transaction`, `alerts`, `budget`, `categories`, `currency`, `debug`, `deposit`, `financial_tools`, `history`, `islamic`, `loans`, `main`, `onboarding`, `overview`, `recurring`, `settings`, `statistics`, `subscription`, `transfer`, `trips`, `wallet`).
  - `presentation/common/`: shared composables (`AppTopBar`, `TransactionItem`, `TransactionDetailBottomSheet`, `TransactionFilterBottomSheet`, `BiometricGate`, `BiometricLockScreen`, `PermissionRationaleDialog`, `ZoomableImageDialog`, `AccountBalanceCards`).
  - `presentation/navigation/` & `presentation/theme/`: type-safe Navigation (`AppDestinations`, `AppRoutes`) and Material 3 themes.
- **Domain** (`domain/`): `calculator/` (including `calculator/runway/`), `prayer/`, `constants/`, `usecase/`, `repository/`, `model/`, `currency/`, `islamic/`, `monetization/`, `sms/`, `trip/`, `features/`, `gamification/`, `goals/`, `receipt/`.
- **Data** (`data/`): Room entities/DAO + repositories + `UserPreferences` DataStore (including `CalculationPreferences`) + WorkManager workers + Hilt DI modules.
- **Core** (`core/`): `core/time/DateUtils`, `core/format/CurrencyUtils`, `core/locale/LocaleHelper`, `core/security/BiometricAuthManager`, `core/export/`, `core/math/ArithmeticEvaluator`.

### 2.2 ViewModels

| ViewModel | Responsibility |
|-----------|----------------|
| `OverviewViewModel` | Hero balance distribution (Cash, Bank, Wallet, Vault), salary period countdown, unreviewed bank SMS inbox, pending review card |
| `HistoryViewModel` | Period bounds, month summary, filters, grouping, wallet year summary, delete guards |
| `AddEditTransactionViewModel` | Add/edit income/expense form, inline arithmetic calculator, time-of-day suggestions, bank SMS fast auto-fill, salary/debt flows, budget warning evaluation |
| `TransferViewModel` | Cash ↔ Bank transfers with balance overdraft protection |
| `WalletViewModel` | Wallet ↔ Cash/Bank moves, validation, closed-period guards |
| `DepositViewModel` | Master Great Wallet (Vault) capital assets, biometric gate, capital purchases isolation |
| `BudgetViewModel` | Category budgets from Categories screen |
| `SettingsViewModel` | Appearance, language, currency, time format, month mode and wallet-vault transfer settings used by the Settings pages |
| `SettingsIndexViewModel` | Settings list: row summaries, app lock switch (with availability check), version taps for the database viewer |
| `AccountBalancesViewModel` | Cash and Bank balances and per-account balance correction |
| `BackupViewModel` | Back up now, restore state, last backup created time (restore runs in `BackupRestoreRunner`, which outlives the page) |
| `ImportExportViewModel` | Report export, CSV import result, blank import template |
| `DueRecurringViewModel` | List of due recurring items that need the user; Add, Skip this time, Later |
| `CalculationSettingsViewModel` | Configurable checkbox rules for Income, Expense, and Smart Financial Insights (`CalculationPreferences`) |
| `StatisticsViewModel` | Period totals, 3-month multi-chart stats, category comparison waterfall engine, day-normalized pacing, transaction drilldown |
| `DatabaseBrowserViewModel` | Table listing and filtered raw queries across all 13 Room tables |
| `BiometricLockViewModel` | Unlock state, error message, lock on background lifecycle events |
| `DebtsViewModel` | Track lent vs borrowed debts, WhatsApp reminder generation, mutual debt offsetting, debtor filters, settle actions, month rollover |
| `LoansViewModel` | Configured loan definitions, monthly payment schedules, salary protection |
| `AlertsViewModel` | Persistent budget alerts and reminder history, individual and "Clear All" dismissal actions |
| `NotificationSettingsViewModel` | Channels master switches, daily 9 PM reminder scheduling, and sticky / ongoing foreground notification toggles |
| `TopBarViewModel` | Unread notifications count reactive flow |
| `PrayerQiblahViewModel` | 12 calculation methods, sensor compass, TimesPrayer Amman elevation calibration, audio preview player, GPS location sync |
| `ZakahViewModel` | Auto-sync liquid cash/bank/vault balances, gold karat Nisab calculator, 354-day lunar Hawl tracking |
| `CurrencyExchangeViewModel` | Multi-currency conversions (JOD, USD, AED, SAR, EUR, GBP), offline exchange rate table, exchange history persistence |
| `TravelModeViewModel` | Trip budget creation, trip-scoped daily pacing, travel expense assignment |
| `PriceHistoryViewModel` | Inflation tracking per item/grocery, price trend charts, percentage deltas |
| `SadaqahJarViewModel` | Micro-charity spare change round-up balance, Friday reminder, one-tap donation logging |
| `FinancialRunwayViewModel` | Liquid wealth vs essential monthly burn rate stress-tester, emergency financial shock slider |
| `MurabahaSimulatorViewModel` | Islamic banking profit margin calculator, installment schedule, one-tap import into Configured Loans |
| `SubscriptionViewModel` | 3-tier monetization (`FREE`, `PRO`, `PRO_PLUS`), 90-day local trial tracking, secret 5-tap Crown Owner VIP bypass |

### 2.3 Domain Services, Calculators & Workers

| Service / Component | Role |
|---------------------|------|
| `PeriodCalculator` | Day/week/month/year bounds; salary month anchors |
| `BalanceCalculator` | Cash/Bank available balance; unified month financial summary |
| `MonthRemaining` | What a month left in cash and bank, split into net, wallet, vault and other (section 6.6). The only rule for remaining income |
| `SalaryPlanCalculator`, `SalaryPlanRows`, `FixedCostCalculator` | Salary Plan suggestions from a typical month, rows and fixed costs (ADR-003, 006, 007) |
| `SalaryLeftover`, `PaydayCalendar`, `EntryRanker`, `SaveFeedback` | Leftover choice for a new salary, upcoming items, ranking of choices, note after saving |
| `PriceMemory`, `ReceiptParser`, `ItemNameKey`, `ArabicText` | Price comparison, item lines found by price x quantity = total, item name matching, decoding of Arabic names (ADR-011) |
| `ReceiptReader`, `ArabicNameReader` | On-device reading with ML Kit, and Arabic names with a PaddleOCR model on ONNX Runtime |
| `BankNotificationListener`, `HawlReminderWorker`, `SalaryPlanWidget` | Optional bank notification inbox, hawl reminder, "Free until salary" widget |
| `SpendingPacingCalculator` | Safe daily spend, spending velocity ratio ($V$), projected surplus/deficit, early-cycle damping |
| `WalletCalculator` | Period wallet balance; open/closed period; salary-year timeline |
| `BudgetProgressCalculator` | Spent vs limit per category for active period |
| `TripPacingCalculator` | Travel mode daily safe spend and status evaluation |
| `CurrencyRates` | Offline exchange rates and reciprocal conversion math for 12 currencies |
| `FinancialRunwayCalculator` | Liquid survival runway in months (`Liquid Wealth / Essential Monthly Outlays`) |
| `MurabahaCalculator` | Islamic financing profit rate, total repayment, and monthly installment math |
| `ArithmeticEvaluator` | On-screen arithmetic expression parser (`+`, `-`, `*`, `/`, `×`, `÷`) for amount fields |
| `BankSmsParser` | Multi-bank Arabic/English SMS regex extractor for Jordan & GCC financial institutions |
| `ProTrialManager` | 90-day local device trial manager with zero account requirements & secret owner bypass |
| `ZakahCalculator` | 85g gold Nisab assessment, net zakat-eligible wealth, and 2.5% obligation math |
| `PrayerTimesCalculator` | High-precision NOAA solar coordinates, elevation horizon dip, 12 global calculation methods |
| `QiblahCalculator` | Spherical forward azimuth calculation to Al-Kaaba in Makkah |
| `CompassSensorManager` | Hardware sensor fusion (rotation vector / accelerometer + magnetometer) with circular low-pass filter |
| `FullBackupManager` | Complete app backup (format version 2) and FK-safe restore of the database tables, then DataStore preferences |
| `ReceiptStorageHelper` | Internal storage photo handling with EXIF orientation correction |
| `GlanceDataRepository` | Prepares cached lightweight payloads for Android Home Screen widgets |
| `WidgetUpdateHelper` | Broadcasts immediate update intents to `PaydayPacingWidget` and `QuickAddWidget` |
| `TransactionExportLoader` | Filtered rows for export |
| `CsvExporter` | Plain import-compatible CSV (with `#` comment header) and the blank import template |
| `StyledExcelExporter` | Styled HTML report (`.html` file) with icon, title, colors |
| `PdfTransactionExporter` | Styled PDF report with icon, title, colored table |
| `CsvImporter` | Parse CSV, upsert by id, skip `#` lines and a leading byte-order mark |
| `evaluateBalanceCorrection` | Reads a typed balance strictly: `Invalid`, `Unchanged` (equal at the shown decimals) or `Change` |
| `DueRecurringAttentionUseCase` | Due items that need the user: all reminder-only items, plus auto-add items the account cannot cover |
| `RecordRecurringOccurrenceUseCase` / `SkipRecurringOccurrenceUseCase` | Save-and-advance, or advance without a transaction, for one named due date; both use `RecurringScheduleLock` |
| `DeleteTransactionUseCase` | Deletes an entry and undoes its side effects: a reminder-only recurring item goes back one period (unless a later entry exists), and a debt settled by the deleted repayment is outstanding again. History and Overview delete through it |
| `RecurringReminderUseCase` | Recurring phone reminders; respects the salary and recurring switch |
| `DatabaseInspector` | `PRAGMA table_info` + filtered `SELECT` on allowed tables |
| `BiometricAuthManager` | Device capability check + `BiometricPrompt` authentication |
| `AlarmScheduler` | Dual-mode daily 9 PM alarm scheduling (`setExactAndAllowWhileIdle` vs `setAndAllowWhileIdle`) |
| `NotificationHelper` | Android notification channel setup, reminder notifications, sticky/ongoing flags, large app icon |
| `DailyExpenseReminderReceiver` | BroadcastReceiver waking at 9 PM to inspect today's expenses and emit reminder if 0 expenses |
| `PrayerReminderReceiver` | Exact-alarm broadcast receiver triggering adhan audio and prayer notifications |
| `DailyExpenseReminderWorker` | WorkManager failsafe executing at 9 PM to protect against OEM background kills |
| `LoanReminderWorker` | Periodic background worker evaluating active loans on new salary/calendar periods |
| `AutoDeductRecurringWorker` | WorkManager daily job executing due recurring bills and auto-deductions |

### 2.4 Compose patterns

- Repository pattern + MVVM + StateFlow
- Central routes: `presentation/navigation/AppRoutes.kt`
- One-shot UI events for post-save navigation (`AddEditUiEvent.NavigateHistory`)
- History organized as **TabRow**: Overview | Transactions | Filters
- Universal Top Bar: `AppTopBar` with unread notification badge on all screens
- Navigation bar with 4 bottom destinations: **Overview**, **History**, **Statistics**, **More**
- `SwipeableTransactionItem` wraps `TransactionItem` with `SwipeToDismissBox`
- `BiometricGate` + `BiometricLockScreen` gate all financial UI until authenticated (when app lock is on)
- `LoanReminderBottomSheet` prompts once per day on month rollover / salary arrival
- `DueRecurringSheet` follows the loan sheet (never stacked); `DueRecurringBanner` on Overview reopens it

### 2.5 Core security

| Component | Role |
|-----------|------|
| `BiometricAuthManager` | `BiometricManager.canAuthenticate`, show system prompt |
| `BiometricGate` | Compose wrapper; lock on stop, `FLAG_SECURE`, auto-prompt |
| `BiometricLockScreen` | Branded lock UI with error + Unlock button |

## 3. Major Features (Complete List)

### 3.1 Salary month vs calendar month
- Toggle in History → **Filters** tab
- Salary period uses anchors (`startsNewPeriod` on salary category income)
- Fallback hint when anchors missing

### 3.2 Week boundaries
- Week is **Saturday to Friday** (`DateUtils.getStartOfWeek`)

### 3.3 Transfers
- Dedicated `TransferScreen`; edit via `editTransfer/{id}`
- Insufficient balance dialog with optional `allowNegativeBalance`

### 3.4 Wallet
- Routes: `wallet`, `editWallet/{id}`
- Entry: Add screen → "Wallet ↔ Cash/Bank"
- History: wallet in month summary; year wallet timeline in Overview (salary mode)
- Type filter includes Wallet moves

### 3.5 Reimbursement
- `awaitingReimbursement`, `linkedExpenseId`, `debtorNote`
- Owed styling and filter in history

### 3.6 Budgets
- Period-bound budgets; progress in Filters → category dropdown

### 3.7 Recurring items and reminders
- Each item has "Add transaction automatically", **off** by default. On: the app records it. Off: the app reminds the user, who saves it through a prefilled form
- Phone reminders come from the worker and follow the "Salary & Recurring Phone Notifications" switch. Notices about automatic entries (added, or blocked for low balance) are not gated by it
- **Due sheet** on opening the app (after app lock and after the loan sheet): lists reminder-only due items and blocked auto-add items, oldest first. **Add** opens the form and the item advances only after saving; **Skip this time** asks for confirmation, advances one period and adds no transaction; **Later** closes it until the app is opened again (fresh process, or return after at least 30 minutes in the background; `OpeningPromptSession`). The notification switch does not affect this list
- Opening from a recurring notification goes to that item's form (`LaunchRequest`); a form for a period already recorded or skipped saves nothing. The due sheet, notifications and the Recurring page all pass the shown due date (`recurringFormRoute`)
- The Overview banner shows the number of due items and reopens the sheet (replaces the old one-item dismissible banner). When it appears while the list is at the top, the list scrolls to it (`DueBannerReveal`); a user who scrolled further down is not moved
- A new salary typed on the Add screen while a recurring salary is due asks whether it is that salary; yes records it for the item. In salary-month mode a new salary also asks whether to start a new month. Edits ask neither
- An edit changes only what its form shows; every other stored field, including `recurringId`, comes from the stored row

### 3.8 More and Settings
**More** (`MoreScreen`, menu list in `presentation/feature/main/more/MoreMenu.kt`, tiles in `MoreTiles.kt`):

| Group | Items, in order | Style |
|-------|-----------------|-------|
| Everyday money | Salary Plan, Recurring, Payday calendar, Budgets and categories, Loans, Debts, Savings vault, Goals | Tiles |
| Plan and travel | Trips, Currency exchange, Price memory, Emergency runway | Tiles |
| Islamic | Zakah, Sadaqah jar, Prayer and Qibla, Murabaha | Tiles |
| App | Badges, Settings, Help and guide | Rows |

- The Islamic, travel and planning tools can be hidden in Settings > Show and hide features (ADR-010)

- Three tiles per row; two when a tile would be narrower than 100 dp or the font scale is 1.3 or more
- Footer: offline storage note and `BuildConfig.VERSION_NAME`
- No top card, Pro banner, Notifications or Database browser entry. The Mizani Pro screen and route are kept, but no control opens them

**Settings** list (`SettingsScreen`): General (Appearance, Language and region), Money (Accounts and balances, Month and calculations), Alerts (Notifications), Data and security (App lock switch, Backup and restore, Import and export), then the version.

- **Appearance**: System / Light / Dark and color themes
- **Language and region**: EN/AR, currency with GPS detection, 12/24 hour time. The saved language is applied through `LocaleHelper` in `App` and `MainActivity.attachBaseContext`; changing it recreates the activity and stays on the page. A user who never chose a language follows the phone language. Until a currency is chosen, `CurrencyUtils.currencyWhenUnset` derives it from the saved language, not the phone region. `DateUtils` display formatters follow the new language at once. Known (2026-11-27): some application-context strings keep the previous language until restart, and screens can show different currencies before one is chosen
- **Accounts and balances**: Cash and Bank, each with **Correct balance**. The field starts empty; the dialog shows old, new and difference. Arabic-Indic and Extended Arabic-Indic digits and `٫` are accepted and outer spaces trimmed; any other character (comma, Arabic comma, minus, letters) is invalid and nothing is silently removed. Confirm is disabled for blank, invalid or unchanged input. Only the chosen account changes and no transaction is added
- **Month and calculations**: salary or calendar month (same setting as the History switch), Calculation rules, wallet-vault transfer switch
- **Notifications**: Budget Warnings off stops the phone notification but keeps the in-app inbox entry. The debt reminder row is hidden (its preference stays). The pinned option mentions loans only
- **App lock**: biometric/PIN switch on the list; **off** by default; cannot be turned on without device authentication
- **Backup and restore**: last backup created (per device, updated only when the file is saved or the share window opens), Back up now, Restore with confirmation, receipt photo warning (section 10.3)
- **Import and export**: report export (all | current salary/calendar month; CSV, styled HTML "Excel", PDF), CSV import, collapsible format help, blank template (comments, header and one commented example row; reads no transactions)
- **Database browser**: row always shown in debug builds; in release builds 7 taps on the version show it and 7 more hide it (`VersionTapCounter`, stored per device). This hides the viewer; it is not password protection

### 3.9 Statistics Overview
- Income, Expense, wallet/vault/other lines (`MonthRemainingLines`), **Remaining Income** and Balance (income minus expense) for the selected period
- Periodic overview bar charts

### 3.10 History month summary (unified)
Single calculator pass (`BalanceCalculator.buildMonthFinancialSummary`):
- **Activity this month** — income, expense, saved (period net)
- **Your money now** — matches Add screen Cash/Bank cards
- **Cash & bank change this month**
- **Wallet this month** (salary mode)

### 3.11 Category Usage-Based Sorting
- Added `getCategoriesSortedByUsage()` in `CategoryDao` and `CategoryRepository`.
- Computes transaction counts per category across all history via SQL `LEFT JOIN` and orders by `COALESCE(txn_count, 0) DESC, name ASC`.
- Used in `AddEditTransactionViewModel` and `HistoryViewModel` so frequently used categories appear at the top of category dropdowns.

### 3.12 Subcategory Management & "Other" Filter
- Hierarchical subcategories stored in Room `sub_categories` table (`SubCategory.kt`).
- In `HistoryScreen`, when filtering by a category that has subcategories, an **"Other"** filter item is displayed with its accurate spending total (`Other — $XX.XX`).
- In `HistoryGrouping`, selecting `SUBCATEGORY_OTHER` filters transactions where `subDescription` is null, blank, or equals `"Other"`.
- If a category has no subcategories at all, the subcategory dropdown remains hidden.

### 3.12.1 Annual History Month Filtering & Dynamic Subcategory Isolation
- In `HistoryScreen`, when `selectedPeriod == HistoryPeriod.YEAR`, a dynamic **Month Filter** dropdown appears immediately above the Category selector.
- `HistoryGrouping.buildMonthOptionsForYear(startDate, monthMode, salaryPeriods)` generates the 12 calendar months (`HistoryMonthOption`) or active salary periods for the selected year in **descending chronological order** (December down to January, or most recent salary cycle first), placing recent spending front and center.
- Selecting a specific month dynamically scopes:
  1. **Category Dropdown**: `periodUiState` recalculates category totals and budget adherence solely within that month's date bounds.
  2. **Subcategory Dropdown**: `subCategorySpendMap` aggregates splits and subcategories for the filtered month only (`Subcategory — $XX.XX`).
  3. **Grouped Sections**: Displays only the transactions belonging to the selected month.
- Users can clear the filter with a single tap on the trailing `Close` icon or via `TransactionFilterBottomSheet`.

### 3.13 3-Month Multi-Chart & Category Comparison Pie Charts
- In `StatisticsViewModel`, `calculateThreeMonthStats()` computes 3-month metrics (`MonthlyBreakdown`, `CategoryExpenseShare`, `ThreeMonthStats`) for both Calendar and Salary month modes.
- `ThreeMonthMultiChart`: Custom Compose `Canvas` supporting switchable views:
  - **Bar Chart**: Grouped bars for Income (Green), Expense (Red), and Wallet (Purple) across the 3 months.
  - **Trend Line**: Smooth cubic Bézier spline with gradient area fill and glowing indicator dots.
  - **Combined**: Side-by-side grouped bars with trend spline overlay.
  - Summary metrics: 3-month average monthly spend and Month-over-Month (MoM) spending change badges.
- `CategoryPieChart`: Interactive Donut / Pie Chart:
  - Touch-interactive slices displaying category icon, name, percentage, and exact amount in the center hole.
  - Month selection chips: `[All 3 Months]`, `[Month 1]`, `[Month 2]`, `[Month 3]` with actual month labels.
  - Detailed category legend below with color swatches, icons, names, percentage badges, and amounts.

### 3.14 Overview Remaining Balance Breakdown
- Overview clearly differentiates between:
  - **Remaining Income**: The real change in cash and bank this period (`MonthRemaining.amount`): income minus expense, plus moves with the wallet and vault, plus amounts the shown totals count differently.
  - **Total Remaining**: Total money across accounts (`currentBalances.cash + currentBalances.bank`).
  - **Last Month Remaining**: What was in cash and bank when the period started (`totalRemaining - remainingIncome`).
- A dedicated **Remaining Balance Breakdown** card in Overview shows the exact addition:
  `Last month remaining` + `Current remaining income` = `Total remaining (Cash + Bank)`.

### 3.15 Add Transaction Simplified Types
- The transaction type switcher in Add Transaction is restricted to **Expense** and **Income** only.
- `WALLET_MOVE` is removed from Add Transaction because wallet movements are performed via the dedicated "Move to/from Wallet" button in Overview.

### 3.16 3-Decimal Currency Formatting & Input Controls
- `CurrencyUtils.formatCurrency(amount)` and `formatAmountOnly(amount)` format numbers with 3 decimal places (`#,##0.000 JOD`) and comma grouping for thousands (e.g. `1,250.500 JOD`).
- Added extension functions: `Double.formatCurrency()` and `Double.formatAmount()`.
- Form inputs across all screens enforce `singleLine = true`, `KeyboardType.Decimal` for amounts with input sanitization (`CurrencyUtils.cleanDecimalInput`), and appropriate `ImeAction.Next` / `ImeAction.Done`.

### 3.17 Transaction History Item Layout & Visual Differentiation
- Redesigned `TransactionItem` with a clear 3-row layout:
  - **Row 1**: Transaction description and account badge (`Cash` / `Bank`) aligned side-by-side.
  - **Row 2**: Category name in `MaterialTheme.colorScheme.onSurfaceVariant` (darker grey) with `FontWeight.Medium`, separated by a subtle dot `•`, followed by transaction date in `MaterialTheme.colorScheme.outline` (lighter grey).
  - **Row 3**: Subcategory chip (if present) on the left and the formatted amount on the right on the same line.
- The redundant trash delete icon on the card is hidden to eliminate visual clutter, while keeping full swipe-to-delete support.

### 3.18 Universal Date Formatting (`DateUtils`)
- `core/time/DateUtils` and `presentation/theme/DateUtils` provide standardized pattern constants:
  `PATTERN_DEFAULT`, `PATTERN_FULL_DATE`, `PATTERN_SHORT_DATE`, `PATTERN_MONTH_DAY`, `PATTERN_MONTH_YEAR`, `PATTERN_TIME_24H`, `PATTERN_TIME_12H`, `PATTERN_DATE_TIME`, `PATTERN_ISO`.
- `DateUtils.format(date, pattern, locale)` and `DateUtils.parse(dateString, pattern, locale)` allow formatting/parsing in any pattern needed.
- `Date` extension functions: `Date.format(pattern)`, `Date.formatDate()`, `Date.formatTime()`, `Date.formatDateTime()`, `Date.formatMonthYear()`.
- The cached display formatters follow the current default locale and are rebuilt when it changes, so month names switch with the app language without a restart. Formatters for stored or exported values pin `Locale.US`.

---

## 4. Database and Migration State

**Current Room Database Version: 25 (December 2026)**

| Migration | Summary |
|-----------|---------|
| 1→2 | Transfer/salary anchor columns, initial categories |
| 2→3, 3→4 | Salary anchor corrections |
| 4→5 | Reimbursement columns; budget period schema |
| 5→6 | `awaitingReimbursement` flag |
| 6→7 | Default account migration to `BANK` |
| 7→8 | Additional default expense categories |
| 8→9 | `carriedForwardBalance` support |
| 9→10 | `subDescription` item details |
| 10→11 | `SubCategory` table + `subCategoryId` column on `Transaction` |
| 11→12 | `debt_records` & `configured_loans` tables with `MonthlyLoanPayment` |
| 12→13 | `app_alerts` persistent notification center schema |
| 13→14 | `receipt_uri` column on `Transaction` for image attachments |
| 14→15 | `isDebtSettled` & `settledAt` on `Transaction` for debt management |
| 15→16 | Expanded shopping subcategories: `Chicken & Meat` and `Snacks & Sweets` |
| 16→17 | `transaction_splits` table with foreign key cascade deletion for multi-item split transactions |
| 17→18 | Great Vault & Capital Assets: added `isPaidFromVault` and `capitalYear` to `transactions` table |
| 18→19 | Multi-Currency & Travel Mode: added `currency_exchanges` and `trips` tables; added `currency`, `originalAmount`, `exchangeRateUsed`, and `tripId` to `transactions` |
| 19→20 | Inflation Tracker & Price Memory: added `item_price_history` table with indexes on normalized name & date |
| 20→21 | Bank SMS Ingestion & Auto-Deduct: added `pending_sms_transactions` table with status indexes |
| 21→23 | Opt-in recurring auto-add: added `autoAdd` and `anchorDay` to `recurring_transactions` |
| 23→24, 24→25 | Both run the repeat-safe `ensureSchemaV25`: `translatedName` on `categories` and `sub_categories`, the `salary_plan_reserves` table, and more Personal Care and Home subcategories |

### Core Entities & Key Fields (14 Tables)

1. **`Transaction` (`transactions`)**:
   `id, amount, description, subDescription, date, type, categoryId, subCategoryId, accountType, toAccountType, startsNewPeriod, carriedForwardBalance, allowNegativeBalance, linkedExpenseId, debtorNote, awaitingReimbursement, isDebtSettled, settledAt, receiptUri, isPaidFromVault, capitalYear, currency, originalAmount, exchangeRateUsed, tripId, createdAt, updatedAt`
2. **`TransactionSplit` (`transaction_splits`)**:
   `id, transactionId (FK), subCategoryId, amount, description, debtorName, debtType, createdAt`
3. **`SubCategory` (`sub_categories`)**:
   `id, categoryId (FK), nameEn, nameAr, isDefault`
4. **`Category` (`categories`)**:
   `id, name, nameAr, iconName, colorHex, isDefault, isExpense`
5. **`Budget` (`budgets`)**:
   `id, categoryId (FK), amount, period`
6. **`ConfiguredLoan` (`configured_loans`)**:
   `id, loanName, lenderName, totalPrincipal, monthlyInstallment, remainingAmount, dueDayOfMonth, startDate, endDate, isActive`
7. **`MonthlyLoanPayment` (`monthly_loan_payments`)**:
   `id, loanId (FK), periodYearMonth, paymentAmount, isPaid, paidDate, transactionId`
8. **`RecurringTransaction` (`recurring_transactions`)**:
   `id, amount, description, categoryId, accountType, dayOfMonth, isActive, isAutoDeduct, lastExecutedDate`
9. **`AppAlert` (`app_alerts`)**:
   `id, alertType, title, message, categoryId, thresholdPercentage, isDismissed, createdAt`
10. **`CurrencyExchange` (`currency_exchanges`)**:
    `id, sourceAccount, fromCurrency, fromAmount, toCurrency, toAmount, exchangeRate, feeAmount, vendorOrLocation, date, notes, createdAt`
11. **`Trip` (`trips`)**:
    `id, name, destination, startDate, endDate, budgetAmount, currency, isActive, notes, createdAt`
12. **`ItemPriceRecord` (`item_price_history`)**:
    `id, normalizedItemName, rawItemName, unitPrice, currency, subCategoryId, storeOrVendor, date, transactionId, splitId, createdAt`
13. **`PendingSmsTransaction` (`pending_sms_transactions`)**:
    `id, sender, rawBody, amount, currency, merchant, cardOrAccount, transactionDate, suggestedCategory, isProcessed, isDismissed, createdAt`
14. **`SalaryPlanReserve` (`salary_plan_reserves`)**:
    `id, periodStart, categoryId, subCategoryName, amount, createdAt`

Goals, badges, hawl date, hidden features and names learned from receipts are kept in DataStore, not in Room (ADR-009, 010, 011).

---

## 5. Runtime Flows

### 5.1 Add / edit income or expense

1. User opens **Add** tab → `AppRoutes.addTransactionRoute()` (query args required for NavHost match)
2. Form: type, amount, description, **subDescription**, category, account, date
3. Optional: owed toggle, dept linking, salary month dialog, carry-forward
4. Save via `AddEditTransactionViewModel.saveTransaction`
5. `emitNavigateHistory()` → History tab

Edit from History → `addTransactionRoute(transactionId = id)`.

### 5.2 Transfer / wallet

- Transfer: `TransferScreen` — does not use Add form
- Wallet: `WalletScreen` — validates max amount, blocks closed periods

### 5.3 History

1. **Overview**: `buildMonthSummary`, reminder, wallet year card, remaining balance breakdown
2. **Transactions**: filtered stream → `HistoryGrouping` → swipe delete with confirm
3. **Filters**: period/type/category/subcategory (including "Other"); drives same transaction query

### 5.4 Export

1. User picks scope + format in Settings > Import and export
2. `TransactionExportLoader.loadRows(filter)`
3. CSV → plain re-importable `.csv`; Excel (styled) → `StyledExcelExporter` → `.html` file
4. PDF → `PdfTransactionExporter` → `.pdf` file
5. `ExportDeliveryHost` offers View, Share (via `FileProvider` + `ExportShareRequest`) or Save to Downloads

The blank import template does not read the transaction database. Failures show a translated message.

### 5.5 Import

1. User picks file → `CsvImporter.importTransactions`
2. Skip `#` lines (and a leading byte-order mark); first data line = header
3. Upsert by `id` if exists, else insert

---

---

## 6. Deep Dive: Every Calculation Method & Mathematical Algorithm

This section outlines the exact mathematical formulas, astronomical models, and financial equations implemented across the domain layer.

### 6.1 Astronomical Solar Position & Prayer Calculation Engine (`PrayerTimesCalculator.kt`, `PrayerCalculationMethod.kt`)

The prayer calculation engine is an offline, autonomous astronomical calculator based on the **Jean Meeus / NOAA standard solar position models**:

1. **Julian Date ($JD$) Computation**:
   $$JD = 367 \cdot Y - \left\lfloor \frac{7 \cdot \left(Y + \left\lfloor \frac{M + 9}{12} \right\rfloor\right)}{4} \right\rfloor + \left\lfloor \frac{275 \cdot M}{9} \right\rfloor + D + 1721013.5$$
   Where $Y$, $M$, $D$ represent the Gregorian year, month, and day.

2. **Solar Coordinate Calculations**:
   - Elapsed Julian centuries since J2000.0: $T = \frac{JD - 2451545.0}{36525.0}$
   - Solar Mean Anomaly: $g = 357.529^\circ + 0.98560028^\circ \cdot d$
   - Solar Mean Longitude: $q = 280.459^\circ + 0.98564736^\circ \cdot d$
   - Apparent Ecliptic Longitude: $l = q + 1.915^\circ \sin(g) + 0.020^\circ \sin(2g)$
   - Obliquity of the Ecliptic: $e = 23.439^\circ - 0.00000036^\circ \cdot d$
   - Solar Declination ($\delta$): $\sin(\delta) = \sin(e) \cdot \sin(l)$
   - Right Ascension ($RA$): $\tan(RA) = \frac{\cos(e) \cdot \sin(l)}{\cos(l)}$
   - Equation of Time ($EqT$ in hours): $EqT = \frac{q}{15^\circ} - \frac{RA}{15^\circ}$

3. **Solar Noon (Midday / Dhuhr)**:
   $$\text{Solar Noon} = 12.0 - EqT - \frac{\text{Longitude}}{15^\circ} + \text{TimezoneOffsetHours}$$
   Dhuhr occurs when the sun crosses the local meridian (solar noon).

4. **Hour Angle ($\omega$ or $HA$) Formula**:
   $$\cos(HA) = \frac{\sin(\alpha) - \sin(\text{Latitude}) \cdot \sin(\delta)}{\cos(\text{Latitude}) \cdot \cos(\delta)}$$
   Where $\alpha$ is the sun's altitude angle relative to the celestial horizon.

5. **Sunrise & Sunset Elevation Horizon Dip Correction**:
   Standard solar disc semi-diameter + atmospheric refraction is $-0.8333^\circ$.
   For an observer at elevation $h$ (meters above sea level), the apparent horizon dips according to:
   $$\text{Dip} = 0.0347^\circ \cdot \sqrt{h}$$
   $$\alpha_{\text{rise/set}} = - (0.8333^\circ + \text{Dip})$$
   *Example: For Amman ($h \approx 780\text{m}$), $\text{Dip} \approx 0.97^\circ$, giving $\alpha \approx -1.80^\circ$, precisely matching official Ministry of Awqaf & TimesPrayer Jordan timings.*

6. **Asr Shadow Ratio (Shafi'i / Standard)**:
   The sun's altitude for Asr occurs when an object's shadow equals its height plus the shadow at noon:
   $$\text{Noon Shadow} = \tan|\text{Latitude} - \delta|$$
   $$\alpha_{\text{Asr}} = \operatorname{arccot}(1.0 + \text{Noon Shadow})$$

7. **Iterative Two-Pass Precision**:
   Because declination $\delta$ and Equation of Time $EqT$ continuously change throughout the day, the engine performs a two-pass calculation:
   - *Pass 1*: Initial time estimate using solar noon coordinates.
   - *Pass 2*: Recomputes exact solar coordinates ($\delta, EqT$) at the exact calculated instant of Fajr, Sunrise, Asr, Maghrib, and Isha.

8. **12 Global Juridical Standards (`PrayerCalculationMethod`)**:
   | Method | Fajr Twilight Angle ($\alpha_f$) | Isha Rule |
   |--------|----------------------------------|-----------|
   | **Jordan (Iftaa')** | $18.0^\circ$ | $18.0^\circ$ |
   | **Umm al-Qura (Makkah)** | $18.5^\circ$ | Fixed 90 min after Maghrib (120 in Ramadan) |
   | **Egyptian Survey Authority** | $19.5^\circ$ | $17.5^\circ$ |
   | **Turkey (Diyanet)** | $18.0^\circ$ | $17.0^\circ$ |
   | **Karachi (Univ. Islamic Sciences)** | $18.0^\circ$ | $18.0^\circ$ |
   | **ISNA (North America)** | $15.0^\circ$ | $15.0^\circ$ |
   | **Muslim World League (MWL)** | $18.0^\circ$ | $17.0^\circ$ |
   | **Dubai (UAE Islamic Affairs)** | $18.2^\circ$ | $18.2^\circ$ |
   | **Kuwait (Awqaf)** | $18.0^\circ$ | $17.5^\circ$ |
   | **Qatar (Awqaf)** | $18.0^\circ$ | Fixed 90 min after Maghrib |
   | **MUIS / JAKIM (Southeast Asia)** | $20.0^\circ$ | $18.0^\circ$ |
   | **Tehran (Geophysics)** | $17.7^\circ$ | $14.0^\circ$ |

---

### 6.2 Great-Circle Qiblah Bearing & Sensor Fusion (`CompassSensorManager.kt`)

1. **Spherical Trigonometry Forward Azimuth (Qiblah Bearing)**:
   Calculates the initial great-circle bearing from observer coordinates $(\phi_1, \lambda_1)$ to the Holy Kaaba in Makkah $(\phi_2 = 21.4225^\circ\text{ N}, \lambda_2 = 39.8262^\circ\text{ E})$:
   $$\Delta\lambda = \lambda_2 - \lambda_1$$
   $$\theta = \operatorname{atan2}\left(\sin(\Delta\lambda), \; \cos(\phi_1)\tan(\phi_2) - \sin(\phi_1)\cos(\Delta\lambda)\right)$$
   $$\text{Bearing}_{\text{Qiblah}} = (\theta \cdot \frac{180^\circ}{\pi} + 360^\circ) \pmod{360^\circ}$$

2. **Hardware Sensor Fusion & Fallback**:
   - **Primary**: Android `Sensor.TYPE_ROTATION_VECTOR` — hardware quaternion fusion of gyroscope, accelerometer, and magnetometer.
   - **Fallback**: Dual sensor array (`Sensor.TYPE_ACCELEROMETER` + `Sensor.TYPE_MAGNETIC_FIELD`) passed to `SensorManager.getRotationMatrix` and `SensorManager.getOrientation`.

3. **Shortest-Path Circular Low-Pass Exponential Smoothing**:
   Prevents dial jitter and handles the $0^\circ \leftrightarrow 360^\circ$ boundary seamlessly:
   $$\Delta = ((\text{TargetAzimuth} - \text{CurrentAzimuth} + 540^\circ) \pmod{360^\circ}) - 180^\circ$$
   $$\text{Azimuth}_{\text{Smoothed}} = (\text{CurrentAzimuth} + \alpha \cdot \Delta + 360^\circ) \pmod{360^\circ}$$
   With smoothing coefficient $\alpha = 0.15$.

4. **Kaaba Target Needle & Haptic Trigger**:
   - Needle angle on screen: $\theta_{\text{needle}} = (\text{Bearing}_{\text{Qiblah}} - \text{Azimuth}_{\text{device}} + 360^\circ) \pmod{360^\circ}$.
   - Tactile feedback + glowing emerald halo activates when $|\theta_{\text{needle}}| \le 3.5^\circ$ or $\ge 356.5^\circ$.

---

### 6.3 Financial Spending Pacing & Velocity Engine (`SpendingPacingCalculator.kt`)

The financial intelligence engine computes real-time pacing metrics relative to the active budget period:

1. **Active Period Boundaries**:
   - **Calendar Month**: From 1st day to last day of current month.
   - **Salary Month**: Starts on latest salary transaction date ($D_{\text{start}}$). Natural end date ($D_{\text{end}}$) is $D_{\text{start}} + 1\text{ month} - 1\text{ day}$, preventing premature cycle end when no next salary is recorded yet.

2. **Baseline Budget Formulation & Liquid Balance Grounding**:
   The engine grounds the baseline budget against the user's actual liquid funds ($\text{CurrentAvailableBalance} = \text{Cash} + \text{Bank}$, e.g. ~500 JOD), preventing false deficit alarms when income has not yet been recorded in the active period or when capital moves occurred:
   $$\text{BaselineBudget} = \begin{cases}
   \max(\text{TotalIncome}, \; \text{CurrentAvailableBalance}) & \text{if } \text{CurrentAvailableBalance} > 0 \\
   \text{TotalIncome} & \text{if } \text{TotalIncome} > 0 \\
   \max(100.0, \; \text{TotalExpense} \cdot 1.15) & \text{otherwise}
   \end{cases}$$

   **Strict Isolation of Vault and Pocket Wallet**:
   - **Vault (Deposit) Transactions**: Isolated as long-term capital assets. Purchases or withdrawals from the Vault have `accountType = DEPOSIT` and `excludeFromMonthExpenses = true`, completely excluding them from operational monthly expenses ($\text{PeriodExpense}$) and pacing calculations.
   - **Pocket Wallet Movements**: Internal cash allocations (`type = WALLET_MOVE`) are isolated personal money and do not artificially deflate the spendable budget baseline ($\text{WalletReserved} = 0.0$ in pacing calculations).

3. **Temporal & Budget Progress Ratios**:
   $$\text{TimeElapsedRatio} = \frac{\text{DayOfPeriod}}{\text{TotalPeriodDays}}$$
   $$\text{BudgetConsumedRatio} = \frac{\text{TotalExpense}}{\text{BaselineBudget}}$$

4. **Spending Velocity Ratio ($V$) & 5 Pacing Statuses**:
   $$V = \frac{\text{BudgetConsumedRatio}}{\text{TimeElapsedRatio}}$$

   The engine classifies financial rhythm into five discrete, mathematically grounded statuses:

   | Status | Mathematical Trigger Condition | Rationale & User Financial Guidance | Color Indicator |
   | :--- | :--- | :--- | :--- |
   | **Super Saver** (`SUPER_SAVER`) | $V < 0.50\text{x}$ | Outlays are consuming budget at less than half the calendar rate. Outstanding discipline; substantial projected surplus at month-end. | Green (`FinancePositive`) |
   | **Healthy Rhythm (Optimal)** (`OPTIMAL`) | $0.50\text{x} \le V \le 1.10\text{x}$ | Spending pace matches elapsed time ($\pm 10\%$). Balanced and sustainable; no budget intervention needed. | Blue (`Primary`) |
   | **Pacing Slightly Elevated** (`MODERATE_BURN`) | $1.10\text{x} < V \le 1.35\text{x}$ or Early Cycle ($d \le 5$) $V > 1.25\text{x}$ | Outlays are 10%–35% faster than calendar days. Aim for the recommended safe daily allowance to rebalance comfortably. | Amber (`Color(0xFFF59E0B)`) |
   | **High Spending Velocity** (`HIGH_BURN`) | $V > 1.35\text{x}$ | Outlays are running $> 35\%$ faster than elapsed time. Discretionary spending must be restricted to safe daily spend to prevent a deficit. | Red (`FinanceNegative`) |
   | **Deficit Critical Alert** (`DEFICIT_CRITICAL`) | $\text{TotalExpense} \ge \text{BaselineBudget}$ ($\text{Consumed} \ge 100\%$) | Outlays have consumed 100%+ of available spendable funds. Spending restricted strictly to critical survival essentials for remaining days. | Deep Alert Red (`Color(0xFFDC2626)`) |

5. **Safe Daily Spend Remaining**:
   $$\text{SafeDailySpend} = \max\left(0.0, \; \frac{\text{BaselineBudget} - \text{TotalExpense}}{\text{DaysRemaining}}\right)$$

6. **Projected Period Outcome & Early-Cycle Damping**:
   $$\text{DailySpendRate} = \frac{\text{TotalExpense}}{\max(1, \; \text{DayOfPeriod})}$$
   - **Early-Cycle Damping ($\text{DayOfPeriod} \le 5$)**: Lump sums (rent, school fees, bulk grocery shopping) occurring on Days 1–5 are recognized as standard upfront outlays. Linearly multiplying day 1 spend ($700) by 30 produces absurd projections ($21,000). The engine blends early spending with remaining safe allowance:
     $$\text{BlendedDailyFuture} = (0.20 \cdot \text{DailySpendRate}) + (0.80 \cdot \text{SafeDailySpendRemaining})$$
     $$\text{ProjectedTotalSpend} = \min(\text{BaselineBudget} \cdot 1.50, \; \text{TotalExpense} + (\text{BlendedDailyFuture} \cdot \text{DaysRemaining}))$$
   - **Mid-to-Late Cycle ($\text{DayOfPeriod} > 5$)**: Standard run-rate extrapolation:
     $$\text{ProjectedTotalSpend} = \text{TotalExpense} + (\text{DailySpendRate} \cdot \text{DaysRemaining})$$
   - **Projected Net Outcome**:
     $$\text{ProjectedDifference} = \text{BaselineBudget} - \text{ProjectedTotalSpend}$$
     Positive values indicate projected surplus; negative indicates projected deficit.

---

### 6.4 Gamified Financial Health Score Engine (`FinancialHealthScoreCard.kt`)

Computes a composite financial health score from $0$ to $100$:
$$\text{Score} = (40 \cdot S_{\text{savings}}) + (35 \cdot S_{\text{budget}}) + (25 \cdot S_{\text{debt}})$$

Where:
- **Savings Component ($S_{\text{savings}} \in [0, 1]$)**:
  $$S_{\text{savings}} = \left(\frac{\text{TotalIncome} - \text{TotalExpense}}{\text{TotalIncome}}\right) \cdot \frac{1}{0.30}$$
  (Scores $1.0$ when saving 30% or more of income).
- **Budget Adherence Component ($S_{\text{budget}} \in [0, 1]$)**:
  Percentage of active category budgets currently under 100% capacity.
- **Debt & Loan Component ($S_{\text{debt}} \in [0, 1]$)**:
  Deducts 25 points for every overdue or unpaid loan installment in the current period.

---

### 6.5 Zakah Calculation Engine (`ZakahCalculator.kt`)

1. **Nisab Threshold**:
   Value equivalent to **85 grams of 24k gold**:
   $$\text{Nisab} = 85.0 \cdot \text{GoldPricePerGram}$$

2. **Net Zakat-Eligible Wealth ($W_{\text{net}}$)**:
   $$W_{\text{net}} = (\text{Cash} + \text{Bank} + \text{BusinessGoods} + \text{GoldSilverInvestments}) - \text{ImmediateLiabilities}$$

3. **Zakah Obligation**:
   $$\text{ZakahDue} = \begin{cases} 0.0 & \text{if } W_{\text{net}} < \text{Nisab} \\ W_{\text{net}} \cdot 0.025 & \text{if } W_{\text{net}} \ge \text{Nisab} \text{ and Hawl (1 lunar year) is met} \end{cases}$$

---

### 6.6 Multi-Account Balance State Machine (`BalanceCalculator.kt`)

1. **Liquid Balances**:
   $$\text{CashBalance} = \text{CashOpening} + \sum \text{CashIncome} - \sum \text{CashExpense} \pm \Delta\text{Transfers} \pm \Delta\text{WalletMoves}$$
   $$\text{BankBalance} = \text{BankOpening} + \sum \text{BankIncome} - \sum \text{BankExpense} \mp \Delta\text{Transfers} \mp \Delta\text{WalletMoves}$$
   $$\text{TotalAvailable} = \text{CashBalance} + \text{BankBalance}$$

2. **Transfer Neutrality Invariant**:
   For any transfer between Cash and Bank:
   $$\Delta\text{Cash} + \Delta\text{Bank} = 0$$
   Transfers never affect net income, net expense, or period savings.

3. **Remaining Income (`MonthRemaining`)**:
   $$\text{Remaining} = (\text{Income} - \text{Expense}) + \Delta\text{Wallet} + \Delta\text{Vault} + \text{Other}$$
   - $\Delta\text{Wallet}$ and $\Delta\text{Vault}$ are the moves between cash or bank and that pocket: negative when money leaves the accounts. Spending from the wallet is not subtracted again, because the money left the accounts when it was moved.
   - $\text{Other}$ is what the shown income and expense count differently, such as expenses marked "not in month".
   - The result is always the change in cash and bank, so the balance at the start plus $\text{Remaining}$ equals the balance at the end. Overview, Statistics and the leftover question for a new salary use it.

---

### 6.7 Multi-Item Split Transactions & Debtor Attribution (`TransactionSplit`)

Room DB version 17 introduces parent-child transactional decomposition:
$$\text{TotalTransactionAmount} = \sum_{i=1}^{N} \text{SplitAmount}_i$$
- When calculating subcategory totals (`subCategorySpendMap`), the engine inspects each split item. If a transaction has splits, its base amount is bypassed and individual split amounts are credited to their respective `subCategoryId`.
- Split lines with `debtType = LENT` allocate debt balances to `debtorName`, preventing lent amounts from polluting personal expense categories.

#### Split Transaction UI/UX & Real-Time Synchronization Architecture:
1. **Permanent Amount Visibility**:
   - The primary amount field in `AddTransactionScreen` remains visible regardless of whether `isSplitMode` is active.
   - When split mode is enabled, the input field is labeled as `Total Receipt Amount (${currency})`, supporting full inline arithmetic evaluation (e.g. `20 + 15.5 * 2`).
2. **Bidirectional Top-Down & Bottom-Up Synchronization**:
   - **Top-Down Flow**: The user enters the total receipt amount (e.g. `50.00 JOD`) and turns on Split Items. The system displays a live status bar tracking `Allocated: $XX.XX / Receipt: $50.00 (Remaining: $YY.YY)`. Adding a new split item or tapping "Fill Remainder" atomically prefills the unallocated remainder without race conditions.
   - **Bottom-Up Flow**: The user enters individual item breakdown amounts first without knowing the grand total. The system renders an actionable `Sync Total with Splits` chip (`≈ $XX.XX JOD (Sync from splits)`). Tapping it copies the split sum to the receipt total. Furthermore, `isFormValid` and the save pipeline automatically inherit $\sum \text{SplitAmount}_i$ as the transaction total if the user leaves the main field blank, preventing form validation lockups.
3. **Card Header Badges & Tabular Numerals**:
   - Each `SplitItemCard` displays a formatted amount badge in its top header (e.g. `JOD 15.50`) formatted via `CurrencyUtils.formatCurrency` and tabular figures, ensuring clear item-level visibility.
   - Explicit labels and currency prefixes are rendered in the item amount text fields.

---

### 6.8 Day-Normalized Category Pacing & Waterfall Variance Engine

1. **The Partial-Month Normalization Problem**:
   Comparing Month A (on Day 12) directly against Month B (full 30 days) yields a distorted delta (e.g. Month A appears 60% lower simply because 18 days haven't happened yet).

2. **Day-to-Day Normalized Formulation**:
   Given current day-of-period $d \in [1, 31]$:
   $$\text{NormalizedSpend}(M_A, d) = \sum_{t \in M_A, \text{day}(t) \le d} \text{Amount}(t)$$
   $$\text{NormalizedSpend}(M_B, d) = \sum_{t \in M_B, \text{day}(t) \le d} \text{Amount}(t)$$
   $$\Delta\% = \begin{cases} 0.0 & \text{if } \text{Spend}(M_B, d) = 0 \\ \left(\frac{\text{Spend}(M_A, d) - \text{Spend}(M_B, d)}{\text{Spend}(M_B, d)}\right) \cdot 100\% & \text{otherwise} \end{cases}$$

3. **Subcategory Proportionality & Waterfall Hierarchy**:
   For parent category $C$ with child subcategories $S_1, S_2, \dots, S_k$:
   $$\text{Weight}(S_j) = \frac{\text{Spend}(S_j)}{\sum_{i=1}^{k} \text{Spend}(S_i)}$$
   Renders proportional horizontal spend bars and flags variance spikes ($|\Delta\%| > 30\%$) with driver merchant diagnoses.

4. **UI/UX Waterfall Redesign & Elimination of Truncation (Zero Ellipsis Architecture)**:
   - **No Truncated Labels**: Category and Subcategory names allow natural multi-line wrapping with `maxLines = 2` without single-line ellipsis clipping.
   - **Full-Width Driver Spike Banners**: Top merchant spike insights (e.g., `Top: Carrefour Supermarket (+JOD 45.00)`) are extracted into dedicated full-width alert pills beneath category headers instead of competing for horizontal space against titles and amounts.
   - **Multi-Tiered Subcategory Cards**:
     - *Tier 1*: Subcategory name + transaction count badge on left (`Modifier.weight(1f)`); current spend + delta percentage pill + drill-down chevron on right.
     - *Tier 2*: Clean comparison sub-row displaying `Previous: JOD XX.XX` alongside explicit dollar difference (`+$YY.YY difference`).
     - *Tier 3*: Dual proportional comparison bars labeled `Current` vs `Previous` (both clickable to drill into their respective period transactions).
     - *Tier 4*: Full-width variance diagnosis alert banner wrapping cleanly with zero truncation.
   - **Dual-Period Comparison Drill-Down (`SubcategoryDrillDownBottomSheet`)**:
     - `SubcategoryDrillDownData` encapsulates transactions, total spend, and transaction counts for both Base (Current) and Compare (Previous) periods.
     - Interactive period selector chips allow seamless switching between months without exiting the sheet.
     - Tapping the "Previous" bar or difference row in `SubcategoryComparisonCard` directly opens the sheet pre-focused on the compare period.

---

### 6.9 Scoped Trip Pacing & Safe Burn Rate (`TripPacingCalculator.kt`)

1. **Trip Days Elapsed & Remaining**:
   $$d_{\text{total}} = \max\left(1, \; \frac{T_{\text{end}} - T_{\text{start}}}{86400000} + 1\right)$$
   $$d_{\text{remaining}} = \max\left(1, \; \frac{T_{\text{end}} - T_{\text{now}}}{86400000} + 1\right)$$

2. **Safe Daily Travel Allowance**:
   $$\text{SafeDailySpend} = \max\left(0.0, \; \frac{\text{TripBudget} - \text{TotalTripSpend}}{d_{\text{remaining}}}\right)$$

3. **Trip Velocity & Status Thresholds**:
   $$\text{PacingRatio} = \frac{\text{TotalTripSpend} / \text{TripBudget}}{(d_{\text{total}} - d_{\text{remaining}} + 1) / d_{\text{total}}}$$
   - `UNDER_BUDGET`: $\text{PacingRatio} < 0.85$
   - `ON_TRACK`: $0.85 \le \text{PacingRatio} \le 1.05$
   - `PACING_WARNING`: $1.05 < \text{PacingRatio} \le 1.25$
   - `BUDGET_EXCEEDED`: $\text{TotalTripSpend} > \text{TripBudget}$

---

### 6.10 Financial Runway Stress-Testing (`FinancialRunwayCalculator.kt`)

1. **Total Liquid & Reserve Assets ($A_{\text{liquid}}$)**:
   $$A_{\text{liquid}} = \text{CashBalance} + \text{BankBalance} + \text{VaultBalance}$$

2. **Monthly Essential Burn Rate ($B_{\text{essential}}$)**:
   Computed from the past 3 to 6 months of essential category spending:
   $$B_{\text{essential}} = \frac{1}{N} \sum_{m=1}^{N} \left(\text{Rent}_m + \text{Groceries}_m + \text{Utilities}_m + \text{Loans}_m + \text{Fuel}_m\right)$$

3. **Survival Runway Duration ($R$ in months)**:
   $$R = \begin{cases} 99.0 & \text{if } B_{\text{essential}} \le 0 \\ \frac{A_{\text{liquid}}}{B_{\text{essential}}} & \text{otherwise} \end{cases}$$

4. **Runway Vulnerability Gauge**:
   - $R < 1.0\text{ month}$: 🔴 High Vulnerability (Critical cash cushion deficit)
   - $1.0 \le R < 3.0\text{ months}$: 🟠 Fragile (Building essential safety buffer)
   - $3.0 \le R < 6.0\text{ months}$: 🟡 Moderate Security (Standard 3-month fund)
   - $R \ge 6.0\text{ months}$: 🟢 Rock-Solid Security (Complete independence)

---

### 6.11 Murabaha Islamic Financing vs Conventional Loans (`MurabahaCalculator.kt`)

1. **Murabaha Total Cost & Bank Profit ($P$)**:
   Given Principal ($C$), Annual Profit Rate ($r_{\text{profit}}$ as a decimal), and Tenor in Years ($Y$):
   $$\text{TotalProfit} = C \cdot r_{\text{profit}} \cdot Y$$
   $$\text{TotalRepayment} = C + \text{TotalProfit} = C \cdot (1 + r_{\text{profit}} \cdot Y)$$

2. **Fixed Monthly Installment ($M$)**:
   $$n_{\text{months}} = Y \cdot 12$$
   $$M = \frac{\text{TotalRepayment}}{n_{\text{months}}} = \frac{C \cdot (1 + r_{\text{profit}} \cdot Y)}{12 \cdot Y}$$

3. **Zero Compounding Invariant**:
   Unlike conventional compound interest loans ($C \cdot (1 + r)^Y$), Murabaha specifies the cost of goods plus agreed fixed profit upfront, guaranteeing that late fees never capitalize into principal.

---

### 6.12 Virtual Sadaqah Jar Round-up Algorithm (`SadaqahJarViewModel.kt`)

1. **Transaction Spare Change Round-up ($\Delta_{\text{sadaqah}}$)**:
   For an expense of amount $X$:
   $$\Delta_{\text{sadaqah}} = \begin{cases} 0.0 & \text{if } X = \lceil X \rceil \\ \lceil X \rceil - X & \text{otherwise} \end{cases}$$
   *Example: An expense of $4.350\text{ JOD}$ produces $\lceil 4.350 \rceil - 4.350 = 5.000 - 4.350 = 0.650\text{ JOD}$ added to the virtual jar.*

2. **Accumulation & Friday Jumu'ah Dispatch**:
   Every Friday at 09:00 AM, if $\text{JarBalance} > 0.0$, a system notification alerts the user to donate their accumulated micro-charity, recording an official expense upon tap.

---

### 6.13 Inline Arithmetic Evaluator Parsing Engine (`ArithmeticEvaluator.kt`)

1. **Grammar & Operator Precedence**:
   Standard left-associative PEMDAS parsing with unary negation:
   - Level 1: `+`, `-` (Addition, Subtraction)
   - Level 2: `*`, `/`, `×`, `÷` (Multiplication, Division)
   - Level 3: Unary `+`, `-`

2. **Zero-Crash Evaluation Pipeline**:
   - Sanitizes comma groupings, Arabic-Indic numerals (`٠-٩` $\rightarrow$ `0-9`), and unicode operators.
   - Guard against divide-by-zero: if $|divisor| < 10^{-9}$, falls back to previous valid operand or displays warning indicator without crashing the compose UI.

---

### 6.14 Regional Bank SMS Regex Extraction Grammar (`BankSmsParser.kt`)

1. **Amount & Currency Grammar**:
   Matches both English and Arabic currency tokens:
   `(?i)(?:amount|amt|مبلغ|بقيمة|بقيمه|بمبلغ|قيمة|شراء)\s*[:=]?\s*(?:JOD|JD|SAR|AED|USD|EUR|GBP|د\.أ|ر\.س|د\.إ)?\s*([0-9]+(?:[\.,][0-9]{1,3})?)\s*(JOD|JD|SAR|AED|USD|EUR|GBP|د\.أ|ر\.س|د\.إ)?`

2. **Merchant Extraction Pipeline**:
   Extracts text following store prepositions (`at`, `at:`, `لدى`, `من`, `في`):
   `(?:at|لدى|من|في)\s+([A-Za-z0-9\u0600-\u06FF\s\.\-_&']{2,35}?)(?=\s+(?:on|in|بتاريخ|في|الساعة|بطاقة|card|avl|balance|\.|\n|$))`

3. **Keyword-to-Category Lexicon**:
   - `Groceries`: Carrefour, Cozmo, Panda (`بندة`), Othaim (`عثيم`), Safeway, C-Town, Hypermarket, Supermarket.
   - `Fuel / Transportation`: Shell, Manaseer, Total, JoPetrol, Gas Station, Careem, Uber, Taxi.
   - `Dining Out`: McDonald's, Starbucks, KFC, Pizza, Burger, Café, Restaurant, Shawarma.
   - `Shopping`: Zara, H&M, Amazon, Shein, Mall, Boutique.

---

## 7. Deep Dive: Every Architecture & Framework Pattern Used

### 7.1 Presentation Layer: Jetpack Compose + MVVM
- **Declarative Reactive UI**: Single unidirectional data flow (UDF). Screens observe immutable `StateFlow<UiState>` emitted by ViewModels.
- **Material 3 Design System**: Theme with dynamic color scheme, dark/light surface containers, and tailored typographic scales.
- **Hardware-Accelerated Canvas Visualizations**: `ThreeMonthMultiChart`, `CategoryPieChart`, and the Qiblah Compass dial use custom Jetpack Compose `Canvas` with native Bézier spline paths and touch-coordinate geometry.

### 7.2 Type-Safe Navigation Compose (Navigation 2.8.8)
- Eliminates string-based URL routes. Routes are modeled as Kotlin `@Serializable` objects and data classes:
  ```kotlin
  @Serializable object Overview
  @Serializable object History
  @Serializable data class AddTransaction(val transactionId: Long? = null, val recurringId: Long? = null)
  ```
- Compile-time argument type validation via `toRoute<T>()`.

### 7.3 Dependency Injection Architecture (Google Hilt)
- **Application Level**: `@HiltAndroidApp` initializes singletons and lifecycle containers.
- **ViewModels**: Injected via `@HiltViewModel` and `@Inject constructor`.
- **Module Provision**:
  - `DatabaseModule`: Singleton `AppDatabase`, DAOs.
  - `LocationModule`: `LocationHelper` with `@ApplicationContext`.
  - `SchedulerModule`: `AlarmScheduler` for exact alarms.

### 7.4 Offline-First Persistence Layer (Room DB v17)
- **Entities & Tables**: Normalized relational tables with SQLite indexes.
- **Foreign Key Cascade Deletion**: Deleting a parent `Transaction` automatically deletes all associated `TransactionSplit` records via SQLite foreign keys (`onDelete = ForeignKey.CASCADE`).
- **Reactive Queries**: DAOs expose Kotlin `Flow<List<T>>` for automatic UI updates when underlying tables mutate.
- **Lightweight Preferences**: AndroidX DataStore for user preferences (time format, biometric lock, selected prayer method).

### 7.5 Dual-Engine Background Scheduling Architecture
- **Primary: Android `AlarmManager`**:
  Uses `setExactAndAllowWhileIdle()` to wake the device at the exact scheduled time for:
  - 9:00 PM Daily Expense Reminders (`DailyExpenseReminderReceiver`)
  - 5 Daily Prayer Reminders (`PrayerReminderReceiver`)
- **Fallback: Android `WorkManager`**:
  `DailyExpenseReminderWorker` and `LoanReminderWorker` scheduled with battery-friendly constraints to guarantee execution even if OEM power managers delay exact alarms.

### 7.6 Centralized Runtime Permissions & Rationale Architecture
- `PermissionHelper` unifies runtime permission requests (`CAMERA`, `ACCESS_FINE_LOCATION`, `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`).
- Distinguishes initial request vs rationale vs permanent denial (directing users to system app settings via `ACTION_APPLICATION_DETAILS_SETTINGS`).

### 7.7 Hardware-Backed Biometric Security Architecture
- `BiometricAuthManager` using AndroidX `BiometricPrompt` supporting `BIOMETRIC_STRONG` and `DEVICE_CREDENTIAL`.
- `BiometricGate` Compose wrapper:
  - Automatically re-locks on `Lifecycle.Event.ON_STOP` when app enters background.
  - Sets `FLAG_SECURE` to block system screenshots and task-switcher previews while locked.

---

## 8. Architecture Evaluation & Recommendations

### 8.1 Architectural Strengths
1. **Separation of Concerns**: Domain calculators (`PeriodCalculator`, `BalanceCalculator`, `WalletCalculator`, `BudgetProgressCalculator`, `PrayerTimesCalculator`, `SpendingPacingCalculator`) encapsulate complex mathematical, astronomical, and business rules with zero Android UI dependencies.
2. **Single Source of Truth**: Balance calculations derive income, expenses, transfer impact, and available balances in a single pass over Room entity snapshots, eliminating desynchronization.
3. **Reactive UI State**: Extensive use of Kotlin `StateFlow` and Compose `produceState`/`collectAsState` ensures database mutations trigger atomic, flicker-free UI updates.
4. **Hardware-Accelerated Custom Visualizations**: Native Compose `Canvas` drawing with Bézier splines, gradient brushes, and arc trigonometry avoids bulky external charting libraries.

### 8.2 Recommended Future Enhancements
1. **Extract Domain UseCases**: Introduce domain UseCase classes (`operator fun invoke()`) to streamline ViewModel responsibilities as feature complexity expands.
2. **Feature Modularization**: Split the single `:app` module into `:core:model`, `:core:database`, `:core:astronomy`, and `:feature:*` modules for isolated compile units.

---

## 7. Unit Testing Architecture & Test Catalog

Unit tests execute on the JVM (no emulator required) using JUnit 4, Kotlin Coroutines Test (`runTest`), and Mockito.

### 7.1 Test Execution Command
```bash
./gradlew testDebugUnitTest
```

### 7.2 Test Catalog (Selection)

The full run has 602 tests (24 December 2026). These are the original core suites and the remaining income suite.

| Test Suite | Focus Area | Key Verifications |
|------------|------------|-------------------|
| `PeriodCalculatorTest` | Domain Time/Bounds | Day, week, calendar month, year boundaries; salary fallback when salary income anchor is missing. |
| `BalanceCalculatorTest` | Financial Balances | Income/expense accumulation, transfer neutrality (`transferImpact.cash + bank == 0`), wallet move accounting. |
| `WalletCalculatorTest` | Pocket Money Rules | Validates allowed moves (`CASH/BANK` ↔ `WALLET`) and rejects invalid moves (`WALLET` ↔ `WALLET`, `CASH` ↔ `BANK`). |
| `BudgetProgressCalculatorTest` | Budget Monitoring | Spending percentage, `isNearLimit` threshold (>=90%), `isOverBudget` (>100%), missing budget handling. |
| `HistoryGroupingComprehensiveTest` | Transaction Filtering & Sorting | All `TransactionTypeFilter` modes (`ALL`, `INCOME`, `EXPENSE`, `WALLET`, `OWED`), category filtering, `DESC`/`ASC` sorting. |
| `HistoryGroupingOtherSubcategoryTest` | Subcategory "Other" Filter | Matches null, blank, and `"Other"` subcategories; excludes non-matching named subcategories. |
| `MonthSummaryRemainingTest` | Overview Balance Math | Verifies `previousMonthRemaining + remainingIncome == totalRemaining` and matches `currentBalances.total`. |
| `MonthRemainingTest` | Remaining Income | The parts add up to the real change in cash and bank; wallet spending is not counted twice; vault moves and expenses not in month are included. |
| `StatisticsCalculationsTest` | 3-Month Analytics | Monthly breakdown net balance, 3-month total aggregations, MoM spending percentage calculation, category expense shares. |
| `CoreUtilsTest` | Core Formatting & Time | Currency formatting with 3 decimals (`#,##0.000 JOD`) and thousands grouping, DateUtils custom pattern formatting (`PATTERN_FULL_DATE`, `PATTERN_ISO`), safe parsing, invalid rejection, and start/end bounds. |

---

## 8. Notifications, Reminders & Background Scheduling

The application implements a resilient, dual-engine background scheduling architecture designed to operate reliably across Android 8.0 (API 26) through Android 14+ (API 34+).

### 8.1 Dual-Engine Scheduling Strategy
1. **Primary Engine — `AlarmManager`**:
   - Manages the exact daily 9:00 PM (`21:00`) reminder.
   - On device boot (`BOOT_COMPLETED`), the schedule is automatically re-registered.
   - Wakes `DailyExpenseReminderReceiver`, which queries `TransactionDao` to verify if any expenses were recorded today. If >= 1 expense exists, the notification is skipped.

2. **Secondary Engine — `WorkManager`**:
   - `DailyExpenseReminderWorker` is scheduled as an unconstrained periodic worker.
   - Acts as a safety net against aggressive OEM process termination (e.g., Xiaomi MIUI, Samsung OneUI, Huawei) where standard alarms might be blocked.
   - Checks both expense counts and daily notification dispatch state to prevent duplicate notifications.

3. **Loan Reminder Worker**:
   - `LoanReminderWorker` runs periodically to ensure monthly payment schedules are generated in Room for all active configured loans.

### 8.2 AlarmManager Behavior: Exact vs Inexact & Doze Mode Delay

Understanding how `AlarmManager` behaves across Android versions and device states is critical:

| Scenario / State | Granted Permission (`SCHEDULE_EXACT_ALARM`) | Denied / Revoked Permission (Fallback) |
|---|---|---|
| **API Mechanism** | `setExactAndAllowWhileIdle()` | `setAndAllowWhileIdle()` |
| **Delivery Accuracy** | Exact at `21:00:00` local time | Batched / Deferred by OS power manager |
| **Active Screen / Foreground** | Instant (0 delay) | ~0 to 5 minutes delay |
| **Screen Off / Normal Standby** | Instant (0 delay) | ~5 to 15 minutes delay |
| **Light Doze Mode** | Instant (0 delay, breaks through idle) | Deferred to next Light Doze maintenance window (~15 to 30 min) |
| **Deep Doze Mode** *(stationary, screen off, on battery)* | Instant (0 delay, breaks through deep idle) | **Batched into Deep Doze maintenance windows**. Maintenance intervals start at 15 minutes and exponentially back off to 1 hour, 2 hours, 4 hours, or until the user moves/unlocks the phone. |
| **Android 13/14+ Behavior** | In Android 14, `SCHEDULE_EXACT_ALARM` is restricted. If revoked, app automatically falls back to `setAndAllowWhileIdle()` without crashing. | `POST_NOTIFICATIONS` runtime permission is requested at startup. If denied, notifications are suppressed at the OS level while internal scheduling continues harmlessly. |

---

## 9. Navigation Reference (Type-Safe Compose Navigation)

```kotlin
// presentation/navigation/AppDestinations.kt
// Bottom-tab destinations (singletons)
@Serializable object Overview
@Serializable object History
@Serializable object Statistics
@Serializable object More                        // 4th bottom nav tab: hub for settings & tools

// Secondary / push destinations (singletons)
@Serializable object Transfer
@Serializable object Wallet
@Serializable object Loans
@Serializable object Alerts
@Serializable object Debts
@Serializable object Recurring
@Serializable object Categories
@Serializable object Settings
@Serializable object AppearanceSettings
@Serializable object LanguageRegionSettings
@Serializable object AccountBalancesSettings
@Serializable object MonthCalculationSettings
@Serializable object BackupSettings
@Serializable object ImportExportSettings
@Serializable object DatabaseBrowser
@Serializable object Onboarding

// Parameterized destinations (data classes)
@Serializable
data class AddTransaction(
    val transactionId: Long = -1L,
    val recurringId: Long = -1L,
    val accountType: String? = null,
    val expectedDueMillis: Long = -1L
)

@Serializable
data class EditTransfer(val transactionId: Long)

@Serializable
data class EditWallet(val transactionId: Long)
```

**Architecture**:
- Powered by `kotlinx.serialization` with `androidx.navigation:navigation-compose:2.8.8`.
- In `NavHost`: `composable<T> { ... }`.
- Extracting route arguments: `val route = backStackEntry.toRoute<AddTransaction>()`.
- Navigation: `navController.navigate(AddTransaction(transactionId = 5L))` or `navController.navigate(Overview)`.
- Tab state check: `currentBackStack?.destination?.hasRoute<Overview>()`.
- Compile-time safety guarantees zero routing typos or missing argument bundle crashes.

---

## 10. CSV Import Format (Canonical)

Header (single line):

```
id,date,type,category,amount,account,toAccount,description,subDescription,startsNewPeriod,carriedForwardBalance,linkedExpenseId,debtorNote,awaitingReimbursement,allowNegativeBalance,createdAt,updatedAt
```

- **Required for import**: `date`, `type`, `amount`, `account`, `description`
- **Date format**: `yyyy-MM-dd HH:mm:ss` (US locale)
- **Type**: `INCOME` | `EXPENSE` | `TRANSFER` | `WALLET_MOVE`
- **Account**: `CASH` | `BANK` | `WALLET`
- Lines starting with `#` ignored (export comment header)

Defined in `domain/TransactionExportRow.kt` → `CsvImportFormat` object.

### 10.3 Complete Device Migration Backup & Restore (Full JSON)

`FullBackupManager` writes the database and DataStore settings to one `.json` file. **Receipt photos are not included.**

1. **Payload** (`BackupJsonCodec`): `version` (format 2), `databaseVersion`, `exportedAt`, `preferences`, and one list per table: `categories`, `subCategories`, `budgets`, `configuredLoans`, `monthlyLoanPayments`, `recurringTransactions`, `transactions`, `transactionSplits`, `appAlerts`, `trips`, `currencyExchanges`, `itemPriceHistory`, `pendingSmsTransactions`.
   - Device-only settings are never exported (`DeviceOnlyPreferences`): last backup created time and database viewer unlock. Pro / owner entitlement keys are not restored.

2. **Restore rules**:
   - A file without a supported `version` (1 or 2) and all nine format-1 lists is **rejected** before anything is deleted.
   - Database rows are replaced in one transaction in foreign-key-safe order. Settings are imported afterwards; if that fails, the result says the records were restored and the settings were not.
   - Restore runs in an application scope (`BackupRestoreRunner`), so leaving the page does not stop it. Both buttons are disabled while it runs.
   - A backup cannot turn app lock on when the phone has no fingerprint or screen lock. The message says when the lock was skipped, or turned off by the backup.
   - Only the settings present in the file are written, with one exception (`RestoredBalances`): when the settings block is a real export (it has `onboarding_completed`, which every app export contains), a missing `opening_cash_balance`, `opening_bank_balance` or `sadaqah_jar_balance` is removed, because it was unset (0) when the backup was made. Every exporter since the first (2026-10-06) writes every stored setting, so a set balance is never missing. A file without a settings block, or a block without `onboarding_completed` (for example `{}`), changes no balance. Other absent settings keep their current value.

3. **User flow**:
   - **Settings → Backup and restore**: **Back up now** (View, Share or Save to Downloads) and **Restore Complete Backup** (system file picker, then a confirmation dialog).
   - "Last backup created" is stored per device and updates only when the file is saved or the share window opens. The app cannot confirm that sharing finished.

---

## 11. File-Level Source of Truth

| Area | Files |
|------|-------|
| Navigation | `MainScreen.kt`, `presentation/navigation/AppDestinations.kt` |
| More | `MoreScreen.kt`, `main/more/MoreMenu.kt`, `main/more/MoreTiles.kt` |
| Due recurring items | `recurring/due/*`, `DueRecurringAttentionUseCase.kt`, `RecordRecurringOccurrenceUseCase.kt`, `SkipRecurringOccurrenceUseCase.kt`, `RecurringReminderUseCase.kt`, `core/startup/OpeningPromptSession.kt`, `core/launch/LaunchRequest.kt` |
| Top Bar & Alerts | `AppTopBar.kt`, `AlertsScreen.kt`, `AlertsViewModel.kt`, `AppAlert.kt`, `AppAlertDao.kt`, `AlertRepository.kt` |
| History | `HistoryScreen.kt`, `HistoryViewModel.kt`, `HistoryGrouping.kt`, `TransactionItem.kt`, `SwipeableTransactionItem` |
| Overview | `OverviewScreen.kt`, `HistoryViewModel.kt`, `AccountBalanceCards.kt` |
| Add/Edit | `AddTransactionScreen.kt`, `AddEditTransactionViewModel.kt` |
| Debts | `DebtsScreen.kt`, `DebtsViewModel.kt`, `Transaction.debtType`, `Transaction.isDebtSettled` |
| Loans | `LoansScreen.kt`, `LoansViewModel.kt`, `LoanReminderBottomSheet.kt`, `ConfiguredLoan.kt`, `MonthlyLoanPayment.kt`, `ConfiguredLoanDao.kt`, `MonthlyLoanPaymentDao.kt`, `LoanRepository.kt` |
| Scheduling & Notifications | `AlarmScheduler.kt`, `DailyExpenseReminderReceiver.kt`, `DailyExpenseReminderWorker.kt`, `LoanReminderWorker.kt`, `NotificationHelper.kt` |
| Transfer | `TransferScreen.kt`, `TransferViewModel.kt` |
| Wallet | `WalletScreen.kt`, `WalletViewModel.kt`, `WalletCalculator.kt` |
| Statistics | `StatisticsScreen.kt`, `StatisticsViewModel.kt`, `ThreeMonthMultiChart.kt`, `CategoryPieChart.kt`, `StatisticsBarChart.kt` |
| Settings | `SettingsScreen.kt`, `SettingsIndexViewModel.kt`, `SettingsViewModel.kt`, and under `feature/settings/`: `appearance/`, `region/`, `accounts/`, `month/`, `backup/`, `transfer/`, `components/`; `domain/calculator/BalanceCorrection.kt`; `core/debug/DatabaseViewerAccess.kt` |
| Export/Import | `FullBackupManager.kt`, `CsvExporter.kt`, `CsvImporter.kt`, `StyledExcelExporter.kt`, `PdfTransactionExporter.kt`, `TransactionExportLoader.kt` |
| DB browser | `DatabaseBrowserScreen.kt`, `DatabaseBrowserViewModel.kt`, `DatabaseInspector.kt` |
| Locale | `LocaleHelper.kt`, `UserPreferences.kt`, `values/strings.xml`, `values-ar/strings.xml` |
| Biometric lock | `BiometricAuthManager.kt`, `BiometricGate.kt`, `BiometricLockScreen.kt`, `BiometricLockViewModel.kt`, `MainActivity.kt` |
| Period/Balance | `PeriodCalculator.kt`, `BalanceCalculator.kt`, `MonthRemaining.kt`, `presentation/common/MonthRemainingLines.kt`, `core/time/DateUtils.kt` |
| Receipt prices | `data/receipt/*`, `domain/receipt/*`, `presentation/feature/receipt/*`, `data/preferences/ReceiptMemory.kt` |
| Decisions | `.10x/adrs/*` |
| Data | `entities/*`, `dao/*`, `Migrations.kt` (v25), `AppDatabase.kt` |

---

## 12. Business Glossary

- **Salary month**: spending period anchored by salary start event
- **Wallet**: monthly pocket-money bucket (salary-mode); not the same as “all cash”
- **Debt (Lent)**: `debtType = LENT` expense where money was lent to someone and is owed to user
- **Debt (Borrowed / Repayment)**: `debtType = BORROWED` or debt income repaid to user
- **Configured Loan**: recurring liability (mortgage, auto, personal) tracked across months
- **Monthly Loan Payment**: month-specific instance of a configured loan (`monthly_loan_payments`)
- **App Alert**: persistent notification stored in `app_alerts` with unread/dismissed state
- **Owed expense**: `awaitingReimbursement = true`
- **Sub-description**: optional item-level detail under main description
- **Remaining income**: the real change in cash and bank during the active period (`MonthRemaining`)
- **Total remaining**: available cash + bank across all accounts right now
- **Carry-forward**: previous period net added when starting new salary month

---

## 13. Phase 9: Clean Architecture, The Great Wallet (Deposit Vault), and UI/UX Modernization

### 13.1 Clean Architecture Domain UseCases Layer
To modernize the application from MVVM to Clean Architecture, core business capabilities are encapsulated into single-responsibility domain UseCases (`operator fun invoke`):
1. **`AddTransactionUseCase`**: Validates transaction amounts, ensures negative balance rules, and delegates split items and transaction persistence.
2. **`SettleDebtUseCase`**: Coordinates single-transaction debt settlements, split debt settlements, and linked debt reimbursement rollups.
3. **`GetFinancialSummaryUseCase`**: Derives multi-account period income, expenses, transfer impact, and current available liquid balances.
4. **`ExecuteRecurringTransactionUseCase`**: Advances recurring templates to the next interval upon bill or subscription execution.
- **Testing Standard**: Validated via zero-mock, in-memory fake repositories in `UseCaseTest.kt` for fast, deterministic JVM execution.

### 13.2 Modern Android 15 & Reliability Standards
1. **Edge-to-Edge Display**: Enabled in `MainActivity.kt` via `enableEdgeToEdge()` with dynamic status and navigation bar scrims.
2. **Predictive Back Navigation**: Enabled in `AndroidManifest.xml` via `android:enableOnBackInvokedCallback="true"`.
3. **Receipt Storage Garbage Collection**: In `TransactionRepositoryImpl.kt`, deleting a transaction automatically inspects and removes its orphaned receipt file from private storage via `ReceiptStorageHelper.deleteReceiptImage`.

### 13.3 Room Database Migration 17 → 18
- **Schema Mutation**:
  ```sql
  ALTER TABLE transactions ADD COLUMN excludeFromMonthExpenses INTEGER NOT NULL DEFAULT 0;
  ```
- **New Account Type**: `AccountType.DEPOSIT` added to the account enum, mapped seamlessly via existing Room String TypeConverters.

### 13.4 The Great Wallet (Deposit Vault) Architecture
- **Purpose**: Holds capital assets, long-term reserves, and property investments isolated from liquid daily circulation (Cash, Bank, Wallet).
- **Overview Screen Isolation**: Omitted from `OverviewScreen` and `OverviewViewModel` to prevent distorting daily operational cash flows.
- **Biometric Security Gate**: Placed in `DepositScreen` itself (More only navigates to it) and guarded by `BiometricAuthManager` (supporting `BIOMETRIC_STRONG` and `DEVICE_CREDENTIAL`).
- **Mathematical Invariant**:
  $$\text{VaultBalance} = \sum \text{Inflow} - \sum \text{Outflow}$$
  $$\text{Inflow} = \text{DepositIncome} + \text{DepositTransfersIn} + \text{DepositWalletMovesIn}$$
  $$\text{Outflow} = \text{DepositExpenses} + \text{DepositTransfersOut} + \text{DepositWalletMovesOut}$$
- **Capital Purchases (Buy from Vault)**: Purchases made with `AccountType.DEPOSIT` are flagged with `excludeFromMonthExpenses = true`. They are omitted from `periodExpense` in `BalanceCalculator` to protect monthly salary budgets, and displayed in Annual Statistics under a dedicated `DepositYearCard` breakdown.
- **Wallet-to-Vault Transfers**: Governed by `UserPreferences.enableDepositWalletTransfer` in Settings > Month and calculations.

### 13.5 Wallet Debt & Expenses with Calculator Exclusion Toggle
- Users can record expenses and debt directly from `AccountType.WALLET`.
- **Calculator Toggle**: In `AddTransactionScreen`, selecting `WALLET` presents a toggle: *"Exclude from monthly expense calculation"*. When checked, the transaction is deducted from pocket wallet reserves while leaving monthly salary expense budgets intact.

### 13.6 Qiblah Compass Zero Layout Shift (CLS = 0)
- In `PrayerQiblahScreen.kt`, the calibration guidance banner is locked to `Modifier.height(48.dp)` and the sensor warnings are enclosed in a fixed `Modifier.height(26.dp)` container with `R.string.compass_calibrated` fallback, eliminating UI jumping and table shifting.

### 13.7 Prayer Notification & Adhan Audio Options
- **Mosque Visual Icon**: `NotificationHelper.kt` loads `mosque.png` (using Android's `R.drawable.mosque`) as the prominent large icon for prayer notifications.
- **Curated Adhan Reciters (Assabile)**: `domain/AdhanSoundOption.kt` exposes reciters from Assabile (Makkah, Madinah, Al-Aqsa, Abdul Basit, Takbeer, System Default) selectable in `PrayerQiblahScreen` and persisted in DataStore.

### 13.8 9:00 PM Night Expense Reminder Safeguards
- In `AlarmScheduler.kt`, the daily reminder alarm is locked to 21:00 (9:00 PM evening).
- `DailyExpenseReminderReceiver.kt` verifies `dailyReminderEnabled.first()` and incorporates an evening guard (`Calendar.HOUR_OF_DAY >= 18`).
- `NotificationSettingsViewModel.kt` invokes `cancelDailyExpenseAlarm()` when toggled off.

### 13.9 Full Expense Workflow for Vault & Wallet with Strict Balance Enforcement & Biometric Gate
- **Normal Expense Workflow**: Tapping "Buy from Vault" in `DepositScreen` navigates directly to `AddTransactionScreen` with `initialAccountType = AccountType.DEPOSIT`, providing full access to all standard transaction features (categories, subcategories, tags, notes, receipt photos, split expenses, and recurrence).
- **Strict Balance Enforcement**:
  - `walletCalculator.getCumulativeWalletBalance(excludeId)` and `depositCalculator.getDepositBalance(excludeId)` provide the exact liquid and capital reserves.
  - Unlike Cash and Bank (which offer an optional "Allow negative balance" override), expenses charged to `AccountType.WALLET` or `AccountType.DEPOSIT` strictly block saving if `amount > availableBalance` with an explicit alert dialog, preventing overdrafts.
  - Active balance status badges dynamically render under the account selector chips.
- **Biometric Authorization for Vault Expenses**:
  - Because Great Vault stores long-term capital assets, saving any expense charged to `AccountType.DEPOSIT` triggers `BiometricAuthManager.authenticate()`.
  - The transaction is committed to Room database only upon successful biometric authentication; failure or cancellation immediately halts saving.

### 13.10 Offline Adhan Audio Architecture, In-App Audio Preview Player & Mosque Status Icon
- **Offline High-Fidelity Audio Bundling**: Curated MP3 audio clips for all five Adhans (Makkah, Madinah, Al-Aqsa, Abdul Basit, Gentle Takbeer) are bundled offline in `app/src/main/res/raw/`, eliminating network latency and ensuring 100% reliable alarms and previews offline.
- **Interactive In-App Preview Player**:
  - In `PrayerQiblahScreen`'s `AdhanSoundSelectionDialog`, an interactive `FilledTonalIconButton` is provided for each Adhan option.
  - Users can listen to / stop each audio sample before making a selection.
  - Managed via lifecycle-aware `DisposableEffect` and `MediaPlayer` release guards to prevent audio overlaps and resource leaks.
- **Mosque Status Bar Icon & Dynamic Notification Channels**:
  - `NotificationHelper.kt`'s `showPrayerReminderNotification()` explicitly sets `.setSmallIcon(R.drawable.mosque)`, replacing the generic ring icon in the Android status bar.
  - Creates dedicated high-importance `NotificationChannel` instances mapped to each selected Adhan's audio resource URI (`android.resource://...`) so system alarms sound the exact chosen Adhan recitation.

---

## 14. Architecture Evolution (Room DB Versions 18 → 21 & Product Expansion)

### 14.1 Room Database Migrations
- **MIGRATION 18 → 19 (Multi-Currency & Travel Mode)**:
  - Added `currency_exchanges` and `trips` tables.
  - Mutated `transactions` table with `currency` (default `'JOD'`), `originalAmount`, `exchangeRateUsed`, `tripId`, and index on `tripId`.
- **MIGRATION 19 → 20 (Item Price Memory & Inflation Tracker)**:
  - Added `item_price_history` table storing `normalizedItemName`, `unitPrice`, `currency`, `subCategoryId`, `storeOrVendor`, and `date`.
  - Added indexes on `normalizedItemName` and `date`.
- **MIGRATION 20 → 21 (Bank SMS Review Inbox)**:
  - Added `pending_sms_transactions` table storing `sender`, `rawBody`, `amount`, `currency`, `merchant`, `cardOrAccount`, `suggestedCategory`, `isProcessed`, and `isDismissed`.

### 14.2 Multi-Currency & Scoped Trip Budgets (Travel Mode)
- **Currency Engine (`CurrencyRates`)**: 12 supported currencies (JOD, USD, EUR, GBP, AED, SAR, KWD, QAR, BHD, OMR, TRY, EGP) with pegged and market exchange rates, 3-decimal formatting, and JOD base normalization.
- **Trip Pacing Calculator (`TripPacingCalculator`)**:
  - Safe daily budget allowance: $\text{SafeDailySpend} = \frac{\text{Budget} - \text{TotalSpent}}{\max(1, \text{DaysRemaining})}$.
  - Status evaluation: `UNDER_BUDGET`, `ON_TRACK`, `PACING_WARNING`, `BUDGET_EXCEEDED`.
- **Dedicated UI**: `CurrencyExchangeScreen` & `TravelModeScreen` with trip creation, active trip tagging, and currency conversions.

### 14.3 Advanced Category & Subcategory Comparison Engine
- **Day-Normalized Pacing**: Compares Day 1–N of Base Period vs Day 1–N of Comparison Period to ensure realistic pace comparisons regardless of month length.
- **Expandable Waterfall Tree**: Category rows expand to reveal full subcategory breakdowns with percentage variance badges.
- **Smart Variance Diagnosis**: Identifies major drivers of category spikes (e.g. *"Driven by 2 large purchases at Carrefour"*).
- **Subcategory Drill-Down Bottom Sheet**: Instant tap-to-view transactions, notes, and attached receipt photos.

### 14.4 Home Screen Glance AppWidgets
- **Payday Pacing Widget (4×2)**: Displays current available balance, days until payday, daily safe spend, and one-tap quick action.
- **Quick-Add Widget (2×1)**: Compact one-tap home screen shortcut directly launching `AddTransactionScreen`.

### 14.5 Innovative Market-Differentiating Features
- **Smart Item Price Memory (Inflation Tracker)**: Keeps one price per item, shop and day from reviewed receipt photos or typed by hand, and compares later purchases. Split items no longer write prices (ADR-011).
- **Virtual Sadaqah Jar & Friday Reminders**: Rounds up transactions to nearest integer, accumulates spare change in a virtual jar, and prompts on Friday morning with one-tap donation logging.
- **Financial Runway Stress-Tester**: Evaluates liquid wealth against monthly essential outlays to calculate survival runway in months, with an interactive emergency shock slider.
- **Murabaha Islamic Loan Simulator**: Computes Islamic bank financing profit margins vs principal, monthly installments, and enables one-click loan configuration.
- **Auto-Sync Zakah & 354-Day Hawl Tracker**: One-tap auto-sync for Cash, Bank, and Vault balances, gold karat/gram calculator, and Hijri year countdown.
- **Daily Salah Checklist (سجل الصلوات اليومي)**: In-app daily checkoff for the 5 obligatory prayers with progress indicator.

### 14.6 Existing Feature Enhancements
- **Quick Amount Numpad (`ArithmeticEvaluator`)**: In-field arithmetic evaluation (`+`, `-`, `*`, `/`, `×`, `÷`) with real-time evaluated result badges.
- **Contextual Time-of-Day Suggestions**: Dynamic morning, afternoon, and evening category chips.
- **Debts Screen Enhancements**: One-tap pre-filled Arabic/English WhatsApp courtesy reminders and mutual balance offsetting detection.

### 14.7 Business, Monetization & 90-Day Free Pro Device Trial
- **Privacy-First 90-Day Local Trial (`ProTrialManager`)**: Stored in DataStore with zero registration or credit card requirement. Dynamically calculates remaining days and expiration.
- **Tiered Plans**: Free, Pro ($2.99/mo or $24.99/yr), and Pro+ ($4.99/mo or $39.99/yr).
- **Owner Secret Bypass**: 5-tap gesture on the crown icon toggles permanent Lifetime VIP access for testing and owner usage.
- **`SubscriptionScreen`**: Trial progress bar, monthly/annual billing cycle toggle, tier comparison matrix, and Google Play compliance.

### 14.8 Bank SMS Auto-Parsing & Recurring Auto-Deductions
- **Bank SMS Parser (`BankSmsParser`)**: Extracts amount, currency, merchant, card/account ending, and infers categories for Jordan & GCC banks (Arab Bank, Bank al Etihad, Jordan Kuwait Bank, Cairo Amman Bank, Al Rajhi, Emirates NBD, ADCB, FAB).
- **Review Inbox**: Pending unreviewed bank transactions card on `OverviewScreen` with one-tap "Confirm & Save".
- **Paste Bank SMS**: Quick-fill dialog in `AddTransactionScreen` requiring zero sensitive SMS runtime permissions.
- **Recurring Auto-Deductions**: `ExecuteAutoRecurringUseCase` and `AutoDeductRecurringWorker` (WorkManager) executing due recurring bills automatically with local notifications.

### 14.9 Notification Inbox Management & Sticky / Ongoing Foreground Notifications
- **Clear All Active Notifications (`AppAlertDao.dismissAllActiveAlerts`)**:
  - `AlertsScreen` and `AppTopBar` feature a "Clear All" action with a safety confirmation dialog.
  - Atomically marks all active alerts as dismissed (`UPDATE app_alerts SET isDismissed = 1 WHERE isDismissed = 0`), clearing the inbox and top-bar badge count instantly.
- **Sticky / Ongoing Foreground Notifications (`NotificationCompat.Builder.setOngoing(true)`)**:
  - Granular toggles under `NotificationSettingsScreen` allowing users to pin specific notification types in the Android foreground / status bar.
  - Supported sticky types:
    1. **Sticky Prayer & Adhan Alerts**: Pins prayer notification until prayer is completed or opened.
    2. **Sticky Daily Expense Reminder**: Pins 9 PM reminder until daily expenses are logged.
    3. **Sticky Budget Limit Warnings**: Pins urgent overspend warnings so they cannot be accidentally swiped away.
    4. **Sticky Loan Reminders**: Keeps loan due notices pinned until reviewed.
    5. **Sticky Salary & Recurring Notices**: Keeps salary arrival and recurring auto-deduction notices pinned.
  - Persisted in DataStore via `UserPreferences` (`stickyPrayerAlertsEnabled`, `stickyDailyReminderEnabled`, `stickyBudgetAlertsEnabled`, `stickyLoanAlertsEnabled`, `stickySalaryAlertsEnabled`) and exported in full JSON backup/restore.
  - `NotificationHelper.kt` dynamically inspects the respective sticky preference, configuring `.setOngoing(true)` and `.setAutoCancel(false)` when enabled.

---

## 15. Android Home Screen Glance App Widgets Architecture

ExpenseTracker leverages **Jetpack Glance 1.1.1** (declarative Compose-like UI for RemoteViews) to render high-performance, battery-efficient home screen widgets.

### 15.1 Component Structure
- **`PaydayPacingWidget` (`GlanceAppWidget`)**:
  - XML Provider: `res/xml/payday_pacing_widget_info.xml` (Size: 4×2, minWidth: 260dp, minHeight: 110dp).
  - Displays: Liquid Available Balance (`Cash + Bank`), Payday Countdown (`X days remaining`), Safe Daily Burn Rate (`Y JOD/day`), and a quick action link to open the app.
- **`QuickAddWidget` (`GlanceAppWidget`)**:
  - XML Provider: `res/xml/quick_add_widget_info.xml` (Size: 2×1, minWidth: 140dp, minHeight: 60dp).
  - Displays: Today's accumulated spending total and an instant one-tap floating `+` button triggering `actionStartActivity<MainActivity>()` directly into `AddTransaction`.
- **`GlanceDataRepository`**:
  - Thread-safe repository calculating cached widget payloads (`PaydayWidgetData` & `QuickAddWidgetData`) directly from Room and DataStore without launching the main UI.
- **`WidgetUpdateHelper`**:
  - Broadcasts update requests to both widgets upon:
    - New transaction added/edited/deleted.
    - Currency or salary cycle anchor changes.
    - System boot and midnight date rollover.

---

## 16. Freemium Monetization, 90-Day Pro Trial & Owner VIP Bypass

ExpenseTracker employs a privacy-first, zero-registration monetization architecture that honors Islamic financial ethics (transparent pricing, zero predatory subscriptions).

### 16.1 Plan Tiers (`PlanTier.kt`)
1. **`FREE` Tier**: Core daily expense logging, Cash & Bank accounts, standard categories, and basic prayer timetable.
2. **`PRO` Tier** ($2.99/mo or $24.99/yr): Great Vault (Deposit), unlimited subcategories, receipt photo attachments, PDF export, AI spending pacing, and multi-currency conversions.
3. **`PRO_PLUS` Tier** ($4.99/mo or $39.99/yr): All Pro features + Bank SMS auto-ingestion, recurring auto-deductions, inflation tracker, travel mode trip budgets, and full JSON device migration.

### 16.2 90-Day Local Device Trial Engine (`ProTrialManager.kt`)
- **Zero Registration**: Upon first application launch, `pro_trial_start_timestamp` is written to local DataStore.
- **Trial Status Calculation**:
  $$\text{DaysElapsed} = \frac{\text{CurrentTimeMillis} - \text{TrialStartTimestamp}}{86400000\text{ ms}}$$
  $$\text{DaysRemaining} = \max(0, \; 90 - \text{DaysElapsed})$$
  - Active trial ($0 \le \text{DaysElapsed} \le 90$) unlocks full `PRO_PLUS` capabilities for 3 complete calendar months.
  - Upon expiration, the app gracefully reverts to `FREE` tier without data loss or access lockouts.

### 16.3 Owner Lifetime VIP Access (Secret Bypass)
- **Activation Gesture**: Tapping the large Crown Hero icon **5 times** in `SubscriptionScreen` toggles `isOwnerBypass`.
- **Permanent Access**: When `isOwnerBypass = true`, `ProTrialManager.calculateStatus()` returns permanent `PRO_PLUS` access with zero trial countdown expiration.
- **Testing Safeguard**: Includes a visible "Revoke Owner Bypass" button allowing the developer/owner to return to standard user trial states at any time to verify end-user paywall flows.

---

## 17. Complete Screen & Navigation Catalog (Type-Safe Destinations)

| Destination Route | Screen Composable | Description & Primary Actions |
|-------------------|-------------------|--------------------------------|
| `Overview` | `OverviewScreen` | Hero balance distribution (Cash, Bank, Wallet, Vault), salary period countdown, unreviewed bank SMS inbox card, quick GPS sync. |
| `History` | `HistoryScreen` | Grouped transaction list, subcategory badges, receipt thumbnail previews, swipe-to-delete, type/category filters. |
| `AddTransaction` | `AddTransactionScreen` | Single vs Split toggle, inline calculator numpad, time-of-day suggestions, "Paste Bank SMS" fast-fill, receipt photo picker. |
| `Statistics` | `StatisticsScreen` | Periodic overview charts, 3-month multi-chart (spline/bar), category pie chart, waterfall comparison accordion, subcategory drill-down. |
| `More` | `MoreScreen` | Grouped tiles (everyday money, plan and travel, Islamic tools) and rows for Settings and Help and guide; shows the app version. |
| `Transfer` | `TransferScreen` | Cash ↔ Bank transfer form with overdraft protection. |
| `Wallet` | `WalletScreen` | Scoped monthly wallet (pocket money) movements with closed-period guards. |
| `Deposit` | `DepositScreen` | Great Vault capital assets, annual capital purchases breakdown, biometric unlock gate. |
| `Categories` | `CategoriesScreen` | Category & subcategory manager, icon picker, usage-sorted lists, budget limit setup. |
| `Debts` | `DebtsScreen` | Lent vs Borrowed debt tracker, WhatsApp courtesy reminders, mutual balance offsetting, partial repayments. |
| `Loans` | `LoansScreen` | Configured loan definitions, monthly payment schedules, salary protection reminders. |
| `Alerts` | `AlertsScreen` | In-app notification center with per-item dismissal and "Clear All" confirmation action. |
| `NotificationSettings` | `NotificationSettingsScreen` | Opened from Settings: channel switches, daily 9 PM check-in scheduler, and pinned notification options. |
| `Settings` | `SettingsScreen` | Grouped list with summaries, app lock switch, version, hidden database browser row. |
| `AppearanceSettings` | `AppearanceSettingsScreen` | System / Light / Dark and color themes. |
| `LanguageRegionSettings` | `LanguageRegionSettingsScreen` | Language, currency with GPS detection, 12h/24h. |
| `AccountBalancesSettings` | `AccountBalancesScreen` | Cash and Bank balances with per-account correction. |
| `MonthCalculationSettings` | `MonthCalculationSettingsScreen` | Month mode, calculation rules, wallet-vault transfers. |
| `BackupSettings` | `BackupSettingsScreen` | Last backup created, back up now, restore. |
| `ImportExportSettings` | `ImportExportSettingsScreen` | Report export, CSV import, format help, blank template. |
| `DatabaseBrowser` | `DatabaseBrowserScreen` | Developer-grade SQLite table browser with dynamic PRAGMA filtering across the Room tables. |
| `PrayerQiblah` | `PrayerQiblahScreen` | Real-time sensor Qiblah compass, 12 calculation methods, elevation calibration, Adhan audio preview player. |
| `ZakahCalculator` | `ZakahCalculatorScreen` | Auto-sync liquid balances, gold karat Nisab calculator, 354-day lunar Hawl tracking. |
| `CurrencyExchange` | `CurrencyExchangeScreen` | Real-time / offline currency exchange rates (JOD, USD, AED, SAR, EUR, GBP) and exchange logs. |
| `TravelMode` | `TravelModeScreen` | Vacation trip manager, destination picker, trip-scoped safe daily spend pacing. |
| `PriceHistory` | `PriceHistoryScreen` | Grocery & item inflation tracker, unit price timeline charts, percentage variance. |
| `SadaqahJar` | `SadaqahJarScreen` | Micro-charity spare change round-up jar, Friday reminder, one-tap donation logging. |
| `FinancialRunway` | `FinancialRunwayScreen` | Liquid wealth vs essential monthly burn rate stress-tester with interactive emergency shock slider. |
| `MurabahaSimulator` | `MurabahaSimulatorScreen` | Islamic financing profit rate simulator, monthly installment schedule, one-tap import into Configured Loans. |
| `SubscriptionPlan` | `SubscriptionScreen` | 3-tier comparison matrix, trial tracker, 5-tap owner bypass. Currently no control opens it. |
| `Onboarding` | `OnboardingScreen` | Guide of 9 short pages, in English and Arabic. |
| `SalaryPlan` | `SalaryPlanScreen` | Suggested amounts to set aside, fixed costs, plan against actual, budget offers. |
| `SavingsGoals` | `SavingsGoalsScreen` | Goals backed by the vault, with the amount per salary. |
| `PaydayCalendar` | `PaydayCalendarScreen` | Recurring items and unpaid loans for the next 30 days. |
| `Badges` | `BadgesScreen` | Badges and streaks. |
| `ReceiptPrices` | `ReceiptPricesScreen` | Review and tick item prices read from a receipt photo. |
| `FeatureSettings` | Settings, Show and hide features | Choose Overview cards, tool groups and motivation features. |
| `BiometricLock` | `BiometricLockScreen` | Branded biometric and device PIN gate preventing unauthorized access on launch/resume. |
| `LoanPaymentHistory` | `LoanPaymentHistoryScreen` | Historical installment records per configured loan with payment timestamps. |

---

**Maintenance rule**: When adding features, update this guide and `RELEASE_NOTES.md` first, then `QA_CHECKLIST.md` and `Readme.md`.

