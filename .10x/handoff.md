# Handoff (2026-12-18, later): app review decisions built

- Every accepted review item is built: A2, A4, A5, A7, A8, A9; B1–B7; C1–C7. Committed 2026-12-19. Details are in `status.md` and ADR-008/ADR-009.
- Where things live:
  - **Domain (pure, tested):** `domain/calculator` (SalaryLeftover, PriceMemory, PaydayCalendar), `domain/gamification` (streak, badges, scorecard, Challenges), `domain/goals`, `domain/islamic/HawlReminder`, `domain/sms/BankNotificationFilter`.
  - **Stores:** `data/preferences` (GamificationPreferences, SavingsGoalStore, ZakahPreferences).
  - **Background:** `data/notification/BankNotificationListener`, `data/worker/HawlReminderWorker`, `glance/SalaryPlanWidget`.
- Screens split: Overview → `Overview*.kt`, History → `HistoryFilterControls.kt` and `HistoryDropdowns.kt`, Prayer → `Prayer*.kt`. The `HistoryScreen` composable itself is still long (about 550 lines of state and list); a state holder would be the next step.
- Checks: 553 unit tests pass; `assembleDebug` succeeds.
- Installed 2026-12-19 with `adb install -r -t`; Overview, History, More, Goals and Payday calendar checked by screenshots.
- Show and hide features (ADR-010), built 2026-12-19: setup screen once after the guide or update (`MainActivity`), Settings > "Show and hide features" (replaces Motivation), Overview cards and More tool groups hidden by choice, hawl and prayer notifications silent while Islamic tools are hidden. Code: `domain/features/FeatureChoices.kt`, `data/preferences/FeaturePreferences.kt`, `presentation/feature/features/`.
- 2026-12-22 fixes: `entryNumber` in the Add form state reloads balances and plan after "Save + add another"; split items no longer write prices at all (next point).
- 2026-12-24 fix: `MonthRemaining` is the only rule for what a month left: the real change in cash and bank, split into income minus expense, wallet, vault and other. Used by Overview, Statistics and the leftover question for a new salary. Before, wallet spending was added back. Not changed: the insights budget still subtracts the net wallet amount, and "count wallet expenses" has no effect on new entries because the form always marks them as not in month.
- 2026-12-26 fix: delete transactions from screens through `DeleteTransactionUseCase`, never the repository, so a recurring item's period becomes due again. The entry does not store its period; the rule is "one period back unless a later day's entry exists", and automatic items are left alone. The Add form must read the month mode with `currentMonthMode()`: the uncollected StateFlow always said CALENDAR since the screen split (782f79f), which hid the new-salary question. A hand-typed salary while a recurring salary is due (by the end of today) first asks whether it is that one (`SaveQuestion.DueSalary`); the answer lives in the save flow, not the form state. Salary questions are for new entries only. Dialog answers must run in the screen's scope, never one remembered inside the dialog. Same review, 2026-12-26: an edit must copy the stored row and change only what its form shows (Transfer, Wallet, Loans, Recurring and split items broke this); `DeleteTransactionUseCase` also reopens a debt whose last repayment is deleted; Statistics and Wallet read the month mode from preferences, not from the screen's StateFlow. Tests: `EditKeepsStoredFieldsTest`, `DeleteTransactionUseCaseTest`, `DueSalaryQuestionTest`, `NewSalaryQuestionTest`. Open: an automatic salary item still records plain income without starting a salary month.
- 2026-12-24 docs: `RELEASE_NOTES.md`, `Readme.md`, `QA_CHECKLIST.md` and the architecture guide now cover the December work and database version 25. Update them with each feature.
- Prices from receipts (ADR-011), built 2026-12-22. Flow: `ReceiptReader` (ML Kit, offline) -> `ReceiptParser` (pure rules, tested with a real reading) -> `ArabicNameReader` (names ML Kit cannot read; `ArabicText` decodes them) -> `ReceiptPricesScreen` (tick, name, save) -> `IItemPriceRepository.savePrices` (one price per item, shop and day). Names by item code: `ReceiptMemory`. Opened from the Add form tick box, an expense's details and Price memory.
  - Tried on the emulator: all three entry points, saving, scanning twice (no copy), Arabic with dark mode and large text. The release build was tried on the emulator only. Not tried: the camera, other shops' receipts.
  - Records saved from splits before this stay until the user deletes them with the bin or "Delete all prices" (Price memory, top bar).
  - One item per name: `ItemNameKey` groups spelling variants; the other prices are in the item's sheet.
  - Commits: show the user the message first and wait for a yes.
- Next:
  - Check by screenshots: Overview challenge card, More → Goals and Payday calendar, Settings → Motivation and "Read bank notifications", the widget, and the Arabic layout.

# Handoff (2026-12-18): Salary Plan round 3, new guide, review plan

- Built, not committed:
  - ADR-007: suggestions from up to 5 months using a typical month; own amounts; category general amount ("Any subcategory") and category removal; budget offers without irregular costs or "Other".
  - An empty state when there are fewer than 3 months.
  - The guide rewritten as 9 short pages, in English and Arabic.
- Checks: 478 unit tests pass; `assembleDebug` succeeds. Installed with `adb install -r -t`.
- Checked on the phone by screenshots only, with no data changed:
  - The plan shows the 4 earlier-skipped subcategories folded into "Any subcategory" rows.
  - The guide's page 3.
- Not tried on the phone: saving an amount, × and Add, and the Arabic layout.
- Waiting on the user: `specs/2026-12-18-app-review-plan.md`, which covers the Add screen, gamification and the app review. No code for it until approved.
- Never run `connectedAndroidTest` on the user's phone.

# Handoff (2026-12-16): Salary Plan redesign built and on the phone

- Built: ADR-006 and `decisions/sde/salary-plan-and-stats.md` ("Redesign"). Not committed. 465 unit tests pass.
- Database still version 25, no schema change. Installed with `adb install -r -t`.
- Next: the user tries changing an amount, × and Add, and checks Arabic. Commit only when asked.
- Never run `connectedAndroidTest` against the user's phone: it can uninstall the app and erase its data.

# Handoff (2026-12-14, evening): Salary Plan finished, version 25 on the phone

- Branch: `fix/recurring-auto-add`. Nothing committed (commit only when the user asks).
- Database is now **version 25**. The first install crashed: the phone was already at 24 from an earlier build, so the changed 23 → 24 migration never ran (Room identity-hash error; no data lost, no destructive fallback). Fix: `MIGRATION_23_24` and `MIGRATION_24_25` both call the repeat-safe `ensureSchemaV25` (adds columns only if missing, `CREATE ... IF NOT EXISTS`). Installed with `adb install -r -t`; the app opens with the user's data.
- Added after the first phone check:
  - Loan and Dept categories and money lent (`debtType`, split `isDebt`) are left out of the plan; they are handled in Loans and Debts. The phone had shown "Other 10,000 JOD" (money lent) and the house loan as reserves.
  - "Other" rows name their category ("Food · Other").
  - Overview "Salary Plan" card (`SalaryPlanOverviewCard`, `GetSalaryPlanStatusUseCase`), placed above Smart Financial Insights: a prompt with no plan; "Truly free", per day and still reserved with one; the shortfall in red. Chosen instead of a line inside the Insights card, which already holds a lot.
  - "Recurring still due" card in the plan: active recurring expenses still owed by the period end (each missed occurrence counted), taken off Truly free. Hidden now on the phone because every recurring item is paid for this period.
- Later the same evening (user request): the plan rows got a × that skips them for this salary only (device-only preference `salary_plan_excluded`; the next salary asks again), only spending from each of the last 3 periods is suggested (Travel was showing), an income-vs-plan card was added, and the plan loads off the main thread with lighter amount fields (janky frames 43% -> 14% after warm-up). The Overview card has no ×. 448 tests pass; installed on the phone.
- Next:
  1. The user checks the Salary Plan in Arabic, saves a plan and tries "Set" budget.
  2. Default transaction descriptions ("To wallet", and similar) are still English in Arabic mode.
  3. A Room migration instrumentation test (23 → 25 and 24 → 25).
- Rules: tests first; commit only when the user asks. For this install the user waived the backup but required that the database stay intact: always `adb install -r`, never uninstall.

## Earlier: Salary Plan v1, Statistics fixes, Wallet Summary move, translated names

- Branch: `fix/recurring-auto-add`. Nothing committed (commit only when the user asks).
- What was built: `decisions/sde/salary-plan-and-stats.md`. ADR-003 is now Accepted (budgets stay separate, with an offer to set a budget from the median). ADR-005 covers translated names.
- The app-wide string session (`claude/pensive-jennings-9dc36f`) was merged into this checkout by that session. Its notes are in `decisions/sde/app-wide-string-resources.md`.
- Next:
  1. The user backs up the app, then the debug build is installed on the phone. Check:
     - the Salary Plan (English and Arabic);
     - Statistics: labels, pickers, leaderboard, "Driven by";
     - the Wallet summary;
     - translated names;
     - the insights card.
  2. Salary Plan follow-ups:
     - Overview "Plan this salary" card;
     - shortfall line and `reservedRemaining` on Smart Financial Insights;
     - locked recurring commitment rows.
  3. Default transaction descriptions ("To wallet", and similar) are still English in Arabic mode. They need display-time mapping like `CategoryNames`.
- Rules: tests first; commit only when the user asks; ask for a backup before the user installs a new build.

## Previous handoff (2026-12-13)


- Branch: `fix/recurring-auto-add`. Nothing committed for this work yet (commit only when the user asks).
- Built: `decisions/sde/insights-and-category-localization.md` (insights fix, DB 23 → 24 Personal Care & Home subcategories, display-only category localization).
- ADRs: `adrs/003-salary-plan-reserves.md` (Proposed), `adrs/004-display-only-category-localization.md` (Accepted).
- Spec for review: `specs/2026-12-13-salary-plan-design.md` (two open questions in section 9).
- Next:
  1. The user backs up, then install on the phone. Check the Overview insights card (English/Arabic), the new subcategories and Arabic names on all screens.
  2. After approval: build the Salary Plan (DB 24 → 25).
  3. Move Wallet Summary to the Wallet screen; redesign Statistics.
  4. App-wide sweep of the remaining hard-coded strings.
- Rules: tests first; commit only when the user asks; ask for a backup before the user installs a new build.

## Previous handoff (2026-11-27)

- Branch: `fix/recurring-auto-add` (not merged into master, not pushed by this work).
- Specs: `specs/2026-11-27-more-settings-redesign-design.md`, `specs/2026-11-27-debt-review-design.md`.
- ADRs: `adrs/001-grouped-menus-and-presentation-only-redesign.md`, `adrs/002-debt-review-is-a-reminder-only.md`.
- Plan: `plans/2026-11-27-more-settings-redesign-plan.md` (completed).
- Decisions that changed or extended the redesign spec during implementation:
  - Balance correction rejects commas, minus signs and other symbols (spec 3.3 said "same input as today"). Arabic and Persian digits and the Arabic decimal mark are accepted; extra decimals are rejected.
  - Added: restore rejects non-backup files and reports a settings-only failure; opening balances and the Sadaqah jar follow the backup.
  - Added: the in-app language now applies; app content waits for the lock state.
  - Added: App lock cannot be turned on without device authentication.
  - Added: recurring record and due-date advance share one database transaction; the due date travels with the form.
- Next: test on a device (see `status.md`), then plan the debt review.
- Rules: tests first; commit only when the user asks; ask for a backup before the user installs a new build.
- Per-role decision files were not written: they would only repeat the specs, ADRs and plan.
