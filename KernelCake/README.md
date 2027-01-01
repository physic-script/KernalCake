# KernelCake v0.1

Starter Android/Meta Quest app containing:
- Compose dashboard and device information
- Basic app-UID shell terminal with command history
- SU/root availability probe
- Root diagnostics
- CakeBlock update-monitor information screen

## Important limitations
- Installing this APK does not root a Quest.
- Terminal commands run as the app's Android UID; the app does not grant itself root.
- The `su` probe only checks for an already-installed, working root service.
- CakeBlock is informational only in v0.1. A normal APK cannot reliably block Meta OTA updates, so this build does not claim to block them.
- No boot, recovery, system, or update partitions are modified.

## Open and build
1. Extract the ZIP.
2. In Android Studio choose **Open** and select the `KernelCake` folder.
3. Use a JDK 17-compatible Android Studio setup.
4. Let Gradle sync. Install Android SDK Platform 35 if prompted.
5. Select **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
6. Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## First test
Install on an Android device or Quest with developer-mode/ADB installation enabled. In Terminal try:
- `id`
- `getprop ro.build.version.release`
- `getprop ro.build.display.id`
- `pwd`

Expected: `id` shows the app's non-root UID. That is normal.
