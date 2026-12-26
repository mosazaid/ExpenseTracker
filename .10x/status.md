# Status (2026-12-26)

| Feature | Phase | State |
|---|---|---|
| more-settings-redesign | Built | Committed earlier; device testing outstanding |
| debt-review | Design | Spec approved; not built |
| insights-fix + category-localization | Built | Committed (4da61ce); on the phone (2026-12-14) |
| translated-category-names (ADR-005) | Built | Committed (4da61ce); on the phone |
| wallet-summary-move | Built | Committed (4da61ce); on the phone |
| stats-fixes | Built | Committed (4da61ce); checked against screenshots only, not re-checked on the phone |
| app-wide string resources | Built (other session, merged into this checkout) | Committed (4da61ce) |
| salary-plan (ADR-003, ADR-006, ADR-007) | Built | Redesign committed (2dfe708). ADR-007 round (own amounts, typical month from 5 months, category general amounts, empty state) committed (de9877f); on the phone, checked in English by screenshots only |
| guide (onboarding) rewrite | Built | Committed (de9877f); on the phone; 9 pages |
| app review plan | Built | User decisions 2026-12-18 all built (see below); committed 2026-12-19 in feature commits; on the phone, screenshots only |
| show-and-hide features (ADR-010) | Built | Committed 2026-12-19; on the phone, setup screen checked by screenshots (all switches on; nothing tapped) |
| save + add another figures; duplicate item prices | Fixed | 2026-12-22; balances after "Save + add another" confirmed on the emulator |
| prices from receipts (ADR-011) | Built | 2026-12-22; splits no longer feed price memory. Tried on the emulator with a real two-receipt photo: 9 of 9 items read |
| price memory: one item per name, delete all | Built | 2026-12-22; committed (1503892). Tried on the emulator with made-up data |
| Arabic item names read from receipts (ADR-011) | Built | 2026-12-22; committed (1503892). Real receipt on the emulator: all 9 names filled in, most right, numbers inside names wrong |
| salary reminder and new-salary question | Fixed | Committed 2026-12-26; on the phone. The questions, the edit and the delete were tried on an emulator in English; Arabic not checked |
| edits that lost stored fields, debt reopening, statistics month | Fixed | Committed 2026-12-26; on the phone. Unit tests only, except the statistics change, which has no test |
| remaining income and carried amount | Fixed | Committed 2026-12-24. Remaining is the real change in cash and bank (`MonthRemaining`); Overview and Statistics checked on the phone |

Branch: `fix/recurring-auto-add`. Database version 25, installed on the phone 2026-12-14 (`adb install -r`, data kept, no backup by the user's choice). A read-only copy of the phone database taken before the install is in `db-safety-copy-2026-12-14/` (git-excluded).

Latest checks (2026-12-26): `testDebugUnitTest` 630 tests, 0 failures; `assembleDebug` succeeds (`assembleRelease` last built 2026-12-22), without the INTERNET permission. The release build crashed at start (the unused `SubscriptionPlan` route lost its serializer in R8); fixed with a keep rule in `proguard-rules.pro`, then opened and scanned a receipt on the emulator. It has not been run on a phone. `StringResourceParityTest` covers every `strings*.xml`, including `strings_salary_plan.xml`. Lint was not run.

## App review build (2026-12-18, committed 2026-12-19)
- Add screen split (ADR-008); gamification with a switch per feature in Settings, Motivation; savings goals (More, Goals) with Car, Travel, Umrah and Home suggestions; end-of-salary choice (carry, vault, wallet or none); debt repayments default to the vault.
- Challenges (one per salary, Overview card); payday calendar (More); hawl reminder (daily worker, a week before and on the day); price note after saving; "Free until salary" widget.
- Bank notification reading (Settings, Money, "Read bank notifications" opens Android notification access). The paste-SMS button stays. Confirmed inbox items now keep income or expense type.
- Overview, History and Prayer & Qibla split into smaller files (each under 800 lines). Theme.kt (849 lines) and SubcategoryComparisonCard.kt (816) split too: no source file is over 800 lines now.
- Challenges never suggest a catch-all category (Other, Misc, أخرى); with nothing else planned they offer no-spend days.
- All new state outside Room (ADR-009); database still version 25.
- On the phone 2026-12-19 (`adb install -r -t`, data kept), checked by screenshots only: the app opens with balances intact; Overview shows the streak, challenge offer, plan card and health score; History filters; More lists Payday calendar and Goals; both screens open. No buttons that change data were tapped.
- Not checked on a device: the widget, bank notification reading, hawl reminder notification, the Arabic layout of the new screens.

## Not verified
- Salary Plan redesign on the phone: saving an amount, ×, Add, Reset and "Set" budget (left alone to keep the user's data unchanged); "View all budgets" (the user has one budget); the Arabic layout. The instrumented UI tests compile but were not run: that can uninstall the app from the phone.
- On the phone: app opens with balances, loans and transactions intact; Salary Plan suggestions, the Overview card and the Recurring screen checked in English. A saved plan, "Set" budget and Copy last plan were not tried on the phone (to leave the user's data as it is).
- Migration 24 → 25 ran on the real phone database (it was already at 24 from an earlier build); 23 → 25 has no instrumentation test.
- Arabic layout of the Salary Plan and the Statistics changes.

After the final fix wave: 349 unit tests, 0 failures; `assembleDebug` succeeds; the same 12 Lint errors as the baseline. The fix wave was not run on a device.

## Verified (Task 11, before the final fix wave)
- `testDebugUnitTest --rerun-tasks`: 337 tests, 0 failures, 0 errors (baseline 137).
- `assembleDebug` and `assembleRelease` succeed. The release APK is unsigned.
- `lintDebug` fails as before: 12 errors, the same as the baseline (none new). Warnings 189 -> 202, all in `values/strings.xml`: 12 newly unused strings and 4 more plural candidates, while 3 old unused-string warnings are gone. No new warnings in Kotlin or other files.
- `values` and `values-ar` have the same 705 string keys; no placeholder mismatch.
- Emulator, debug build, test data (API 36.1, read-only AVD), partial: all 15 More items open and return; Settings pages and Back; English/Arabic switch stays on its page; large text in Arabic and at 320 dp in English; Cash correction (comma rejected, one account changed); blank template and its import (0 added); CSV import; CSV/Excel/PDF files created; backup (cancel does not record, save does); restore of a real backup and rejection of non-backup files; app lock stays off without a screen lock; due sheet after the loan sheet, Add, Skip, Later, short background return; notification launch simulated with intent extras.

## Not verified
- Anything on a physical phone.
- Signed release build: version taps and any R8 effect (no release signing setup).
- App lock on (including file pickers and the lock before the due sheet).
- The 30-minute background return (unit tests only), a real tapped notification, posted notifications and alert switches (permission declined).
- GPS currency detection, Share and View targets, opening the exported files, screen reader, Arabic-digit typing, restore messages about app lock or failed settings.

## Open problems found in Task 11
1. Fixed in the final fix wave (unit-tested, not on a device): a restore of a real export now resets a Cash/Bank opening balance or Sadaqah jar balance that the file lacks (it was unset then). Other absent settings still keep their current value. Rule and history check: `final-fix-report.md`.
2. Fixed in the final fix wave (not on a device): the Overview list scrolls to the due banner when it appears while the list is at the top.
3. Before a currency is chosen: Settings shows USD (English) while Overview, the due sheet and the form show JOD; the Recurring page showed either. Switching language changes the Settings and balance-page currency. (Not fixed.)
4. Fixed in the final fix wave (unit-tested): `DateUtils` display formatters follow the current language.

## Final fix wave (2026-11-27)
- Done: `alert_salary_desc` and `recurring_form_already_handled` (en, ar); `RecurringScreen` passes the expected due date. Report: `.superpowers/sdd/2026-11-27-more-settings-redesign-plan/final-fix-report.md`.

## Still waiting (from the ledger)
- Balance dialog: check too many decimals before Unchanged, on the typed text; restore the error color for "balance unavailable".
- Unused old strings.
- A Save cancelled after commit shows the "already handled" message; its text now points to History, but the case itself is unchanged.
- Minor items listed in `progress.md`.

## Before installing on the phone
Export a backup first and keep receipt photos separately (backups do not include them). If Android refuses to install over the old app, stop; do not uninstall to force it.
