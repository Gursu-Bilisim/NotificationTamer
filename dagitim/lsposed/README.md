# Notification Tamer

Keeps the persistent notifications of chosen apps from being swiped away and restores dismissed notifications
without restarting the app.

Since Android 14, ongoing notifications can be swiped away, and some apps do not post them again even after a
restart. Notification Tamer hooks the notification service in the system framework and works per app:

- **Persistent notifications:** the app's ongoing, foreground service and no-clear notifications cannot be swiped.
- **Channel protection:** every notification in a chosen channel becomes persistent and stops closing on tap.
- **Block deletion:** the app cannot remove its own protected notification, only update it.
- **Restore:** swiped notifications, and protected ones the app removed itself, can be posted again under the
  app's own package, silently, with their actions and tap intent.

Also: protected list export and import, search, sort and filter, a hook log, light, dark and custom color themes,
English and Turkish interface.

## Requirements

- Root and LSPosed, scope: **System Framework**
- Android 9 or later; tested on Android 16 and 17

Reboot after enabling the module.

## Source code, issues and translations

https://github.com/Gursu-Bilisim/NotificationTamer

## License

GPL-3.0-only. Copyright (C) 2026 Gürsu Bilişim (https://gursubilisim.com)
