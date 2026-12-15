import 'package:flutter/material.dart';

class C {
  static const green = Color(0xFF0E4D41);
  static const mint = Color(0xFFDDEFE7);
  static const bg = Color(0xFFF6F4EF);
  static const ink = Color(0xFF14231F);
  static const mute = Color(0xFF5B6762);
  static const line = Color(0xFFE6E2D8);
  static const amber = Color(0xFFE0A526);
  static const red = Color(0xFFB3432D);
}

ThemeData buildTheme() => ThemeData(
      useMaterial3: true,
      colorScheme: ColorScheme.fromSeed(seedColor: C.green, primary: C.green, surface: C.bg),
      scaffoldBackgroundColor: C.bg,
      appBarTheme: const AppBarTheme(backgroundColor: C.bg, foregroundColor: C.ink, elevation: 0),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: Colors.white,
        border: OutlineInputBorder(borderRadius: BorderRadius.circular(14), borderSide: const BorderSide(color: C.line)),
      ),
      filledButtonTheme: FilledButtonThemeData(
        style: FilledButton.styleFrom(
          backgroundColor: C.green,
          minimumSize: const Size.fromHeight(52),
          shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(26)),
        ),
      ),
    );
