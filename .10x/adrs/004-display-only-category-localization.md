# ADR-004: Category and subcategory names are translated at display time only

**Status:** Accepted
**Date:** 2026-12-13
**Feature:** category-localization
**Author:** 10x-Team (Architect + Staff Engineer)

## Context
The user asked that everything be localized, "even category/sub category". Built-in names are stored in English and the code matches them by name in several places:
- the Salary, Debt and Loan system keys;
- migrations;
- JSON backups and CSV import/export;
- the Statistics and History grouping keys (for example "Other").

Users also type their own names in any language.

## Decision
- The database keeps the stored names. `presentation/common/CategoryNames` maps a built-in English name (trimmed, case-insensitive, with known aliases) to a string resource.
- Every screen, widget and notification shows `localizedCategoryName(name)` / `CategoryNames.localize(context, name)`. A user-typed name is shown as typed.
- Search matches both the stored and the shown name (`CategoryNames.matches`).
- Saving keeps the stored name in two cases:
  - Editing a built-in category without renaming it keeps its English name.
  - Picking a built-in subcategory by its translated text stores the English name.
- ViewModels keep English keys ("Other", "Uncategorized") and build no sentences. Sentences such as the Statistics spike lines are built in the UI from resources (`SpikeInsight`, `SpikeDriver`).
- Data exports stay raw: CSV, JSON backups and stored split summaries.

## Alternatives Considered
| Alternative | Pros | Cons | Why Not |
|---|---|---|---|
| Rename rows in the database when the language changes | Names are "real" | Breaks name matching, backups and CSV; a language switch rewrites user data | Data-destroying risk |
| Store a translation key column on categories | Clean model | Needs a migration and every query and backup changed; user names still need a fallback | Larger change for the same result |

## Consequences
### Positive
- No data changes; switching language is instant and reversible.

### Negative
- New built-in names must be added to the map and to both `strings.xml` files. `CategoryNamesTest` fails if one is missing.

### Risks
- A user who renames a built-in category gets their own text, not a translation. This is intended.
