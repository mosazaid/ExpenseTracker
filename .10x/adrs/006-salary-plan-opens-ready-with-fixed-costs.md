# ADR-006: The Salary Plan opens ready, includes loans, and compares plan with actual

**Status:** Accepted (2026-12-15, approved by the user). Amends ADR-003.
**Date:** 2026-12-15
**Feature:** salary-plan
**Author:** 10x-Team (Architect + Staff Engineer)

## Context
The plan was a form: plan-vs-actual showed only after Save. Loans were excluded although they are paid monthly, and a paid recurring item dropped out of the plan. Overview had two cards, budgets and plan.

## Decision
- **Effective plan:** the saved rows of this salary period if any, otherwise the pre-ticked suggestions; rows skipped (×) for this period are left out of both. Nothing is written until the user changes an amount, which saves the whole effective plan.
- **Fixed costs** are computed, never stored in the plan: loans of the current month key plus loans paid inside the period, and recurring expenses (paid this period + still due by its end). They stay listed once paid.
- **Income is gross** (`MonthFinancialSummary.grossIncome`): the app takes paid loans off `periodIncome`, so planning the loan against it would count it twice.
- **Free** = Cash + Bank − still reserved, signed. Still reserved = sum of max(0, planned − spent) per row, so overspending one row never hides what another still needs.
- Each row and category shows planned − spent, signed.
- One Overview card: the plan's free amount, then the budget closest to its limit. "View all budgets" opens the existing Budgets tab in Categories.

## Alternatives Considered
| Alternative | Pros | Cons | Why Not |
|---|---|---|---|
| Save the suggested plan when the period starts | Amounts are frozen | Writes without the user acting | Suggestions use complete past periods only, so they are already stable |
| Store loans as plan rows | One list | Two sources of truth with Loans | Computing keeps Loans and Recurring the owners |
| Merge budgets into the plan | One concept | Expected spending and a limit are different jobs | The user agreed to keep them separate |
| A new Budgets screen | Dedicated route | Duplicates the Budgets tab | Link to the tab |

## Consequences
- Positive: useful without setup; loans counted once; plan-vs-actual is the main view.
- Negative: Overview computes suggestions from 3 periods (off the main thread).
- Risk: correcting old transactions can change an unsaved plan. Accepted.
- Budgets already carry over: `BudgetProgressCalculator` falls back to the latest budget. The plan's budget offers now use the same rule.
