# SDE: Salary Plan, Statistics fixes, Wallet Summary move, translated names (2026-12-14)

## Salary Plan (ADR-003 Accepted, spec 2026-12-13 sections 10–11)
- Logic, pure and unit-tested (`domain/calculator/SalaryPlanCalculator.kt`, `SalaryPlanCalculatorTest`, 17 tests):
  - `SubcategoryKey`: case-insensitive; a blank name means "Other".
  - `expenseBySubcategory`: splits count per split; recurring and excluded expenses, money lent (`debtType`, split `isDebt`) and the Loan/Dept categories are left out.
  - `commitmentsDue`: active recurring expenses still owed by the period end, each missed occurrence counted; their total comes off Truly free.
  - `freePerDay`: Truly free over the days left, today included.
  - `ReserveSuggestionCalculator`: median of 3, rounded up to 5. Only subcategories with spending in each of the last 3 periods are suggested (user decision 2026-12-14: no one-time or unfamiliar ones; 2 of 3 still let a trip across two months through). Pre-ticked when the median is at least 5 before rounding.
  - `SalaryPlanCalculator`: still reserved, truly free, shortfall. Overspent rows count as 0.
- Data: table `salary_plan_reserves` (entity `SalaryPlanReserve`, `SalaryPlanDao`), created by the repeat-safe `ensureSchemaV25`, called from both `MIGRATION_23_24` and `MIGRATION_24_25` (database version 25; the phone was already at 24 from an earlier build). Unique on (periodStart, categoryId, subCategoryName). FK to categories with CASCADE.
- Backup: the optional `salaryPlanReserves` list goes in the JSON. Older files decode as null and restore with no plan. The sanitizer drops reserves whose category is missing. Tests: `FullBackupCodecTest`, `BackupFileValidationTest`, `FullBackupManagerTest`.
- UI: `presentation/feature/salaryplan` holds `SalaryPlanState` (pure, `SalaryPlanStateTest`, 5 tests), the ViewModel and the Screen. The entry is the first tile of More › Everyday (`MoreMenuTest` updated).
- Budgets stay separate (user decision). "Update category budgets?" lists planned categories whose budget differs from the median by more than 5. "Set" calls `IBudgetRepository.upsertBudget` for the current period.
- Strings: `values/strings_salary_plan.xml` and `values-ar/strings_salary_plan.xml`.
- Overview: `SalaryPlanOverviewCard` (with `SalaryPlanCardViewModel`) above Smart Financial Insights, fed by `GetSalaryPlanStatusUseCase`. It replaces the planned shortfall line inside the Insights card, which is already full.
- Plan screen: a locked "Recurring still due" card; "Other" rows show their category.
- × on every plan row (editor and saved plan): skips that subcategory for the current salary only. Stored by `SkippedReserves` as "periodStart|categoryId|name" in the device-only string-set preference `salary_plan_excluded`; only the current period is kept, so the next salary suggests it again. Skipping a saved reserve also removes it from the saved plan. Tests in `SalaryPlanStateTest`.
- Income vs plan (`IncomeVsPlan`): this period's income (`BalanceCalculator.buildMonthFinancialSummary().periodIncome`, the Overview figure) against the ticked total while editing or the saved total, with the share, what is left, and a red line when the plan is bigger than the income.
- Lag (measured with `dumpsys gfxinfo` on the phone, debug build): 43% janky frames before. Loading now runs on `Dispatchers.Default`; each row's `OutlinedTextField` became a light `BasicTextField`; list items have a `contentType`. After: 23% on first scroll (one-time warm-up), 14% and no skipped-frame warnings once warmed up.
- Tree layout (user request 2026-12-15): editor and saved plan show one card per category, with its icon, name and total (editor: ticked rows; plan: reserved, with spent and left), and its subcategories beneath on a tree line. `groupCandidatesByCategory` / `groupReservesByCategory` order categories by total, largest first (tests in `SalaryPlanStateTest`). The "Category · Other" title is gone: the category header names it.
- Not built: a Room migration instrumentation test.

### Redesign (ADR-006, 2026-12-16); replaces the editor, saved view and Overview card described above
- `LoadSalaryPlanUseCase` builds the whole plan for the screen and the Overview card. It opens ready; only changes are saved (`SalaryPlanRows`).
- `FixedCostCalculator`: loans and recurring expenses stay listed and show "Paid". Income is gross (`grossIncome`).
- Screen: `SalaryPlanScreen.kt` + `SalaryPlanCards.kt`. Each category and subcategory shows spent, planned and a signed green/red difference; tap a row to change its amount, × leaves it out.
- Overview: `PlanAndBudgetsCard` replaces `CategoryBudgetsCard` and `SalaryPlanOverviewCard`. The `Budgets` route opens the Budgets tab of Categories.
- `budgetFor`: the budget offers now respect carried-over budgets, as `BudgetProgressCalculator` already did.
- `ensureMonthlyPaymentsCreated` runs in one transaction: Overview and the plan both call it on resume, and could have created a loan's month twice.
- Removed: the candidate editor, `GetSalaryPlanStatusUseCase`, unused `stats_budgets_*` strings.

## Statistics
- Short period labels ("Nov 26 – Dec 25") via `DateUtils.formatShortRange` (test in `DateUtilsLocaleTest`). They are used for the 3-month chart and the comparison pickers. The current period shows as "This period", and the menu says "(current)".
- Comparison modes come from resources (`labelRes`): "Same days" / "Full period".
- Leaderboard: the amounts moved under the category name, so long names are no longer squeezed.
- "Driven by" shows only when the category went up, and never for "Other".
- The summary title is "%1$s summary" (was "Month Monthly Summary"). The Monthly Comparison date range sits below its title.
- The wallet line stays "−" on purpose: it is taken off the remaining income. Its colour already matches the bar.

## Wallet Summary
- Moved from Overview to the Wallet screen (`WalletYearSummaryCard`, salary mode only).

## Translated names (ADR-005)
- An optional `translatedName` on categories and subcategories (DB 24), shown through `CategoryNames.resolve`. It is edited in Categories and in the subcategory sheet.
