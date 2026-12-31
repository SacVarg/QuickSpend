# QuickSpend — Software Requirements Specification

## Product decisions
- Android personal expense tracker with a modern interface.
- INR as the default currency; no mandatory login.
- Offline-first local storage with user-controlled JSON backup and restore.
- Monthly budget support.
- Manual expense entry plus optional SMS history import and automatic new-message detection.
- Multiple bank and credit-card account labels.
- Salary-cycle reporting, income recognition, and spending insights.

## Functional requirements
1. Users can create expenses with amount, merchant/description, category and account label.
2. Transactions persist locally across app restarts.
3. Users can browse, correct and delete transactions.
4. Users can select a report month and view that month's salary-funded spending cycle.
5. Salary is expected on the last Monday-Friday day of each calendar month. The app does not assume public holidays.
6. Salary credited in one calendar month is assigned as funding income to the following month's spending cycle.
7. Salary and other recognised bank credits are recorded as income, not expenses.
8. Users can import existing inbox SMS for the selected salary cycle with explicit READ_SMS permission.
9. With explicit RECEIVE_SMS permission, new bank SMS alerts can be parsed automatically on-device.
10. SMS parsing attempts to identify amount, merchant, category, salary/other income, and bank or credit-card account.
11. Credit-card purchases are reported separately from bank-account spending. Recognised credit-card bill repayments are not counted as purchases a second time.
12. The dashboard shows salary received, additional credits, bank-account spending, credit-card purchases, budget progress and remaining budget.
13. Insights show category and account breakdowns for the selected salary cycle.
14. Users can create account labels and assign transactions to them.
15. Users can export and restore transactions, account labels and budgets using JSON.
16. Users can use the app without creating an account.

## Salary-cycle rules
- A salary cycle labelled with a month is funded by salary received on the last weekday of the previous month.
- "Last working day" means Monday through Friday only. Public holidays are not modelled.
- Expenses dated on or after the calculated payday are assigned to the next month's cycle; earlier expenses remain in the current month's cycle.
- The selected cycle includes the previous month's expected payday through the selected month's expected payday.
- Salary recognition is based on SMS wording such as salary/payroll/credited. The user should review imported transactions because bank message formats vary.

## Non-functional requirements
- Android 8.0+ baseline.
- Offline-first local persistence.
- SMS permissions are optional and requested only for the corresponding feature.
- SMS parsing and classification occur on-device.
- Duplicate SMS bodies are fingerprinted to avoid repeat ingestion.
- Invalid/non-positive manual amounts are not saved.

## Architecture
- Kotlin and Jetpack Compose for UI.
- Room for local transactions, accounts and budgets.
- Kotlin Coroutines and Flow for asynchronous persistence/reactive screens.
- Android Telephony APIs and BroadcastReceiver for new incoming SMS.
- Android SMS inbox provider for explicit selected-cycle history import.
- Android Storage Access Framework for user-selected JSON backup and restore.

## Requirement status
| Requirement | Status |
|---|---|
| Manual expense entry and transaction correction/deletion | Implemented |
| Local persistence and monthly budgets | Implemented |
| Selected-month salary-cycle selector | Implemented |
| Last Monday-Friday payday calculation | Implemented; excludes public holiday calendars |
| Salary and other bank credit recognition | Implemented with heuristics |
| Existing SMS import for selected cycle | Implemented; READ_SMS permission required |
| Automatic new SMS detection | Implemented; RECEIVE_SMS permission required |
| Credit-card purchase and repayment distinction | Implemented with heuristics |
| Category and account spending visualisation | Implemented for selected cycle |
| JSON backup/restore | Implemented; includes income and salary-cycle metadata |
| No mandatory login and INR defaults | Implemented |

## Known gaps and validation requirements
- SMS parsing is heuristic and needs validation against consented sample messages from the user's banks. Incorrectly classified transactions can be corrected in the app.
- Salary detection depends on the SMS containing recognisable salary/payroll/credit wording. Transfers, cash deposits and unusual payroll formats may not be classified correctly.
- Weekends are excluded from payday calculation, but Indian bank/public holidays are not.
- Account labels are not live bank integrations and do not maintain reconciled balances.
- Credit-card repayments are excluded from spending totals when the SMS wording is recognised; unrecognised repayment formats may need manual correction.
- Manual transaction date selection is not exposed in the UI.
- Cloud synchronisation is not implemented; backup/restore is manual file-based JSON.
- Unit tests cover parser and salary-cycle calculations. Database, backup/restore, Compose UI and physical-device SMS testing remain necessary.
- READ_SMS and RECEIVE_SMS are sensitive Android permissions. The user must grant them; distribution through Google Play may be subject to SMS permission policy restrictions.
- Build success is not equivalent to physical-device validation.
