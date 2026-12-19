# Translating Notification Tamer

Translations are made on Weblate and arrive in this repository as pull requests. You can also edit
`app/src/main/res/values-<language>/strings.xml` directly and open a pull request; the English source is
`app/src/main/res/values/strings.xml`.

## About the app

Notification Tamer is an LSPosed module for rooted Android devices. It keeps the
persistent notifications of chosen apps from being swiped away and can restore
notifications the user swiped. Most users are technical; clear and short wording
matters more than a friendly tone.

## Key terms

Please keep these consistent across the whole translation:

- **Persistent notification**: an ongoing notification (music player, VPN,
  download). Use the term Android itself uses in your language, if there is one.
- **Protected**: an app or channel the user added to the module's list.
- **Block deletion**: the app cannot remove its own protected notification.
- **Restore**: show a removed notification again.
- **Light copy**: a copy taken from Android's notification history; it lacks the
  large icon and custom layout.
- **Channel**: an Android notification channel. Use the word Android's own
  Settings app uses in your language.
- **Hook**: a technical term for the module's code inside the system. Keep it
  short or leave it in English if your language has no common word.

## Do not translate

- Notification Tamer, LSPosed, Android, GPL-3.0
- Code names in capitals, such as BOOT_COMPLETED
- Placeholders such as %1$s, %1$d and %d. Keep every placeholder. You may move
  it within the sentence.

For "System Framework", use the label LSPosed shows in your language.

## Length and style

- Menu items, buttons and tab names must stay short; they appear on small
  phone screens. If a direct translation is long, shorten it.
- Sort and filter options start with a label ("Sort:", "Filter:"); keep a
  similar prefix.
- Use the same form of address (formal or informal) throughout.

## Plurals

Strings such as "%d entries exported" have one form per plural category of
your language. Fill in every form Weblate shows.

## License

Translations are part of the app and are licensed under the same license as the code, the GNU General
Public License version 3 (GPL-3.0-only). By contributing a translation you agree to this.

## Testing and questions

A test APK is built for every change: see the Actions tab of
https://github.com/Gursu-Bilisim/NotificationTamer. For questions, open an
issue on GitHub.
