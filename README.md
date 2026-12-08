# To-do (Android)

A personal to-do app built around ADHD-friendly reminders.

- **Today** list with carry-over, repeating tasks, drag to reorder, progress bar, upcoming tasks
- **Someday** list for goals and projects, with one-tap "→ Today"
- **Reminders**: fully editable schedules (set time, first unlock after a time, or repeating in a window), per-day selection, "only if tasks remain", and a pause after you tick something off
- **Home-screen widgets**: small (count + add) and large (count + add + top tasks)
- Quick add from the widget, notifications or the app, with voice input

## Getting the APK

Every push to `main` builds a signed APK. Open the repo's **Releases** page on your phone,
download the newest `todo-app-N.apk`, and install it (allow "Install unknown apps" for your
browser the first time). New builds install over the old one and keep your tasks.

## Backup

Tasks are stored on the phone and included in Android's automatic Google backup
(Settings › Google › Backup), which restores them on a new phone.
