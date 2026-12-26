# SDE: app-wide string resources and structured alerts (2026-12-13)

Follows `insights-and-category-localization.md` and ADR-004. Builds on the uncommitted work of that session.

## Built
- **Every user-visible English literal in `presentation/`, `glance/` and notifications now comes from string resources**, in English and Arabic.
- **Per-feature string files.** Strings added in this sweep live in `res/values{,-ar}/strings_<group>.xml`, so parallel work never edits the same file:
  - `money`: Travel, Currency exchange, Deposit, Transfer;
  - `tx`: Add transaction, History, transaction sheets;
  - `stats`: Statistics, Overview, Main;
  - `islamic`: Prayer, Zakah, Murabaha, Sadaqah, financial tools;
  - `misc`: Subscription, Wallet, Loans, Debts, Recurring history.

  App-wide keys (alerts, notifications, prayer methods) stay in `strings.xml`.
- **Alerts are stored as data, not English sentences** (`domain/model/AlertContent`):
  - `title` holds a kind key such as `@budget_warning`.
  - `message` holds `|`-joined values, with the free-text name last.
  - `presentation/feature/alerts/AlertText` builds the sentence in the app language at display time, and localizes category names through `CategoryNames`.
  - Alerts saved by older versions as English sentences still display exactly as stored.
  - The DB schema and the backup format are unchanged. Only the text stored for new alerts changes.
- **ViewModels never hold a Context for messages.** They expose `@StringRes` ids or `presentation/common/MessageText`, a string id plus arguments that can nest. Enum labels became `@StringRes labelRes` or presentation-side `@Composable` mappers:
  - `HistoryPeriod.localizedLabel()`;
  - `PrayerCalculationMethod.localizedName()` and `localizedDescription()`;
  - `accountTypeLabelRes()`.
- **Notifications:** channel names, the prayer reminder (now uses the localized prayer name) and the loan "remaining of" text all come from resources.
- **Guard test `StringResourceParityTest`:**
  - `values` and `values-ar` have the same keys across all `strings*.xml` files;
  - Arabic plurals have all six quantities;
  - the placeholders match;
  - no bare `%` appears in a formatted string. Strings marked `formatted="false"` with no arguments may contain a single `%`.

- **Default texts the app saves into transactions** are stored in English but shown translated:
  - `presentation/common/StoredTexts` maps exact matches such as "Deposit Inflow", "To wallet", "Card Purchase" and "Fully Paid".
  - It also maps prefixed texts, keeping the user's part: "Loan payment: …", "Debt Repayment: …", "Partial: …".
  - `localizedStoredText()` tries `CategoryNames` first, then these texts, then shows the text as typed. Transaction rows and sheets, Deposit, Overview, Statistics, the drill-down and recurring history all use it.

## Bug fixes (2026-12-14)
- **Statistics drill-down crash** ("Key … was already used"): when one transaction had two splits in the same subcategory, both rows had the transaction id as their LazyColumn key.
  - Rows now come from `buildSubcategoryDrillDown`, and each row has its own `rowKey`.
  - This also takes 56 lines out of `StatisticsViewModel`.
- **Loan paid twice:** `deductAndPayLoan` never checked `isPaid`, so a double tap, or paying from both the reminder sheet and the Loans screen, recorded a second loan expense.
  - The repository now reads and writes in one transaction and refuses a paid month.
  - The ViewModel ignores a second tap, and treats an already-paid month as done.
- **Loan month shown again in salary mode:** the month key is the salary date ("salary-2026-12-24"), so recording or editing the salary a few days off made a new unpaid row for a month already paid.
  - `samePeriodPayment` re-keys the loan's row when its salary key is 1–10 days away (periods are about 30 days apart).
  - The user's device data had no duplicate rows yet.

## Deliberately still English (stored data, not UI)
- `AdhanSoundOption` titles and city names are shown as English/Arabic pairs from domain data. `PlanTier` names ("Pro", "Pro+") are brand names.
- `debug/DatabaseBrowserScreen` is a developer-only screen.

## Tech debt
- These files were already over 800 lines and were only touched, not split: `AddTransactionScreen.kt` (~1,746), `PrayerQiblahScreen.kt` (~1,823), `OverviewScreen.kt` (~1,557) and `HistoryScreen.kt` (~1,119).
- `RecordDebtPaymentDialog` was moved out of `DebtsScreen.kt` to keep it under 800 lines.
- `NotificationHelper` (util) still imports `presentation.common.CategoryNames`.
