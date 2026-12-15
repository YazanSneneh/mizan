import 'dart:math' as math;

import 'models.dart';

class Upcoming {
  Upcoming(this.day, this.name, this.amount, this.isDebt);
  final int day;
  final String name;
  final double amount;
  final bool isDebt;
}

class MonthSummary {
  MonthSummary({
    required this.income,
    required this.spent,
    required this.committedLeft,
    required this.reserved,
    required this.pool,
    required this.free,
    required this.safeToday,
    required this.daysLeft,
    required this.savingsRate,
    required this.needsReview,
    required this.upcoming,
  });
  final double income;
  final double spent;
  final double committedLeft;
  final double reserved;
  final double pool;
  final double free;
  final double safeToday;
  final int daysLeft;
  final double? savingsRate;
  final int needsReview;
  final List<Upcoming> upcoming;
}

double _receivedOfKind(List<Tx> txs, String kind, List<IncomeSource> sources) {
  double sum = 0;
  for (final t in txs.where((t) => t.isIncome)) {
    final src = sources.where((s) => s.id == t.sourceId);
    final k = src.isEmpty ? 'occasional' : src.first.kind;
    if (k == kind) sum += t.amount;
  }
  return sum;
}

double _ruleAmount(Rule r, double base) => r.kind == 'fixed' ? r.value : base * r.value / 100.0;

/// "Safe to spend" maths. Same rules as the original Android app:
/// free = income received + regular income still expected
///        - spent - fixed payments still due this month - money reserved for savings.
MonthSummary summarize({
  required List<Tx> window,
  required List<IncomeSource> sources,
  required List<Commitment> commitments,
  required List<Debt> debts,
  required List<Rule> rules,
  DateTime? now,
}) {
  final today = now ?? DateTime.now();
  final d = today.day;
  final monthDays = DateTime(today.year, today.month + 1, 0).day;
  final month = window.where((t) => t.occurredAt.year == today.year && t.occurredAt.month == today.month).toList();

  final income = month.where((t) => t.isIncome).fold<double>(0, (a, t) => a + t.amount);
  final spent = month.where((t) => !t.isIncome).fold<double>(0, (a, t) => a + t.amount);

  final regExpected = sources.where((s) => s.kind == 'regular').fold<double>(0, (a, s) => a + s.expected);
  final regReceived = _receivedOfKind(month, 'regular', sources);
  final occReceived = _receivedOfKind(month, 'occasional', sources);
  final pool = income + math.max(0.0, regExpected - regReceived);

  final commits = commitments.where((c) => c.dueDay >= d).toList();
  final debtsDue = debts
      .where((x) => x.dir == 'owe' && x.remaining > 0 && (x.monthly ?? 0) > 0 && x.dueDay != null && x.dueDay! >= d)
      .toList();
  final committedLeft = commits.fold<double>(0, (a, c) => a + c.amount) +
      debtsDue.fold<double>(0, (a, x) => a + (x.monthly ?? 0));

  const reservedBuckets = {'savings', 'emergency', 'investment'};
  final reserved = rules
      .where((r) => reservedBuckets.contains(r.bucket))
      .fold<double>(0, (a, r) => a + _ruleAmount(r, r.appliesTo == 'regular' ? regReceived : occReceived));

  final free = pool - spent - committedLeft - reserved;
  final daysLeft = monthDays - d + 1;
  final safeToday = daysLeft > 0 ? math.max(0.0, free) / daysLeft : 0.0;

  final upcoming = <Upcoming>[
    for (final c in commits) Upcoming(c.dueDay, c.name, c.amount, false),
    for (final x in debtsDue) Upcoming(x.dueDay ?? d, x.name, x.monthly ?? 0, true),
  ]..sort((a, b) => a.day.compareTo(b.day));

  return MonthSummary(
    income: income,
    spent: spent,
    committedLeft: committedLeft,
    reserved: reserved,
    pool: pool,
    free: free,
    safeToday: safeToday,
    daysLeft: daysLeft,
    savingsRate: income > 0 ? (income - spent) / income : null,
    needsReview: month.where((t) => t.needsReview).length,
    upcoming: upcoming,
  );
}
