# QuickSpend

QuickSpend is an offline-first Android expense tracker for INR users. It is built with Kotlin, Jetpack Compose and Room. No sign-in or network connection is required.

## Features currently implemented
- Modern Material 3 UI with light and dark themes, category chips and account dropdowns
- Manual expense entry with amount, merchant, category and account label
- Tap-to-edit transactions with a delete confirmation step
- Local transaction persistence with Room
- Selectable salary-cycle dashboard and persistent monthly budgets (editable per month)
- Salary recognition: salary credited on the last Monday-Friday of a month funds the following month's spending cycle
- Additional bank credits shown separately from salary and expenses
- Existing SMS inbox import for a selected salary cycle, plus optional automatic detection of new incoming SMS
- Separate bank-account spending and credit-card purchase totals; recognised card bill repayments are not double-counted
- Transaction history with SMS-origin labeling and signed amounts for income, spending and card payments
- Category and account spending breakdowns for the selected salary cycle
- Multiple user-created account labels, including savings and credit-card accounts
- Optional SMS history and incoming-alert parsing using on-device heuristics for common Indian bank transaction patterns
- SMS classification checks debit signals before credit signals, extracts payee names from common UPI narration, and categorizes food, groceries, transport, fuel, shopping, bills, health, entertainment, travel, education, home, personal care and fees, with an Other fallback
- Best-effort source-account detection for credit cards versus savings/bank accounts; imported SMS dates are retained
- Database-enforced unique SMS fingerprints to prevent duplicate imports, including concurrent receiver deliveries
- JSON backup and restore for transactions, account labels, budgets, income type and salary-cycle metadata; restores run in a single database transaction and preserve SMS-origin labels and fingerprints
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

GitHub Actions runs the unit tests and creates a named APK artifact on pushes to main or version branches/tags. Pushing a `v*` tag builds and attaches the APK to a GitHub Release.

## SMS privacy and accuracy
SMS access is optional and permission-gated. RECEIVE_SMS enables new-alert detection; READ_SMS enables importing inbox messages for the selected salary cycle. Message text is processed locally and is not uploaded. Salary, merchant, amount and account inference is heuristic; review imported transactions and correct mistakes. Last-working-day salary calculation excludes weekends but does not account for public holidays. SMS permissions are sensitive and distribution through Google Play may require eligibility and policy review.

## Backup
Use Accounts → Export backup to save a JSON file using Android's document picker. Use Restore backup to replace the current transaction, account and budget data with the contents of a QuickSpend backup. Keep backup files somewhere safe; restore replaces current data.

## Documentation
- `docs/QuickSpend-SRS.md` — software requirements specification for the v1.2.0 salary-cycle and SMS-import features.

## Known limitations
- SMS classification and salary recognition are heuristic, not guaranteed bank integrations.
- Automatic transaction matching/reconciliation and bank statement import are not implemented.
- Account records are labels and do not yet maintain reconciled live balances.
- Manual transaction date editing is not yet exposed in the UI.
- Unit tests cover SMS parser and salary-cycle date calculations; full UI/instrumentation and physical-device SMS testing remain outstanding.
- Backup is user-triggered JSON export/import, not automatic cloud synchronization.
