# Mobile development

The Flutter application is Android-first and currently provides a branded, tested starter screen. It does not yet port the React games.

## VS Code and phone launch

```powershell
cd C:\Users\xdweb\OneDrive\Desktop\Jma3a
code mobile
cd mobile
flutter pub get
adb devices -l
flutter devices
flutter run -d <device-id>
```

Install the VS Code Flutter extension if it is not already available. The Dart extension is installed with it.

## Verification

```powershell
flutter format --set-exit-if-changed lib test
flutter analyze
flutter test
flutter build apk --debug
```

The Android package is temporarily `com.example.jma3a_mobile`. Replace it only after the permanent domain/package naming decision, and before release signing or store publication.

The categorized `assets/` folders are intentionally empty placeholders. Design mockups are not runtime assets. Add only approved, optimized runtime artwork and declare it in `pubspec.yaml` when code actually uses it.
