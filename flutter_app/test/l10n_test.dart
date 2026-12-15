import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mizan/i18n.dart';
import 'package:mizan/widgets.dart';

void main() {
  testWidgets('text switches language when the locale changes (not only the direction)', (tester) async {
    appLocale.value = const Locale('ar');
    await tester.pumpWidget(MaterialApp(
      home: L10n(builder: (_) => Text(t('مرحبا', 'Hello'))),
    ));
    expect(find.text('مرحبا'), findsOneWidget);
    toggleLanguage();
    await tester.pump();
    expect(find.text('Hello'), findsOneWidget);
    expect(find.text('مرحبا'), findsNothing);
  });
}
