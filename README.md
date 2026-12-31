# QuickSpend

QuickSpend is an offline-first Android expense tracker for INR users. It is built with Kotlin, Jetpack Compose and Room. No sign-in or network connection is required.

## Features currently implemented
- Modern Material 3 UI with light and dark themes, category chips and account dropdowns
- Manual expense entry with amount, merchant, category and account label
- Tap-to-edit transactions (merchant, category, account/card, transaction type and card-repayment target) with a delete confirmation step
- Local transaction persistence with Room; schema v5 adds transaction metadata and duplicate audit events through a non-destructive migration
- Selectable salary-cycle dashboard and persistent monthly budgets (editable per month)
- Salary recognition: salary credited on the last Monday-Friday of a month funds the following month's spending cycle
- Additional bank credits shown separately from salary and expenses
- SMS inbox import for a selected salary cycle plus optional automatic detection of new incoming SMS, both using the same parser, fingerprinting and dedup path
- Transaction types: expense, income, salary, refund, card repayment, transfer, reversal and failed transaction. Credits/refunds/repayments are never mislabelled as income just because an SMS says "credit" or "credited".
- Smart duplicate prevention: canonical fingerprint from type, amount, time, UTR/RRN/UPI reference, merchant and account/card, with legacy v1.2 fingerprints checked for upgraded data; reference numbers are strongest, and a configurable time-window + normalized-text similarity fallback is guarded by balance, merchant, account/card and reference conflicts so separate same-amount purchases are not merged
- Database-enforced unique fingerprint index plus atomic insert guard, duplicate detection audit log, and safe manual duplicate cleanup that hides suspected duplicates while keeping both rows recoverable
- Source detection for savings, current, credit-card and UPI-linked accounts with bank/issuer, masked card/account last4, UPI ID and payment method; uncertain sources are shown as "Unknown Account" rather than guessed
- Card-repayment handling: card bill payments, payments towards a card, total/minimum due paid and card-side payment-received alerts become card repayments (or failed transactions when failed), are matched to the target card by last4/issuer/reference, and never count as purchase spending. Card views show purchases, matched payments, refunds, recorded outstanding and bank-reported due separately; partial and multiple payments are tracked, and a payment SMS alone never declares a card fully paid.
- Activity screen with salary-cycle month selector, "All Transactions" plus a tab per detected account/card, and a summary per view: spending, refunds, net spending, transaction count, card repayments (or debits toward repayments), and a category breakdown with totals, percentages, counts and bars. Unmatched repayments are flagged and can be assigned to a card from the edit dialog.
- Transaction rows show merchant/beneficiary, signed amount, category, date+time, account/card, payment method, type, reference, duplicate/edit indicators and expandable original SMS, with distinct icons and colours for expenses, credits, refunds and repayments
- Multiple user-created account labels, including savings and credit-card accounts
- On-device parsing heuristics for common Indian bank patterns with categories for food, groceries, transport, fuel, shopping, bills, health, entertainment, travel, education, home, personal care and fees, with an Other fallback
- Backup and restore (format v2) for transactions with all new metadata and duplicate links, account labels, budgets and duplicate events; restores run in a single transaction and preserve IDs, SMS-origin labels and fingerprints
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
SMS access is optional and permission-gated. RECEIVE_SMS enables new-alert detection; READ_SMS enables importing inbox messages for the selected salary cycle. Message text is processed locally and is not uploaded. Salary, merchant, amount, category, account/card and repayment-target inference is heuristic; review imported transactions and correct mistakes. Original SMS text is stored with imported transactions so you can verify the source, and can be removed by deleting the transaction or restoring a backup without it. Last-working-day salary calculation excludes weekends but does not account for public holidays. SMS permissions are sensitive and distribution through Google Play may require eligibility and policy review.

## Backup
Use Accounts → Export backup to save a JSON file using Android's document picker. Use Restore backup to replace the current transaction, account and budget data with the contents of a QuickSpend backup. Keep backup files somewhere safe; restore replaces current data.

## Documentation
- `docs/QuickSpend-SRS.md` — software requirements specification for the v1.2.0 salary-cycle/SMS-import features and the v1.3.0 dedup/accounts/card-repayment extension.

## Known limitations
- SMS classification, source detection, duplicate similarity and salary recognition are heuristic, not guaranteed bank integrations.
- Card outstanding is computed from recorded purchases − refunds − matched repayments; bank-reported due is displayed separately and payments are not assumed to settle charges absent from the app.
- Bank statement import and automatic reconciliation against bank feeds are not implemented.
- Account records are labels and do not yet maintain reconciled live balances.
- Manual transaction date editing is not yet exposed in the UI.
- Unit tests cover parser classification, dedup scenarios, card-repayment ledger, salary-cycle dates and SQLite schema migration; full UI/instrumentation and physical-device SMS testing remain outstanding.
- Backup is user-triggered JSON export/import, not automatic cloud synchronization.
