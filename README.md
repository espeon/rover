# rover

An Android launcher for most e-ink reading tablets.

Download the [latest release](https://github.com/espeon/rover/releases/latest).

Build with JDK 17 or newer and Android SDK 37.1 installed:

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
