import 'package:flutter_test/flutter_test.dart';
import 'package:mizan/money.dart';

void main() {
  test('formats with 3 decimals and thousands separators', () {
    expect(money(1100), '1,100.000');
    expect(money(17.166), '17.166');
    expect(money(0), '0.000');
  });

  test('keeps the minus sign', () {
    expect(money(-5.5), '-5.500');
    expect(money(-1234567.891), '-1,234,567.891');
  });
}
