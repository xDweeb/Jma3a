# Repository architecture

Jma3a is a single repository with two independently runnable clients.

- The root React/Vite application is the established web client. Its `src/`, `public/`, package files, base path, and GitHub Pages workflow remain in place.
- `mobile/` is an Android-first Flutter client with no dependency on the web build.
- `design/` preserves source-quality visual references outside runtime bundles.
- `docs/` records shared development decisions and operational setup.

The Flutter source is grouped by responsibility: `app` owns the root widget, `config` application constants, `theme` exact brand tokens, `routing` navigation, `screens` page composition, `shared/widgets` reusable UI, `games` feature modules, and `core/utils` cross-cutting helpers. This is intentionally modest and can grow by feature without adopting a state-management or routing package prematurely.

The web app reads its runtime Intrus artwork from `public/assets/games/intrus`. Design-library copies must not replace those paths.
