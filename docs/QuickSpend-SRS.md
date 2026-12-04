# QuickSpend — Software Requirements Specification

## Product decisions
- Android personal expense tracker with a modern interface.
- Default currency INR; no mandatory login.
- Local persistence plus user-controlled backup/restore.
- Monthly budget support.
- SMS handling: automatic transaction detection, with imported entries visible in transaction history.
- Multiple accounts, including savings accounts and credit cards.
- Spending insights by category and account.

## Functional requirements
1. Users can create expenses with amount, merchant/description, category and account label. Creation time is recorded automatically.
2. Transactions persist locally across app restarts.
3. The dashboard shows current-month spend and monthly budget progress.
4. Users can browse transaction history.
5. Insights aggregate spending by category and by account label for a user-selected salary cycle.\n6. The selected salary cycle is funded by salary credited on the last Monday-Friday day of the previous calendar month; salary credit is assigned to the following month.\n7. Users can import existing inbox SMS for the selected salary cycle with explicit READ_SMS permission, in addition to optional automatic detection of new SMS.\n8. Salary and other bank credits are recorded as income, not expenses. Credit-card purchases are tracked separately from bank-account spending; detected card bill repayments are excluded from purchase-spend totals.\n9. The dashboard shows salary received, other credits, bank spending, credit-card purchases and category/account breakdown bars.
6. Users can create multiple account labels and assign transactions to them.
7. With explicit runtime permission, the app parses incoming bank SMS alerts on-device and infers amount, merchant, category and account type where possible.
8. Users can use the app without creating an account.
9. Currency formatting defaults to INR.
10. Users can export and restore a JSON backup containing transactions, account labels and budgets.

## Non-functional requirements
- Android 8.0+ baseline.
- Offline-first local persistence.
- SMS access is optional, permission-gated and processed on-device.
- Invalid/non-positive manual amounts are not saved.
- Duplicate SMS bodies are fingerprinted to avoid repeat ingestion.
- Compose UI, Room persistence and coroutine-based database work.

## Architecture
- Kotlin and Jetpack Compose for UI.
- Room for local transactions, accounts and budgets.
- Kotlin Coroutines and Flow for asynchronous persistence/reactive screens.
- BroadcastReceiver and Android Telephony APIs for optional incoming SMS alerts.
- Android Storage Access Framework for user-selected JSON backup and restore.

## Requirement status
| Requirement | Status |
|---|---|
| Manual expense creation | Implemented |
| Local transaction persistence | Implemented |
| Monthly spend dashboard | Implemented |
| Persistent monthly budget | Implemented |
| Transaction history | Implemented |
| Category spending insights | Implemented |
| Account-wise spending insights | Implemented |
| Multiple account labels | Implemented; balances are not reconciled |
| Optional SMS ingestion | Implemented with conservative heuristic parsing; rejects common credits/refunds/OTP alerts |
| Duplicate SMS body prevention | Implemented with a unique database index |
| INR formatting | Implemented |
| No mandatory login | Implemented |
| JSON export/restore | Implemented for transactions, account labels and budgets |
| Correct/delete a transaction | Implemented; supports correcting SMS-derived category and account labels |

## Known gaps and validation requirements
- SMS parsing is heuristic; supported formats and classification accuracy require testing with consented sample messages from each bank. It must not be treated as a guaranteed bank integration.
- Account labels do not yet maintain live reconciled balances or model transfers and card repayments.
- Manual transaction date selection is not yet exposed in the UI.
- Cloud synchronization is not implemented; backup/restore is manual file-based JSON.
- Automated tests cover common SMS parser cases; database, backup/restore, Compose UI and instrumentation tests remain to be added.
- Build success is not equivalent to device validation; verify SMS behavior and restore flow on physical devices before production distribution.
