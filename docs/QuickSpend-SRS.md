# QuickSpend — Software Requirements Specification

## Product decisions
- Android personal expense tracker; modern interface.
- Default currency INR; no mandatory login.
- Local persistence plus backup capability as a product requirement.
- Monthly budget support.
- SMS handling: automatic transaction detection and manual review/addition.
- Multiple accounts, including savings accounts and credit cards.
- Both transaction-level and category/account spending insights.

## Functional requirements
1. Users can create expenses with amount, merchant/description, category, date/time, and account label.
2. Transactions persist locally across app restarts.
3. The dashboard shows current-month spend and budget progress.
4. Users can browse transaction history.
5. Insights aggregate spending by category.
6. Users can create multiple account labels and distinguish savings and credit-card sources.
7. With explicit runtime permission, the app can parse incoming bank SMS alerts on-device and infer amount, merchant, category, and account type where possible.
8. Users can use the app without creating an account.
9. Currency formatting defaults to INR.
10. Backup/restore is required in the product scope.

## Non-functional requirements
- Android 8.0+ baseline.
- Offline-first data storage.
- SMS access is optional, permission-gated, and processed on-device.
- Clear empty states and invalid amount handling.
- Responsive Compose UI and local Room persistence.

## Architecture
Kotlin, Jetpack Compose, Room, coroutine-based persistence, and a BroadcastReceiver for SMS transaction alerts.

## Implementation status
The current repository implements requirements 1–9 in an initial form. Requirement 10 (backup/restore) is not yet implemented. SMS parsing is heuristic, not bank-certified; user review is required. Monthly budget editing currently uses in-memory UI state and does not yet persist the budget entity. Account labels are stored, but transaction selection currently uses the built-in savings/credit-card toggle. These gaps must be closed before calling the application production-ready.
