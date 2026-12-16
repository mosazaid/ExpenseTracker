# Salary Plan: design (draft for review)

**Date:** 2026-12-13
**Status:** Approved and built (2026-12-14). See "Build notes" at the end.
**ADR:** `adrs/003-salary-plan-reserves.md`

## 1. Problem

At the start of each salary period the user can't see how much of the salary is already "spoken for" by regular spending (groceries, fuel, bills), so the Overview's money left looks bigger than it really is. In the real data from 2026-12-13, Cash + Bank was 123.474 JOD with 13 days left. Several regular subcategories had nothing left for them, and the app didn't say so.

**Job:** "When my salary arrives, help me set money aside for the things I always pay for, so I know what is truly free to spend and I'm warned before a reserve can't be covered."

## 2. Outcome and how we know

- Outcome: the user sees "truly free" money every period and runs out less often before payday.
- Signals (on-device only):
  - a plan exists for 3 periods in a row;
  - the number of days the period ends with Cash + Bank at or below 0 goes down;
  - the shortfall warning is shown and then cleared within the period.

## 3. Scope

In:
- A **Salary Plan** screen, opened from Overview (a "Plan this salary" card shown in the first days of a period) and from More.
- The app **suggests** a reserve per subcategory from the last 3 complete periods. The user ticks the reserves they want and can edit amounts.
- **Commitments:** recurring expenses due in this period are included first and locked; they are edited in Recurring, not here.
- Plan view:
  - per reserve: reserved, spent so far, still reserved;
  - totals: Available (Cash + Bank), Still reserved, **Truly free = Available − Still reserved**.
- **Shortfall warning:** when Truly free < 0 ("You have X but Y is still reserved. Short by Z."). The same warning shows on the Overview insights card.
- The Smart Financial Insights card's safe daily amount uses Truly free when a plan exists.
- Copy last period's plan in one tap.

Out (YAGNI):
- No cloud AI, no network. The "smart" part is the on-device suggestion in section 4.
- No moving money between accounts; reserves are labels on the user's money, not separate balances.
- No category-level (only subcategory-level) reserves in the first version. A transaction with no subcategory counts toward a reserve named "Other" in its category.

## 4. Suggestion rule

For each expense subcategory:
- Take its total spend in each of the last 3 **complete** salary periods (using `PeriodCalculator`).
- Count a missing period as 0.
- **Suggested = median of the 3 totals, rounded up to the nearest 5.**
- Median, not mean: one big one-off month (for example a new appliance) does not inflate the suggestion.

Which subcategories are shown:
- **Pre-ticked:** the subcategory has spend in at least 2 of the 3 periods and a suggested amount of at least 5 (a regular cost).
- **Shown but not ticked:** spend in only 1 of the 3 periods.
- **Hidden:** no spend, or less than 3 complete periods of history (then the screen says "Not enough history yet, enter amounts yourself").

Subcategories that are recurring commitments are excluded from suggestions, so nothing is counted twice.

## 5. Data model (Room migration 23 → 24; version 24 had not shipped)

New table `salary_plan_reserves`:

| column | type | note |
|---|---|---|
| id | INTEGER PK | |
| periodStart | INTEGER (date) | start of the salary period the reserve belongs to |
| categoryId | INTEGER | FK → categories, CASCADE |
| subCategoryName | TEXT | stored English/raw name, same as transactions |
| amount | REAL | > 0 |
| createdAt | INTEGER | |

- Unique on (`periodStart`, `categoryId`, `subCategoryName`, lowercased).
- The existing `budgets` table (category budgets) is kept as it is. Category Budgets stays a separate feature in v1, and ADR-003 records the decision to revisit merging later.
- Backups: the table is added to the JSON backup and restore. Older backups without it restore with no plan.

## 6. Components

- `domain/calculator/ReserveSuggestionCalculator`: pure; input is per-period totals per subcategory, output is suggestions. Fully unit-tested.
- `domain/calculator/SalaryPlanCalculator`: pure; input is reserves, spend this period per subcategory, Available and commitments. Output is per-reserve remaining, Still reserved, Truly free, and shortfall.
- `SalaryPlanRepository` and DAO.
- `SalaryPlanViewModel` and `SalaryPlanScreen` (setup mode with checkboxes + amounts; view mode with progress).
- `SpendingPacingCalculator.analyze` gets an optional `reservedRemaining`. When set, `remainingSpendable = min(budgetLeft, available − reservedRemaining)`. The card shows a "Reserved: X" row.

## 7. Edge cases

- Overspent reserve: remaining is 0, never negative. The overspend already reduced Available.
- A reserve for a deleted subcategory still counts by stored name, the same as transactions.
- Mid-period plan: suggestions are for the full period. The screen shows how much has already been spent per subcategory this period.
- Changing the period start (anchor) moves the plan only if `periodStart` matches the new period. Otherwise the user is asked to copy it.
- Arabic: every name goes through `CategoryNames` (ADR-004); amounts use the existing formatters.

## 8. Testing

- Unit tests for both calculators:
  - median and rounding, the 2-of-3 rule, short history, commitments excluded;
  - truly free and shortfall, including overspent reserves.
- Migration test 24 → 25.
- Backup round-trip test.
- Device check in English and Arabic.

## 9. Open questions for the user

1. Should reserves later replace Category Budgets (one place to plan), or stay separate?
2. Show the Plan card on Overview only in the first 5 days of a period, or always until a plan exists?

## 10. Decisions (2026-12-14)

1. **Budgets stay separate.** The user's words: Category Budgets is "responsible to give alerts and chart if the user exceeds the budget given by the user", so the plan does not replace it. The plan shows "Update category budgets?" for planned categories whose budget differs from the usual amount (median of the last 3 periods, rounded up to 5) by more than 5. Each change is one tap ("Set"); nothing changes on its own.
2. **Where the plan opens:** first tile of the Everyday group in More.

## 11. Build notes (what differs from the draft)

- The table is created by `ensureSchemaV25`, run from both the 23 → 24 and 24 → 25 migrations (database version 25). The phone already had version 24 from an earlier build, so a changed 23 → 24 alone crashed on start; no data was lost.
- **Commitments:** recurring payments (transactions with a `recurringId`) are left out of both the suggestions and "spent so far", so nothing counts twice. Recurring expenses still owed this period are listed in a locked "Recurring still due" card and taken off Truly free. Loan and Dept categories and money lent are left out too.
- A period counts as history only if the first record is on or before its start. A half-recorded first month does not pull suggestions down.
- Only spending in each of the last 3 periods is suggested; one-time or unfamiliar spending is not (user decision 2026-12-14; 2 of 3 still let a two-month trip through). The "Regular" / "Occasional" labels were removed.
- Each salary period starts with no plan and fresh suggestions from the last 3 periods; "Copy last plan" carries the previous one over.
- Pre-ticking is judged on the amount before rounding: rounding up would lift 1 JOD to 5.
- **Overview:** a Salary Plan card above Smart Financial Insights (prompt, or Truly free, per day and still reserved, or the shortfall) instead of a line inside the Insights card.
- **Skip (×):** every plan row has a × that leaves it out for the current salary only; the next salary suggests it again (device-only preference, current period only).
- **Income vs plan:** this salary's income (the Overview figure) against the planned total, with the share and what is left; red when the plan is bigger.
- **Tree:** rows sit under their category, each category card showing its total; largest category first.
- **Not built yet:** a migration instrumentation test.
- **Redesign (2026-12-16, ADR-006):** no editor step; loans and recurring are fixed rows; free = balance − still reserved, signed; one Overview card with budgets. Where this section or sections 3 and 6 differ, ADR-006 wins.
