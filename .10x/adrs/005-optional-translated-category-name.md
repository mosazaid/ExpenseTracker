# ADR-005: One optional "translated name" per category and subcategory

**Status:** Accepted
**Date:** 2026-12-13
**Feature:** category-localization
**Extends:** ADR-004. Built-in names are still translated from string resources.

## Context
ADR-004 translates built-in names only, so names the user creates are shown as typed in both languages. For example, "Kitchen & Home supplies" stays English in Arabic.

The user suggested an Arabic column but felt a database column for it might be too much. The goal is that the user's own names can be shown in both languages without breaking the stored names. Those stored names are used for name matching (Salary, Debt, Loan), backups, CSV and split rows.

## Decision
- Add one nullable column, `translatedName`, to `categories` and `sub_categories`. It holds the name in the *other* language. The app has two languages, so one column covers both directions.
- It is folded into migration 23 → 24. Version 24 has never been installed anywhere, so no new version is needed.
- `name` is unchanged and stays the key for every match, backup, CSV and stored split.
- The shown name is decided by a pure rule (`CategoryNames.resolve`):
  - if `name` is already in the app language (Arabic letters ⇔ Arabic app), show the built-in text if there is one, otherwise `name`;
  - otherwise show `translatedName` if it is set, then the built-in text, then `name`.
- A small app-wide cache (`CategoryTranslations`), keyed by stored name, is filled from the database in `App.onCreate`. Every existing display site (`localizedCategoryName`, `CategoryNames.localize`) uses it automatically, including split rows and statistics that only carry the name.
- UI:
  - The category dialog gets an optional "Name in the other language" field.
  - The Subcategory sheet can set or change a subcategory's translated name.
  - Built-ins already translate themselves; a translated name the user sets overrides the built-in text.
- JSON backups include `translatedName`. Older backups without it restore with none.

## Alternatives Considered
| Alternative | Pros | Cons | Why Not |
|---|---|---|---|
| `nameAr` column (and `name` = English) | Very explicit | A user who types Arabic names has their Arabic in `name` and nothing sensible for `nameAr`; adding a third language means another column | One "other language" column is direction-free |
| Translation table `(entityType, entityId, locale, text)` | Any number of languages | Joins or extra queries everywhere, more backup work, and the app has two languages | YAGNI |
| Copy Arabic built-in text into the database | Users could edit built-in Arabic | Duplicates the string resources; a language switch can't follow resource fixes | Resources stay the source for built-ins; the column overrides when the user wants |
| Resources only (ADR-004 as it was) | No schema change | Custom names never translate | Doesn't meet the request |

## Consequences
### Positive
- Custom names can be shown in both languages.
- Stored names and every name-based rule stay as they are.
- All display sites benefit without being changed.

### Negative
- One more field in two dialogs and in backups.
- A global cache to keep in sync. It is refreshed from a Room Flow, so edits show at once.

### Risks
- A name with mixed scripts is treated as Arabic if it has any Arabic letter. That is acceptable for this user's data.
