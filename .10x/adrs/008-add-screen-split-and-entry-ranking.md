# ADR-008: Add screen split into a form, a save flow and components; usage-ranked choices

**Status:** Accepted
**Date:** 2026-12-18
**Feature:** add-screen-redesign (review plan A2, A4, A5, A7, A8, A9)

## Context
`AddTransactionScreen.kt` was 1,746 lines: layout, dialogs, balance checks, biometric, salary questions and the
transaction mapping in one function. The user asked for faster entry (ranked categories and subcategories, fewer
fields, a result line, "add another") and for big screens to be split cleanly.

## Decision
- `AddTransactionScreen` only wires state and effects. `AddTransactionForm` lays out the form and talks to the
  `AddTransactionFormActions` interface (implemented by the ViewModel). `AddTransactionSaveFlow` runs the save steps
  as plain suspend functions with one `SaveQuestion` state for its dialogs. Each section lives in `components/`.
- The form → `Transaction` mapping moved to the pure `TransactionFormMapper` (unit-tested).
- Ranking is the pure `EntryRanker`: past use + same time of day (±2 h) + same weekday, over the last 90 days,
  loaded once per screen by `LoadEntryContextUseCase`. Fixed time-of-day suggestion lists were removed.
- The result line is the pure `SaveFeedback`: the category's Salary Plan rows win, else its budget. It is measured
  before saving, so the new amount is added exactly once.
- Description, date/time, currency/trip, receipt, "someone owes" and repeat fold into "More details", opened by
  itself when an edited entry uses any of them. Paste SMS stays one tap away at the top (C1 keeps the button).

## Alternatives Considered
| Alternative | Why not |
|---|---|
| Keep one file, only reorder | Still unreadable; the user asked for clean, maintainable screens |
| Remember the account per category (A6) | Rejected by the user; Bank stays the default |
| Feedback read from the database after saving | The ViewModel scope ends on navigation; preloaded plan rows avoid a race |

## Consequences
Each file is under 450 lines and the logic parts are unit-tested. The Toast is the result line, so it is brief and
not interactive. No database change.
