import 'package:flutter/material.dart';

import '../../theme/app_colors.dart';

class GameCard extends StatelessWidget {
  const GameCard({
    required this.title,
    required this.subtitle,
    required this.icon,
    required this.color,
    required this.available,
    super.key,
  });

  final String title;
  final String subtitle;
  final IconData icon;
  final Color color;
  final bool available;

  @override
  Widget build(BuildContext context) {
    return Card(
      color: color,
      clipBehavior: Clip.antiAlias,
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(24)),
      child: InkWell(
        onTap: available
            ? () {
                ScaffoldMessenger.of(context).showSnackBar(
                  SnackBar(content: Text('$title arrive bientôt sur mobile.')),
                );
              }
            : null,
        child: Padding(
          padding: const EdgeInsets.all(20),
          child: Row(
            children: [
              Container(
                width: 58,
                height: 58,
                decoration: BoxDecoration(
                  color: AppColors.moroccanCream.withValues(alpha: 0.94),
                  borderRadius: BorderRadius.circular(18),
                ),
                child: Icon(icon, color: AppColors.midnightInk, size: 30),
              ),
              const SizedBox(width: 16),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(title, style: Theme.of(context).textTheme.titleLarge),
                    const SizedBox(height: 4),
                    Text(subtitle),
                  ],
                ),
              ),
              Icon(
                available ? Icons.arrow_forward_rounded : Icons.lock_outline,
                color: AppColors.midnightInk,
              ),
            ],
          ),
        ),
      ),
    );
  }
}
