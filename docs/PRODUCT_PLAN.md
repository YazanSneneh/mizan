# Mizan: product definition and plan

## What Mizan is

Mizan is a read-only personal wealth and cash-flow manager. It answers four questions at any moment:

- How much money do I really have?
- How much is already committed?
- How much can I safely spend today?
- Is my position improving?

It has three layers, built in this order:

1. **Cash flow:** income and expenses captured from bank-app notifications, plus quick manual and voice entry. This is the daily habit.
2. **Net worth:** bank balances, gold, and real estate, minus debts, with liquid and illiquid wealth shown separately.
3. **Decisions:** affordability checks, debt payoff order, savings goals, and later a Zakat estimate.

Mizan never moves money, gives investment advice, or asks for bank credentials. The first release targets a single user on Android. The long-term target is a salaried or variable-income person whose wealth sits in bank accounts, gold, and property. The app is Arabic-first with full English support.

## Objectives and non-goals

The first release succeeds if the user can trust the numbers without checking the bank app. Targets are proposed and are confirmed during dogfooding.

| Objective | Measure | Target |
| --- | --- | --- |
| Trustworthy balance | In-app balance vs bank balance | Within 1% after 14 days of use |
| Automatic capture | Bank notifications parsed correctly | At least 95% |
| Zero data loss | Records lost across updates and offline use | None |
| Clear daily answer | "Safe to spend today" understood without help | Opens Home and acts on it |
| Net worth in one place | Cash + gold + property − debts | Phase 3 |
| Store-ready | Passes Play closed testing and review | Phase 4 |

**Non-goals:** moving or initiating payments; lending or credit products; investment or trading advice; issuing religious rulings (Zakat is an editable estimate); collecting bank logins or scraping bank sites.

## What can and cannot be done

Android can capture transactions automatically; iOS cannot. That one platform difference shapes the whole plan, because notification capture is Mizan's main edge.

| Capability | Android | iOS | Notes |
| --- | --- | --- | --- |
| Capture from bank-app notifications | Yes, with user-granted notification access | No | iOS apps cannot read other apps' notifications |
| Read SMS | Restricted on Google Play | No | Not needed: banks increasingly send app notifications instead of SMS |
| Manual and voice entry | Yes | Yes | Same Flutter UI on both |
| Statement import (CSV or PDF) | Yes | Yes | The realistic automation path for iOS |
| Bank connection via Open Finance | Possible later | Possible later | A regulatory framework exists in the region; access is through a licensed provider |
| Gold ledger (grams, karat, making charge) | Yes | Yes | Manual first; live price feed later |
| Invoice OCR | Yes | Yes | On-device OCR for Latin text; Arabic-only receipts need a cloud fallback |
| Real estate ledger | Yes | Yes | Manual value, optional per-m² benchmarks |
| Zakat estimate | Yes | Yes | Editable assumptions; not a ruling |

**Bank connectivity:** the regional central bank has issued Open Finance instructions covering account information and payment initiation, and a first licensed third-party provider reported multi-bank aggregation in September 2026. A personal app should connect through a licensed provider, not build its own. Coverage and cost are unverified, so this stays a Phase 5 decision.

**Zakat:** scholars differ on points that matter, such as personal-use gold, the Hawl (one lunar year) start date, and deductible debts. Mizan shows the rule it applied and lets the user change it.

## Play Store and App Store constraints

Google Play is the gating item: a new personal account needs a 14-day closed test before production, and the permission model rules out SMS. Apple's main constraints are the missing notification access and its account-deletion rule.

### Google Play

| Constraint | What it means for Mizan |
| --- | --- |
| Personal developer accounts created after 13 Nov 2023 must run a closed test with at least 12 testers opted in continuously for 14 days before applying for production ([Play Console Help](https://support.google.com/googleplay/android-developer/answer/14151465)) | Recruit 12 or more testers early; the clock restarts if testers drop out. Organization accounts are exempt but need a D-U-N-S number ([overview](https://www.choicely.com/blog/google-play-12-tester-rule)) |
| SMS and Call Log permissions are limited to the default SMS, Phone or Assistant handler, with a Play Console declaration ([policy](https://support.google.com/googleplay/android-developer/answer/9047303)) | Mizan must not request SMS permissions. It uses notification access instead |
| Data accessed through restricted permissions is sensitive and must honor a user's refusal, keeping the app usable without it ([April 2026 preview](https://support.google.com/googleplay/android-developer/answer/16909972)) | Manual, voice and import entry must work fully without notification access |
| Notification access is not in the SMS and Call Log group, but it exposes personal data | Show a clear in-app disclosure before opening the system setting, complete the Data safety form, publish a privacy policy. Confirm against the current User Data policy before submission (not verified here) |
| Apps must target a recent Android API level each year | Check the current requirement at release time (approximate, not verified) |

### Apple App Store

| Constraint | What it means for Mizan |
| --- | --- |
| Apps that support account creation must let users delete the account inside the app ([Apple](https://developer.apple.com/support/offering-account-deletion-in-your-app)) | Add delete-account and delete-all-data in Settings, on both platforms |
| iOS does not let apps read other apps' notifications or SMS | The iOS app is manual entry, voice, and statement import at first |
| Privacy details and a privacy policy URL are required at submission | Reuse the Play Data safety answers |
| Building and submitting needs Apple's developer program (about USD 99 a year, approximate) and macOS build tooling | Use cloud macOS CI instead of owning a Mac |

### Local law

A personal data protection law is likely to apply wherever the app is offered. Treat other people's financial data as regulated before opening Mizan beyond the first user, and get local legal advice (not verified here).

## Deliverables and architecture

Mizan moves to one Flutter codebase for Android and iOS, keeps Supabase as the backend, and keeps notification capture as small native Android code. See [ARCHITECTURE.md](ARCHITECTURE.md).

| Layer | Choice | Why |
| --- | --- | --- |
| App | Flutter (Dart), Material 3, Arabic RTL and English | One UI for Android and iOS; replaces the Kotlin Compose app |
| Android capture | Kotlin notification service and parser, bridged to Flutter | iOS has no equivalent; the parser is already written and gets tests with real notifications |
| Backend | Supabase Postgres with row-level security, email login | Needed for sync and iOS; already live with the current data |
| Offline | Local cache and an upload queue | Capture must work with no connection |
| Schema | Versioned migration files, never drop-and-recreate | Protects real data |
| Build | GitHub Actions: analyze, test, build APK and AAB, then release | Blocks bad builds |

Mizan stays cloud-synced rather than local-only, because iOS and multi-device need it. Sensitive fields can be encrypted before upload later if wanted.

**Deliverables**

1. Flutter app at parity with the current Android app, in Arabic and English.
2. Native Android notification capture with tests built from real bank notifications.
3. CI pipeline that tests and builds on every push.
4. Migration-based schema, CSV export, and delete-account.
5. Net-worth module: bank, gold and property ledgers, with debts.
6. Store package: privacy policy, Data safety answers, listing text and screenshots in both languages.
7. iOS build with manual, voice and import entry.

## Phased plan, risks and decisions

Each phase ends with a gate; the next phase starts only when the gate is met. Durations are rough estimates for one developer working with Claude, to be revised after Phase 0.

| Phase | Scope | Gate | Estimate | Status |
| --- | --- | --- | --- | --- |
| 0. Foundation | Flutter project, CI (analyze, test, APK), Supabase login, Arabic RTL and English, theme from the design | Signed APK installs and logs in; CI green | 1 week | Done (build flutter-2) |
| 1. Parity | Home, Add, Plan, Debts, Ask, Settings, review sheet; Android notification bridge; parser tests from real notifications; migrations; CSV export | All current features work; parser tests pass on real samples | 2 to 3 weeks | In progress: Home, Quick Add, Activity, setup steps (build flutter-3). Next: Plan, Debts, notification bridge |
| 2. Dogfood | The first user runs it daily and logs every bug | 14 days: about 95% capture, balance within 1% of bank, no data loss | 2 weeks | Not started |
| 3. Wealth | Gold ledger, property ledger, bank holdings, net worth with liquid and illiquid split, debts included | Net worth matches a manual spreadsheet | 3 weeks | Not started |
| 4. Play beta | Privacy policy, Data safety form, account deletion, 12 or more testers for 14 days, store listing | Production access granted | 3 to 4 weeks | Not started |
| 5. iOS | iOS build, manual, voice and CSV import; decide on an Open Finance provider | App Review passed | 2 to 3 weeks | Not started |
| 6. Intelligence | Zakat estimate with editable rules, invoice OCR, live gold price, reminders and daily summary | Each feature tested against hand calculations | Later | Not started |

**Risks and how we handle them**

- **The rewrite resets stability.** Keep the Kotlin app installable as a fallback until Phase 2 passes.
- **Bank notification formats differ.** Build a parser per bank with tests; start with the first user's bank.
- **Play review or the tester requirement delays launch.** Start recruiting testers during Phase 2.
- **Zakat errors damage trust.** Label as an estimate, show the rule used, allow edits.
- **Personal data law.** Do not open to other users before a privacy review.

**Decisions made**

- Flutter for both platforms; Android capture stays native.
- Supabase stays; the app is not local-only.
- Android first, iOS after the core is stable.
- Gold, property and Zakat wait until the cash-flow core passes Phase 2.

**Open items:** the real bank notification samples; whether to register an organization account to avoid the 14-day test; which bank connectivity provider to evaluate.
