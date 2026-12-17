import 'package:flutter_test/flutter_test.dart';
import 'package:jma3a_mobile/app/app.dart';

void main() {
  testWidgets('shows the Jma3a starter games', (tester) async {
    await tester.pumpWidget(const Jma3aApp());

    expect(find.text('Jma3a'), findsOneWidget);
    expect(find.text('Intrus'), findsOneWidget);
    expect(find.text('Undercover'), findsOneWidget);
    expect(find.text('Mafia'), findsOneWidget);
  });
}
