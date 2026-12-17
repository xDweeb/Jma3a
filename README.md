# Jma3a

Jma3a is a Moroccan social party-games project. The existing React/Vite web application is the currently working product; the Flutter Android application is a new, intentionally small development foundation. Intrus and Undercover remain available in the web application and its source has not been relocated.

## Repository map

```text
Jma3a/
|-- .github/                 GitHub Pages deployment for the web app
|-- design/                  preserved brand sources and UI references
|-- docs/                    architecture, setup, and roadmap
|-- mobile/                  Flutter/Dart Android application
|-- public/                  web runtime assets and original asset drop
|-- scripts/                 web validation scripts
|-- src/                     existing React application
|-- package.json             web scripts and dependencies
`-- vite.config.js           Vite and GitHub Pages base-path configuration
```

The web application deliberately stays at the repository root so existing imports, GitHub Pages configuration, and history remain valid. See [Repository architecture](docs/architecture/repository.md) and the [design asset catalog](design/README.md).

## Run the existing web app

Requirements: Node.js 22 (matching CI) and npm.

```powershell
cd C:\Users\xdweb\OneDrive\Desktop\Jma3a
npm install
npm run validate:content
npm run dev
```

Build production files with `npm run build`. Vite uses `/` during local development and `/Jma3a/` for production builds. `.github/workflows/deploy.yml` still deploys `dist/` to GitHub Pages on pushes to `main`.

## Run the Flutter Android app

Requirements: Flutter at `C:\src\flutter`, JDK 17, and Android SDK at `C:\Android\SDK`.

```powershell
cd C:\Users\xdweb\OneDrive\Desktop\Jma3a\mobile
flutter pub get
flutter analyze
flutter test
flutter run
```

The generated application ID `com.example.jma3a_mobile` is temporary. Choose the permanent reverse-domain identifier before signing or publishing any Android build. Full instructions are in [Mobile development](docs/mobile/getting-started.md).

## Physical Android phone

1. Enable Developer options and USB debugging on the phone.
2. Connect it with a data-capable USB cable and accept the RSA authorization prompt.
3. Run `adb devices -l`; the device must appear as `device`, not `unauthorized`.
4. From `mobile/`, run `flutter devices`, then `flutter run -d <device-id>`.

No Android Studio, emulator, system image, or NDK is required for this workflow.

## Safe Git synchronization

Review before changing history or sharing work:

```powershell
git status --short --branch
git fetch origin
git log --oneline --decorate --graph HEAD..origin/main
git pull --ff-only
```

Use `git pull --ff-only` only after committing or safely stashing local work. This setup intentionally made no commit and did not push. More detail is in [Git workflow](docs/development/git-workflow.md).

## Current direction

See [project-roadmap.md](docs/project-roadmap.md) for the next milestones. The immediate focus is confirming the permanent package ID, implementing the Intrus vertical slice, and translating approved mockups into native Flutter widgets rather than embedding screenshots.
