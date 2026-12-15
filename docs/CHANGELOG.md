# Changelog

## flutter-3 (Phase 1, first slice)
- Fixed: Arabic/English switch now changes all text, not only the direction.
- New app shell: Home, Activity, More, and a persistent Add button.
- Home: safe-to-spend hero, balance, income and spending for the month, upcoming fixed payments, three-step setup card, uncategorised-items notice.
- Quick Add: amount, category or income source, payment method, optional note; Undo after saving.
- Activity: list, categorise, swipe to delete.
- Safe-to-spend calculation ported with unit tests; Arabic digit input supported.
- Default categories and allocation rules are created on first sign-in if missing.

## flutter-2 (Phase 0)
- Sign in, balance from the database, language toggle, CI pipeline and signed debug APK.
