double _d(dynamic v) {
  if (v == null) return 0;
  if (v is num) return v.toDouble();
  return double.tryParse(v.toString()) ?? 0;
}

int? _i(dynamic v) => v == null ? null : (v is int ? v : int.tryParse(v.toString()));

class Category {
  Category({required this.id, required this.name, this.nameEn, required this.kind, this.tag, this.budget});
  final int id;
  final String name;
  final String? nameEn;
  final String kind;
  final String? tag;
  final double? budget;

  String label(bool ar) => ar ? name : (nameEn ?? name);

  factory Category.fromJson(Map<String, dynamic> j) => Category(
        id: _i(j['id'])!,
        name: j['name'] as String,
        nameEn: j['name_en'] as String?,
        kind: (j['kind'] ?? 'expense') as String,
        tag: j['tag'] as String?,
        budget: j['monthly_budget'] == null ? null : _d(j['monthly_budget']),
      );
}

class Tx {
  Tx({
    required this.id,
    required this.amount,
    required this.type,
    this.categoryId,
    this.sourceId,
    this.merchant,
    this.note,
    required this.occurredAt,
    this.source = 'manual',
    this.method = 'cash',
    this.needsReview = false,
  });
  final int id;
  final double amount;
  final String type;
  final int? categoryId;
  final int? sourceId;
  final String? merchant;
  final String? note;
  final DateTime occurredAt;
  final String source;
  final String method;
  final bool needsReview;

  bool get isIncome => type == 'income';

  factory Tx.fromJson(Map<String, dynamic> j) => Tx(
        id: _i(j['id'])!,
        amount: _d(j['amount']),
        type: j['type'] as String,
        categoryId: _i(j['category_id']),
        sourceId: _i(j['income_source_id']),
        merchant: j['merchant'] as String?,
        note: j['note'] as String?,
        occurredAt: DateTime.parse(j['occurred_at'] as String).toLocal(),
        source: (j['source'] ?? 'manual') as String,
        method: (j['payment_method'] ?? 'other') as String,
        needsReview: (j['needs_review'] ?? false) as bool,
      );
}

class IncomeSource {
  IncomeSource({required this.id, required this.name, required this.kind, required this.expected, this.payDay});
  final int id;
  final String name;
  final String kind;
  final double expected;
  final int? payDay;

  factory IncomeSource.fromJson(Map<String, dynamic> j) => IncomeSource(
        id: _i(j['id'])!,
        name: j['name'] as String,
        kind: (j['kind'] ?? 'regular') as String,
        expected: _d(j['expected']),
        payDay: _i(j['pay_day']),
      );
}

class Commitment {
  Commitment({required this.id, required this.name, required this.amount, required this.dueDay});
  final int id;
  final String name;
  final double amount;
  final int dueDay;

  factory Commitment.fromJson(Map<String, dynamic> j) => Commitment(
        id: _i(j['id'])!,
        name: j['name'] as String,
        amount: _d(j['amount']),
        dueDay: _i(j['due_day']) ?? 1,
      );
}

class Debt {
  Debt({required this.id, required this.name, required this.dir, required this.remaining, this.monthly, this.dueDay});
  final int id;
  final String name;
  final String dir;
  final double remaining;
  final double? monthly;
  final int? dueDay;

  factory Debt.fromJson(Map<String, dynamic> j) => Debt(
        id: _i(j['id'])!,
        name: j['name'] as String,
        dir: (j['direction'] ?? 'owe') as String,
        remaining: _d(j['remaining']),
        monthly: j['monthly_payment'] == null ? null : _d(j['monthly_payment']),
        dueDay: _i(j['due_day']),
      );
}

class Rule {
  Rule({required this.appliesTo, required this.bucket, required this.kind, required this.value});
  final String appliesTo;
  final String bucket;
  final String kind;
  final double value;

  factory Rule.fromJson(Map<String, dynamic> j) => Rule(
        appliesTo: j['applies_to'] as String,
        bucket: j['bucket'] as String,
        kind: j['kind'] as String,
        value: _d(j['value']),
      );
}
