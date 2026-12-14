# To-do (Android)

A personal to-do app built around ADHD-friendly reminders.

- **Today** list with carry-over, repeating tasks, drag to reorder, progress bar, upcoming tasks
- **Someday** list for goals and projects, with one-tap "→ Today"
- **Reminders**: fully editable schedules (set time, first unlock after a time, or repeating in a window), per-day selection, "only if tasks remain", and a pause after you tick something off
- **Home-screen widgets**: small (count + add) and large (count + add + top tasks)
- Quick add from the widget, notifications or the app, with voice input
- **Fitness**: exercises grouped by muscle (Legs, Back, Chest, Shoulders, Arms, Core) with search, set logging
  (weight × reps) and progress per exercise
- **Body weight**: tick a weigh-in task to enter a weight (or skip); the shown weight is the average of every
  entry from the last 7 days
- **OpenAthlete**: paste your calendar link under More; the next 7 days of sessions go on Today with Run/Gym tags,
  and gym sessions open a set-logging screen with the plan pre-filled
- **Themes**: six colour themes under More › Theme colour

Builds of other branches are test builds: their APK is attached to the workflow run, not published as a release.

## Getting the APK

Every push to `main` builds a signed APK. Open the repo's **Releases** page on your phone,
download the newest `todo-app-N.apk`, and install it (allow "Install unknown apps" for your
browser the first time). New builds install over the old one and keep your tasks.

## Backup

Tasks are stored on the phone and included in Android's automatic Google backup
(Settings › Google › Backup), which restores them on a new phone.
