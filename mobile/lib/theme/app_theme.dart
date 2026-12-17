import 'package:flutter/material.dart';

import 'app_colors.dart';

abstract final class AppTheme {
  static ThemeData get light {
    final colorScheme = ColorScheme.fromSeed(
      seedColor: AppColors.atlasTeal,
      brightness: Brightness.light,
      primary: AppColors.atlasTeal,
      secondary: AppColors.tangerineCoral,
      tertiary: AppColors.warmAmber,
      surface: AppColors.moroccanCream,
      onSurface: AppColors.midnightInk,
    );

    return ThemeData(
      useMaterial3: true,
      colorScheme: colorScheme,
      scaffoldBackgroundColor: AppColors.moroccanCream,
      textTheme: const TextTheme(
        headlineLarge: TextStyle(
          color: AppColors.midnightInk,
          fontWeight: FontWeight.w800,
        ),
        titleLarge: TextStyle(
          color: AppColors.midnightInk,
          fontWeight: FontWeight.w700,
        ),
        bodyLarge: TextStyle(color: AppColors.midnightInk),
      ),
      cardTheme: const CardThemeData(elevation: 0, margin: EdgeInsets.zero),
      filledButtonTheme: FilledButtonThemeData(
        style: FilledButton.styleFrom(
          backgroundColor: AppColors.warmAmber,
          foregroundColor: AppColors.midnightInk,
          minimumSize: const Size.fromHeight(54),
          textStyle: const TextStyle(fontSize: 17, fontWeight: FontWeight.w700),
        ),
      ),
    );
  }
}
