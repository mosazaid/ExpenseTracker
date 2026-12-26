# Mizani review: proposals to accept, reject or change

Date: 2026-12-18. **Nothing here is built.** Mark each item ✅ accept, ❌ reject or ✏️ change. Answer the questions at the end.

The ★ items are the ones I recommend doing first.

---

## A. Adding an expense or income (your point 6)

### What I found
- The amount is the 7th field on the screen. Before it come: your balances, Expense/Income, Single/Split, the account, time-of-day suggestions, the category, the subcategory, and currency/trip. Recording a 1.500 coffee takes a lot of scrolling and taps.
- The time-of-day suggestions are fixed lists ("Cafés, Coffee…" in the morning). They don't learn what you actually buy.
- Description, date, receipt, bank SMS, split and debt are always open, even though most entries use none of them.
- The screen is one 1,746-line function. That makes every change slow and risky.

### Proposals
| # | Proposal | What changes for you |
|---|---|---|
| A1 ★ | **Amount first.** A large amount field at the top with the keyboard open, Expense/Income above it, and a Save button fixed at the bottom. | Type the number, pick a category, save: 3 taps. |
| A2 ★ | **Category chips instead of a dropdown.** Your 6 most-used categories appear as chips, plus "More". Picking one shows its subcategories as chips, most-used first. | No dropdown or search for common entries. |
| A3 ★ | **"Again" row.** Your last few repeated entries (for example "Cafés · Coffee · 1.500") fill the whole form in one tap. | Daily repeats take 2 taps. |
| A4 | **Learned suggestions.** Replace the fixed morning, lunch and evening lists with what you usually record at this hour and on this weekday. | The suggestions fit you. |
| A5 ★ | **"More details" folded away.** Description, date, receipt, bank SMS, split, currency/trip, debt and "exclude from month" sit in one section that opens on tap, and opens by itself when editing an entry that uses them. | A short screen for the usual case, with nothing lost. |
| A6 | **Account remembers the last one used** for each category (for example Cash for Cafés, Bank for Bills). | One less choice. |
| A7 | **After saving, a one-line result:** "Cafés: 2.100 JOD over plan this salary" or "Groceries: 4.190 JOD left". Tapping it opens the Salary Plan. | You see the effect at once, which also feeds part B. |
| A8 | **"Save and add another"** for entering several receipts in a row. | Faster catch-up. |
| A9 | Split the screen into small components as part of A1–A5. Behaviour is unchanged and covered by tests. | Nothing visible; it makes later changes safe. |

---

## B. Gamification (your point 7)

Ground rules I suggest:
- Every item can be turned off.
- No leaderboards and nothing shared.
- No rewards for spending, and no gambling-like mechanics such as spins or random prizes.
- Missing a day never punishes you.
- Rewards are for **good habits** (recording, staying within the plan, saving, paying debts), never for using the app more.

| # | Proposal | Detail |
|---|---|---|
| B1 ★ | **Recording streak** | Days in a row with an entry, or with a one-tap "No spending today". Each week gives you one free missed day, so a streak doesn't break on a busy day. Shown as a small flame on Overview. |
| B2 ★ | **Salary scorecard** | When a new salary starts, a one-screen summary of the last period: categories kept within plan (for example 6 of 8), saved vs plan, best and worst category, and one tip. It ends with a "Start this salary's plan" button. |
| B3 ★ | **Milestone badges** (a quiet badge shelf in More) | First full month recorded · 3 salaries planned · 30-day streak · emergency runway reaches 1, 3 and 6 months · a debt fully settled · a loan's 12th payment on time · Sadaqah jar given 4 times · Zakah worked out. |
| B4 | **Savings goals** (the app has none today) | A named goal with a target and date (for example "Car 3,000 JOD by Aug"), a progress ring, and "X JOD a salary to get there", linked to the Savings vault. Badges at 25, 50, 75 and 100%. |
| B5 | **Opt-in monthly challenge** | One challenge at a time, suggested from your data: "Cafés under 40 JOD this salary" or "3 no-spend days this week". The progress bar sits on the Plan and budgets card. |
| B6 | **Small celebrations** | A short animation and a vibration when a category ends the period under plan, a debt is settled, or a goal is reached. Nothing more. |
| B7 | **Health score trend** | The Financial Health Score card already exists. Add "+6 since last salary" so it feels like progress. |

---

## C. Full app review: design and features (your point 8)

### Design issues found
1. **Overview gives two numbers that conflict.** "Projected shortfall 87.360" and "Cash + Bank holds 512.914 less than your budget says". I suggest one headline ("Free until salary") with one supporting line, and the Salary Plan's "free after reserved" becoming the same number as Overview's.
2. **Amounts always show 3 decimals** (26.000 JOD). Proposal: hide ".000" on whole amounts and in lists, and keep the fils where they matter (for example 1.500).
3. **Oversized screens:** Prayer and Qibla (1,823 lines), Add (1,746), Overview (1,436), History (1,119). This is not visible to you, but they are where bugs hide. Fix them while doing A and C1.
4. **Salary Plan "Not in this plan"** keeps the costs you removed in the old version. They now show clearly with "Add". It's fine, but the list will grow; I suggest folding it after 3 rows.
5. **The × buttons are close together** in plan rows. They should get a confirm-by-undo snackbar ("Removed Fuel · Undo") instead of acting at once.
6. **No dark-theme or large-font pass** has been done for the newer screens (Salary Plan, the Plan card). Worth one check.

### Feature ideas
| # | Idea | Value | Effort |
|---|---|---|---|
| C1 ★ | **Bank notification reading** (Android notification access, which you allow once) instead of pasting SMS. New bank messages appear as pending entries you confirm. Fully on the phone. | High: most entries without typing | Medium |
| C2 ★ | **Savings goals** (= B4) | High | Medium |
| C3 | **Payday calendar**: one month view of salary, loan payments, recurring bills and debts due. | Medium | Small |
| C4 | **End-of-salary sweep**: when a salary ends with money free, offer "Move 72 JOD to Savings vault / goal". | High (builds savings) | Small |
| C5 | **Zakah hawl reminder**: remember the date your savings passed nisab and remind you one lunar year later. | Medium | Small |
| C6 | **Price memory alert**: "Milk is 15% dearer than last time". | Low–medium | Small |
| C7 | **Plan widget**: "Free until salary: 18.6 JOD" on the home screen. | Medium | Small |
| C8 | **Optional encrypted backup** to your own Google Drive. It goes against "no cloud", so off by default. | Medium (no lost data) | Medium |

### Business rules to review
- **Debts in plan:** money you expect back from debtors is not counted anywhere in the plan. Should expected repayments show as "incoming"?
- **Wallet/Deposit:** these are left out of "Balance now (Cash + Bank)". This is correct, but the Salary Plan could show "plus X in Savings vault" so the full picture is visible.
- **Income other than salary** (bonus, gifts) currently raises "This salary's income". Should a bonus go to the plan or straight to savings or a goal?

---

## Suggested order
1. A1–A3, A5 and A9 (the faster Add screen), and C-design-1 (one clear Overview number).
2. B1–B3 (streak, scorecard, badges) and C4 (sweep to savings).
3. B4/C2 (savings goals) and C1 (bank notifications).
4. The rest, as you choose.

## Questions for you
1. **Add screen:** should the account default to Bank, or to the last account used for that category?
2. **Add screen:** do you mostly record right after paying (one at a time) or in batches in the evening? This decides whether A3 or A8 matters more.
3. **Gamification:** which tone do you want: calm (badges and scorecard only) or playful (streak flame, celebrations, challenges)?
4. **Savings goals:** do you have real goals today that you'd use (car, Hajj/Umrah, emergency fund)?
5. **Bank notifications (C1):** which bank apps do you use? I need sample notifications to build the parsers, with names and numbers removed.
6. **Cloud backup (C8):** keep "no cloud" strictly, or allow an opt-in?
7. **Amounts:** hide ".000" on whole JOD amounts: yes or no?

---

## Decisions (user, 2026-12-18)

**Add screen:**
- Accepted: A2, A4, A5, A7, A8, A9.
- Not accepted: A1 (amount first), A3 ("Again" row), A6 (remember the account).
- The account stays defaulted to Bank.
- The user records mostly in the evening in batches, and sometimes right after paying.

**Gamification:**
- All of B1–B7 accepted.
- Each one gets its own on/off switch in Settings.

**Features:**
- C1 accepted, keeping the "Paste bank SMS" button: the user sometimes pays from another phone that receives the SMS. The parser must work for many banks, not just the user's (Arab Islamic Bank).
- C2 accepted.
- C3 accepted.
- C4 accepted: when a salary ends with money left, ask whether to move it to the Savings vault, move it to the Wallet, or carry it to next month (as today).
- C5, C6 and C7 accepted.
- C8 rejected. Amounts keep their 3 decimals.

**Business rules:**
- Debts: a reminder only, nothing in the plan. When a debtor repays, record it as income into the Savings vault.
- Wallet and vault are not shown in the Salary Plan, because they are outside the month calculations.
- A bonus or other income goes to the plan, unless the user moves it to the vault or Wallet themselves.

**Order:** chosen by Claude, and everything is to be done. Large screens get split into clean components as they are touched.

### Build order
1. Add screen (A9 split first, then A5, A2, A4, A7, A8).
2. Gamification switches, then B1 streak, B2 scorecard, B3 badges, B6 celebrations and B7 health trend.
3. Savings goals (B4/C2), then C4 end-of-salary choice, then debt repayment to vault.
4. B5 challenges, C3 payday calendar, C5 hawl reminder, C6 price alert, C7 plan widget.
5. C1 bank notification reading.
6. Split the remaining large screens: Overview, History, Prayer and Qibla.
