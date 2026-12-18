# Ash — notes for agents

Read `HANDOFF.md` first for the current state and what is next.

## What this is
A native Android (Kotlin + Jetpack Compose) port of the "Ash" smoke-counter web app that Grok made (source came as `ash-source.zip`, React + TanStack Start). Behaviour and look follow that source; see the code map in `README.md`.

## Rules
- Keep behaviour the same as the web version unless Chris asks otherwise. The logic lives in `data/SmokeMath.kt` and has unit tests in `app/src/test`; add a test when you change a rule.
- Data is local only (SharedPreferences `ash`): key `ash-smokes-v1`, JSON `[{id, at}]`; key `ash-purchases-v1`, JSON `[{id, at, kind, cents, name, group, finishedAt?}]` — items of one shop visit share `group` and `at` (older entries without `group` use their own id) (kind: tobacco|papers|filters|other, price in euro cents). Don't change the format without a migration: existing installs must keep their log.
- Smokes may carry `tags` and `note`. Plan, past plans (`past-plans`, each with `until`), beaten cravings, reasons to quit and quit line live in prefs `ash-plan`; settings and export in `ash-settings`.
- Health and medicine text must stay sourced (NHS, HSE, WHO, Cochrane) and say it isn't medical advice. Keep it country-neutral; examples only.
- `versionCode` comes from the CI run number (`ASH_VERSION_CODE`); release tags are `v1.0.<run_number>`. The in-app updater compares against that number, so keep the tag format.
- Signing key is only in repo secrets (`ASH_KEYSTORE_B64`, `ASH_KEYSTORE_PASSWORD`, `ASH_KEY_ALIAS`, `ASH_KEY_PASSWORD`). Never commit a keystore or password.
- This repo is public: no personal names, hosts or real log data in code, tests or commits.
- Push, merge and release each need Chris's yes. Releases are made by running the workflow by hand with `publish` ticked (`gh workflow run build.yml -R BookahCoding/Ash -f publish=true`).

## How to check the real state
- `git log --oneline -5` and the GitHub Releases page (or `gh api repos/BookahCoding/Ash/releases/latest`) beat anything written here.
- CI: `gh run list -R BookahCoding/Ash -L 5`.

## Build
`./gradlew testDebugUnitTest assembleDebug` (JDK 17, Android SDK 35). On BookahPC see Dreaming Memory `tools/android-builds`.
