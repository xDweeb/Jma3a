# Git workflow

The repository remote is `origin` at `https://github.com/xDweeb/Jma3a.git`. Before synchronization:

```powershell
git status --short --branch
git fetch origin
git log --oneline --decorate --graph HEAD..origin/main
```

If the worktree is clean or local changes are safely committed/stashed, update without creating an unexpected merge commit:

```powershell
git pull --ff-only
```

Then create a focused branch, review changes, and commit deliberately. Never add `mobile/android/local.properties`, `.env` files, keystores, `key.properties`, build outputs, or dependency caches. Pushing and deployment remain explicit user actions.
