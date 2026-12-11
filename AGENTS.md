# Contributor / agent guide

Read [README.md](README.md), [docs/PLAN.md](docs/PLAN.md) and [architecture progress](docs/architecture/progress.md) before changes. Detailed ownership and rationale live in `docs/architecture/{map,decisions,backlog,completion}.md`.

## Repository layout

- `app/` — the Android application: domain, data, application effects, notify/widget/icon/appfunctions entries, navigation, ViewModels and screens.
- `yohaku/` — git submodule pinned to a [kuailiaojie/Yohaku](https://github.com/kuailiaojie/Yohaku) release tag. It is a standalone Compose UI library (`io.github.kuailiaojie:yohaku`) consumed through the Gradle composite build declared in `settings.gradle.kts`.
- `warehouse/`, `netlify/`, `tools/` — course-source data, proxy/site and build/architecture gates.

## Boundaries

- Scheduling rules belong to `domain`; no Android, persistence, UI or network I/O there.
- Data repositories depend on `ScheduleEffects`; platform implementations live in `application` and are bound in `di`.
- Shared preference keys and decoding belong to `SettingsPreferences`; defaults belong to `AppSettings`/`Defaults`. Preserve stored keys and remote field whitelists.
- Room v13, backup/share v1 and installed Android component names are compatibility contracts. Do not introduce destructive migration fallbacks.
- UI dependencies are one-way: `app → yohaku`. The library contains only stateless Compose components, theme/tokens, bundled fonts and brand graphics; it must not reference `domain`, `data`, Android component names, launcher icons or app navigation. App-specific mapping (for example `design/CoursePalette.kt`, `ui/ClasstableTheme.kt`) stays in `app`.
- UI library changes belong in its own repository and PR, with its own build/test/lint CI. The integration PR updates the submodule pin and the `libs.versions.toml` coordinate together. Keep the submodule on a release tag, never a floating branch, and never edit files inside the submodule checkout from this repository.
- Use descriptive names and extract complex conditions into named booleans. Follow existing patterns; no new forwarding-only layers.
- Use isolated branches/worktrees and explicit staged paths; never commit another worktree's local changes. Dependency exceptions must name one file, one target and a reason, not a directory.

## Verification

- Fresh clone: `git clone --recurse-submodules <url>`; existing checkout: `git submodule update --init`. A missing submodule makes Gradle configuration fail.
- Node.js 22+: `npm run check`; regenerate dependency documentation with `npm run architecture:report`.
- Android: `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain`.
- Yohaku library (from `yohaku/`, or in its own CI): `./gradlew :yohaku:assembleDebug :yohaku:testDebugUnitTest :yohaku:lintDebug --console=plain`.
- Windows JDK: set `JAVA_HOME` to Android Studio's `jbr` directory (usually `C:\Program Files\Android\Android Studio\jbr`). Set `sdk.dir` in ignored `local.properties`, or export `ANDROID_HOME`.
- CI checks out submodules recursively and runs architecture contracts, warehouse validation, JVM tests, Android lint and APK builds. Do not suppress failures or equate tests with real-device notification coverage.

## Delivery

Follow `.agents/AGENTS.md`: each code release increases `versionCode`/`versionName`, adds CHANGELOG notes and updates `docs/PLAN.md`; documentation-only commits need no version bump. Changes go through PRs; squash only after checks pass. Pure UI extraction is tracked in `docs/architecture/completion.md` and must keep app → UI dependencies one-way.
