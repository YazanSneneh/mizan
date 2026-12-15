import 'package:flutter/material.dart';

/// App language. Arabic is right-to-left; Flutter flips layout from the locale.
final ValueNotifier<Locale> appLocale = ValueNotifier(const Locale('ar'));

bool get isAr => appLocale.value.languageCode == 'ar';

/// Picks the Arabic or English text for the current language.
String t(String ar, String en) => isAr ? ar : en;

void toggleLanguage() {
  appLocale.value = isAr ? const Locale('en') : const Locale('ar');
}
