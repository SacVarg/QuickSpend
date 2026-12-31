package com.sacvarg.quickspend

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.sql.DriverManager

class MigrationSqlTest {

    /** Creates the v4 schema as shipped in QuickSpend 1.2.0. */
    private fun createV4Schema(connection: java.sql.Connection) {
        connection.createStatement().use { st ->
            st.execute(
                "CREATE TABLE transactions (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "amount REAL NOT NULL, " +
                    "merchant TEXT NOT NULL, " +
                    "category TEXT NOT NULL, " +
                    "account TEXT NOT NULL, " +
                    "date INTEGER NOT NULL, " +
                    "note TEXT NOT NULL, " +
                    "source TEXT NOT NULL, " +
                    "fingerprint TEXT, " +
                    "kind TEXT NOT NULL, " +
                    "cycleMonth TEXT)"
            )
            st.execute(
                "CREATE UNIQUE INDEX index_transactions_fingerprint ON transactions(fingerprint)"
            )
            st.execute(
                "CREATE TABLE accounts (" +
                    "name TEXT NOT NULL PRIMARY KEY, " +
                    "type TEXT NOT NULL, " +
                    "balance REAL NOT NULL)"
            )
            st.execute(
                "CREATE TABLE budgets (" +
                    "month TEXT NOT NULL PRIMARY KEY, " +
                    "amount REAL NOT NULL)"
            )
            st.execute(
                "INSERT INTO transactions " +
                    "(amount, merchant, category, account, date, note, source, fingerprint, kind, cycleMonth) " +
                    "VALUES (5000.0, 'HDFC Credit Card', 'Credit Card Repayment', " +
                    "'HDFC Credit Card', 1796800000000, '', 'SMS', 'legacy-fp', 'CARD_PAYMENT', '2026-12')"
            )
            st.execute(
                "INSERT INTO transactions " +
                    "(amount, merchant, category, account, date, note, source, fingerprint, kind, cycleMonth) " +
                    "VALUES (250.0, 'SWIGGY', 'Food', 'Savings Account', " +
                    "1796800001000, '', 'SMS', 'legacy-fp-2', 'EXPENSE', '2026-12')"
            )
            st.execute(
                "INSERT INTO accounts (name, type, balance) VALUES ('Salary', 'Savings', 100.0)"
            )
            st.execute("INSERT INTO budgets (month, amount) VALUES ('2026-12', 15000.0)")
        }
    }

    @Test
    fun migrationFromV4PreservesDataAndAddsNewSchema() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { connection ->
            createV4Schema(connection)
            connection.autoCommit = false
            connection.createStatement().use { st ->
                DbMigrations.MIGRATION_4_5_STATEMENTS.forEach { sql -> st.execute(sql) }
            }
            connection.commit()

            val columns = mutableListOf<String>()
            connection.createStatement().use { st ->
                st.executeQuery("PRAGMA table_info(transactions)").use { rs ->
                    while (rs.next()) columns += rs.getString("name")
                }
            }
            listOf(
                "reference", "paymentMethod", "accountType", "bankName", "cardLast4",
                "accountLast4", "upiId", "originalSms", "normalizedSms", "balanceAfter",
                "outstandingDue", "targetAccount", "targetCardLast4", "manuallyEdited",
                "duplicateOfId"
            ).forEach { column ->
                assertTrue("Missing column $column", column in columns)
            }

            connection.createStatement().use { st ->
                st.executeQuery("SELECT COUNT(*) AS n FROM transactions").use { rs ->
                    assertTrue(rs.next())
                    assertEquals(2, rs.getInt("n"))
                }
                st.executeQuery(
                    "SELECT amount, kind, accountType FROM transactions WHERE fingerprint='legacy-fp'"
                ).use { rs ->
                    assertTrue(rs.next())
                    assertEquals(5000.0, rs.getDouble("amount"), 0.001)
                    assertEquals(KIND_CARD_REPAYMENT, rs.getString("kind"))
                    assertEquals(ACCOUNT_CREDIT_CARD, rs.getString("accountType"))
                }
                st.executeQuery(
                    "SELECT accountType FROM transactions WHERE fingerprint='legacy-fp-2'"
                ).use { rs ->
                    assertTrue(rs.next())
                    assertEquals(ACCOUNT_SAVINGS, rs.getString("accountType"))
                }
                st.executeQuery("SELECT COUNT(*) AS n FROM accounts").use { rs ->
                    assertTrue(rs.next())
                    assertEquals(1, rs.getInt("n"))
                }
                st.executeQuery("SELECT amount FROM budgets WHERE month='2026-12'").use { rs ->
                    assertTrue(rs.next())
                    assertEquals(15000.0, rs.getDouble("amount"), 0.001)
                }
            }

            // New duplicate_events table accepts writes with the expected shape.
            connection.createStatement().use { st ->
                st.execute(
                    "INSERT INTO duplicate_events " +
                        "(existingExpenseId, incomingFingerprint, existingFingerprint, reason, smsBody, action, createdAt) " +
                        "VALUES (1, 'fp-a', 'fp-b', 'same fingerprint', 'body', 'SKIPPED', 1796800002000)"
                )
                st.executeQuery("SELECT COUNT(*) AS n FROM duplicate_events").use { rs ->
                    assertTrue(rs.next())
                    assertEquals(1, rs.getInt("n"))
                }
                st.executeQuery(
                    "SELECT name FROM sqlite_master WHERE type='index' AND tbl_name='transactions'"
                ).use { rs ->
                    val indices = mutableListOf<String>()
                    while (rs.next()) indices += rs.getString("name")
                    assertTrue(indices.contains("index_transactions_reference"))
                    assertTrue(indices.contains("index_transactions_fingerprint"))
                }
            }
            assertFalse(connection.autoCommit)
        }
    }
}
