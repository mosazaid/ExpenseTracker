# SDE: insights fix, Personal Care & Home subcategories, category localization (2026-12-13)

## Built

### 1. Smart Financial Insights fix (`SpendingPacingCalculator`, `FinancialInsightsCard`, widgets)
- **Money left is capped by Cash + Bank.** Before, the floor used `max()`, so the card showed 34.699 JOD/day when only 123.474 JOD was really there.
- **Status follows the projection.** It no longer says "On Track" when the card shows a deficit.
- **Days left include today.**
- **Recurring (lump-sum) costs are no longer extended forward:** `fixedExpense` comes from `MonthFinancialSummary.periodRecurringExpense`.
- All card, dialog and widget text is in string resources (English and Arabic); the advice text is chosen in the UI.
- The widget repository rethrows `CancellationException` and logs other errors.

### 2. Personal Care & Home subcategories (DB 23 → 24)
- `MIGRATION_23_24` only adds names: Barber & Salon, Skincare & Cosmetics, Toiletries, Perfume, Kitchenware, Tools & Hardware, Furniture & Décor, Appliances & Electronics, Laundry, Garden & Plants. A name the user already has (any case) is skipped.
- "Kitchenware" was chosen so it doesn't clash with the user's own "Kitchen & Home supplies".
- The new-install seed now reads `DefaultCategories.subCategories` with SQL bind arguments. It used to interpolate strings into SQL.

### 3. Display-only category localization (ADR-004)
- `CategoryNames` is used in:
  - transaction item, detail and filter;
  - the Add form (category, subcategory, split chips, budget warning);
  - Categories (whole screen text plus the dialogs) and the Subcategory sheet;
  - History (chips, filters, subcategory menu, search on both languages);
  - Overview;
  - Recurring and its sheets;
  - Statistics (pie, rows, budgets, comparison, drill-down);
  - the budget notification.
- Statistics "Driven by…" and "Spike…" are now structured (`SpikeDriver`, `SpikeInsight`); the UI builds the sentence.

## Deviations
- The fallback "Other / Uncategorized" became "Uncategorized" (a translatable key). "General" on Recurring became "Other".
- Stored budget alerts (`AlertRepository.postBudgetAlert`) are still saved as English sentences. They need the app-wide string sweep.

## Tech debt left
- About 300 hard-coded English strings remain in other screens (Travel, Currency exchange, Deposit, parts of Add, History, Statistics).
- `NotificationHelper` (util) imports `presentation.common.CategoryNames`.
- `androidTest/NewFeaturesUiTest.kt` was not run.

## Verified
- `testDebugUnitTest`: 386 tests, 0 failures. Includes `SpendingPacingCalculatorTest` (13 tests, among them the real 2026-12-13 data) and the new `CategoryNamesTest`.
- `assembleDebug` succeeds.
- `values` and `values-ar` have the same keys.
- Not yet run on the phone: waiting for a backup before installing, because of the DB migration.
