# Changelog

Notable changes to Kid Space, newest first. Version numbers match `versionName` in `app/build.gradle.kts`.

## 1.1 (2026-12-15)

- Before Android's Accessibility settings open, Kid Space now shows a pop-up that explains what app protection does and asks the parent to tap Agree or Decline. Only Agree opens the settings. The "Why this is needed" link is gone because the pop-up always shows that text.
- Fixed allowed apps closing right after they opened on Samsung phones. Floating helpers such as the edge panel and Game Tools were mistaken for a blocked app.
- App protection now blocks any app that has an icon in the app drawer and is not on the parent's list. Parts of the phone without an icon, such as permission pop-ups, Google sign-in and crash dialogs, stay open so allowed apps keep working.
- App installers, Settings, app stores, the file browser and Bixby stay blocked whether or not they have an icon.

## 1.0 (2026-11-13)

First public release.

- Kid home screen that shows only the apps a parent chose.
- App protection through an Accessibility service that sends the child home from any other app and closes the notification panel.
- Play timer with 15, 30, 45 and 60 minute presets, a custom time, or no limit, and a "Time's up" screen with an option to add 15 minutes.
- 4-digit parent PIN, stored as a salted PBKDF2 hash, with a growing lockout after 5 wrong tries.
- Emergency link on the PIN screen that opens the dialer.
- Optional Do Not Disturb during Kid mode and an optional backup guard that uses Usage access.
- Takes the home app role only while Kid mode runs, then hands it back to the parent's launcher.
- App data excluded from cloud backup and device-to-device transfer.
- 13 languages.
