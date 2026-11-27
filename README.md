# rover

An Android launcher for the Boox Go Color 7 Gen 2. The current build includes pinned home pages, a paged app drawer with search and a letter index, an optional status line, in-place app menus, and settings for layout, drawer, typography, colors, backgrounds, icons, input, and apps. By default, swipe up for the drawer, swipe horizontally or use page-up/page-down keys to change drawer pages, and long-press an app for its actions.

Build with JDK 17 or newer and Android SDK 37.1 installed:

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The physical-device checks are in the [M1 checklist](docs/m1-device-checklist.md), [M2 checklist](docs/m2-device-checklist.md), [M3 checklist](docs/m3-device-checklist.md), [M4 checklist](docs/m4-device-checklist.md), and [M5 checklist](docs/m5-device-checklist.md).
