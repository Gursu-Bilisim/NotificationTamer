# Notification Tamer

LSPosed module that keeps the persistent notifications you choose from being swiped away and restores
dismissed ones without restarting the app.

Since Android 14, ongoing notifications can be swiped away. A removed notification only comes back when its
app posts it again, and some apps (Brevent, for example) do not repost it even after a restart. Notification
Tamer hooks `NotificationManagerService` in `system_server` and works per app:

- **Persistent notifications:** the app's ongoing, foreground service and no-clear notifications get
  `FLAG_NO_DISMISS`, the flag Android 14+ already uses for media and call notifications. They cannot be swiped.
- **Channel protection:** every notification in a chosen channel becomes ongoing and stops closing on tap.
- **Block deletion:** the app cannot remove its own protected notification, only update it. When the app posts a
  newer protected notification in the same channel, the older one may still be removed.
- **Restore:** swiped notifications and protected ones the app removed itself are kept in memory. Restore posts
  the copy again under the app's own package and uid, silently, with its actions and tap intent.

Other features: protected list export and import (merge, match or replace, with a preview), search, sort and
filter, a hook log, light and dark themes with custom colors.

## Requirements

- Root and an Xposed framework, scope **System Framework**:
  - LSPosed 2.x or Vector 2.1+: loaded through the modern libxposed API (101 or later).
  - LSPosed 1.9.2, Vector 2.0 and older: loaded through the legacy Xposed API 82. This path is expected to
    work but has not been tested since 0.21.0. Please report how it goes.
- Android 9 (API 28) or later. Tested on Android 16 (LineageOS 23) and Android 17 (BaikalOS). Code paths for
  Android 9, 10 and 11 exist but are not tested.
- The APK contains only Java code and runs on 32-bit and 64-bit devices.

## Install

1. Download `NotificationTamer-v<version>.apk` from [Releases](https://github.com/Gursu-Bilisim/NotificationTamer/releases)
   or build it yourself (below).
2. Install it and enable it in LSPosed with **System Framework** in scope.
3. Reboot. The hooks are installed when `system_server` starts.
4. Open Notification Tamer. The subtitle should read "Module active (version 17)".

## Build

- **Windows:** install Android Studio, then run `DERLE.bat`. The APK is written as `NotificationTamer.apk`.
- **Any platform:** `./gradlew assembleDebug`. Gradle 9.6.0 needs Java 17 or later.
- **GitHub Actions:** every push builds a debug APK.

Releases on the GitHub Releases page are signed with the project's release key, so each release installs over
the previous one. Debug builds (including the Actions artifacts) use a different key and cannot update a release
install. The SHA-256 fingerprint of the signing certificate is listed in each release's notes.

## Language

The interface is in English and Turkish. The app follows the system language; Language in the menu
overrides it, and on Android 13 and later the same choice appears in the system's per-app language settings.
The hook log is always in English so that bug reports can be read by anyone.

Strings live in `app/src/main/res/values/strings.xml` (English, the source) and one
`app/src/main/res/values-<language>/strings.xml` file per translation. A new translation file is picked up by the
next build and appears in the Language menu without code changes. Community translation through Weblate is
being set up; see [TRANSLATING.md](TRANSLATING.md) for terms, rules and the translation license.

The detailed documentation is in Turkish: [OKUBENI.md](OKUBENI.md).

## License

Copyright (C) 2026 Gürsu Bilişim (https://gursubilisim.com)

This program is free software: you can redistribute it and/or modify it under the terms of the GNU General
Public License version 3 as published by the Free Software Foundation. It is distributed without any warranty.
See [LICENSE](LICENSE).
