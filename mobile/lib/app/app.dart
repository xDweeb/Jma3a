import 'package:flutter/material.dart';

import '../config/app_config.dart';
import '../routing/app_router.dart';
import '../theme/app_theme.dart';

class Jma3aApp extends StatelessWidget {
  const Jma3aApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: AppConfig.appName,
      debugShowCheckedModeBanner: false,
      theme: AppTheme.light,
      initialRoute: AppRoutes.home,
      onGenerateRoute: AppRouter.onGenerateRoute,
    );
  }
}
