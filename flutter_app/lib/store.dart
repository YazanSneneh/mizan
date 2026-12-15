import 'package:flutter/foundation.dart';
import 'package:supabase_flutter/supabase_flutter.dart';

import 'calc.dart';
import 'models.dart';

/// All app data in one place. Screens listen to it and call its methods.
class AppStore extends ChangeNotifier {
  SupabaseClient get _sb => Supabase.instance.client;

  List<Category> categories = [];
  List<Tx> window = [];
  List<IncomeSource> sources = [];
  List<Commitment> commitments = [];
  List<Debt> debts = [];
  List<Rule> rules = [];
  double balance = 0;
  bool hasOpening = false;
  bool loading = false;
  bool loaded = false;
  String? error;
  String lastMethod = 'cash';

  List<Category> get expenseCats => categories.where((c) => c.kind == 'expense').toList();
  Category? category(int? id) {
    for (final c in categories) {
      if (c.id == id) return c;
    }
    return null;
  }

  Summary get summary => summarize(
        window: window,
        sources: sources,
        commitments: commitments,
        debts: debts,
        rules: rules,
      );

  bool get setupBasicsDone => (hasOpening || window.isNotEmpty) && sources.isNotEmpty && commitments.isNotEmpty;

  Future<void> load() async {
    loading = true;
    error = null;
    notifyListeners();
    try {
      await _ensureDefaults();
      final now = DateTime.now();
      final since = DateTime(now.year, now.month - 2, 1).toUtc().toIso8601String();
      final fCats = _sb.from('categories').select().order('id');
      final fTx = _sb.from('transactions').select().gte('occurred_at', since).order('occurred_at', ascending: false);
      final fSrc = _sb.from('income_sources').select().order('id');
      final fCom = _sb.from('commitments').select().order('due_day');
      final fDebt = _sb.from('debts').select().order('id');
      final fRules = _sb.from('allocation_rules').select().order('id');
      final fSet = _sb.from('settings').select();
      final bal = await _sb.rpc('account_balance');
      categories = (await fCats).map(Category.fromJson).toList();
      window = (await fTx).map(Tx.fromJson).toList();
      sources = (await fSrc).map(IncomeSource.fromJson).toList();
      commitments = (await fCom).map(Commitment.fromJson).toList();
      debts = (await fDebt).map(Debt.fromJson).toList();
      rules = (await fRules).map(Rule.fromJson).toList();
      hasOpening = (await fSet).isNotEmpty;
      balance = double.tryParse(bal.toString()) ?? 0;
      loaded = true;
    } catch (e) {
      error = e.toString();
    } finally {
      loading = false;
      notifyListeners();
    }
  }

  Future<void> _ensureDefaults() async {
    final existing = await _sb.from('categories').select('id').limit(1);
    if (existing.isEmpty) {
      Map<String, dynamic> c(String ar, String en, String kind, [String? tag]) =>
          {'name': ar, 'name_en': en, 'kind': kind, 'tag': tag};
      // every row of a bulk insert must have the same keys, so tag is always present
      await _sb.from('categories').upsert([
        c('أغراض الطفل', 'Baby', 'expense'),
        c('بقالة', 'Groceries', 'expense'),
        c('البيت', 'Home', 'expense'),
        c('فواتير', 'Bills', 'expense'),
        c('ديون وأقساط', 'Debt payments', 'expense'),
        c('مواصلات', 'Transport', 'expense'),
        c('أكل برا', 'Eating out', 'expense'),
        c('صحة', 'Health', 'expense'),
        c('وقود', 'Fuel', 'expense', 'car'),
        c('صيانة السيارة', 'Car maintenance', 'expense', 'car'),
        c('تأمين وترخيص', 'Car insurance', 'expense', 'car'),
        c('أخرى', 'Other', 'expense'),
        c('راتب', 'Salary', 'income'),
        c('فريلانس', 'Freelance', 'income'),
        c('دخل إضافي', 'Other income', 'income'),
      ], onConflict: 'user_id,name', ignoreDuplicates: true);
    }
    final r = await _sb.from('allocation_rules').select('id').limit(1);
    if (r.isEmpty) {
      Map<String, dynamic> rule(String applies, String bucket, String kind, double v) =>
          {'applies_to': applies, 'bucket': bucket, 'kind': kind, 'value': v};
      await _sb.from('allocation_rules').insert([
        rule('regular', 'household', 'fixed', 0),
        rule('regular', 'child', 'fixed', 0),
        rule('regular', 'debt', 'fixed', 0),
        rule('regular', 'savings', 'percent', 10),
        rule('regular', 'emergency', 'percent', 5),
        rule('regular', 'investment', 'percent', 5),
        rule('occasional', 'debt', 'percent', 50),
        rule('occasional', 'savings', 'percent', 30),
      ]);
    }
  }

  /// Saves a transaction and returns its id so the caller can offer Undo.
  Future<int> addTx({
    required double amount,
    required String type,
    int? categoryId,
    int? sourceId,
    required String method,
    String? note,
  }) async {
    final row = await _sb
        .from('transactions')
        .insert({
          'amount': amount,
          'type': type,
          'category_id': categoryId,
          'income_source_id': sourceId,
          'note': (note == null || note.trim().isEmpty) ? null : note.trim(),
          'payment_method': method,
          'source': 'manual',
          'needs_review': type == 'expense' && categoryId == null,
        })
        .select()
        .single();
    lastMethod = method;
    await load();
    return (row['id'] as num).toInt();
  }

  Future<void> deleteTx(int id) async {
    await _sb.from('transactions').delete().eq('id', id);
    await load();
  }

  Future<void> setCategory(int txId, int categoryId) async {
    await _sb.from('transactions').update({'category_id': categoryId, 'needs_review': false}).eq('id', txId);
    await load();
  }

  Future<void> setOpening(double v) async {
    await _sb.from('settings').upsert({'opening_balance': v}, onConflict: 'user_id');
    await load();
  }

  Future<void> addSource(String name, String kind, double expected, int? payDay) async {
    await _sb.from('income_sources').insert({'name': name, 'kind': kind, 'expected': expected, 'pay_day': payDay});
    await load();
  }

  Future<void> addCommitment(String name, double amount, int dueDay) async {
    await _sb.from('commitments').insert({'name': name, 'amount': amount, 'due_day': dueDay});
    await load();
  }
}

final AppStore store = AppStore();
