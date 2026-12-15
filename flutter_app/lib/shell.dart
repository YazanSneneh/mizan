import 'package:flutter/material.dart';
import 'package:supabase_flutter/supabase_flutter.dart';

import 'activity.dart';
import 'add.dart';
import 'home_tab.dart';
import 'i18n.dart';
import 'store.dart';
import 'theme.dart';
import 'widgets.dart';

/// Signed-in frame: three tabs and one always-visible Add button.
class Shell extends StatefulWidget {
  const Shell({super.key});

  @override
  State<Shell> createState() => _ShellState();
}

class _ShellState extends State<Shell> {
  int _tab = 0;

  @override
  void initState() {
    super.initState();
    store.load();
  }

  @override
  Widget build(BuildContext context) => L10n(builder: (context) {
        final pages = [const HomeTab(), const ActivityTab(), const _MoreTab()];
        return Scaffold(
          body: SafeArea(child: pages[_tab]),
          floatingActionButton: FloatingActionButton.extended(
            onPressed: () => showAddSheet(context),
            backgroundColor: C.green,
            foregroundColor: Colors.white,
            icon: const Icon(Icons.add),
            label: Text(t('إضافة', 'Add')),
          ),
          floatingActionButtonLocation: FloatingActionButtonLocation.centerFloat,
          bottomNavigationBar: NavigationBar(
            selectedIndex: _tab,
            onDestinationSelected: (i) => setState(() => _tab = i),
            destinations: [
              NavigationDestination(icon: const Icon(Icons.home_outlined), label: t('الرئيسية', 'Home')),
              NavigationDestination(icon: const Icon(Icons.receipt_long_outlined), label: t('الحركات', 'Activity')),
              NavigationDestination(icon: const Icon(Icons.more_horiz), label: t('المزيد', 'More')),
            ],
          ),
        );
      });
}

class _MoreTab extends StatelessWidget {
  const _MoreTab();

  @override
  Widget build(BuildContext context) => ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Panel(
            child: Column(children: [
              ListTile(
                leading: const Icon(Icons.language),
                title: Text(t('اللغة', 'Language')),
                subtitle: Text(t('English', 'العربية')),
                onTap: toggleLanguage,
              ),
              const Divider(height: 1),
              ListTile(
                leading: const Icon(Icons.logout),
                title: Text(t('تسجيل الخروج', 'Sign out')),
                onTap: () => Supabase.instance.client.auth.signOut(),
              ),
            ]),
          ),
          const SizedBox(height: 12),
          Panel(
            color: C.mint,
            child: Text(t('الديون والأهداف والتقارير تنضاف في المراحل القادمة.',
                'Debts, goals and reports arrive in the next phases.')),
          ),
        ],
      );
}
