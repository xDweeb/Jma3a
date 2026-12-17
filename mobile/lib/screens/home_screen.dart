import 'package:flutter/material.dart';

import '../config/app_config.dart';
import '../shared/widgets/game_card.dart';
import '../theme/app_colors.dart';

class HomeScreen extends StatelessWidget {
  const HomeScreen({super.key});

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: SafeArea(
        child: CustomScrollView(
          slivers: [
            SliverPadding(
              padding: const EdgeInsets.fromLTRB(24, 28, 24, 16),
              sliver: SliverList.list(
                children: [
                  const _BrandMark(),
                  const SizedBox(height: 32),
                  Text(
                    AppConfig.appTagline,
                    style: Theme.of(context).textTheme.headlineLarge,
                  ),
                  const SizedBox(height: 10),
                  Text(
                    'La nouvelle application Android est prête à accueillir les jeux Jma3a.',
                    style: Theme.of(context).textTheme.bodyLarge,
                  ),
                  const SizedBox(height: 28),
                  Text(
                    'Nos jeux',
                    style: Theme.of(context).textTheme.titleLarge,
                  ),
                  const SizedBox(height: 14),
                  const GameCard(
                    title: 'Intrus',
                    subtitle: "Trouvez l'intrus parmi vous",
                    icon: Icons.style_rounded,
                    color: AppColors.atlasTeal,
                    available: true,
                  ),
                  const SizedBox(height: 12),
                  const GameCard(
                    title: 'Undercover',
                    subtitle: 'Devinez qui se cache',
                    icon: Icons.visibility_off_rounded,
                    color: AppColors.warmAmber,
                    available: true,
                  ),
                  const SizedBox(height: 12),
                  const GameCard(
                    title: 'Mafia',
                    subtitle: 'Prochainement',
                    icon: Icons.theater_comedy_rounded,
                    color: AppColors.tangerineCoral,
                    available: false,
                  ),
                  const SizedBox(height: 24),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _BrandMark extends StatelessWidget {
  const _BrandMark();

  @override
  Widget build(BuildContext context) {
    return Row(
      children: [
        Container(
          width: 48,
          height: 48,
          decoration: BoxDecoration(
            color: AppColors.atlasTeal,
            borderRadius: BorderRadius.circular(15),
          ),
          child: const Icon(
            Icons.auto_awesome_rounded,
            color: AppColors.moroccanCream,
          ),
        ),
        const SizedBox(width: 12),
        Text(
          AppConfig.appName,
          style: Theme.of(context).textTheme.headlineLarge
              ?.copyWith(color: AppColors.atlasTeal),
        ),
      ],
    );
  }
}
