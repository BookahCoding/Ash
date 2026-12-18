# Handoff

_Updated: 2026-12-18_

## Done
- Full native port of the web app: log button with undo, live since-last timer, today/week counts, compare with yesterday, per-day chart (7/14/30, tap a bar), times list (45 days, grouped, remove with undo), add a past time (date + time pickers), clear history with undo.
- ⋮ → About & updates: shows the version and checks the latest GitHub release.
- Unit tests for the date/count logic. GitHub Actions builds a signed release APK on every push to `main`; running the workflow by hand with `publish` ticked makes release `v1.0.<run>`.

## Added 2026-12-18 (released as v1.0.39)
- Yesterday comparison is by the same time of day (`SmokeMath.yesterdayByNow`, `vsYesterday`).
- Export: `ash-days.csv` + `days` in JSON (smokes, plan_limit, vs_limit, within_limit, cravings_beaten, spent_eur). Past plans kept in `past-plans` with `until` (`PlanMath.dailyLimit`).

## Added 2026-12-17 (home-screen widget, released as v1.0.33)
- `widget/AshWidgetProvider.kt` + `res/layout/widget_ash.xml`: classic RemoteViews widget with live Chronometers (since last / smoke-free, countdown to next smoke), today vs limit, note, tip, + Log. Content from `data/WidgetState.kt` (tested).
- Stores are now process-wide singletons (`SmokeStore.get`, `PurchaseStore.get`, `PlanStore.get`) so widget and app share data.
- Redraws: on data change (ViewModel), + Log, countdown end / midnight / day end (inexact AlarmManager window), 30-min system refresh.

## Added 2026-12-15 (pacing, released as v1.0.29)
- Plan spacing is recalculated after every smoke: time left until the day ends / smokes left (`PlanMath.pace`, `todayLine`).
- Setting "My day ends around" (21:00–02:00, default 23:00), stored as `day-end-hour` in `ash-settings`.

## Added 2026-12-12, later (main screen plan info, released as v1.0.24)
- Under "Since last": next time that fits the plan's spacing / smokes left / over-limit note (`PlanMath.todayLine`).
- Today count shows the day's limit; Tip card with Another tip (`data/Tips.kt`).
- Branch `feature/widget` (home-screen widget) was abandoned: Chris meant the app's main screen. Not merged.

## Added 2026-12-12 (released as v1.0.19)
- Quit plans (set day / 1–4 week taper), plan card, chart limits, craving helper, tips, quit line, smoke-free tracking.
- Already on main but not released: reasons/triggers after logging, Settings sheet, scheduled export to a picked folder.
- Taper ladder: even steps from ~85% to ~25% of baseline (12/day over 3 weeks = 10, 9, 7, 6, 4, 3).
- Next: Chris tries it on the phone.

## Added 2026-12-09, second round (released as v1.0.11)
- Swipe between Smokes and Tobacco (HorizontalPager; header and tab switch pinned at the top).
- Multi-item purchases: one visit, several items with their own prices (`group` field). Edit/remove works on the whole visit.
- Update check on app start with a Download banner.

## Added 2026-12-09 (released as v1.0.8)
- Tobacco tab: purchase log (tobacco/papers/filters/other), current tobacco with run-out estimate, spending stats, per-month chart, purchase list with edit/remove. Tests in `PurchaseMathTest`.

## Released
- v1.0.39: same-time yesterday comparison, day-by-day export with plan limits — https://github.com/BookahCoding/Ash/releases/tag/v1.0.39
- v1.0.33: home-screen widget — https://github.com/BookahCoding/Ash/releases/tag/v1.0.33
- v1.0.29: spacing recalculated after every smoke, day-end setting — https://github.com/BookahCoding/Ash/releases/tag/v1.0.29
- v1.0.24: main-screen plan line, limit label, tip card — https://github.com/BookahCoding/Ash/releases/tag/v1.0.24
- v1.0.19: reasons/triggers, export, quit plans, craving helper — https://github.com/BookahCoding/Ash/releases/tag/v1.0.19
- v1.0.11: swipe tabs, multi-item purchases, update check
- v1.0.8: Tobacco tab — https://github.com/BookahCoding/Ash/releases/tag/v1.0.8
- v1.0.4 (first release, signed with the real key): https://github.com/BookahCoding/Ash/releases/tag/v1.0.4

## Not verified yet
- Not yet tested on a phone.
- Chris does the feel test on his phone.

## Ideas, not started
- Import from the web app's localStorage (export JSON there, import here).
- Home-screen widget with a one-tap "log" button.
- An intent or other hook so agents can log or read counts.
