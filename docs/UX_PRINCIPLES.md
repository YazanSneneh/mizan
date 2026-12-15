# UX principles

The app should answer one question first: how much can I safely spend today. Everything else supports that.

## Rules every screen follows

1. **One primary action per screen.** Home: read the number. Add: save. Setup: one number per step.
2. **Recording an expense takes three taps.** Open Add, type the amount, tap a category (Save). Expense is the default; the last payment method is remembered.
3. **No dead ends.** Empty states say what to do next. Missing setup shows as a three-step card on Home, never as a blank number.
4. **Plain words.** No accounting terms. "Safe to spend today", "Coming up", "Needs a category".
5. **Undo instead of confirm.** Saving shows an Undo action; swiping a row deletes it. No "are you sure" dialogs for ordinary actions.
6. **Language is complete.** Switching Arabic/English changes text and direction together, on every screen, without losing state. Numbers always display left-to-right with Latin digits; Arabic digits are accepted on input.
7. **Touch targets of at least 44 dp**, high contrast, no information carried by colour alone.
8. **Fast and forgiving.** Pull to refresh; clear error text with a retry button; amounts are validated before the Save button enables.

## Navigation

Three tabs and one always-visible Add button.

| Tab | Purpose |
| --- | --- |
| Home | Safe to spend today, balance, month income and spending, upcoming fixed payments, setup steps, items needing a category |
| Activity | Every transaction; tap an uncategorised one to categorise it; swipe to delete |
| More | Language, sign out; later: debts, goals, reports, settings |

## Language switching

The cause of the earlier bug: screens were created as constants, so they did not rebuild when the language changed and only the layout direction flipped. Every screen now rebuilds from the language setting, and a test checks that text changes.
