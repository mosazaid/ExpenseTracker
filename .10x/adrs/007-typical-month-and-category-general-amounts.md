# ADR-007: Typical-month suggestions and category general amounts

**Status:** Accepted
**Date:** 2026-12-18
**Feature:** salary-plan
**Author:** 10x-Team (Architect + Staff Engineer)

## Context
The user asked for three things:
- To set plan amounts themselves.
- Suggestions from up to 5 months instead of 3.
- A better figure than the mean or the median. Bills that are normally 35 JOD with one 60 JOD month should suggest about 35.

Removing every subcategory of a category also had to keep a plan for the category as a whole, and a whole category had to be removable.

## Decision
- **History:** use up to 5 complete salary periods; suggest nothing below 3 (`MAX_PERIODS`, `PERIODS_NEEDED`).
- **Which costs are monthly:**
  - With 3 periods, a cost counts as monthly when it has spending in all 3.
  - With 4 or 5 periods, it counts when it has spending in all but one.
- **Typical month** (`typicalMonth`):
  1. Take the median of the months with spending.
  2. Set aside months more than 50% away from it.
  3. Take a recency-weighted mean of the rest (weights 1..k, newest heaviest).
  4. Round up to a whole JOD.
  5. Fall back to the median when no month is left.
- **Category general amount:**
  - Stored as a row whose subcategory name is `"*"` (`SubcategoryKey.CATEGORY_WIDE`), shown as "Any subcategory".
  - It covers the category's spending in subcategories not planned on their own.
  - × on a subcategory moves its amount into the general row.
  - Adding a subcategory back takes its amount from the general row.
  - Old per-period skips are read the same way.
- **Removing a category:** saves a single general row of 0. That marks the category as taken out and keeps the saved plan from ever being empty, since an empty plan means "use the suggestions".
- **Budget offers:** suggested from the pre-ticked, non-"Other" subcategory suggestions per category, rounded up to 5. Irregular costs and "Other" no longer inflate budgets.

## Alternatives Considered
| Alternative | Pros | Cons | Why Not |
|---|---|---|---|
| Plain mean | Simple | One 60 month lifts 35s to ~40 | The user's example |
| Plain median | Robust to one outlier | Ignores trend; with 3 months a rise is half-ignored | Recency matters for rising costs |
| Trimmed mean (drop max and min) | Robust | With 3 periods leaves one month | Too few months |
| New table for category amounts | Explicit | Room migration on the user's real database | `"*"` key needs no schema change |

## Consequences
- **Positive:** suggestions follow the usual month and recent rises. Category-level plans need no schema change.
- **Negative:** `"*"` is a reserved subcategory name. A user subcategory literally named "*" would clash; this is unlikely, and it is not blocked.
- **Risk:** a 0-amount general row must never be filtered on save. Covered by `SalaryPlanRepositoryTest`.
