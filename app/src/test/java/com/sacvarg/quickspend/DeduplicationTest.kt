package com.sacvarg.quickspend

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class DeduplicationTest {

    private fun time(day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun row(sms: String, at: Long, id: Long = 0L): Expense {
        val parsed = BankSmsParser.parseTransaction(sms)
            ?: error("SMS not parsed: $sms")
        return SmsIngest.buildExpense(parsed, at).copy(id = id)
    }

    @Test
    fun sameSmsTwiceIsDetectedByFingerprint() {
        val sms = "HDFC Bank: Rs. 499.00 debited from A/c XX1234 on 10-Dec via UPI to ZOMATO. Avl Bal Rs 10,000"
        val at = time(10, 12, 30)
        val existing = row(sms, at, id = 1L)
        val incoming = row(sms, at)
        val match = DuplicateDetector.findDuplicate(incoming, listOf(existing))
        assertNotNull(match)
        assertEquals(1L, match!!.existingId)
        assertTrue(match.reason.contains("fingerprint"))
    }

    @Test
    fun liveAndHistoricalImportOfSameTxnDeduplicateAcrossTimestamps() {
        val sms = "Your A/c XX1234 debited by Rs 650 at SWIGGY on 10-Dec. Avl Bal Rs 9,000"
        val live = row(sms, time(10, 13, 0), id = 7L)
        // Inbox timestamps can differ by a second or two from the live broadcast.
        val history = row(sms, time(10, 13, 0) + 2_000)
        val match = DuplicateDetector.findDuplicate(history, listOf(live))
        assertNotNull(match)
        assertEquals(7L, match!!.existingId)
    }

    @Test
    fun legacyV12FingerprintStillCatchesReimportAfterUpgrade() {
        val sms = "Rs 199 debited at BIGBASKET on 10-Dec"
        val at = time(10, 14, 0)
        val legacyFp = DuplicateDetector.legacyFingerprint(at, sms)
        val oldRow = Expense(
            id = 4L,
            amount = 199.0,
            merchant = "BIGBASKET",
            category = "Groceries",
            account = "Savings Account",
            date = at,
            source = SOURCE_SMS,
            fingerprint = legacyFp,
            kind = KIND_EXPENSE
        )
        val incoming = row(sms, at)
        val match = DuplicateDetector.findDuplicate(
            incoming,
            listOf(oldRow),
            legacyFingerprint = DuplicateDetector.legacyFingerprint(at, sms)
        )
        assertNotNull(match)
        assertEquals(4L, match!!.existingId)
    }

    @Test
    fun slightlyDifferentWordingSameTransactionIsDuplicate() {
        val first = "HDFC Bank: Rs. 499.00 debited from A/c XX1234 on 10-Dec via UPI to ZOMATO. Avl Bal Rs 10,000"
        val second = "HDFC Bank: INR 499 debited from your account XX1234 via UPI at ZOMATO on 10-Dec. Available balance Rs 10,000"
        val a = row(first, time(10, 15, 0), id = 2L)
        // 45 seconds later, still well inside the dedup time window.
        val b = row(second, time(10, 15, 0) + 45_000)
        assertTrue("Fingerprints should differ for different wording", a.fingerprint != b.fingerprint)
        val match = DuplicateDetector.findDuplicate(b, listOf(a))
        assertNotNull(
            "a=(merchant=${a.merchant}, account=${a.account}, type=${a.kind}, card=${a.cardLast4}, " +
                "acct4=${a.accountLast4}, ref=${a.reference}, bal=${a.balanceAfter}, sim=${a.normalizedSms}) " +
                "b=(merchant=${b.merchant}, account=${b.account}, type=${b.kind}, card=${b.cardLast4}, " +
                "acct4=${b.accountLast4}, ref=${b.reference}, bal=${b.balanceAfter}, sim=${b.normalizedSms}) " +
                "textSim=${DuplicateDetector.textSimilarity(a.normalizedSms, b.normalizedSms)}",
            match
        )
        assertEquals(2L, match!!.existingId)
        assertTrue(match.reason.contains("near-duplicate"))
    }

    @Test
    fun twoLegitimateSameAmountTransactionsOutsideWindowAreNotMerged() {
        val sms = "Rs 250 debited at SWIGGY on 10-Dec"
        val a = row(sms, time(10, 9, 0), id = 3L)
        val b = row(sms, time(10, 11, 0))
        assertNull(DuplicateDetector.findDuplicate(b, listOf(a)))
    }

    @Test
    fun sameAmountSameTimeWithConflictingBalancesIsNotMerged() {
        val at = time(10, 12, 0)
        val a = row("Rs 250 debited at SWIGGY. Avl Bal Rs 9,000", at, id = 3L)
        val b = row("Rs 250 debited at SWIGGY. Avl Bal Rs 8,750", at)
        assertTrue(a.fingerprint != b.fingerprint)
        assertNull(DuplicateDetector.findDuplicate(b, listOf(a)))
    }

    @Test
    fun twoDifferentCardsSameAmountAreNotMerged() {
        val at = time(10, 16, 0)
        val hdfc = row(
            "HDFC Bank Credit Card XX1234 spent Rs 499 at AMAZON on 10-Dec",
            at,
            id = 5L
        )
        val icici = row(
            "ICICI Bank Credit Card XX5678 spent Rs 499 at AMAZON on 10-Dec",
            at
        )
        assertEquals("1234", hdfc.cardLast4)
        assertEquals("5678", icici.cardLast4)
        assertNull(DuplicateDetector.findDuplicate(icici, listOf(hdfc)))
    }

    @Test
    fun distinctReferencesSameAmountAreNotMerged() {
        val at = time(10, 17, 0)
        val first = row(
            "HDFC Bank: Rs 499 debited from A/c XX1234 via UPI to ZOMATO. UPI Ref 111222333444",
            at,
            id = 6L
        )
        val second = row(
            "HDFC Bank: Rs 499 debited from A/c XX1234 via UPI to ZOMATO. UPI Ref 999888777666",
            at
        )
        assertEquals("111222333444", first.reference)
        assertNull(DuplicateDetector.findDuplicate(second, listOf(first)))
    }

    @Test
    fun manualCategoryAndAccountCorrectionPersistsAcrossReimport() {
        val sms = "Your A/c XX1234 debited by Rs 700 at SWIGGY on 10-Dec. Avl Bal Rs 9,000"
        val at = time(10, 18, 0)
        val original = row(sms, at, id = 9L)
        val corrected = original.copy(
            merchant = "Swiggy Dinner",
            category = "Personal Care",
            account = "HDFC Credit Card",
            accountType = ACCOUNT_CREDIT_CARD,
            cardLast4 = "1234",
            manuallyEdited = true
        )
        // Re-import of the same SMS must be skipped, not overwrite the correction.
        val reimport = row(sms, at)
        val match = DuplicateDetector.findDuplicate(reimport, listOf(corrected))
        assertNotNull(match)
        assertEquals(9L, match!!.existingId)
        assertEquals("Swiggy Dinner", corrected.merchant)
        assertEquals("Personal Care", corrected.category)
        assertEquals("HDFC Credit Card", corrected.account)
        assertTrue(corrected.manuallyEdited)
        assertTrue(corrected.fingerprint == original.fingerprint)
    }

    @Test
    fun existingDuplicateScanKeepsOldestAndReportsLaterRow() {
        val sms = "Rs 300 debited at SWIGGY on 10-Dec"
        val at = time(10, 19, 0)
        val first = row(sms, at, id = 1L)
        val second = row(sms, at + 1_000, id = 2L)
        val candidates = DuplicateDetector.findExistingDuplicates(listOf(second, first))
        assertEquals(1, candidates.size)
        assertEquals(1L, candidates.first().original.id)
        assertEquals(2L, candidates.first().duplicate.id)
    }
}
