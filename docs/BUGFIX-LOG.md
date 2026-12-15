# Equate Extend: bug and fix log

A short reference for the bugs that were hard to find, so a similar failure can be
recognised faster next time, and so an old build can be rolled back to knowingly.

Keep entries short: symptom, cause, fix. Add the commit or tag when one exists.

## Rollback points

| Point | What it holds |
| --- | --- |
| GitHub tag `v2.2.0` (commit `11f68dd`) | The released 2.2.0 source |
| Local tag `backup-2.2.0-rc1-edge-fixes45` | Pre-merge state of the Edge fixes branch |
| Branch `backup/pre-merge-chamfer` | Same pre-merge state (`355a62d`) |
| `Shared\backups\EquateExtend-source-c041446-2026-12-14.zip` | Source snapshot of `main` after the 2.2.0 docs (c041446) |
| `Shared\restore-points\*.zip` | Older restore points (chamfer overhaul, trig fixes) |
| `Shared\equateextend-2.2.0.apk` | The released, signed APK |

## Fixes

| Symptom | Cause | Fix |
| --- | --- | --- |
| Black/white screen on launch | `CalcActivity` never called `setContentView()`, so the Activity had no layout | Added `res/layout/activity_calc.xml` and the `setContentView()` + `Calculator` init call |
| "App not installed" / APK appears invalid on Android 11+ | The APK was unsigned; Android refuses unsigned packages | Sign release builds with the keystore (the debug keystore was the first working test) |
| `ClassNotFoundException` crash on a fresh install | Java package declarations and imports did not match the manifest namespace; old `android.support.v4` classes were mixed with AndroidX | Moved sources into matching packages (`ec9f08e`), replaced support-v4 layout classes with AndroidX, rebuilt with AGP 8.4/Gradle 8.6/JDK 17 |
| `InflateException` on launch | A layout view had no explicit `android:layout_width`/`layout_height` | Declared both attributes on the view |
| Crash while dragging sections to reorder in Settings (`IndexOutOfBoundsException`) | The mutable `dragIndex` field was read inside `section.post()` after it had already reset to -1 | Capture `dragIndex` into a final local at `ACTION_UP` before posting |
| Utilities drag-to-reorder swallowed by the scroll view in landscape | The scroll container consumed the drag | Fixed the gesture handling so the row keeps the drag (`355a62d`) |
| Wrong history timestamps ("Apr 1") and timestamps on non-currency results | Formatting used a fixed pattern and every conversion got a stamp | Locale-aware formatting, and only currency conversions show a timestamp (`355a62d`) |
| "Speed Of Sound", "Inches Of Mercury" in history | Country-word matching capitalised connecting words | Exclude `of`, `and`, `the`; tightened the nationality match so "British thermal unit" keeps `unit` lowercase (`11f68dd`) |
| Unit key text and the » arrow drifted off centre | The fraction halves and the arrow were centred as separate boxes | Centre the fraction block and each half inside it (`355a62d`, build 43) |
| Tapping the portrait history handle closed the keypad | A tap was treated as a drag | A drag past halfway closes it, a tap does nothing; tapping the closed handle still reopens (`355a62d`) |
| Edge unit keys looked smaller than Material's | A 2dp-per-side inset on Edge's square keys | Removed the inset, then restored 1dp as the final compromise (builds 44/45) |
| F-Droid warned about an insecure Gradle wrapper | Wrapper without a checksum | Gradle 9.6.0 wrapper with `distributionSha256Sum` (`3d5696a`) |
| Dialog shadows, dividers, widths and fading list edges looked wrong in Edge | Many small drawing details | Series of dialog polish fixes (`94fe2d5` … `803d4cb`) |
| A toast raised from a dialog's OK click could vanish | The toast was attached to the dialog window while that window was being dismissed | Refresh runs after dismissal, and the toast falls back to the activity root if its parent is detached (this session) |
| Value shown as `6.2137E-1` style after a unit conversion | Digit-count based formatting | Not a bug: E notation only appears for extreme pairs (picometres, parsecs, light years, eV). Left as is |
| Currency Sources dialog saves toggles and home currency on Cancel | Each toggle writes its preference immediately; only the drag order waits for OK | **Open**, issue #1: keep a working copy and apply it on OK |
