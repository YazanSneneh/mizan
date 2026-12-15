import 'package:flutter_test/flutter_test.dart';
import 'package:mizan/calc.dart';
import 'package:mizan/models.dart';
import 'package:mizan/money.dart';

Tx tx(double a, String type, {int? src, DateTime? at, bool review = false}) => Tx(
      id: 1, amount: a, type: type, sourceId: src, occurredAt: at ?? DateTime(2026, 12, 5), needsReview: review);

void main() {
  final now = DateTime(2026, 12, 10);
  final salary = IncomeSource(id: 1, name: 'Salary', kind: 'regular', expected: 1000);

  test('safe to spend: expected salary, spending, fixed payments and savings reserve', () {
    final s = summarize(
      window: [tx(100, 'expense')],
      sources: [salary],
      commitments: [Commitment(id: 1, name: 'Rent', amount: 300, dueDay: 15)],
      debts: [],
      rules: [Rule(appliesTo: 'regular', bucket: 'savings', kind: 'percent', value: 10)],
      now: now,
    );
    // pool 1000 (salary expected, none received) - spent 100 - rent 300 - reserve 0 (nothing received yet)
    expect(s.pool, 1000);
    expect(s.free, 600);
    expect(s.daysLeft, 22);
    expect(s.safeToday, closeTo(600 / 22, 1e-9));
  });

  test('received salary counts once and reserves its percentage', () {
    final s = summarize(
      window: [tx(1000, 'income', src: 1), tx(200, 'expense')],
      sources: [salary],
      commitments: [],
      debts: [],
      rules: [Rule(appliesTo: 'regular', bucket: 'savings', kind: 'percent', value: 10)],
      now: now,
    );
    expect(s.pool, 1000);
    expect(s.reserved, 100);
    expect(s.free, 700);
  });

  test('past-due commitments and other months are ignored; review items counted', () {
    final s = summarize(
      window: [tx(50, 'expense', review: true), tx(999, 'expense', at: DateTime(2026, 10, 3))],
      sources: [],
      commitments: [Commitment(id: 1, name: 'Old', amount: 100, dueDay: 3)],
      debts: [],
      rules: [],
      now: now,
    );
    expect(s.spent, 50);
    expect(s.committedLeft, 0);
    expect(s.needsReview, 1);
  });

  test('never shows a negative daily allowance', () {
    final s = summarize(window: [tx(500, 'expense')], sources: [], commitments: [], debts: [], rules: [], now: now);
    expect(s.free, -500);
    expect(s.safeToday, 0);
  });

  test('parseAmount reads Arabic digits and separators', () {
    expect(parseAmount('١٢٫٥'), 12.5);
    expect(parseAmount('12,5'), 12.5);
    expect(parseAmount(' 7 '), 7);
    expect(parseAmount('abc'), isNull);
    expect(parseAmount(''), isNull);
  });
}
