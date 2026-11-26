# Changelog

All notable changes to ROVELIA are listed here.

## [1.2.0]

### Added
- Simplified Chinese interface (简体中文), with Chinese date formats.
- "Snooze 10 min" button on reminder notifications.
- Home-screen widget showing how many tasks are left today and what's next.
- Quick Settings tile that opens the new-task editor.
- Optional wallpaper colors (Material You) on Android 12 and newer.

### Changed
- New encrypted backups use 600,000 PBKDF2 iterations. Older backups still restore.
- Backup import now rejects oversized or malformed files before touching your data.
- Release builds are shrunk and obfuscated.

### Fixed
- Reminders are rescheduled only after a restore or "move to tomorrow" is fully saved.
- Reminders come back when exact-alarm permission is granted again.
- Opening the same notification twice no longer stacks two editors.

## [1.1.0]

- Jalali calendar, Persian interface, repeating tasks, encrypted backups and statistics.
