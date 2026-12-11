# Contributor / agent guide

Read [README.md](README.md), [docs/PLAN.md](docs/PLAN.md) and [architecture progress](docs/architecture/progress.md) before changes. Detailed ownership and rationale live in `docs/architecture/{map,decisions,backlog,completion}.md`.

## Boundaries

- Scheduling rules belong to `domain`; no Android, persistence, UI or network I/O there.
- Data repositories depend on `ScheduleEffects`; platform implementations live in `application` and are bound in `di`.
- Shared preference keys and decoding belong to `SettingsPreferences`; defaults belong to `AppSettings`/`Defaults`. Preserve stored keys and remote field whitelists.
- Room v13, backup/share v1 and installed Android component names are compatibility contracts. Do not introduce destructive migration fallbacks.
- Use descriptive names and extract complex conditions into named booleans. Follow existing patterns; no new forwarding-only layers.
- Use isolated branches/worktrees and explicit staged paths; never commit another worktree's local changes. Dependency exceptions must name one file, one target and a reason, not a directory.

## Verification

- Node.js 22+: `npm run check`; regenerate dependency documentation with `npm run architecture:report`.
- Android: `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain`.
- Windows JDK: set `JAVA_HOME` to Android Studio's `jbr` directory (usually `C:\Program Files\Android\Android Studio\jbr`). Set `sdk.dir` in ignored `local.properties`, or export `ANDROID_HOME`.
- CI runs architecture contracts, warehouse validation, JVM tests, Android lint and APK builds. Do not suppress failures or equate tests with real-device notification coverage.

## Delivery

Follow `.agents/AGENTS.md`: each code release increases `versionCode`/`versionName`, adds CHANGELOG notes and updates `docs/PLAN.md`; documentation-only commits need no version bump. Changes go through PRs; squash only after checks pass. Pure UI extraction is tracked in `docs/architecture/completion.md` and must keep app → UI dependencies one-way.
