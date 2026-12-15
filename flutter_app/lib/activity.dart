import 'package:flutter/material.dart';

import 'i18n.dart';
import 'models.dart';
import 'money.dart';
import 'store.dart';
import 'theme.dart';
import 'widgets.dart';

class ActivityTab extends StatelessWidget {
  const ActivityTab({super.key});

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: store,
        builder: (context, _) {
          final items = store.window;
          if (items.isEmpty) {
            return Center(
              child: Padding(
                padding: const EdgeInsets.all(32),
                child: Text(t('ما في حركات بعد. اضغط "إضافة" لتسجّل أول مصروف.', 'No activity yet. Tap Add to record your first expense.'),
                    textAlign: TextAlign.center, style: const TextStyle(color: C.mute)),
              ),
            );
          }
          return RefreshIndicator(
            onRefresh: store.load,
            child: ListView.separated(
              padding: const EdgeInsets.fromLTRB(16, 12, 16, 110),
              itemCount: items.length,
              separatorBuilder: (_, __) => const SizedBox(height: 8),
              itemBuilder: (context, i) => _Row(tx: items[i]),
            ),
          );
        },
      );
}

class _Row extends StatelessWidget {
  const _Row({required this.tx});
  final Tx tx;

  @override
  Widget build(BuildContext context) {
    final cat = store.category(tx.categoryId);
    final title = tx.merchant ?? cat?.label(isAr) ?? (tx.isIncome ? t('دخل', 'Income') : t('بدون تصنيف', 'Uncategorised'));
    final d = tx.occurredAt;
    return Dismissible(
      key: ValueKey(tx.id),
      background: Container(color: C.red, alignment: AlignmentDirectional.centerStart, padding: const EdgeInsets.all(16), child: const Icon(Icons.delete, color: Colors.white)),
      direction: DismissDirection.startToEnd,
      onDismissed: (_) => store.deleteTx(tx.id),
      child: Panel(
        padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
        child: InkWell(
          onTap: tx.needsReview && !tx.isIncome ? () => _pick(context) : null,
          child: Row(children: [
            Expanded(
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text(title, style: const TextStyle(fontWeight: FontWeight.w600)),
                Text('${d.day}/${d.month}${tx.note == null ? '' : ' · ${tx.note}'}', style: const TextStyle(color: C.mute, fontSize: 12)),
                if (tx.needsReview && !tx.isIncome)
                  Text(t('اضغط للتصنيف', 'Tap to categorise'), style: const TextStyle(color: C.amber, fontSize: 12)),
              ]),
            ),
            Num('${tx.isIncome ? '+' : '-'}${money(tx.amount)}',
                style: TextStyle(fontWeight: FontWeight.w700, color: tx.isIncome ? C.green : C.ink)),
          ]),
        ),
      ),
    );
  }

  void _pick(BuildContext context) {
    showModalBottomSheet<void>(
      context: context,
      builder: (ctx) => Directionality(
        textDirection: isAr ? TextDirection.rtl : TextDirection.ltr,
        child: Padding(
          padding: const EdgeInsets.all(20),
          child: Wrap(spacing: 8, runSpacing: 8, children: [
            for (final c in store.expenseCats)
              ActionChip(
                label: Text(c.label(isAr)),
                onPressed: () {
                  Navigator.pop(ctx);
                  store.setCategory(tx.id, c.id);
                },
              ),
          ]),
        ),
      ),
    );
  }
}
