# ROVELIA – Testing

## Test suites

| Kind | Location | What it covers |
|---|---|---|
| JVM unit tests | `app/src/test/java/com/smarttask/unit` | validation, Jalali conversion, overdue rules, filtering, sorting, statistics |
| Robolectric | `app/src/test/java/com/smarttask/robolectric`, `app/src/test/java/com/smarttask/presentation` | Room CRUD and schema reopen, backup round trips, reminders, localization, date pickers |
| Instrumentation | `app/src/androidTest` | app start-up on a device or emulator |

## Running

```sh
./gradlew :app:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest   # needs a device or emulator
```

Reports are written to `app/build/reports/tests/`.

## Manual checks before a release

- Install over an existing build that already has tasks, then confirm nothing is lost.
- Create a reminder a few minutes ahead, lock the phone and confirm it fires; check that the lock-screen version hides the title.
- Reboot and change the time zone, then confirm upcoming reminders still fire.
- Export an encrypted backup, wipe the data, restore it. Try a wrong passphrase and confirm existing tasks stay untouched.
- Switch to Persian and check RTL layout, Persian digits and large font sizes.
