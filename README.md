# Deadlines

An Android app for students, for keeping CATs, assignments, projects and exams in one place. It shows what's due
first, warns of busy stretches before they arrive, and reminds you a day before and three hours before each deadline.
Kotlin, Jetpack Compose, Room and WorkManager, with no account and nothing sent anywhere.

<p>
  <img src="docs/screenshots/home.png" width="270" alt="The home screen: a Next up card counting down to tonight's socket chat lab, a two-week bar chart with three red bars warning of a busy stretch from Monday to Wednesday, then overdue, today and next-7-days sections with each deadline's unit, weight and countdown">
  <img src="docs/screenshots/edit.png" width="270" alt="Editing CAT 2: the title, a row of unit chips with BSD 3204 selected, kind chips with CAT selected, the due date Mon 21 Dec 2026 at 09:00, a 15% weight and notes">
  <img src="docs/screenshots/home-dark.png" width="270" alt="The home screen in the dark theme">
</p>

**[Download the APK](https://github.com/LEONARD-CCNA/deadline-tracker/releases/latest)** for Android 8 or newer.

## Why

A semester at university is a pile of deadlines from five or six units, each announced in a different class or group
chat. They're easy to lose track of, and they bunch up: three CATs in one week is normal. This app answers three
questions at a glance: what's next, what's late, and which week is going to be hard.

## What it does

- **Groups by urgency**: overdue, today, tomorrow, the next 7 days, later and done, each sorted soonest first, with
  "today" meaning today in your own time zone.
- **Counts down** in plain words: "in 3 h 20 min", "in 2 days 4 h", "19 h late".
- **Shows the next two weeks** as a bar per day, and calls out a busy stretch when three or more deadlines fall
  within three days, so you can start early.
- **Reminds you** a day before and three hours before each deadline. Finishing, moving or deleting a deadline
  updates its reminders, and a reminder checks the deadline is still open before it fires. Each one has a
  "Mark done" button, and says how long is really left even if Android delivers it late.
- **Colours each unit** and keeps the unit code next to the colour, so nothing depends on colour alone.
- **Undoes deletes** from a snackbar, and works in light and dark themes.

## How it's built

```text
model/      the data classes and the scheduling rules: groups, countdowns, workload,
            busy stretches, reminder times. Plain Kotlin, tested without Android.
data/       Room database and DAOs, and the Repository: the one place that changes
            deadlines, so reminders always follow
reminders/  WorkManager: one job per reminder, tagged by deadline, and the notification
ui/         Compose screens, ViewModels, and the theme
```

- **The rules are plain functions.** Which group a deadline is in, how a countdown reads, where the busy stretches
  are and when to remind are functions of the deadlines, the time and the time zone. Tests run them at a fixed
  moment instead of whatever time it is when CI runs.
- **One way to change data.** Screens never write to the database directly. The repository saves the deadline and
  then schedules or cancels its reminders, so the two can't drift apart.
- **Reminders survive reboots.** WorkManager keeps scheduled work across restarts, and each reminder looks the
  deadline up when it fires, so a deadline finished since stays quiet.
- **Asks for notifications in context.** On Android 13 and later, a card on the home screen explains that reminders
  are off and asks for permission only when the student taps "Turn on".
- **No dependency injection framework.** A small `AppContainer` builds the database, clock and scheduler. Tests
  build their own with an in-memory database, a fixed clock and a fake scheduler.

The toolchain is current as of December 2026: AGP 9.5 with built-in Kotlin, Compose 1.13 (compileSdk 37.1), Room
2.8 through KSP, WorkManager 2.12 and Navigation 2.10. The app supports Android 8 (API 26) and up.

## Tests

`./gradlew testDebugUnitTest` runs 48 tests on the JVM, with Robolectric for the Android parts:

- **The rules** (22 tests): every group boundary, "today" in Nairobi time rather than UTC, countdown wording, due
  labels, the two-week workload, busy stretches (and merging overlapping ones), reminder times and wording, form
  validation, and the home screen built from a sample week.
- **The data** (9): saving schedules reminders, finishing cancels them, unticking brings them back, delete and
  undo keep the id, unit codes are tidied and unique, and the ViewModels follow the database.
- **Reminders** (8): WorkManager gets two jobs with the right delays, rescheduling replaces them, cancelling clears
  them, and a reminder shows the right text, or nothing at all for finished work or without permission.
- **The screens** (5): the whole app driven like a student would: the home screen, ticking a deadline done, a new
  deadline missing its name and day, editing and saving, and deleting with Undo.
- **Screenshots** (4): Roborazzi renders the screens above. `./gradlew recordRoborazziDebug` writes them to
  `docs/screenshots`.

CI builds the app, runs the tests and Android lint, and builds the release APK with R8 on every push. Publishing a
release on GitHub runs the tests again and attaches the APK to it.

## Run it

Open the project in Android Studio and run the `app` configuration, or:

```bash
./gradlew installDebug        # onto a connected phone or emulator
./gradlew testDebugUnitTest   # the tests
```

You need JDK 17 or newer and the Android SDK with platform 37.1.

## What I practised

- **Android with Kotlin**: Compose, ViewModels with StateFlow, Room, WorkManager, runtime permissions and
  notifications.
- **Software engineering**: keeping the rules in plain functions, one repository as the only writer, and small,
  explicit dependencies.
- **Testing**: a fixed clock and time zone, in-memory databases, WorkManager's test tools, Compose UI tests and
  screenshot tests, all on the JVM.

## Known limits

- One phone only: there's no sync or backup beyond Android's own app backup.
- Reminder times are fixed at a day and three hours before; they can't be changed in the app yet.
- The APK is signed with a development key, so it's for trying out, not for the Play Store.

## Licence

MIT.
