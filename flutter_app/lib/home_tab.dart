import 'package:flutter/material.dart';

import 'i18n.dart';
import 'money.dart';
import 'setup.dart';
import 'store.dart';
import 'theme.dart';
import 'widgets.dart';

class HomeTab extends StatelessWidget {
  const HomeTab({super.key});

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: store,
        builder: (context, _) {
          if (!store.loaded && store.loading) return const Center(child: CircularProgressIndicator());
          if (!store.loaded && store.error != null) return _ErrorView(error: store.error!);
          final s = store.summary;
          return RefreshIndicator(
            onRefresh: store.load,
            child: ListView(
              padding: const EdgeInsets.fromLTRB(16, 12, 16, 110),
              children: [
                _Hero(s: s),
                const SizedBox(height: 12),
                if (!store.setupBasicsDone) ...[const SetupCard(), const SizedBox(height: 12)],
                if (s.needsReview > 0) ...[
                  Panel(
                    color: const Color(0xFFFFF4D6),
                    child: Row(children: [
                      const Icon(Icons.flag_outlined, color: C.amber),
                      const SizedBox(width: 10),
                      Expanded(
                          child: Text(t('${s.needsReview} حركة بدون تصنيف. افتح "الحركات" وصنّفها.',
                              '${s.needsReview} items need a category. Open Activity to sort them.'))),
                    ]),
                  ),
                  const SizedBox(height: 12),
                ],
                Row(children: [
                  Expanded(child: _Stat(label: t('دخل الشهر', 'Income'), value: s.income, color: C.green)),
                  const SizedBox(width: 12),
                  Expanded(child: _Stat(label: t('مصروف الشهر', 'Spent'), value: s.spent, color: C.red)),
                ]),
                const SizedBox(height: 12),
                Panel(
                  child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                    Text(t('قادم هذا الشهر', 'Coming up this month'),
                        style: const TextStyle(fontWeight: FontWeight.w700)),
                    const SizedBox(height: 8),
                    if (s.upcoming.isEmpty)
                      Text(t('ما في دفعات ثابتة قادمة.', 'No fixed payments coming.'),
                          style: const TextStyle(color: C.mute))
                    else
                      for (final u in s.upcoming.take(5))
                        Padding(
                          padding: const EdgeInsets.symmetric(vertical: 4),
                          child: Row(children: [
                            SizedBox(width: 56, child: Text(t('يوم ${u.day}', 'Day ${u.day}'), style: const TextStyle(color: C.mute))),
                            Expanded(child: Text(u.name)),
                            Num(money(u.amount)),
                          ]),
                        ),
                  ]),
                ),
              ],
            ),
          );
        },
      );
}

class _Hero extends StatelessWidget {
  const _Hero({required this.s});
  final dynamic s;

  @override
  Widget build(BuildContext context) {
    final neg = s.free < 0;
    return Container(
      padding: const EdgeInsets.all(20),
      decoration: BoxDecoration(color: neg ? C.red : C.green, borderRadius: BorderRadius.circular(24)),
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Text(t('تقدر تصرف اليوم', 'Safe to spend today'), style: const TextStyle(color: Colors.white70)),
        const SizedBox(height: 6),
        Row(crossAxisAlignment: CrossAxisAlignment.baseline, textBaseline: TextBaseline.alphabetic, children: [
          Num(money(s.safeToday), style: const TextStyle(color: Colors.white, fontSize: 44, fontWeight: FontWeight.w700)),
          const SizedBox(width: 8),
          Text(t('د.أ', 'JOD'), style: const TextStyle(color: Colors.white, fontSize: 16)),
        ]),
        const SizedBox(height: 4),
        Text(
          neg
              ? t('أنت متجاوز الميزانية بـ ${money(-s.free)}', 'You are over by ${money(-s.free)}')
              : t('المتبقي للشهر ${money(s.free)} · ${s.daysLeft} يوم', '${money(s.free)} left · ${s.daysLeft} days'),
          style: const TextStyle(color: Colors.white70),
        ),
        const Divider(color: Colors.white24, height: 28),
        Text(t('رصيدك الآن', 'Balance now'), style: const TextStyle(color: Colors.white70)),
        Num(money(store.balance), style: const TextStyle(color: Colors.white, fontSize: 22, fontWeight: FontWeight.w600)),
      ]),
    );
  }
}

class _Stat extends StatelessWidget {
  const _Stat({required this.label, required this.value, required this.color});
  final String label;
  final double value;
  final Color color;

  @override
  Widget build(BuildContext context) => Panel(
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Text(label, style: const TextStyle(color: C.mute)),
          const SizedBox(height: 4),
          Num(money(value), style: TextStyle(color: color, fontSize: 20, fontWeight: FontWeight.w700)),
        ]),
      );
}

class _ErrorView extends StatelessWidget {
  const _ErrorView({required this.error});
  final String error;

  @override
  Widget build(BuildContext context) => Center(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Column(mainAxisSize: MainAxisSize.min, children: [
            Text(t('تعذّر تحميل البيانات', 'Could not load your data'),
                style: const TextStyle(fontWeight: FontWeight.w700)),
            const SizedBox(height: 8),
            Text(error, style: const TextStyle(color: C.mute), textAlign: TextAlign.center),
            const SizedBox(height: 16),
            FilledButton(onPressed: store.load, child: Text(t('أعد المحاولة', 'Try again'))),
          ]),
        ),
      );
}
