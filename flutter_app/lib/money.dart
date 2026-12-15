import 'package:flutter/material.dart';

/// Formats a JOD amount with 3 decimals and thousands separators.
String money(num v) {
  final neg = v < 0;
  final parts = v.abs().toStringAsFixed(3).split('.');
  final whole = parts[0].replaceAllMapped(RegExp(r'\B(?=(\d{3})+(?!\d))'), (m) => ',');
  return '${neg ? '-' : ''}$whole.${parts[1]}';
}

/// Numbers always read left-to-right, even inside Arabic text.
class Num extends StatelessWidget {
  const Num(this.text, {super.key, this.style});
  final String text;
  final TextStyle? style;

  @override
  Widget build(BuildContext context) => Directionality(
        textDirection: TextDirection.ltr,
        child: Text(text, style: style),
      );
}

/// Parses an amount typed on an Arabic or English keyboard.
/// Accepts Arabic-Indic digits and the Arabic decimal separator. Returns null if it is not a number.
double? parseAmount(String input) {
  const arabic = '٠١٢٣٤٥٦٧٨٩';
  var s = input.trim();
  for (var i = 0; i < arabic.length; i++) {
    s = s.replaceAll(arabic[i], '$i');
  }
  s = s.replaceAll('٫', '.').replaceAll('٬', '').replaceAll(',', '.').replaceAll(' ', '');
  return double.tryParse(s);
}
