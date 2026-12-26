# Release Notes

## Unreleased — Salary Plan, Goals, Receipt Prices and Summary Fix (December 2026)

The app version number is unchanged (`versionName` 1.0). Room database version **25** (from 23). Upgrading only adds what is missing: a `salary_plan_reserves` table, a `translatedName` column for categories and subcategories, and more Personal Care and Home subcategories. Existing entries are not changed.

### Fixed
- **Missing salary and recurring reminders**: deleting an entry that was added from a recurring item now makes that period due again. Before, the due date stayed a month ahead for every deleted entry, so the reminder did not come back. Items with "Add transaction automatically" on are not made due again, because the entry would be added right back. Due dates that already moved too far are not changed: edit the item and set its next due date.
- **New salary month question**: saving a salary in salary-month mode, from Recurring or by hand, asks again whether it starts a new salary month and what to do with the leftover. "No, just add income" now closes the form after saving. Editing a salary never asks; it keeps its month start and leftover. A salary added from its recurring item is not offered a second monthly reminder.
- **Edited entries stay linked to their recurring item.** Before, editing removed the link, so deleting the entry later could not bring its reminder back. Entries edited before this version stay unlinked.
- **Edits no longer change what the form does not show**: a transfer or wallet move keeps its other details (such as "not in month"), a paused recurring item stays paused, and a loan keeps its status and creation date.
- **Removing split items** while editing an entry now really removes them.
- **Deleting the repayment that settled a debt** makes the debt outstanding again. A debt you marked as settled yourself stays settled.
- **Statistics** uses the salary month from the first load in salary-month mode.
- **Salary typed by hand while the recurring one is due**: the app asks whether it is the same salary. Yes records it for the recurring item and moves the reminder on; no saves a separate salary and keeps the reminder.
- **Remaining income and "Carried from last month"** (Overview): remaining income is now the real change in cash and bank during the month. Before, money spent from the wallet was added back, and expenses marked "not in month" were missed, so the carried amount was wrong by the same sum in the other direction. Income, expense, the wallet figure and saved entries did not change.
  - Overview and Statistics list what lies between income minus expense and what is left: moves to or from the wallet and vault, and amounts not counted in income or expense.
  - The question about leftover money when a new salary starts uses the same amount.
- After **Save + add another**, the form shows the new balances and plan instead of those from before the save.
- Smart Financial Insights calculations were corrected, and a month's loan payments can no longer be created twice.
- The release build no longer crashes at start.

### Planning
- **Salary Plan** (More, and the "Plan and budgets" card on Overview): suggests what to set aside from a typical month, based on 3 to 5 complete months. Loans and recurring expenses are listed as fixed costs. You can set your own amounts, remove rows, and compare the plan with what was spent.
- **Goals**: savings goals backed by the vault, with the amount to set aside each salary.
- **Payday calendar**: recurring items for the next 30 days and this month's unpaid loans.
- **Leftover money**: when a new salary starts, carry it, move it to the vault or wallet, or leave it out.
- **Free until salary** home-screen widget.

### Adding entries
- Categories and accounts are ordered by recent use, and a note after saving shows how the category stands against the plan.
- **Bank notifications** (optional, needs Android notification access): messages with an amount go to the Overview inbox and are recorded only after you confirm them. Pasting an SMS still works.

### Price memory
- Item prices now come from **receipt photos** or are typed by hand. Split items no longer add prices, because a split holds the line total and not the unit price.
- The photo is read on the phone, without internet. Nothing is saved before you review and tick the items. Arabic names are filled in as a draft to correct; numbers inside them are often wrong.
- One entry per item name, with its other prices in the item's history. **Delete all prices** clears the memory after a confirmation; prices saved from splits earlier stay until you delete them.

### Motivation, Islamic tools and settings
- Recording streak, no-spend days, badges, an end-of-salary scorecard and one optional challenge per salary, each with its own switch.
- Zakah remembers the hawl start date and reminds you a week before the lunar year ends and on the day.
- **Show and hide features** (Settings, and once after the guide): hide Overview cards and the Islamic, travel and planning tools. Hiding the Islamic tools also silences their notifications.
- The guide was rewritten as 9 short pages. Category names, insights and statistics follow the app language, and a category can have your own translated name. The wallet year summary moved to the Wallet screen.

### Before installing
- The precautions listed for November below still apply.
- Reading receipts adds about 26 MB on a phone.

### Not yet verified
- The new-salary leftover question and the Arabic layout of the new summary lines on a device.
- The bank notification reader, the hawl reminder and the widget on a device.
- Receipts from other shops, and scanning with the camera.
- A release build that includes the summary fix, and any release build on a phone.

## Unreleased — More & Settings Redesign and Recurring Reminders (November 2026)

The app version number is unchanged (`versionName` 1.0). Room database version **23**.

### Before installing over an existing copy
- Export a backup, check the file is not empty, copy it off the phone, and keep receipt photos separately (backups do not include them).
- If Android refuses to install over the old app, do not uninstall to force it: uninstalling deletes the data.
- With App lock on, turn it off while making, restoring, importing or exporting. The lock engages when a file picker opens, so the choice may be lost or the saved file left empty (older behavior, not yet verified on a device).
- Choose a currency in **Settings > Language and region**. Until then some screens show USD and others JOD. Amounts are not changed.

### More and Settings
- **More** shows grouped tool tiles (Everyday money, Plan and travel, Islamic) and two App rows (Settings, Help and guide), in English and Arabic.
- **Settings** is a grouped list with pages for Appearance, Language and region, Accounts and balances, Month and calculations, Notifications, Backup and restore, and Import and export. App lock is a switch on the list.
- The salary/calendar month choice is now in Settings as well as History.
- Both screens show the same version number, taken from the build.
- The database viewer is no longer on More. Debug builds always show it in Settings; release builds show it after 7 taps on the version (7 more hide it). This hides it; it is not password protection.
- Mizani Pro is hidden. Its screen and code are kept.

### Safer data handling
- **Correct balance** changes one account at a time and previews the old amount, new amount and difference. Commas, minus signs and other symbols are rejected instead of being removed. Arabic and Persian digits and the Arabic decimal mark work. Extra decimals are rejected.
- **Restore** rejects files that are not Mizani backups before deleting anything, finishes even if you leave the page, and says when settings could not be restored. Opening balances and the Sadaqah jar match the backup; a backup made before the jar existed resets it to zero.
- **App lock** cannot be turned on, including by a restore, when the phone has no fingerprint or screen lock. Removing the screen lock while App lock is on can still lock you out.
- The last backup date is shown. It and the database viewer unlock stay on the device and are not written into backups.
- App content is no longer shown before the app knows whether it must be locked.

### Recurring items and alerts
- Recurring items are only recorded automatically if **Add transaction automatically** is on for that item (off by default).
- When the app opens, a panel asks about due items that need you: **Add** (prefilled form), **Skip this time**, or **Later**. It returns on the next start, or after at least 30 minutes in the background. The loan payment sheet comes first.
- Protection against recording one period twice: the panel and new notifications carry the due date, and the entry and next date are saved in one database transaction. Notifications posted by an older build carry no date, so check the prefilled form before saving.
- The Budget and Salary & Recurring alert switches now work. Notices about automatic entries still appear. The debt alert switch is hidden because nothing sends debt phone notifications.

### Fixes
- **Download import template** is now blank. It previously exported every real transaction.
- CSV files that start with a byte order mark can be imported.
- The in-app language choice now applies to screens and layout direction. If you never chose a language, the app follows the phone's language. Some notification text updates after a restart.
- Month names follow a language change without a restart.
- Screen insets, a backup settings restore gap, and a missing launcher icon file were fixed.

### Follow-up fixes (30 November 2026)
- Spending or moving an account's exact balance no longer warns that it will go negative. The balance checks ignore binary rounding differences, and an emptied account shows zero rather than "-0.00".
- Subcategories can be deleted from **Categories > Subcategories**, one at a time or all unused ones after a preview. Transactions keep their text and amounts. Many subcategories are built in and were added by the app, not by the user. Restoring an older backup brings back the ones saved in it.
- Prayer reminders use each day's own calculated time instead of repeating the previous day's. The screen, app start and reminders choose the location the same way: the current one, otherwise the last used one, otherwise Amman with the Jordan method.
- The last prayer location is saved (and included in backups) because Android may not give a location to a background reminder. A city chosen by hand is still replaced by the detected location the next time the app or prayer screen opens.
- A calculation method chosen by hand is never changed. For Amman on 30 November 2026, the Jordan method gives Isha at 18:58, while Umm al-Qura and Qatar give 19:08.
- These follow-up fixes were checked with unit tests and a debug build only, not on a device.

### Not yet verified
Not tested on a physical phone, on a signed release build, with App lock enabled, or with real notification taps. Some features were checked on an emulator with test data before the final fixes.

## Version 2.1.0 — Mizani Rebrand, Clean Architecture & Calculation Rules (November 2026)

### Highlights
- **Package & Namespace Rebrand (`com.mousa.mizani`)**:
  - Updated `namespace`, `applicationId`, `AndroidManifest.xml` alarm actions, and all `main`/`test`/`androidTest` source trees from `com.example.expensetracker` to `com.mousa.mizani`.
- **Feature-by-Feature Clean Architecture Restructure**:
  - Organized `domain/` into `calculator/` (including `calculator/runway/`), `prayer/`, and `constants/`.
  - Grouped `presentation/` into `feature/<name>/` packages (`overview`, `history`, `add_transaction`, `statistics`, `transfer`, `wallet`, `deposit`, `budget`, `categories`, `loans`, `recurring`, `currency`, `trips`, `settings`, `alerts`, `islamic`, `financial_tools`, `subscription`, `onboarding`, `main`, `debug`), with shared composables consolidated in `presentation/common/`.
- **Customizable Calculation Rules (`CalculationSettingsScreen`)**:
  - Added a dedicated **Calculation Rules** screen in **Settings** with 5 checkbox sections:
    - **Income Calculations**: Include Deposit / Vault Income; Deduct Loan Payments from Income.
    - **Expense Calculations**: Include Wallet Expenses; Include Deposit / Vault Expenses; Include Loan-Linked Expense Transactions.
    - **Smart Financial Insights**: Include Carried-Forward Balance; Use Available Liquid Balance as Floor; Reserve Wallet Allocation from Budget.
    - **Statistics Calculations**: Apply Income & Expense Rules to Statistics; Include Manually Excluded Expenses in Statistics.
    - **Financial Runway & Zakah**: Include Vault Balance in Financial Runway; Exclude Wallet & Vault from Runway Burn Rate; Include Vault Balance in Zakah Auto-Sync.
  - Wired `CalculationPreferences` (DataStore) into `BalanceCalculator`, `SpendingPacingCalculator`, `FinancialInsightsCard`, `OverviewViewModel`, `StatisticsViewModel`, `FinancialRunwayViewModel`, `ZakahViewModel`, `GlanceDataRepository`, and `UserPreferences.importAllPreferencesMap`, with a **Reset** action to restore defaults.
- **History Filtered Header Totals Fix**:
  - Fixed `HistoryGrouping` across all period modes (`DAY`, `WEEK`, `MONTH`, `YEAR` calendar & salary) so section header `expenseTotal` reflects only the **filtered** expenses—and sums only matching split amounts when subcategory filters or exclusions are active.

## Version 2.0.0 — Master Product & Architecture Program & Notification Overhaul (November 2026)

### Highlights
- **Advanced Category & Subcategory Comparison Engine**:
  - Added **Day-Normalized Pacing Toggle**: compare Day 1–N of the current period against Day 1–N of prior months for realistic, un-skewed velocity assessments.
  - Interactive **Waterfall Accordion Tree**: parent categories expand to reveal all subcategories with proportional progress bars, spend totals, and month-over-month deltas (`+/−%`).
  - **Instant Subcategory Drill-Down**: tap any subcategory in the comparison view to open a bottom sheet showing filtered transactions, notes, splits, and zoomable receipt images.
  - **Smart Variance Diagnosis**: auto-identifies categories spiking >30% and attributes the jump to top merchant purchases.
- **Android Home Screen Glance App Widgets**:
  - `PaydayPacingWidget` (4×2): live display of current liquid balance (`Cash + Bank`), countdown days until next payday, and safe daily burn rate.
  - `QuickAddWidget` (2×1): displays today's spending total and provides instant one-tap entry into `AddTransactionScreen`.
  - Reactive sync powered by `WidgetUpdateHelper` for immediate updates on transaction entry.
- **Multi-Currency Platform & Dedicated Travel Mode**:
  - Native multi-currency engine supporting JOD, USD, AED, SAR, EUR, and GBP with offline rate tables and reciprocal conversions.
  - New `currency_exchanges` table for tracking real-world conversions between accounts.
  - Dedicated `trips` table with budget pacing, trip date tracking, and vacation-specific spend isolation.
- **Market-Differentiating & Islamic Finance Modules**:
  - **Item Price History & Inflation Tracker**: logs unit price points across split receipts (`item_price_history`), displaying price delta chips on recurring items.
  - **Virtual Sadaqah Jar (حصّالة الصدقة)**: optional micro-charity rounding up daily expenses to nearest integer, accumulating change with an automated Friday morning reminder.
  - **Financial Runway & Emergency Stress-Tester**: computes liquid survival duration in months (`(Cash + Bank + Vault) / Essential Monthly Burn`).
  - **Islamic Murabaha & Loan Simulator**: computes bank profit rates, principal repayment, and installment schedules for Islamic financing, with direct import into Configured Loans.
  - **Zakah Auto-Sync & Hawl Lunar Tracker**: calculates eligible assets across liquid cash, bank accounts, and gold grams against dynamic Nisab thresholds.
- **Freemium Monetization, 90-Day Local Pro Trial & Owner VIP Bypass**:
  - 3-tier structure (`FREE`, `PRO`, `PRO_PLUS`) with rich feature matrix in `SubscriptionScreen`.
  - Automatic 90-day device trial starting from first launch with zero login or credit card required.
  - **Secret Owner VIP Bypass**: tap the Crown Hero icon **5 times** in `SubscriptionScreen` to toggle permanent Lifetime VIP access.
- **Bank SMS Ingestion & Background Auto-Deductions (Room Schema V21)**:
  - Database updated to version 21 with new `pending_sms_transactions` table and `MIGRATION_20_21`.
  - Regional Bank SMS parser (`BankSmsParser`) for Jordan & GCC banks (Arab Bank, Etihad, JKB, Cairo Amman, Al Rajhi, Emirates NBD, ADCB, FAB).
  - Unreviewed Bank Transactions review card on `OverviewScreen` with one-tap confirm/dismiss.
  - "Paste Bank SMS" auto-fill button in `AddTransactionScreen`.
  - Daily WorkManager worker (`AutoDeductRecurringWorker`) automatically posting due recurring expenses with system confirmation notifications.
- **Notification Management Overhaul**:
  - Added **Clear All Active Notifications** button in `AlertsScreen` and `AppTopBar` with safety confirmation dialog.
  - Added **Sticky / Ongoing Foreground Notifications** preferences in `NotificationSettingsScreen` (pinned Prayer times, 9 PM daily expense reminder, budget exceeded warnings, loan dues, and salary notifications) preventing accidental swipe dismissals.
- **Smart Financial Insights Pacing & Vault/Wallet Isolation Fix**:
  - **Liquid Balance Grounding**: Resolved false "Deficit Alert with 105% Budget Consumed" by grounding the pacing baseline against the user's actual liquid funds (`totalAvailable = cashBal + bankBal`, e.g. ~500 JOD) when current cycle income has not yet been logged or when previous cycle savings exist.
  - **Strict Vault & Wallet Isolation**: Excluded pocket wallet and vault (deposit) funds from artificially shrinking the spendable budget baseline. Payments from vault (`AccountType.DEPOSIT`) and pocket wallet (`AccountType.WALLET`) are strictly excluded from monthly operational expenses, keeping the AI insight accurately pacing ~21% consumed rather than false deficit spikes.
- **Yearly Transaction History Month Filtering & Category/Subcategory Isolation**:
  - Added dynamic Month filtering dropdown on `HistoryScreen` when reviewing Annual history (`selectedPeriod == HistoryPeriod.YEAR`), alongside full integration into `TransactionFilterBottomSheet`.
  - When filtering by a specific month (e.g. October 2026), the Category dropdown, Subcategory dropdown, and active transaction sections immediately recalculate to display the exact expenses, subcategory breakdowns, and transactions for that specific month only. One-tap 'X' button restores full-year inspection.
  - **Descending Chronological Ordering**: Month options in the filter dropdown and bottom sheet chips are sorted descending (December down to January in Calendar mode; most recent cycle first in Salary mode), putting the latest months at the top.
- **Statistics Comparisons Redesign (Zero Ellipsis Architecture)**:
  - Eliminated all truncation and ugly ellipsis (`...`) across category names, subcategory titles, merchant driver insights, and variance alerts in `SubcategoryComparisonCard`, `SubcategoryDrillDownBottomSheet`, and `StatisticsScreen`.
  - Re-architected subcategory waterfall items into modern, multi-tiered cards:
    - *Tier 1*: Subcategory title (wrapping naturally up to 2 lines) + transaction count badge on left; current spend + delta percentage pill + drill-down chevron on right.
    - *Tier 2*: Clean comparison sub-row displaying `Previous: JOD XX.XX` alongside explicit dollar difference (`+$YY.YY difference`).
    - *Tier 3*: Dual proportional comparison bars labeled `Current` vs `Previous`.
    - *Tier 4*: Full-width variance diagnosis alert banner wrapping cleanly without text clipping.
  - Extracted category spike driver insights (e.g. `Top: Carrefour (+JOD 45.00)`) to dedicated full-width warning pills beneath headers.
  - Updated `MonthlyComparisonCard` with flexible weighted columns and tabular numerals for zero clipping.
- **Feature Transparency & Smart Financial Insights Status Guide**:
  - Integrated a dedicated, interactive **Spending Pacing Status Guide** into `FinancialInsightsInfoDialog`:
    - Full mathematical breakdown of all 5 Pacing Statuses (`SUPER_SAVER`, `OPTIMAL`, `MODERATE_BURN`, `HIGH_BURN`, `DEFICIT_CRITICAL`), their velocity ratios, conditions, and actionable advice.
    - Dynamically highlights user's current active status with real-time velocity metrics.
    - Explains baseline liquid budget grounding, Vault/Wallet exclusion, Safe Daily Spend formula, and early-cycle damping (Days 1–5).
  - Expanded in-app **App Guide & Walkthrough** (`OnboardingScreen`) into an 8-module comprehensive educational tour:
    - **Page 1: Accounts & Safe Vaults**: Pocket cash separation, deposit vault protection, and seamless multi-account transfers.
    - **Page 2: Smart Financial Insights**: Proactive burn rate velocity, 5-status pacing engine, dynamic safe daily spend, and early-cycle damping.
    - **Page 3: Deep Comparisons & Analytics**: Day-normalized comparisons, zero-ellipsis waterfall trees, annual history month filter, and spike merchant diagnosis.
    - **Page 4: Split Receipts & Debts**: Multi-item single receipt splitting, contact debtor attribution, and Islamic Murabaha loan simulation.
    - **Page 5: Bank SMS & Automated Bills**: Regional bank SMS parsing, WorkManager background auto-deductions, and sticky foreground alerts.
    - **Page 6: Travel Mode & Multi-Currency**: 6 native currencies, offline exchange ledger, and dedicated holiday trip budgets.
    - **Page 7: Islamic Finance & Sadaqah Jar**: Virtual Sadaqah spare-change round-up, Friday reminder, and lunar Zakah & Nisab calculator.
    - **Page 8: Glance Widgets & Privacy**: 4×2 Payday Pacing widget, 2×1 Quick-Add widget, and 100% offline biometric privacy.
    - Added dedicated **Feature Highlight Cards**, **Actionable Pro-Tip Banners**, Step Counter pills (`Step X of 8`), and bidirectional Back/Next navigation.
  - Full Arabic and English localization for all new guide strings.
- **Split Transaction Amount Visibility & Real-Time Sync**:
  - Resolved user-reported issue where activating "Split Items" mode hid the main transaction amount field and failed to display the split item amounts clearly.
  - **Always-Visible Amount Input**: The main amount input is permanently visible and labeled `Total Receipt Amount (${currency})` when split mode is active, retaining full inline arithmetic calculations.
  - **Live Sync Total with Splits**: Added an interactive chip displaying the real-time split sum (`≈ $XX.XX JOD (Sync from splits)`). If the user adds split items without entering a total receipt amount, saving automatically derives the total from the split sum without blocking form validation.
  - **Split Item Header Amount Badges**: Each split card now features a prominent formatted amount badge in its header (`CurrencyUtils.formatCurrency` with tabular figures) and an explicit `Amount (${currency})` input field.
  - **Atomic Remainder Allocation**: Upgraded "+ Add Split Item" and "Fill Remainder" to atomically prefill unallocated amounts, resolving race conditions.
- **Form Keyboard Focus Flow & Subcategory Clear Action**:
  - **Direct Focus Progression**: Configured `KeyboardActions(onNext)` and `FocusRequester` chains so clicking "Next" from Subcategory proceeds directly to Amount, and from Amount proceeds to Description, skipping read-only dropdowns (Currency/Category) to prevent unexpected keyboard closure.
  - **Subcategory Clear 'X' Button**: Added an inline clear button (`Icons.Outlined.Close`) in the Subcategory text field when text is present, allowing one-tap clearing of custom subcategory inputs.
- **Dual-Period Subcategory Drill-Down & Comparison Inspection**:
  - **Multi-Month Comparison Drill-Down**: Upgraded `SubcategoryDrillDownBottomSheet` to support viewing both Base (Current) and Compare (Previous) period transactions and metrics with interactive period selector chips.
  - **Targeted Progress Bar Interaction**: Tapping the "Current" or "Previous" comparison bars or the difference row in `SubcategoryComparisonCard` opens the bottom sheet pre-focused on that specific month's transaction records.
- **Category & Subcategory Exclusion Filtering in Transaction History**:
  - Added dedicated **Exclude Categories (Hide)** and **Exclude Subcategories (Hide)** multi-select filters inside `TransactionFilterBottomSheet`.
  - When exclusions are active, an interactive banner appears at the top of `HistoryScreen` displaying active exclusion chips with one-tap removal and a "Clear All" button.
  - Excluded categories and subcategories are skipped in `HistoryGrouping` across parent expenses and multi-item transaction splits.

---

## Version: Feature Expansion Phase 13 — Overview Hero Asset Distribution & Wallet Proportionality (October 2026)

### Highlights
- **Overview Hero Asset Distribution & Wallet Separation**:
  - Resolved user-reported issue where the Bank ratio / percentage in the Overview hero header card appeared to absorb or include the Wallet balance (previously showing 100% Bank when Cash was 0%, even if significant funds were held in Wallet).
  - Updated `MonthSummaryUiState` and `OverviewViewModel` to compute and expose `cumulativeWalletBalance` alongside liquid Cash and Bank balances.
  - Upgraded `HeroBalanceCard` in `OverviewScreen`:
    - **Liquid Available Balance Preserved**: The primary display figure strictly reflects spendable liquid cash (`Cash + Bank`), completely excluding funds allocated to Wallet.
    - **Wallet Indicator**: Added dedicated wallet indicator badge in the card header displaying `${CurrencyUtils.formatCurrency(safeWallet)}` when wallet funds are present.
    - **3-Way Proportional Asset Distribution Bar**: Segmented bar dynamically accommodates **Cash (Green/Primary)**, **Bank (Blue/Secondary)**, and **Wallet (Purple `Color(0xFF7E57C2)`)**, accurately dividing proportional weights by `Cash + Bank + Wallet`.
    - **Clear Multi-Asset Legend**: Bottom legend row renders independent percentages (`Cash: X%`, `Bank: Y%`, `Wallet: Z%`), ensuring Bank percentage never artificially captures 100% when wallet reserves exist.
  - Added unit test `testHeroAssetDistribution_withCumulativeWallet` in `MonthSummaryRemainingTest` verifying exact mathematical proportionality.

---

## Version: Feature Expansion Phase 12 — GPS Elevation Inheritance & Maghrib Prayer Calibration (October 2026)

### Highlights
- **GPS Elevation Inheritance & Calibration**:
  - Fixed 5–6 minute Maghrib discrepancy caused when GPS/device location detection was active: previously, `CityLocation` created from detected GPS locations defaulted `elevationMeters` to `0.0`, computing prayer times at sea-level horizon instead of the user's actual altitude.
  - Added `elevationMeters` to `DeviceLocationInfo` in `LocationHelper`: now checks `location.altitude` if available (> 0), or falls back to `nearestPresetCity.elevationMeters`.
  - Updated `PrayerQiblahViewModel.loadPreferencesAndLocation` and `onGpsLocationDetected` to pass and preserve resolved elevation in `CityLocation`.
  - Updated `PrayerQiblahScreen` permission callback and GPS refresh button to supply `elevationMeters`.
- **Jordan Ministry of Awqaf Official Calibration**:
  - Calibrated reference elevation for Amman in `PRESET_CITIES` to 1000m (matching the official reference altitude for the King Hussein Mosque / Dabouq baseline used by the Ministry of Awqaf).
  - Added `maghribOffsetMinutes` to `PrayerCalculationMethod` with a 1-minute safety margin for `JORDAN`, matching the official Awqaf calendar (Fajr 05:13, Dhuhr 12:24, Asr 15:43, Maghrib 18:19, Isha 19:34 on October 8, 2026).
  - Added `prayerSavedElevationKey` to `UserPreferences` and included in full JSON device backup/restore.

---

## Version: Feature Expansion Phase 11 — Complete App Backup & Device Migration (JSON), Debt Partial Payments & History, Wallet Balance Correction, and Elevation-Calibrated Prayer Engine (October 2026)

### Highlights
- **Complete App Backup & Device Migration (Full JSON)**:
  - Created `FullBackupManager` supporting comprehensive JSON export and atomic restore of 100% of the application state.
  - Backs up all Room database entities across 9 tables: Categories, Subcategories, Budgets, Configured Loans, Recurring Transactions, Transactions, Transaction Splits, Monthly Loan Payments, and App Alerts.
  - Exports and restores all user configurations and preferences (`UserPreferences` / DataStore / SharedPreferences) including selected currency, theme mode, language, 12h/24h time format, account opening balances, alert master switches, prayer methods, notification preferences, and backup timestamps.
  - Strict Foreign Key order management: atomic deletion (`splits` -> `transactions` -> `payments` -> `budgets` -> `subcategories` -> `recurring` -> `loans` -> `categories` -> `alerts`) and insertion (`categories` -> `subcategories` -> `budgets` -> `loans` -> `recurring` -> `transactions` -> `splits` -> `payments` -> `alerts`) inside `AppDatabase.withTransaction`.
  - Accessible UI in `SettingsScreen`: dedicated **"Complete App Backup (Transfer to Another Device)"** card with system file picker (`CreateDocument` / `OpenDocument`), destructive confirmation dialog, and granular toast/snackbar reporting exact item counts restored.
- **Enhanced CSV Import & Export**:
  - Upgraded `CsvImporter` to parse `debtType`, `isDebtSettled`, `recurringId`, and `receiptImagePath` fields from CSV rows if present.
- **Debts & Loans Modernization (Partial Payments & Transaction History)**:
  - Added support for partial and full debt repayments with progress tracking (`x/y` paid).
  - Automatically records payment transactions in history with type-aware linking (`EXPENSE` for debts you owe, `INCOME` for debts owed to you).
- **Wallet Balance Fix**:
  - Corrected balance accounting in `WalletCalculator` and `WalletViewModel` to ensure held wallet balances correctly display positive funds without inverted signs.
- **Elevation Horizon Dip Correction in Solar Prayer Calculations**:
  - Incorporated astronomical elevation horizon dip ($\text{dip} = 0.0347^\circ \times \sqrt{h}$) into `PrayerTimesCalculator.calculateDaySchedule`.
  - Fixed discrepancy where Maghrib was calculated ~4 minutes early in high-elevation locations like Amman (~780m above sea level), achieving exact minute alignment with official Ministry of Awqaf and TimesPrayer schedules.
- **Overview Available Balance Refinement**:
  - Confirmed and verified that the Total Available Balance in the Overview header (`HeroBalanceCard`) strictly represents liquid available funds (`Cash + Bank`), excluding amounts reserved or moved into the Wallet (`WALLET_MOVE`).
  - Updated `OverviewViewModel` reactive state flow to re-emit immediately whenever transaction contents change.
  - Replaced hardcoded currency badges in Overview with dynamic `CurrencyUtils.activeCurrencyCode`.
  - Updated `OverviewViewModel` reactive state flow to re-emit immediately whenever transaction contents change.
  - Replaced hardcoded currency badges in Overview with dynamic `CurrencyUtils.activeCurrencyCode`.
- **Test Notification Cleanup**:
  - Removed "Send Test Notification" UI button from `NotificationSettingsScreen`.
  - Cleaned up obsolete test notification dispatch methods from ViewModels, `NotificationHelper`, and localized string resources.

---

## Version: Feature Expansion Phase 10 — 12H/24H Time Format, App Icon Notifications, High-Precision Solar Prayer Engine, Expanded Global Cities & Financial Insights Info Fix (October 2026)

### Highlights
- **Financial Insights Card Info Icon & Responsive Layout**:
  - Restructured `FinancialInsightsCard` header row to guarantee the Info `IconButton` is always rendered, accessible, and never pushed off-screen or clipped by long titles on compact screens.
  - Title and period subtitle are constrained with `Modifier.weight(1f)` and `TextOverflow.Ellipsis`.
  - Positioned the Info icon (`Icons.Outlined.Info`) in the right-hand action cluster adjacent to the Status Pill with an accessible 36dp touch target.
  - Tapping opens the interactive `FinancialInsightsInfoDialog` with detailed visual breakdowns for spending velocity, daily safe allowance, early cycle damping, and projected month-end surplus/deficit.
  - Subtitle now displays the custom cycle label if configured (e.g. "Salary Cycle • Day 12/30") or falls back to "Day X of Y • Z days left".
- **12-Hour vs 24-Hour Time Format Configuration**:
  - Added user toggle in `SettingsScreen` under General settings to choose between 12-hour format (`hh:mm a` e.g. `02:30 PM`) and 24-hour format (`HH:mm` e.g. `14:30`).
  - Preference persisted via DataStore in `UserPreferences.timeFormat12H` (default: 12-hour).
  - Applied dynamically across the app including the transaction time picker in `AddTransactionScreen` and the prayer timetable on `PrayerQiblahScreen`.
  - Fully localized in English and Arabic with responsive preview chips.
- **Application Launcher Icon in Notifications**:
  - Replaced generic Android dialog icons in `NotificationHelper` with the official app launcher icon (`R.mipmap.ic_launcher`) for recurring expense reminders, salary notifications, and prayer alert notifications.
- **High-Precision Solar Prayer Engine Calibration (TimesPrayer Amman)**:
  - Upgraded solar calculation equations in `PrayerTimesCalculator` to Jean Meeus / NOAA high-precision standard solar coordinates.
  - Added elevation horizon dip correction ($\text{dip} = 0.0347^\circ \times \sqrt{h}$) calibrated to Amman's elevation (~800m), eliminating the 5-minute Maghrib and Isha discrepancy and precisely matching official times from `timesprayer.com/en/prayer-times-in-amman.html` (Fajr 5:10, Sunrise 6:27, Dhuhr 12:25, Asr 15:47, Maghrib 18:23, Isha 19:40 for Oct 3, 2026).
- **Expanded Global Cities & Countries in City Picker**:
  - Enriched the offline city catalog with comprehensive city lists across:
    - **Austria (Namsa)**: Vienna, Graz, Linz, Salzburg, Innsbruck, Klagenfurt, Villach, Wels.
    - **Philippines**: Manila, Quezon City, Davao City, Caloocan, Cebu City, Zamboanga, Taguig, Antipolo, Pasig, Cagayan de Oro, Iloilo City, General Santos.
    - **Malaysia**: Kuala Lumpur, George Town, Johor Bahru, Ipoh, Shah Alam, Melaka, Kota Kinabalu, Kuching, Petaling Jaya, Alor Setar.
    - **Europe**: Germany, France, United Kingdom, Italy, Spain, Netherlands, Switzerland, Sweden, Norway, Denmark, Poland, Belgium, Greece, Ireland, Portugal, Czech Republic, Romania, Hungary.
    - **Middle East & North Africa**: Jordan, Saudi Arabia, UAE, Egypt, Palestine, Turkey, Qatar, Kuwait, Oman, Bahrain, Morocco, Algeria, Tunisia, Lebanon, Iraq.
  - Searchable country and city picker bottom sheet with instant filtering by English or Arabic name.

---

## Version: Feature Expansion Phase 9 — Split Subcategory Attribution, Financial Pacing Fixes, Subcategory Stats Comparison, Real-Time Sensor Qiblah Compass & Multi-Method Prayer Calculation (October 2026)

### Highlights
- **Split Subcategory Breakdown & History Display**:
  - Solved split expense amounts collapsing into "Others": `subCategorySpendMap` now parses all `TransactionSplit` items, accurately mapping each split amount to its designated subcategory (e.g. Shopping -> Grocery 5.00 JOD, Sweets 7.00 JOD).
  - Enriched transaction items in `HistoryScreen` to display individual subcategory badges with exact split amounts (`Grocery 5.00 JOD • Sweets 7.00 JOD`) alongside debtor attribution chips.
- **Financial Insights Wallet Calculation & Salary Cycle Anchor Fix**:
  - **Wallet Reserved Balance**: Fixed calculation in `FinancialInsightsCard` where `totalWallet` was previously added to `totalExpense`, creating an artificial expense spike. Wallet funds are now passed as `walletReserved` and subtracted from `baselineBudget = max(0.0, totalIncome - walletReserved)` in `SpendingPacingCalculator`.
  - **Salary Cycle Period Boundary**: Fixed `PeriodCalculator` where cycles without a future salary anchor previously truncated the period end date to today, creating a false "1 day remaining" warning for a salary received 8 days prior. Natural end now extends a full month minus one day from the salary anchor.
- **Statistics Screen Subcategory Comparison & 3-Month Trends**:
  - Added interactive `SubcategoryComparisonCard` on `StatisticsScreen` below the category pie chart.
  - **Within-Period Breakdown**: Category selector dropdown displaying all subcategories with spent amounts and visual percentage progress bars.
  - **Cross-Month Trend (3-Month Comparative Table)**: Analyzes subcategory expenses across current month, previous month, and 2 months ago, displaying tabular month-over-month (MoM) delta percentage badges (+/- %).
- **Real-Time Sensor-Driven Qiblah Compass (`PrayerQiblahScreen`)**:
  - Built `CompassSensorManager` using `Sensor.TYPE_ROTATION_VECTOR` with seamless fallback to `TYPE_ACCELEROMETER` + `TYPE_MAGNETIC_FIELD`, featuring shortest-circular-path exponential smoothing for responsive and jitter-free dial rotation.
  - Interactive compass dial rotating by `-azimuth` so True North aligns with physical room North.
  - Kaaba needle pointing to Mecca relative to device orientation with golden/emerald spearhead and Kaaba emblem.
  - **Alignment State**: Outer ring glows with an animated emerald green pulse (`#10B981`) and triggers tactile haptic feedback when the user points their phone within ±3.5° of Al-Kaaba.
  - Real-time turn guidance: displays "Facing Al-Kaaba (Qiblah)!" or "Turn phone right/left by X°" with directional navigation arrows.
  - Device tilt warning (advising user to hold phone flat) and sensor accuracy badge with figure-8 calibration hint.
- **12 International Prayer Calculation Methods & Auto-Detection**:
  - Added `PrayerCalculationMethod` supporting 12 global calculation standards:
    - Jordan (General Iftaa' Department - 18.0° / 18.0°)
    - Umm al-Qura (Makkah, Saudi Arabia - 18.5° / 90 min)
    - Egyptian General Authority of Survey (19.5° / 17.5°)
    - Diyanet İşleri Başkanlığı (Turkey - 18.0° / 17.0°)
    - University of Islamic Sciences (Karachi - 18.0° / 18.0°)
    - Islamic Society of North America (ISNA - 15.0° / 15.0°)
    - Muslim World League (MWL - 18.0° / 17.0°)
    - Dubai UAE Islamic Affairs (18.2° / 18.2°)
    - Kuwait Ministry of Awqaf (18.0° / 17.5°)
    - Qatar Ministry of Awqaf (18.0° / 90 min)
    - MUIS (Singapore / Malaysia / Indonesia - 20.0° / 18.0°)
    - Institute of Geophysics (Tehran - 17.7° / 14.0°)
  - Automatic detection based on device country code with manual override dialog.
- **Salah Reminders & Overview Quick GPS Sync**:
  - Created `PrayerReminderReceiver` and updated `AlarmScheduler` with `CHANNEL_PRAYER` notification channel and per-prayer alarm scheduling.
  - Individual notification bell toggles for Fajr, Dhuhr, Asr, Maghrib, and Isha.
  - Added GPS Location Sync button to the top bar of `OverviewScreen`, detecting user location on demand and presenting immediate feedback via `SnackbarHost`.

---

## Version: Feature Expansion Phase 8 — Multi-Split Transactions, AI Financial Intelligence, Offline Islamic Finance & Persistent Budgets (October 2026)

### Highlights
- **Multi-Item Split Transactions & Debtor Allocations (Room v17)**:
  - Users can divide any expense into multiple sub-items across different subcategories and individual debtors.
  - Interactive split editor in `AddTransactionScreen` featuring real-time remaining balance calculations, quick auto-fill buttons, and per-split debtor assignment (`LENT`).
  - Added `transaction_splits` table and `TransactionSplitDao` with foreign-key cascade deletion.
- **Offline Receipt Photo Capture & Interactive Pinch-to-Zoom Viewer**:
  - Added camera photo capture via `ActivityResultContracts.TakePicture()` alongside the existing system PhotoPicker.
  - Interactive **Image Source Bottom Sheet** allowing users to choose between capturing a photo with their camera or selecting an existing image from their gallery.
  - **Automatic EXIF Orientation Correction**: Solved vertical photos appearing horizontally by reading EXIF metadata (`ExifInterface.TAG_ORIENTATION`) directly from camera/gallery streams and rotating the bitmap upright before saving to disk.
  - Added `ZoomableImageDialog` with finger pinch-to-zoom (up to 5x), pan gestures bounded to viewport, double-tap toggle, a 90° manual rotation button (`RotateRight`), and zoom percentage readout.
  - Tapping attached receipts in `TransactionDetailBottomSheet` or `ReceiptAttachmentSection` opens the full-screen zoomable viewer.
- **Centralized Runtime Permission Architecture & Rationale UI**:
  - Implemented `PermissionHelper` managing `CAMERA`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `POST_NOTIFICATIONS` (Android 13+), and `SCHEDULE_EXACT_ALARM` (Android 12+).
  - Built `PermissionRationaleDialog` adhering to UI/UX Pro Max guidelines with visible hierarchy, clear explanations, and direct navigation to system App Settings when permanently denied.
  - Integrated across `ReceiptAttachmentSection` (Camera), `SettingsScreen` (Location), `PrayerQiblahScreen` (Location), `NotificationSettingsScreen` (Notifications), and `MainActivity`.
- **Split Transaction UI Enhancements**:
  - In `AddTransactionScreen`, the main subcategory input is automatically hidden when Split Mode is active, preventing confusion since each split item designates its own subcategory.
  - Replaced single-row subcategory chips with responsive multi-line `FlowRow` in each split item, allowing all subcategories to be visible with checkmark selection indicators.
- **AI Spending Intelligence & Interactive Info Dialog**:
  - `SpendingPacingCalculator` calculates cycle-aware velocity (`% Budget Spent ÷ % Time Elapsed`), daily burn rates, and safe daily allowances (`Remaining Budget ÷ Days Left`).
  - Implemented early-cycle damping recognizing that upfront lump-sum payments (e.g. rent or bills on days 1–5) are normal, preventing unrealistic linear multipliers.
  - Added an interactive Info (`i`) button on `FinancialInsightsCard` opening `FinancialInsightsInfoDialog` explaining the financial cycle, burn rate, safe spend, and projected outcomes in plain English and Arabic.
- **Gamified Financial Health Score**:
  - `FinancialHealthScoreCard` dynamically scores financial performance (0 to 100) across savings ratio, budget adherence, and debt load.
  - Features gamified tiers (*Financial Novice*, *Budget Builder*, *Wealth Strategist*, *Financial Master*) with expandable actionable financial tips.
- **Offline Islamic Finance & Location Intelligence**:
  - **Zakah Calculator (`ZakahCalculatorScreen`)**: Computes exact 2.5% Zakah obligation with live gold Nisab threshold comparisons (85 grams of gold).
  - **Offline Prayer Times & Qiblah Compass (`PrayerQiblahScreen`)**: Pure mathematical astronomical solar calculations (`PrayerTimesCalculator`) showing 5 daily prayer schedules with live countdowns and a sensor-driven Kaaba compass.
  - **Location Auto-Detection (`LocationHelper`)**: Requests runtime permissions (`ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`), performs reverse geocoding with fallback to nearest preset cities, and automatically selects the local currency.
- **Persistent Category Budgets & Categories Screen Redesign**:
  - Solved budget disappearance on month rollover: `BudgetProgressCalculator` now falls back to the latest configured category budget limit if no entry exists for the exact period boundary.
  - Redesigned `CategoriesScreen` with Segmented tabs (**Categories** vs **Monthly Budgets**), clean modal dialogs, and usage-based sorting from most used to least used.
  - Prominent `CategoryBudgetsCard` permanently displayed on `OverviewScreen`.
- **Global Currency Support & Settings Organization**:
  - Expanded `CurrencyUtils` to support Arab nations (IQD, LBP, SYP, ILS, LYD, TND, DZD, MAD, YER, SDG), Turkey (TRY), and European/Global currencies (EUR, GBP, CHF, SEK, NOK, DKK, PLN, CAD, AUD, JPY, CNY, INR, PKR, MYR, SGD).
  - Cleanly organized `SettingsScreen` into 5 logical cards and decoupled all alert toggles into a dedicated `NotificationSettingsScreen`.

---

## Version: Feature Expansion Phase 7 - Type-Safe Navigation, Performance Architecture & Test Hardening (September 2026)

### Highlights
- **Type-Safe Compose Navigation via `kotlinx.serialization`**:
  - Replaced legacy string-based route constants with strongly typed `@Serializable` destinations in `AppDestinations.kt`.
  - Type-safe bottom tab destinations: `Overview`, `History`, `Statistics`, `More`.
  - Type-safe push destinations: `Transfer`, `Wallet`, `Loans`, `Alerts`, `Debts`, `Recurring`, `Categories`, `Settings`, `DatabaseBrowser`, `Onboarding`.
  - Parameterized destination data classes: `AddTransaction(transactionId, recurringId)`, `EditTransfer(transactionId)`, and `EditWallet(transactionId)`.
  - Full compile-time argument verification; zero string parsing or bundle casting errors.
- **Thread-Safe & Concurrency-Safe Date Engine (`DateUtils`)**:
  - Completely migrated internal formatting and parsing from legacy `SimpleDateFormat` (which is not thread-safe across coroutines) to modern `java.time.format.DateTimeFormatter`, `LocalDate`, and `LocalDateTime`.
  - Enhanced ISO date-time parsing with hierarchical fallback ensuring exact hour/minute/second preservation.
  - Corrected Saturday start-of-week calculation with calendar alignment.
- **Overview Recomposition & Performance Optimization**:
  - Converted `monthSummary` in `OverviewViewModel` into a hot, reactive `StateFlow` leveraging `combine` and `flatMapLatest`.
  - Removed UI-layer synchronous data calculation inside `LaunchedEffect(allTransactions)`, preventing frame drops and redundant background recomputations.
- **Comprehensive Test Suite & CI Hardening**:
  - **Unit Tests (`app/src/test`)**: Added `AppDestinationsTest` validating JSON serialization and deserialization of all route contracts and parameter defaults. Extended `CoreUtilsTest` to thoroughly cover monthly/yearly boundary calculations, month keys, and thread-safe date parsing.
  - **Instrumented Tests (`app/src/androidTest`)**: Added `AppDatabaseInstrumentedTest` testing in-memory Room database lifecycle, entity persistence, and `CategoryDao` queries. Added `ComposeUiInstrumentedTest` testing Compose theme rendering and UI node display.
  - All unit tests verified passing (`./gradlew testDebugUnitTest`).

---

## Version: Feature Expansion Phase 6 - UI/UX Pro Max, Stretch Features & Resilience (September 2026)

### Highlights
- **Crash Resolution & Key Uniqueness in Lists**:
  - Fixed `java.lang.IllegalArgumentException: Key was already used` in `LoansScreen` and `DebtsScreen` by introducing distinct string key namespaces (`"monthly_$id"` vs `"configured_$id"`, `"debt_rollover_$id"`).
  - Enforced `.distinctBy { it.id }` safety guards against duplicate database keys in combined lazy lists.
- **Overview Financial Summary Restructuring (Zero Truncation)**:
  - Redesigned `MonthlyFinancialSummaryCard` to eliminate text clipping on compact screens.
  - Divided metrics into a spacious top 3-column row for **Income**, **Expense**, and **Wallet** (dynamically hidden when 0.000).
  - Promoted **Net Remaining Income** into a dedicated full-width card with dynamic surplus/deficit subtitle (`net_surplus_label` / `net_deficit_label`), trending vector indicators, and high visual contrast.
  - Formatted all financial labels with soft wrapping and tabular numeric values (`font-variant-numeric: tabular-nums`).
- **Categories & Budgets Cleanup**:
  - Purged internal system types (`TRANSFER` and `WALLET_MOVE`) from category management; categories are strictly scoped to `EXPENSE` and `INCOME`.
  - Redesigned `CategoryRow` to UI/UX Pro Max standards with rounded surface elevation, circular colored iconography, clear typography hierarchy, and explicit accessible action buttons (`Savings` for budget, `Edit`, and `Delete`).
- **Notifications & Empty State Centering**:
  - Centered empty state titles and descriptive copy in `AlertsScreen` and `LoansScreen` with `TextAlign.Center` and proper horizontal padding for consistent visual rhythm.
- **Full Stretch Features Implementation**:
  - **Interactive 3-Step Onboarding Walkthrough**:
    - `OnboardingScreen` featuring a responsive `HorizontalPager`, vector illustrations, animated indicator pills, tactile feedback, and direct persistence via `UserPreferences.onboardingCompleted`.
    - Integrated into initial app launch and launchable on-demand via the *App Guide & Walkthrough* tile in `MoreScreen`.
  - **Tactile Haptic Feedback**:
    - Integrated `HapticFeedbackType.LongPress` feedback into swipe-to-delete in transaction lists and successful transaction creation.
  - **Monthly Comparison & Delta Analytics**:
    - Added `MonthlyComparisonCard` in `StatisticsScreen` comparing Current Month vs Previous Month with absolute difference, percentage badge, and 3-month average benchmark.
- **Export & Import Automated Testing**:
  - Added unit test suite `StyledExcelExporterTest` validating HTML table and styling structure.
  - Added unit test suite `CsvImporterTest` testing validation, header checks, and empty dataset edge cases.
- **Full Localization Parity**:
  - Updated English and Arabic resource strings for onboarding, comparison analytics, and net summary labels.

---

## Version: Feature Expansion Phase 5 (September 2026)

### Highlights
- **Daily 9:00 PM Expense Reminder (Dual Engine: AlarmManager + WorkManager)**:
  - Intelligently checks if any expense was logged today before notifying; skips if user already logged expenses or was already reminded.
  - **AlarmManager Engine**: Uses `setExactAndAllowWhileIdle()` when exact alarm permission is granted.
  - **Graceful Inexact Fallback & Doze Mode Handling**: When `SCHEDULE_EXACT_ALARM` is denied or restricted (Android 13/14+), seamlessly falls back to `setAndAllowWhileIdle()`. In standard standby, alerts fire within ~5–15 minutes; during deep battery Doze mode, notifications fire at the OS maintenance window (15m to 2+ hours).
  - **WorkManager Secondary Guard**: `DailyExpenseReminderWorker` operates as a concurrent failsafe against aggressive OEM background task killers.
  - Android 13/14 runtime permission flow (`POST_NOTIFICATIONS`) integrated into startup.
- **Category Budget Limits & In-App Alerts**:
  - Live budget threshold evaluation during transaction recording with in-app banner warnings at 85% and 100% capacity.
  - Persistent alert history in Room database (`app_alerts` table) with dismissed status tracking (`isDismissed`).
  - System tray notification automatically triggered if a newly added expense breaches or reaches category limits.
- **Universal Top Bar with Unread Alert Badge (`AppTopBar`)**:
  - Replaces disparate screen headers with a unified top app bar.
  - Includes a real-time reactive notification bell showing unread badge count, directly navigating to the new `AlertsScreen`.
- **Debt Tracking & Directional Separation**:
  - Clarified model: **Expense + Debt** = money lent to someone (debtor owes user); **Income + Debt** = repayment to user OR borrowed debt from someone.
  - Dedicated `DebtsScreen` with outstanding balances, debtor filter chips, settlement dialogs, and month rollover support.
- **Configured Recurring Loans & Preserved Salary**:
  - `ConfiguredLoan` and `MonthlyLoanPayment` entities for recurring liabilities (car, mortgage, personal loans).
  - Once-per-day prompt bottom sheet (`LoanReminderBottomSheet`) on month rollover / salary arrival.
  - Preserves base salary from double-deduction while maintaining clean accounting records.
- **"More" Hub Navigation Tab**:
  - 4th bottom navigation tab consolidating Loans, Debts, Categories, Database Browser, and Settings into a unified launchpad.
- **Optional Time Picker in Transaction Creation**:
  - Material 3 time picker adjacent to date picker in `AddTransactionScreen` for exact timestamp logging.
- **Full Arabic & English Localization Parity**:
  - 100% parity across `values/strings.xml` and `values-ar/strings.xml` for all alerts, reminders, debt labels, and loan actions.
- **Export Template Enhancements**:
  - Updated PDF and styled Excel exporters to represent loan repayments, debt settlements, and subcategories.

### Data and Migration Changes
- Database version **13**.
- `11 -> 12`: Subcategory seed optimizations and enhancements.
- `12 -> 13`: Added `debtType` and `isDebtSettled` to `transactions`; created `configured_loans`, `monthly_loan_payments`, and `app_alerts` tables with indexes; seeded default `Loan` and `Dept` categories.

---

## Version: Feature Expansion Phase 4 (September 2026)

### Highlights
- **Usage-based Category Sorting**: Categories across dropdowns and selection pickers automatically sort by frequency of usage across all transactions.
- **Hierarchical Subcategories & "Other" Filter**:
  - Subcategories supported in Room DB (`sub_categories` table).
  - Transaction history includes an **"Other"** subcategory filter option displaying exact spending totals for unassigned transactions.
- **Advanced 3-Month Multi-Chart & Category Donut/Pie Charts**:
  - `ThreeMonthMultiChart`: Custom Compose Canvas with switchable **Grouped Bar**, **Smooth Spline Trend Line**, and **Combined** modes.
  - `CategoryPieChart`: Interactive donut chart with touch selection, center details, and month-by-month filtering tabs.
  - Horizontal chip scrolling for clutter-free navigation across statistics screens.
- **Overview Remaining Balance Clarification**:
  - Explicit breakdown for **Remaining Income** vs **Total Remaining (Cash + Bank)** vs **Carried Over from Last Month**.
  - Centered balance numbers and labels with currency ("JOD") centered under amounts.
- **Streamlined Add Transaction**:
  - Add form restricted to **Expense** and **Income** types only.
- **3-Decimal Currency Formatting with Thousands Separator**:
  - Standardized formatting to `#,##0.000 JOD` with `Double.formatCurrency()` and `Double.formatAmount()` extension functions.
- **Form Input Hardening**:
  - Enforced `singleLine = true`, decimal keyboards with sanitization (`cleanDecimalInput`), and appropriate `ImeAction.Next` / `ImeAction.Done`.
- **Transaction History Item Visual Hierarchy**:
  - Clean 3-row layout: Row 1 (description + account badge), Row 2 (category in primary/Medium + dot • + date in outline), Row 3 (subcategory + amount).
  - Redundant trash icon hidden in favor of swipe-to-delete.
- **Universal Date Formatting (`DateUtils`)**:
  - Standardized format constants (`PATTERN_DEFAULT`, `PATTERN_FULL_DATE`, `PATTERN_ISO`, etc.), `DateUtils.format()`, `DateUtils.parse()`, and extension functions on `Date`.
- **Automated JVM Unit Test Suite**:
  - Comprehensive 28-test suite across 9 test classes covering domain calculators, grouping/filtering, overview reconciliation, and formatting.

### Data and Migration Changes
- Database version **11**.
- `10 -> 11`: Added `sub_categories` table, added `subCategoryId` column to `transactions`, and consolidated overlapping default categories.

---

## Version: Feature Expansion Phase 3 (July 2026)

### Highlights
- **Wallet (monthly pocket money)**: `WALLET` account type, `WALLET_MOVE` transactions, dedicated Wallet screen, salary-month scoping, closed-period read-only guards.
- **History UI redesign**: Three tabs — **Overview**, **Transactions**, **Filters** — to reduce clutter; swipe-left-to-delete on transaction rows.
- **Sub-description** on income/expense (optional detail line shown under main description in history).
- **Arabic / English** language toggle in Settings (app restarts to apply locale; RTL supported).
- **Statistics**: Third chart bar for **Wallet** balance per period.
- **Database browser**: View all Room tables, column types, row values, and per-column filters (Settings).
- **Import / export**:
  - Export filter: all transactions or current salary/calendar month.
  - Export format: **CSV** (styled `.xls` spreadsheet) or **PDF** (styled report with app icon, title, colored headers/values).
  - **Import CSV** with documented format + downloadable plain import template.
- **Salary carry-forward**: Optional “bring previous balance into new month” when starting a salary period (`carriedForwardBalance`).
- **Balance clarity**: Unified month summary (activity vs money now vs cash/bank change); Add screen balances match History.
- **Navigation fix**: Bottom **Add** tab now navigates correctly to `AddTransactionScreen`.
- **Biometric app lock**: Fingerprint or device credentials required on launch/resume; lock screen on failure; toggle in Settings.

### Data and Migration Changes
- Database version **10**.
- `7 -> 8`: Additional default expense categories.
- `8 -> 9`: `carriedForwardBalance` on transactions.
- `9 -> 10`: `subDescription` on transactions.
- `6 -> 7`: Existing transactions default `accountType` to `BANK`.

### New / Updated Domain Services
- `WalletCalculator` — period wallet balance, open/closed salary period checks, year timeline summaries.
- `TransactionExportLoader`, `CsvExporter`, `CsvImporter`, `StyledExcelExporter`, `PdfTransactionExporter`.
- `DatabaseInspector` — raw table inspection via `PRAGMA table_info` + filtered queries.
- `CsvImportFormat` — canonical header, example row, required/optional column spec.
- `LocaleHelper` + `AppLanguage` — runtime locale via SharedPreferences + DataStore.
- `BiometricAuthManager` — BiometricPrompt wrapper; strong biometric + device credential.

### New Screens / ViewModels
- `WalletScreen`, `WalletViewModel`
- `DatabaseBrowserScreen`, `DatabaseBrowserViewModel`
- `BiometricGate`, `BiometricLockScreen`, `BiometricLockViewModel`

### UI/UX Updates
- Account badge (Cash/Bank) on each history transaction row.
- Month summary card: activity this month, your money now, cash & bank change, wallet this month.
- Settings: language, export format/scope, import format card, database browser entry.
- `values-ar/strings.xml` for Arabic strings on main screens.

---

## Version: Feature Expansion Phase 2

### Highlights
- Added salary-based month mode with stable anchor handling and period labeling.
- Added reimbursement workflow (owed/dept) with explicit `awaitingReimbursement` flag.
- Added transfer flow with edit support and balance validation.
- Added category budgets with period-aligned progress display.
- Added recurring salary reminders (banner + notification + worker path).
- Added settings features for opening balances and CSV export.

### Architecture Improvements
- Split monolithic transaction logic into feature-specific ViewModels:
  - `HistoryViewModel`
  - `AddEditTransactionViewModel`
  - `TransferViewModel`
  - `BudgetViewModel`
  - `SettingsViewModel`
- Introduced centralized route definitions in `AppRoutes`.
- Added one-shot UI event streams for safer Compose side-effects.
- Moved shared date utilities to `core/time/DateUtils` and removed domain -> presentation dependency.

### Data and Migration Changes
- Added migration path up to DB version 6.
- Added transaction fields for reimbursement linking and explicit owed state.
- Converted budgets to period-bound schema (`periodStart`, `periodEnd`) and used safe copy-forward migration.
- Improved recurring reminder advancement by ID lookup.

### UI/UX Updates
- Improved History summary and section behavior.
- Added owed visual treatment and filter semantics.
- Fixed categories screen scroll behavior.
- Added settings entry from history.

### Reliability Fixes
- Fixed Room migration mismatch crash on startup.
- Fixed false-positive owed marking (all expenses no longer auto-owed).
- Fixed salary period boundary handling regressions.

### Documentation
- Added full implementation and architecture guide:
  - `PROJECT_IMPLEMENTATION_AND_ARCHITECTURE_GUIDE.md`
