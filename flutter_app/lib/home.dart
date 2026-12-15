import 'package:flutter/material.dart';
import 'package:supabase_flutter/supabase_flutter.dart';

import 'i18n.dart';
import 'money.dart';
import 'theme.dart';

/// Phase 0 home: proves login, the database connection and the language switch.
/// The full Home, Add, Plan, Debts and Ask screens arrive in Phase 1.
class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key});

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  late final Future<double> _balance = _load();

  Future<double> _load() async {
    final r = await Supabase.instance.client.rpc('account_balance');
    return double.tryParse(r.toString()) ?? 0;
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: Text(t('ميزان', 'Mizan')),
        actions: [
          TextButton(onPressed: toggleLanguage, child: Text(t('English', 'عربي'))),
          IconButton(
            tooltip: t('خروج', 'Sign out'),
            onPressed: () => Supabase.instance.client.auth.signOut(),
            icon: const Icon(Icons.logout),
          ),
        ],
      ),
      body: ListView(
        padding: const EdgeInsets.all(20),
        children: [
          Container(
            padding: const EdgeInsets.all(20),
            decoration: BoxDecoration(color: C.green, borderRadius: BorderRadius.circular(24)),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(t('رصيدك الآن', 'Your balance now'), style: const TextStyle(color: Colors.white70)),
                const SizedBox(height: 8),
                FutureBuilder<double>(
                  future: _balance,
                  builder: (context, snap) {
                    if (snap.hasError) {
                      return Text('${snap.error}', style: const TextStyle(color: Colors.white));
                    }
                    if (!snap.hasData) {
                      return const SizedBox(height: 52, child: Align(alignment: Alignment.centerLeft, child: CircularProgressIndicator(color: Colors.white)));
                    }
                    return Row(
                      crossAxisAlignment: CrossAxisAlignment.baseline,
                      textBaseline: TextBaseline.alphabetic,
                      children: [
                        Num(money(snap.data!), style: const TextStyle(color: Colors.white, fontSize: 44, fontWeight: FontWeight.w700)),
                        const SizedBox(width: 8),
                        Text(t('د.أ', 'JOD'), style: const TextStyle(color: Colors.white, fontSize: 16)),
                      ],
                    );
                  },
                ),
              ],
            ),
          ),
          const SizedBox(height: 16),
          Container(
            padding: const EdgeInsets.all(16),
            decoration: BoxDecoration(
              color: C.mint,
              borderRadius: BorderRadius.circular(20),
            ),
            child: Text(
              t('هاي نسخة فلاتر التجريبية. باقي الشاشات تنضاف في المرحلة التالية.',
                  'This is the Flutter foundation build. The remaining screens arrive in the next phase.'),
            ),
          ),
        ],
      ),
    );
  }
}
