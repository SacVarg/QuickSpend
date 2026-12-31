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


---

## v1.3.0 Extension — Deduplication, Account/Card Detection, Card Repayments and Account Views

### Scope
This extension preserves the v1.2.0 salary-cycle and SMS-import behaviour while improving classification accuracy and duplicate prevention. Storage changes are additive: database version 5 adds columns to `transactions` and a `duplicate_events` audit table via `DbMigrations.MIGRATION_4_5_STATEMENTS`; no destructive fallback is used.

### Functional requirements
1. **Duplicate prevention**
   - Canonical fingerprint = SHA-256 of normalised type, amount (2dp), timestamp (seconds), normalised UTR/RRN/UPI reference, normalised merchant, account/card identity (account name + card/account last4) and balance-after when present.
   - Legacy v1.2 fingerprints (`sha256(timestamp|lowercased trimmed body)`) are also checked so re-importing old SMS after upgrade is deduplicated.
   - Duplicate matching requires the same transaction type and amount. Equal non-blank references match strongly; different references never match. When one side lacks a reference, normalised text similarity must be at least 0.9. Without references, matches require the configurable time window (default 10 minutes), matching merchant, compatible account/card, non-conflicting balances and normalised SMS token Jaccard similarity at least 0.72. Rows without SMS text require a tight 5-second window.
   - The database has a unique fingerprint index and inserts use IGNORE with an explicit conflict check so concurrent receipt/import cannot create duplicates. Every skipped duplicate is logged in `duplicate_events`.
   - Existing duplicates can be scanned; cleanup never deletes. Hiding sets `duplicateOfId` to the preserved original and excludes the row from active totals; hidden rows can be restored. Backups include hidden rows and duplicate events.
2. **Source account/card detection**
   - Types: savings, current, credit card, UPI-linked bank, unknown.
   - Extracts bank/issuer, account/card last4, UPI ID, payment method, reference and post-transaction balance where clearly present. A UPI SMS without account/bank evidence is classified as `Unknown Account` rather than assuming a bank.
   - Accounts/cards are displayed as readable labels (for example `HDFC Credit Card ****1234`).
3. **Classification**
   - Types: `EXPENSE`, `INCOME`, `SALARY`, `REFUND`, `CREDIT_CARD_REPAYMENT`, `TRANSFER`, `REVERSAL`, `FAILED_TRANSACTION`. Legacy `CARD_PAYMENT` values normalise to `CREDIT_CARD_REPAYMENT`.
   - Precedence: failed -> reversal -> refund -> card repayment -> debit/expense/transfer -> income/salary. A message is not income merely because "credit"/"credited" appears.
   - Card repayment signals include card bill payment, payment received towards a card, outstanding/total due/minimum due cleared/paid/settled, and card-side payment received alerts. Failed repayment alerts remain failed transactions and never reduce outstanding.
4. **Card repayment ledger**
   - Repayments are matched to a card by target last4/issuer/reference. Bank-side and card-side alerts for the same payment are collapsed into one event.
   - Card views show purchases, matched payments, refunds/reversals, recorded outstanding (purchases − refunds − repayments, floored at zero) and bank-reported due separately.
   - Partial and multiple repayments accumulate. A card is shown as "Paid off" only when recorded purchases and repayments support it; a payment SMS alone does not declare the card settled.
   - Unmatched repayments are flagged with their total and can be assigned to a card manually.
5. **Account/card transaction views**
   - Activity screen has the salary-cycle month selector, "All Transactions" and a tab per detected account/card.
   - Each view shows total spending, refunds, net spending, non-failed transaction count, repayments where applicable, and a category breakdown with totals, percentages, counts and bars. Repayments, transfers, income and failed transactions are excluded from spending/category totals.
6. **Transaction display and corrections**
   - Rows show merchant/beneficiary, signed amount, category, date+time, account/card, payment method, type, reference, indicators (SMS, edited, unmatched repayment) and expandable original SMS; icons and colours distinguish debit, credit, refund and repayment/transfer/failed rows.
   - Users can correct merchant, category, account/card, type and repayment target card. Corrections set `manuallyEdited` and persist; re-import of the same SMS is treated as a duplicate so corrections are not overwritten.
7. **Backup/restore**
   - Backup format v2 includes all transaction metadata, hidden duplicate links, duplicate events, accounts and budgets. Restore preserves IDs and runs atomically.

### Test coverage (JVM unit tests)
The 15 required scenarios are covered across `BankSmsParserTest`, `ParserClassificationTest`, `DeduplicationTest`, `AccountLedgerTest`, `SalaryCycleTest` and `MigrationSqlTest`: same SMS twice; live+history duplicate; slightly different wording; two legitimate same-amount transactions; two different cards; UPI debit from savings/unknown source; card purchase; full/partial/multiple card repayment; failed repayment; refund after purchase; unmatched repayment and manual assignment; category totals excluding repayments; manual category/account correction persistence; and v4->v5 SQLite migration preserving data.
