# Changelog

Each section becomes the notes of the GitHub release with the same version.

## 0.21.2

- The protected list moved to `/data/system/notificationtamer/protected.list` (backup: `protected_backup.list`). Some root optimizer tools delete every `/data/system/*.txt` file, which emptied the list after a reboot. The old `.txt` files are read once, moved and removed.
- Toggling a switch updates the card in place instead of rebuilding the list, so the buttons no longer flash and the list keeps its scroll position.
- Reboot after updating (hook version 20).

## 0.21.1

- The protected list is also kept in a backup file, written at every boot and every change. If the list file is missing or cannot be read, it is restored from the backup.
- If neither can be read, changes are not saved during that boot, so a partial list cannot overwrite the saved one. The app shows a warning.
- Reboot after updating (hook version 19).

## 0.21.0

- Uses the modern libxposed API (102, works with 101) on LSPosed 2.x and Vector 2.1+.
- The legacy Xposed API 82 entry stays for older frameworks such as LSPosed 1.9.2.
- Log and hooks shows which framework and API loaded the module.
- Reboot after updating (hook version 18).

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
