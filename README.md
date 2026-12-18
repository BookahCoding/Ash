# Ash — a daily smoke counter (native Android)

A native Kotlin + Jetpack Compose port of the Ash web app (originally made in a Grok preview with React / TanStack Start).

## What it does

- **Log a smoke** — the big bottom button adds one for right now and restarts the timer. Undo appears on the button for a few seconds after every change.
- **Since last** — live time since the latest smoke (`hh:mm:ss`, with days when longer), plus "Last at 09:40" / "Last yesterday at …".
- **Today / This week** — counts. The week starts on Monday. A line compares today with yesterday.
- **Per day** — bar chart for 7, 14 or 30 days. Today is the dark bar. Tap a bar to see its date and count.
- **Times** — every smoke from the last 45 days, newest first, grouped by day. The bin removes one (with undo). Older smokes still count in the chart.
- **Add time** — log one you forgot (date picker, then time picker). Future times are refused.
- **Reasons** — after logging, pick what's going on (coffee, after a meal, stress, …) or add your own; **Triggers** shows the most common ones over 30 days.
- **Quit plans** — quit on a set day, or cut down over 1–4 weeks with daily limits (shown on the chart). The plan card shows today's count vs limit, then smoke-free time, money saved and health milestones after quit day.
- **Craving helper** — 5-minute timer with paced breathing, your own reasons to quit, swaps for your top triggers and a call button for your quit line (set in Settings).
- **Tips** — from NHS, HSE, WHO and Cochrane reviews (medicines and support, which smokes to cut first, before quit day, slips). Not medical advice.
- **Export** — Settings → choose any folder via Android's folder picker (e.g. the Nextcloud app), daily/weekly/monthly, JSON and/or CSV (a day-by-day summary with that day's plan limit, every smoke, purchases). No server details or passwords are stored.
- **Tobacco tab** (swipe left/right to switch tabs) — log a shop visit with one or more items (tobacco, papers, filters, other), each with its own price, pre-filled from the last one of that kind. It shows the current tobacco (days open, smokes from it, cost per smoke, when it will likely run out based on the last three), spending (this month, this year, per month, per smoke, yearly pace), a per-month chart and every purchase with how long it lasted. A tobacco ends when the next one is bought, or when you tap **Finished it**.
- **⋮ menu → Clear history** — asks first, and can still be undone.
- **Updates** — the app checks GitHub for a newer release each time it opens and shows a small Download banner; ⋮ → About & updates checks by hand.

Everything is stored only on the phone (app-private storage). Android's own backup includes it if you have device backup on.

## Install

Every push to `main` builds a signed APK (downloadable from the Actions run). A release is published only when the **Build APK** workflow is run by hand with **publish** ticked; it then appears under **Releases**, and the app's "Check for updates" finds it. On the phone, open the latest release, download `Ash-1.0.N.apk` and open it (allow installs from your browser when Android asks). Newer releases install over the old one and keep your data.

## Build it yourself

Android Studio (Ladybug or newer) or the command line with JDK 17 and the Android SDK:

```
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # date/count logic tests
```

## Code map

| File | What it holds |
| --- | --- |
| `app/src/main/java/com/bookah/ash/data/SmokeMath.kt` | dates, counts, chart data, text (port of `smoke.ts`) |
| `app/src/main/java/com/bookah/ash/data/SmokeStore.kt` | saved log (port of `smoke-store.ts`) |
| `app/src/main/java/com/bookah/ash/ui/AshViewModel.kt` | actions, undo, double-tap guard |
| `app/src/main/java/com/bookah/ash/ui/AshScreen.kt` | the screen (port of `ash-app.tsx`) |
| `app/src/main/java/com/bookah/ash/ui/Parts.kt` | chart, add-time form, clear dialog |
| `app/src/main/java/com/bookah/ash/data/Purchases.kt` | purchases: storage and the lasted / spending math |
| `app/src/main/java/com/bookah/ash/ui/TobaccoTab.kt` | Tobacco tab and the purchase sheet |
| `app/src/main/java/com/bookah/ash/data/Plan.kt` | quit plans: limits, status, milestones, swaps, storage |
| `app/src/main/java/com/bookah/ash/data/Export.kt` | scheduled export (WorkManager + folder picker) |
| `app/src/main/java/com/bookah/ash/ui/PlanUi.kt` | plan card, plan sheet with tips, craving helper |
| `app/src/main/java/com/bookah/ash/ui/Reasons.kt` | reason sheet and Triggers |
| `app/src/main/java/com/bookah/ash/ui/Settings.kt` | settings sheet |
| `app/src/main/java/com/bookah/ash/ui/Theme.kt` | colours and fonts (port of `styles.css`) |

## CI signing

The workflow signs release APKs with a key held in repository secrets (`ASH_KEYSTORE_B64`, `ASH_KEYSTORE_PASSWORD`, `ASH_KEY_ALIAS`, `ASH_KEY_PASSWORD`). Without them it falls back to a debug key.

## Fonts

Outfit and DM Mono are bundled under the SIL Open Font License 1.1 (see `FONTS-LICENSE.md`).

## License

MIT — see `LICENSE`. The bundled fonts keep their own license (OFL 1.1).
