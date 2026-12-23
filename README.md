# Khidmati – خدمتي

Android Java/XML application for home maintenance requests.

## Build
Requires JDK 17 and Gradle 8.11+ / compatible Android Gradle Plugin.
Run:
```bash
gradle assembleDebug
```
APK output: `app/build/outputs/apk/debug/app-debug.apk`

The app currently uses a local SQLite database on one device. It does not synchronize accounts or requests between different phones. The registration screen currently offers customer and technician roles; admin account provisioning is not implemented in the UI.
