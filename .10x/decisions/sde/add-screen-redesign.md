# SDE: Add screen redesign (2026-12-18)

Built per ADR-008. New: `EntryRanker`, `SaveFeedback`, `LoadEntryContextUseCase`, `TransactionFormMapper`,
`AddEditTransactionState`, `AddTransactionFormActions`, `AddTransactionForm`, `AddTransactionSaveFlow`, and
components `AccountSection`, `AddTransactionDialogs`, `AmountSection`, `BudgetWarningBanner`, `CategoryPicker`,
`DebtOptions`, `MoreDetailsSection`, `TypeAndModeSection`. The screen went from 1,746 lines to about 230.

- Categories: 6 ranked chips + "More" (bottom sheet with all). Subcategories: field + up to 8 ranked chips.
- "Save + add another" (new, non-recurring entries) keeps type, account and date.
- Tests: TransactionFormMapperTest (12), EntryRankerTest (6), SaveFeedbackTest (6), EntryHistoryTest (2).
- Strings added in EN/AR; `addtx_suggest_*` removed. `addtx_paste_sms_button` and some other old keys may now be unused.

Not verified on the phone yet (no device connected on 2026-12-18).
