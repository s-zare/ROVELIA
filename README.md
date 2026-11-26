# ROVELIA

**English** · [فارسی](README.fa.md) · [简体中文](README.zh-CN.md)

A simple, offline to-do and day planner for Android. It speaks English, Persian and Chinese, and it gets along with both the Persian (Jalali) and the Gregorian calendar.

Honestly, we just wanted a planner that stays on the phone. No account, no sign-up, not even internet access. You open it, see what today looks like, and get on with your day. That's it.

## What it does

- **Today view.** Pick a day from the week strip and your tasks show up in time order. Didn't get to something? One tap pushes it to tomorrow, time and reminder included.
- **Repeating tasks.** Daily or weekly. Every occurrence is its own task, so moving one study session won't mess up the rest.
- **Reminders that actually show up.** Notifications have *Done* and *Snooze 10 min* buttons, and they survive reboots and time-zone changes. Task titles stay off the lock screen unless you say otherwise.
- **Jalali or Gregorian.** Switch whenever you like. The Persian UI is fully right-to-left with Persian digits.
- **Widget and quick tile.** The home-screen widget tells you what's left for today, and the Quick Settings tile jumps straight into a new task.
- **Find stuff fast.** Search, filter by tag, priority or status, and see how your days, weeks and months went.
- **Make it yours.** Light, dark or system theme, wallpaper colors on Android 12+, and a reduced-motion option.

## Your data stays yours

Everything lives on your phone. The app doesn't even ask for network access, so there's no way for it to send your tasks anywhere.

Getting a new phone? Export a backup. It's encrypted with AES-256-GCM using a passphrase you pick (12+ characters). Write it down somewhere; without it the file won't open. Want a plain, readable file instead? There's a separate JSON export for that. The nerdy details are in [the security notes](docs/SECURITY_CHECKLIST.md).

## Install

Grab the latest APK from [Releases](../../releases). Works on Android 8.0 and up.

## Build it yourself

You'll need JDK 21 and the Android SDK (Platform 36.1, Build Tools 36.0.0). Android Studio sorts most of that out for you.

```sh
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

On Windows, use `gradlew.bat`. The APK lands in `app/build/outputs/apk/debug/`.

Under the hood: plain Java, XML layouts, ViewBinding, Material Components, Room and WorkManager.

## Help make it better

Spotted a bug or a weird translation? [Open an issue](../../issues). Pull requests are very welcome; just skim [CONTRIBUTING.md](CONTRIBUTING.md) first.

## More

[User guide](docs/USER_GUIDE.md) · [Architecture](docs/ARCHITECTURE.md) · [Database](docs/DATABASE_SCHEMA.md) · [Release signing](docs/RELEASE_SIGNING.md) · [Changelog](CHANGELOG.md)

Made by Mohammad and Sam under the [MIT license](LICENSE). If it helps you out, a ⭐ would make our day.
