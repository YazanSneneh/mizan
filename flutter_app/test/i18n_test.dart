import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mizan/i18n.dart';

void main() {
  test('t picks the text for the current language', () {
    appLocale.value = const Locale('en');
    expect(t('ميزان', 'Mizan'), 'Mizan');
    toggleLanguage();
    expect(isAr, true);
    expect(t('ميزان', 'Mizan'), 'ميزان');
  });
}
