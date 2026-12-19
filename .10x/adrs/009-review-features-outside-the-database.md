# ADR-009: Review features keep their state outside the Room database

**Status:** Accepted
**Date:** 2026-12-18
**Feature:** app-review (A/B/C items accepted 2026-12-18)
**Author:** 10x-Team (Architect + Staff Engineer)

## Context
The review plan added gamification (B1–B7), savings goals (B4/C2), the end-of-salary choice (C4), the hawl reminder (C5), the price note (C6), the plan widget (C7) and bank notification reading (C1). The user's standing rule: "dont need backup, it must the database not to be efected". Room is at version 25 and the phone holds real data, with no backup.

## Decision
- New state that is not a money record lives in DataStore Preferences, one store per concern:
  - `gamification`: switches, no-spend days, streak, badges, health scores, scorecard seen, challenge.
  - `savings_goals`: a JSON list of goals.
  - `zakah`: the hawl start date and which reminders were shown.
- Money still moves only through existing transaction types:
  - The C4 "vault" or "wallet" choice records an ordinary TRANSFER or WALLET_MOVE, dated a minute before the salary.
  - Goals only describe how vault money is set aside. They never move money.
- C1 reuses the existing `pending_sms_transactions` table. Nothing is saved as a transaction until the user confirms it on Overview.
- No Room schema change. The database stays at version 25.

## Alternatives Considered
| Alternative | Pros | Cons | Why Not |
|---|---|---|---|
| New Room tables (goals, badges, challenges) | Queries, relations, backup export | Needs migration 25 → 26 on a phone without backup | Breaks the "database must not be affected" rule |
| Goals as a real sub-account of the vault | Exact balances per goal | New account type touches every balance calculation | Too wide a change for a target tracker |

## Consequences
### Positive
- A bad build cannot damage money records through these features. Clearing the app's DataStore only resets streaks, goals and reminders.

### Negative
- These stores are not part of the app's JSON backup export. A restore brings back the money, but not the goals, badges or hawl date.
- Goal "set aside" amounts are not checked against later vault withdrawals. The goals screen shows what is not yet set aside, never a negative.

### Risks
- If the JSON formats change, kotlinx.serialization uses `ignoreUnknownKeys`, and an unreadable value is logged and treated as empty.

## Dependencies
- Builds on ADR-003 (Salary Plan reserves) for challenge suggestions and the plan widget.
