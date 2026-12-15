import 'package:flutter/material.dart';

import 'i18n.dart';
import 'money.dart';
import 'store.dart';
import 'theme.dart';
import 'widgets.dart';

/// Three short steps that make "safe to spend" accurate. Each step is one tap and one number.
class SetupCard extends StatelessWidget {
  const SetupCard({super.key});

  @override
  Widget build(BuildContext context) {
    final steps = [
      (done: store.hasOpening || store.window.isNotEmpty, title: t('رصيدك الحالي', 'Your current balance'), act: () => _opening(context)),
      (done: store.sources.isNotEmpty, title: t('دخلك الشهري', 'Your monthly income'), act: () => _income(context)),
      (done: store.commitments.isNotEmpty, title: t('دفعة ثابتة (إيجار، قسط...)', 'A fixed payment (rent, instalment...)'), act: () => _commit(context)),
    ];
    return Panel(
      color: C.mint,
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Text(t('جهّز ميزان بـ 3 خطوات', 'Set up in 3 steps'), style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 16)),
        const SizedBox(height: 4),
        Text(t('حتى يصير الرقم أعلاه دقيق.', 'So the number above is accurate.'), style: const TextStyle(color: C.mute)),
        const SizedBox(height: 8),
        for (final s in steps)
          ListTile(
            contentPadding: EdgeInsets.zero,
            minVerticalPadding: 10,
            leading: Icon(s.done ? Icons.check_circle : Icons.radio_button_unchecked, color: s.done ? C.green : C.mute),
            title: Text(s.title),
            trailing: s.done ? null : const Icon(Icons.chevron_right),
            onTap: s.done ? null : s.act,
          ),
      ]),
    );
  }
}

Future<Map<String, String>?> _ask(BuildContext context, String title, List<(String key, String label, TextInputType type)> fields) {
  final ctrls = {for (final f in fields) f.$1: TextEditingController()};
  return showModalBottomSheet<Map<String, String>>(
    context: context,
    isScrollControlled: true,
    builder: (ctx) => Directionality(
      textDirection: isAr ? TextDirection.rtl : TextDirection.ltr,
      child: Padding(
        padding: EdgeInsets.fromLTRB(20, 20, 20, 20 + MediaQuery.of(ctx).viewInsets.bottom),
        child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          Text(title, style: const TextStyle(fontSize: 18, fontWeight: FontWeight.w700)),
          const SizedBox(height: 12),
          for (final f in fields) ...[
            TextField(
              controller: ctrls[f.$1],
              keyboardType: f.$3,
              autofocus: f == fields.first,
              decoration: InputDecoration(labelText: f.$2),
            ),
            const SizedBox(height: 10),
          ],
          FilledButton(
            onPressed: () => Navigator.pop(ctx, {for (final e in ctrls.entries) e.key: e.value.text}),
            child: Text(t('حفظ', 'Save')),
          ),
        ]),
      ),
    ),
  );
}

const _num = TextInputType.numberWithOptions(decimal: true);

Future<void> _opening(BuildContext context) async {
  final r = await _ask(context, t('رصيدك الحالي', 'Your current balance'), [('v', t('المبلغ', 'Amount'), _num)]);
  final v = r == null ? null : parseAmount(r['v']!);
  if (v != null) await store.setOpening(v);
}

Future<void> _income(BuildContext context) async {
  final r = await _ask(context, t('دخلك الشهري', 'Your monthly income'), [
    ('n', t('الاسم (مثلاً: راتب)', 'Name (e.g. Salary)'), TextInputType.text),
    ('v', t('المبلغ', 'Amount'), _num),
    ('d', t('يوم القبض (اختياري)', 'Pay day (optional)'), TextInputType.number),
  ]);
  if (r == null) return;
  final v = parseAmount(r['v']!);
  if (v == null || v <= 0) return;
  final name = r['n']!.trim().isEmpty ? t('راتب', 'Salary') : r['n']!.trim();
  await store.addSource(name, 'regular', v, int.tryParse(r['d']!));
}

Future<void> _commit(BuildContext context) async {
  final r = await _ask(context, t('دفعة ثابتة', 'Fixed payment'), [
    ('n', t('الاسم (مثلاً: إيجار)', 'Name (e.g. Rent)'), TextInputType.text),
    ('v', t('المبلغ', 'Amount'), _num),
    ('d', t('يوم الاستحقاق (1-31)', 'Due day (1-31)'), TextInputType.number),
  ]);
  if (r == null) return;
  final v = parseAmount(r['v']!);
  final d = int.tryParse(r['d']!) ?? 1;
  if (v == null || v <= 0 || r['n']!.trim().isEmpty) return;
  await store.addCommitment(r['n']!.trim(), v, d.clamp(1, 31));
}
