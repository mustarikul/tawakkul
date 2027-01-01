# Tawakkul · তাওয়াক্কুল

**Prayer times, prayer tracking and Qibla in one calm Android app.** Built with Kotlin, Jetpack Compose and Material 3 Expressive, in English and Bangla.

[**Download the latest release**](https://github.com/mustarikul/tawakkul/releases/latest) · [Report an issue](https://github.com/mustarikul/tawakkul/issues)

<p>
<img src="docs/today.jpg" width="24%" alt="Today screen">
<img src="docs/tracker.jpg" width="24%" alt="Prayer tracker">
<img src="docs/settings.jpg" width="24%" alt="Theme and location settings">
<img src="docs/reminders.jpg" width="24%" alt="Reminders, updates and backup">
</p>

## Features

- **Today:** current waqt with live countdown, sun arc, Sahri, Iftar, sunrise, sunset and Hijri date
- **Tracker:** mark prayers In Time, Qaza or Missed, with streaks and 7 or 30 day views
- **Qibla:** live compass with bearing and distance
- **Reminders:** alert 5 to 30 minutes before a waqt ends, with sound, vibrate or silent
- **Calculation:** Karachi, Muslim World League, ISNA, Umm al-Qura or Egyptian method; Shafi'i or Hanafi Asr
- **Location:** GPS or manual city
- **Widgets:** quick tracker, countdown, timetable and Qibla
- **Personalisation:** light and dark, system, prayer-time or custom colours, adjustable text size
- **Backups:** JSON export and import, plus Android Auto Backup
- **Updates:** checked and downloaded inside the app, with release notes

## Install

Requires Android 8.0 or later. Download the APK from [Releases](https://github.com/mustarikul/tawakkul/releases/latest), open it and allow installation from that source if asked.

Your device may show a caution because the app is distributed outside the Play Store and installs its own updates.

## Permissions

| Permission | Why |
|---|---|
| Location | Prayer times and Qibla direction (optional; you can pick a city) |
| Notifications, exact alarms, vibration | Reminders |
| Foreground service, run at startup | Keep reminders reliable |
| Internet, install packages | Check for and install updates |

## Privacy

No account is needed. Prayer logs are stored on your device. If Android backup is enabled, your logs and settings are included in it.

Prayer times are calculated estimates. Please follow your local mosque where they differ.

## Build from source

Needs JDK 17, Gradle 9.3.1 and the Android SDK.

```sh
cd android
gradle assembleDebug
```

## Contributing

The app is in its early stages. Feedback, bug reports and ideas are welcome through [Issues](https://github.com/mustarikul/tawakkul/issues).

## License

[MIT](LICENSE)
