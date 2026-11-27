# rover

An Android launcher for most e-ink reading tablets.

Build with JDK 17 or newer and Android SDK 37.1 installed:

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

GitHub Actions runs unit tests, lint, and a debug build on pushes and pull requests. Successful runs include a `rover-debug` APK artifact; device and emulator tests are not run in CI. The APK uses the runner's debug signing key and cannot update an installation signed with a different key.
