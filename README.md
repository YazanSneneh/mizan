# Mizan

A read-only personal wealth and cash-flow manager for Android (and iOS to follow). It shows how much you really have, how much is committed, how much you can safely spend today, and whether your position is improving.

- **Cash flow:** transactions captured automatically from bank-app notifications, plus quick manual and voice entry.
- **Plan:** income sources, allocation rules, fixed payments, budgets and savings goals.
- **Debts:** what you owe and are owed, with the best payoff order.
- **Ask:** rule-based answers to affordability questions from your own numbers.
- **Arabic and English**, with full right-to-left support.

Mizan never moves money and never asks for bank credentials.

## Documentation

- [Product definition and plan](docs/PRODUCT_PLAN.md): scope, objectives, platform and store constraints, phases.
- [UX principles](docs/UX_PRINCIPLES.md): the rules every screen follows.
- [Changelog](docs/CHANGELOG.md): what changed in each build.
- [Architecture](docs/ARCHITECTURE.md): components, data flow, data model, security.
- [Build, install and release](docs/BUILD_AND_RELEASE.md): branches, CI, install steps, backend setup.

## Repository layout

| Path | Contents |
| --- | --- |
| `app/` | Kotlin Android app (current full-featured version) |
| `flutter_app/` | Flutter app (cross-platform rewrite, in progress) |
| `supabase/` | Database schema |
| `docs/` | Documentation |
| `.github/workflows/` | Build pipelines |
