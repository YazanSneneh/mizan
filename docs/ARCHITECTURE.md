# Architecture

## Components

| Component | Technology | Role |
| --- | --- | --- |
| Mobile app (target) | Flutter, Dart, Material 3 | One UI for Android and iOS, Arabic RTL and English |
| Mobile app (current, full features) | Kotlin, Jetpack Compose | Reference implementation until the Flutter app reaches parity |
| Notification capture | Android `NotificationListenerService` plus a regex parser | Turns bank-app notifications into transactions |
| Backend | Supabase (Postgres, Auth, REST) | Storage, email login, row-level security |
| Build and release | GitHub Actions | Tests, builds the APK, publishes a release |

There is no custom server. The app talks to Supabase directly over HTTPS; row-level security restricts every table to the signed-in user's rows.

## Data flow

1. A bank app posts a notification.
2. The capture service reads it (only after the user grants notification access) and the parser extracts amount, direction (income or expense), merchant and payment method (card, instant transfer, cash).
3. A dedupe hash of package, title, body and minute prevents double entries.
4. The transaction is uploaded. If offline, it waits in a local queue and uploads later.
5. Uncategorized transactions are flagged for review; merchant rules categorize repeats automatically.
6. The app computes the Home numbers from the data.

## Data model

All tables carry `user_id` and are protected by a policy `user_id = auth.uid()`.

| Table | Purpose |
| --- | --- |
| `categories` | Expense and income categories with optional monthly budget |
| `income_sources` | Regular or occasional income with expected amount and pay day |
| `transactions` | Amount, type, category, source, payment method, scope (family or personal), review flag, dedupe hash |
| `merchant_rules` | Merchant to category memory |
| `commitments` | Fixed recurring payments with due day |
| `debts` | Owed or owed-to-me, balance, interest, monthly payment |
| `goals` | Emergency, savings and other goals |
| `investments` | Contributed amount and current value |
| `allocation_rules` | How each income type is split into buckets |
| `settings` | Opening balance |

`account_balance()` returns opening balance plus income minus expenses.

### Safe to spend

```
free        = received income + expected regular income not yet received
              − spent − remaining commitments − reserved savings
safe today  = max(0, free) / days left in the month
```

## Security and privacy

- Only the publishable API key is in the app; row-level security protects data.
- The app is read-only with respect to money: it never initiates payments and never stores bank credentials.
- Notification access is optional. Every feature also works through manual, voice or import entry.
- Planned: delete-account and delete-all-data, CSV export, and a privacy policy before any public release.

## Planned additions

- Wealth module: gold ledger (purity-normalized grams, making charges, break-even), real estate ledger (intent, area, value, yield), net worth with a liquid and illiquid split.
- Zakat estimate with editable rules and a visible explanation.
- Statement import and, later, a licensed Open Finance provider for bank connections.


## Flutter app structure (Phase 1)

- `store.dart`: single data store (loads categories, last three months of transactions, income sources, fixed payments, debts, rules, balance; exposes add, delete, categorise, setup writes).
- `calc.dart`: safe-to-spend summary, pure functions with unit tests.
- `shell.dart`, `home_tab.dart`, `activity.dart`, `add.dart`, `setup.dart`: screens.
- `widgets.dart`: `L10n` rebuilds a screen when the language changes.
