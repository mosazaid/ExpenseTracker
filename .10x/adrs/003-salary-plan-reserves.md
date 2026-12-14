# ADR-003: Salary Plan reserves are per-period labels, suggested on-device

**Status:** Accepted (2026-12-14)
**Date:** 2026-12-13
**Feature:** salary-plan
**Author:** 10x-Team (Architect + Staff Engineer)

## Context
The user wants to set aside parts of each salary for regular subcategories, with amounts suggested from the last 3 months. The goal is to see what is still reserved and what is truly free, and to be warned when reserves can't be covered. The app is offline-first with Room, and category names are stored in English (ADR-004). The Overview insights card already computes a safe daily amount (SpendingPacingCalculator).

## Decision
- Reserves are rows in a new `salary_plan_reserves` table, keyed by salary-period start, category and stored subcategory name. They are labels on the user's own money, not separate balances, and no money moves.
- Suggestions come from a pure on-device calculator: the median of the last 3 complete periods, rounded up to the nearest 5. Subcategories with spend in at least 2 of 3 periods are pre-ticked.
- Recurring expenses are shown as locked commitments and excluded from suggestions.
- Truly free = Available (Cash + Bank) − Still reserved. The insights card uses it when a plan exists.

## Alternatives Considered
| Alternative | Pros | Cons | Why Not |
|---|---|---|---|
| Extend `budgets` (category budgets) with subcategory rows | One table, one screen | Budgets are category limits with alerts, a different job; mixing them changes existing alerts and backups | Too much risk to an existing feature for v1; revisit after use |
| Cloud LLM suggestions | "AI" branding | Sends financial data off-device, needs a network and costs; a median does the job | Privacy and no added value |
| Mean of 3 months | Simple | One big purchase inflates the reserve | The median is just as simple and robust |
| Envelope balances (moving money into virtual sub-accounts) | Strong discipline | Changes balance maths across the whole app, plus transfers and backups | Far larger change; labels give the same insight |

## Consequences
### Positive
- Pure calculators are easy to test.
- No change to existing balances or transactions.
- The insights card becomes more honest.

### Negative
- A second planning concept next to Category Budgets. The user decided (2026-12-14) to keep them separate: budgets own the alerts and charts for limits the user sets. The plan offers "set this category budget to the usual amount (median)" and changes a budget only when the user taps Set.
- One more table in backups.

### Risks
- Users may be confused by budgets vs reserves. Mitigation: the plan explains that budget alerts use the budget the user sets, and budget changes are one explicit tap per category.
- A wrong period anchor gives wrong history. Mitigation: reuse `PeriodCalculator` and test it.

## Dependencies
- ADR-004 (display-only category localization).
- Room migration 24 → 25 (24 adds Personal Care & Home subcategories).
