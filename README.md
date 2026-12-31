# QuickSpend

QuickSpend is an offline-first Android expense tracker for INR users. It is built with Kotlin, Jetpack Compose and Room. No sign-in or network connection is required.

## Features currently implemented
- Modern Material 3 UI with light and dark themes, category chips and account dropdowns
- Manual expense entry with amount, merchant, category and account label
- Tap-to-edit transactions with a delete confirmation step
- Local transaction persistence with Room
- Monthly spend dashboard and persistent monthly budgets
- Transaction history with SMS-origin labeling
- Month-to-date spending summaries by category and by account
- Multiple user-created account labels, including savings and credit-card accounts
- Optional incoming bank debit SMS detection using an on-device parser for common Indian transaction-alert patterns
- Automatic expense categorization for food, transport, shopping, bills and health, with an Other fallback
- Best-effort source-account detection for credit cards versus savings/bank accounts; imported SMS dates are retained
- Database-enforced unique SMS fingerprints to prevent duplicate imports, including concurrent receiver deliveries
- JSON backup and restore for transactions, account labels and monthly budgets; restores run in a single database transaction and preserve SMS-origin labels and fingerprints
- No mandatory login; INR is the default currency

## Requirements
- Android 8.0 (API 26) or later
- JDK 17
- Android SDK platform 35
- Gradle 8.9 / Android Gradle Plugin 8.7.3

## Build locally
Open the project in Android Studio, sync Gradle and run the app configuration.

Command line (the repo includes the Gradle wrapper, so no local Gradle install is needed):
```bash
./gradlew testDebugUnitTest assembleDebug
./gradlew assembleRelease
```

Release output:
`app/build/outputs/apk/release/app-release.apk`

The CI release APK uses the standard Android debug signing certificate so it can be installed for sideload testing. This is **not a production signing key** and the APK is not ready for Google Play distribution. A permanent private release keystore must be configured for production publishing.

GitHub Actions runs the unit tests and creates a named APK artifact on pushes to main. Pushing a v* tag builds and attaches the APK to a GitHub Release.

## SMS privacy and accuracy
SMS detection is optional and permission-gated. The app processes incoming transaction-alert text locally; it does not upload message contents. Parsing is heuristic and bank-specific templates are not exhaustive. Credit, refund, reversal, failed-payment and OTP messages are deliberately excluded. Merchant, amount and source-account inference can still be wrong; review imported transactions. SMS permissions are sensitive and distribution through Google Play may require eligibility and policy review.

## Backup
Use Accounts → Export backup to save a JSON file using Android's document picker. Use Restore backup to replace the current transaction, account and budget data with the contents of a QuickSpend backup. Keep backup files somewhere safe; restore replaces current data.

## Known limitations
- SMS classification is heuristic, not a guaranteed bank integration.
- Automatic transaction matching/reconciliation and bank statement import are not implemented.
- Account records are labels and do not yet maintain reconciled live balances.
- Manual transaction date editing is not yet exposed in the UI.
- Unit tests currently cover SMS parser behavior; full UI/instrumentation and device testing remain outstanding.
- Backup is user-triggered JSON export/import, not automatic cloud synchronization.
