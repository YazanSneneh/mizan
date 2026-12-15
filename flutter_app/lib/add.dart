import 'package:flutter/material.dart';

import 'i18n.dart';
import 'money.dart';
import 'store.dart';
import 'theme.dart';
import 'widgets.dart';

/// Quick add: type the amount, tap a category, done. Expense by default.
Future<void> showAddSheet(BuildContext context) => showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      useSafeArea: true,
      builder: (_) => const _AddSheet(),
    );

class _AddSheet extends StatefulWidget {
  const _AddSheet();

  @override
  State<_AddSheet> createState() => _AddSheetState();
}

class _AddSheetState extends State<_AddSheet> {
  final _amount = TextEditingController();
  final _note = TextEditingController();
  bool _income = false;
  int? _cat;
  int? _src;
  late String _method = store.lastMethod;
  bool _busy = false;

  double? get _value => parseAmount(_amount.text);
  bool get _valid => (_value ?? 0) > 0;

  Future<void> _save() async {
    final messenger = ScaffoldMessenger.of(context);
    final nav = Navigator.of(context);
    setState(() => _busy = true);
    try {
      final id = await store.addTx(
        amount: _value!,
        type: _income ? 'income' : 'expense',
        categoryId: _income ? null : _cat,
        sourceId: _income ? _src : null,
        method: _method,
        note: _note.text,
      );
      nav.pop();
      messenger.hideCurrentSnackBar();
      messenger.showSnackBar(SnackBar(
        content: Text(t('تم الحفظ', 'Saved')),
        action: SnackBarAction(label: t('تراجع', 'Undo'), onPressed: () => store.deleteTx(id)),
      ));
    } catch (e) {
      if (mounted) {
        setState(() => _busy = false);
        toast(context, e.toString());
      }
    }
  }

  @override
  void dispose() {
    _amount.dispose();
    _note.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => Directionality(
        textDirection: isAr ? TextDirection.rtl : TextDirection.ltr,
        child: Padding(
          padding: EdgeInsets.only(bottom: MediaQuery.of(context).viewInsets.bottom),
          child: SingleChildScrollView(
            padding: const EdgeInsets.all(20),
            child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, mainAxisSize: MainAxisSize.min, children: [
              SegmentedButton<bool>(
                segments: [
                  ButtonSegment(value: false, label: Text(t('مصروف', 'Expense'))),
                  ButtonSegment(value: true, label: Text(t('دخل', 'Income'))),
                ],
                selected: {_income},
                onSelectionChanged: (s) => setState(() => _income = s.first),
              ),
              const SizedBox(height: 14),
              TextField(
                controller: _amount,
                autofocus: true,
                keyboardType: const TextInputType.numberWithOptions(decimal: true),
                textDirection: TextDirection.ltr,
                textAlign: TextAlign.center,
                style: const TextStyle(fontSize: 36, fontWeight: FontWeight.w700),
                decoration: InputDecoration(hintText: '0.000', suffixText: t('د.أ', 'JOD')),
                onChanged: (_) => setState(() {}),
              ),
              const SizedBox(height: 8),
              Wrap(spacing: 8, children: [
                for (final v in [1, 5, 10, 20])
                  ActionChip(
                    label: Text('+$v'),
                    onPressed: () => setState(() {
                      final cur = _value ?? 0;
                      _amount.text = (cur + v).toString();
                    }),
                  ),
              ]),
              const SizedBox(height: 14),
              Text(_income ? t('من وين؟', 'From where?') : t('على شو؟', 'On what?'),
                  style: const TextStyle(fontWeight: FontWeight.w700)),
              const SizedBox(height: 8),
              if (_income)
                Wrap(spacing: 8, runSpacing: 8, children: [
                  for (final s in store.sources)
                    ChoiceChip(
                      label: Text(s.name),
                      selected: _src == s.id,
                      onSelected: (_) => setState(() => _src = s.id),
                    ),
                  if (store.sources.isEmpty)
                    Text(t('أضف مصدر دخل من الرئيسية لتحسين الدقة.', 'Add an income source on Home for better accuracy.'),
                        style: const TextStyle(color: C.mute)),
                ])
              else
                Wrap(spacing: 8, runSpacing: 8, children: [
                  for (final c in store.expenseCats)
                    ChoiceChip(
                      label: Text(c.label(isAr)),
                      selected: _cat == c.id,
                      onSelected: (_) => setState(() => _cat = c.id),
                    ),
                ]),
              const SizedBox(height: 14),
              Wrap(spacing: 8, children: [
                for (final m in [('cash', t('كاش', 'Cash')), ('card', t('بطاقة', 'Card')), ('cliq', 'CliQ')])
                  ChoiceChip(label: Text(m.$2), selected: _method == m.$1, onSelected: (_) => setState(() => _method = m.$1)),
              ]),
              const SizedBox(height: 10),
              TextField(controller: _note, decoration: InputDecoration(labelText: t('ملاحظة (اختياري)', 'Note (optional)'))),
              const SizedBox(height: 16),
              FilledButton(
                onPressed: _valid && !_busy ? _save : null,
                child: Text(_busy ? '...' : t('حفظ', 'Save')),
              ),
            ]),
          ),
        ),
      );
}
