# rover

An Android launcher for the Boox Go Color 7 Gen 2. The current build includes pinned home pages, a date, time and battery widget, a paged app drawer with search and a letter index, an optional status line, in-place app menus, and settings for layout, drawer, typography, colors, backgrounds, icons, input, apps, and backups. By default, swipe up for the drawer, swipe horizontally or use page-up/page-down keys to change drawer pages, and long-press an app for its actions.

Settings → Widgets controls the widget's placement, alignment, background, and text sizes. App labels and widget text align with the pinned side. The widget uses the status font and the date and time formats from Status line settings. There is one built-in widget so far; no cycling controls are shown until there are more.

Under Settings → Backup, export a `.rover` file containing the configuration and its referenced fonts and images. Import can restore everything or just the theme. Reset requires confirmation and keeps imported asset files. The generic build uses the device's refresh settings; the full-refresh interval has no effect in this build.

Build with JDK 17 or newer and Android SDK 37.1 installed:

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The physical-device checks are in the [M1 checklist](docs/m1-device-checklist.md), [M2 checklist](docs/m2-device-checklist.md), [M3 checklist](docs/m3-device-checklist.md), [M4 checklist](docs/m4-device-checklist.md), [M5 checklist](docs/m5-device-checklist.md), [M6 checklist](docs/m6-device-checklist.md), and [widget checklist](docs/widget-device-checklist.md).
