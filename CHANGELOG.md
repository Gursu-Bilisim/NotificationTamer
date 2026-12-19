# Changelog

Each section becomes the notes of the GitHub release with the same version.

## 0.20.0

First public test release.

- Keeps the persistent notifications of chosen apps from being swiped away (`FLAG_NO_DISMISS`).
- Channel protection: every notification in a chosen channel becomes persistent and stops closing on tap.
- Block deletion: the app cannot remove its own protected notification, only update it.
- Restores swiped notifications, and protected ones the app removed itself, under the app's own package and silently.
- Start: force stops the app and sends it the boot broadcast.
- Protected list export and import with preview (merge, match, replace); search, sort and filter.
- Light, dark and custom color themes.
- English and Turkish; in-app language choice, also in Android 13+ per-app language settings.
- Hook log in English for bug reports.
