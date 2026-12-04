# QuickSpend

QuickSpend is an offline-first Android expense tracker built with Kotlin and Jetpack Compose. It uses INR by default, stores transactions locally with Room, supports manual expense entry, monthly budget tracking, category insights, multiple account labels and optional on-device bank SMS transaction parsing.

## Requirements
- Android 8.0 (API 26) or later
- Android Studio Ladybug or newer / JDK 17

## Build
Open this repository in Android Studio and allow Gradle sync, then run `./gradlew assembleDebug` or `./gradlew assembleRelease`. The release APK is generated at `app/build/outputs/apk/release/app-release.apk`.

## Features
- No sign-in or cloud account required
- Local Room database
- INR transaction entry and activity list
- Monthly budget progress
- Category-level spending breakdown
- Multiple named account types (e.g. savings and credit card)
- Optional SMS_RECEIVED ingestion with on-device keyword/amount parsing

## Privacy
SMS access is optional and requested only when enabling automatic detection. Messages are parsed on-device; message bodies are not uploaded. SMS parsing is heuristic and bank formats differ, so imported entries should be checked. The app does not request network access.

## Current scope
This repository is an initial implementation based on product decisions recorded in the project conversation. Cloud backup/synchronization, robust bank-specific parsers, statement reconciliation, CSV/JSON export/import, and a complete automated UI/instrumentation test suite are not yet implemented. The default budget value is currently held in the UI; saving it across restarts is planned for a subsequent implementation pass.
