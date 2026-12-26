# ADR-010: One screen to show and hide features

**Status:** Accepted
**Date:** 2026-12-19
**Feature:** feature-choices
**Author:** 10x-Team (Architect + Staff Engineer)

## Context
After the app review the Overview tab holds up to a dozen cards, and More lists 19 tools. Not every user wants streaks, insights or Islamic tools. The user asked for a one-time setup after the guide, and the same choice in Settings. The database must not change (ADR-009).

## Decision
- A "Show and hide features" screen with three groups:
  - Overview cards: monthly summary, health score, plan and budgets, insights, bank-message inbox, recent activity, loan banners. The balance card, quick actions and Cash/Bank balances always show.
  - Tools in More, switched by group: Islamic (Zakah, Sadaqah, Prayer & Qibla, Murabaha), Travel (Trips, Currency exchange), Planning extras (Payday calendar, Goals, Emergency runway, Price memory). Core money screens, Settings and Help always show.
  - Motivation: the six existing gamification switches, moved here. The old Motivation screen is removed.
- Two quick choices: Simple (hides health score, insights and all tool groups, turns motivation off) and Everything.
- Stored in a DataStore file `features` as the *hidden* keys, so anything added later shows by default and an unknown key is ignored.
- Shown once after the guide, and once to existing users after the update (a `setup_done` flag). Everything starts shown, so nothing changes until the user turns something off. Settings opens the same screen at any time.
- Hiding the Islamic tools also silences the hawl and prayer notifications. Prayer alarms keep rescheduling quietly, so reminders return as soon as the tools are shown again.
- Hiding only hides. No data, calculation or background job that keeps money right is stopped.

## Alternatives Considered
| Alternative | Pros | Cons | Why Not |
|---|---|---|---|
| Show/hide plus drag-to-reorder | Full control of the home tab | Much more UI and state; harder to test | The user chose show/hide only for now |
| A switch per More tool | Finest control | 19 switches; long screen | Groups match how people think of the tools |
| Store shown (not hidden) keys | Simple to read | New cards in a later version would start hidden | Hidden keys keep new features visible |

## Consequences
### Positive
- A calmer Overview for people who want less; the same app for those who want everything.
### Negative
- A hidden tool cannot be reached until it is switched back on in Settings.
- Like ADR-009, these choices are not part of the JSON backup export.
### Risks
- A user may hide something and forget where it went. Mitigation: the screen says everything can be brought back from Settings, and the Settings row is named after what it does.

## Dependencies
- ADR-009 (state outside Room); uses `GamificationPreferences` for the motivation switches.
