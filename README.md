# rover

An Android launcher for the Boox Go Color 7 Gen 2. The current build implements the M1 skeleton: swipe up for a paged app drawer, swipe horizontally or use page-up/page-down keys to change pages, and tap an app to launch it.

Build with JDK 17 or newer and Android SDK 37.1 installed:

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The physical-device acceptance steps and outstanding checks are in [the M1 checklist](docs/m1-device-checklist.md). Later milestones depend on M1 passing that checklist.
