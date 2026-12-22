# HabitTracker 2.0 — Manual QA Checklist

This checklist is for final hands-on verification. Passing automated CI does not replace these checks. Record device, Android version, app build/commit, date, and result.

## Test setup
- Device/emulator: ____________________
- Android version: ____________________
- Build/commit: ____________________
- Test date: ____________________
- Tester: ____________________

Use a test device or emulator and non-critical test data. Do not uninstall an existing installation containing data you need to keep.

## A. Installation and startup
- [ ] Fresh install launches without a crash.
- [ ] Dashboard and empty states display correctly.
- [ ] Navigate between Home, Habits, Mood, and Settings; each destination opens and returns correctly.
- [ ] Close and relaunch the app; it opens normally.
- [ ] Verify Light, Dark, and System appearance modes.

## B. Existing-install migration
Perform only on a test installation containing legacy SharedPreferences data.
- [ ] Upgrade over the legacy app without clearing app data.
- [ ] Confirm habits retain descriptions, targets, schedules, completion dates, and completion notes.
- [ ] Confirm mood entries and notes are present.
- [ ] Confirm saved theme and hydration interval are retained.
- [ ] Restart the app and confirm records/settings remain.
- [ ] Confirm the safety backup pre_room_migration_backup.json is created (debug inspection only).
- [ ] Confirm legacy SharedPreferences data has not been cleared.
- [ ] If Room already contains records but the migration marker is absent, confirm migration fails safely without overwriting those records.

## C. Habit records and dashboard
- [ ] Create, edit, and delete a habit.
- [ ] Mark a habit complete and incomplete.
- [ ] Add, edit, and clear a completion note.
- [ ] Confirm completion history and notes remain after restart.
- [ ] Confirm dashboard totals/progress update after habit changes.
- [ ] Confirm scheduled days and target-per-day values remain correct.

## D. Mood records
- [ ] Add a mood check-in with a note.
- [ ] Edit a mood entry and verify other check-ins remain intact.
- [ ] Delete one mood entry and confirm other entries remain.
- [ ] Restart and confirm mood history and insights still load.

## E. Backup export and restore
- [ ] Export a JSON backup using the system document picker.
- [ ] Confirm the selected destination contains a non-empty JSON file.
- [ ] Make a distinct test change to a habit and mood entry.
- [ ] Import the exported backup and confirm habits, moods, completion notes/history, theme, and hydration interval are restored.
- [ ] Confirm the app applies the restored theme and refreshes the hydration schedule.
- [ ] Import an invalid/malformed JSON file; confirm it is rejected and existing data remains unchanged.
- [ ] Cancel export/import pickers; confirm the app remains usable.

## F. Theme and hydration reminders
- [ ] Select Light, Dark, and System; confirm the UI updates immediately.
- [ ] Force-stop and relaunch after changing theme; confirm the mode persists.
- [ ] Set a hydration interval and save; confirm the displayed schedule updates.
- [ ] Restart device/app and confirm the reminder schedule remains configured.
- [ ] On Android 13+, verify notification behavior when permission is granted and denied.
- [ ] Confirm changing the interval replaces the previous schedule rather than creating duplicate reminders.

## G. Home-screen widget
- [ ] Add the HabitTracker widget to the home screen.
- [ ] Confirm it displays current habit progress.
- [ ] Complete/uncomplete a habit and confirm the widget refreshes.
- [ ] Tap the widget and confirm it opens the expected app screen.
- [ ] Restart launcher/device and confirm the widget remains functional.

## H. Layout and accessibility smoke test
- [ ] Check a small phone screen and a larger phone/tablet or emulator size.
- [ ] Check portrait and landscape if supported.
- [ ] Check default and larger font/display scaling.
- [ ] Confirm text is readable, controls are not clipped, and scrolling reaches each screen bottom.
- [ ] Check light/dark themes for readable text, icons, dialogs, and empty states.

## Results and defects
| Area | Pass / Fail / Blocked | Notes / issue reference |
|---|---|---|
| Installation/startup | | |
| Existing-install migration | | |
| Habits/dashboard | | |
| Mood records | | |
| Backup export/restore | | |
| Theme/hydration | | |
| Widget | | |
| Layout/accessibility | | |

**Release gate:** Do not mark the pull request ready or merge until applicable checks pass, or remaining failures are documented and explicitly accepted.