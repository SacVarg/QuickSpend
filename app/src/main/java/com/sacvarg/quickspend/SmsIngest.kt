package com.sacvarg.quickspend

/**
 * Shared ingestion path used by both live SMS reception and historical inbox
 * import. Keeps fingerprinting, cycle assignment, deduplication and duplicate
 * audit logging identical for both entry points.
 */
object SmsIngest {

    /** Builds the persisted transaction (including canonical fingerprint) for a parsed SMS. */
    fun buildExpense(parsed: ParsedTransaction, timestamp: Long): Expense {
        val kind = normalizeKind(parsed.type)
        val fingerprint = DuplicateDetector.canonicalFingerprint(
            kind = kind,
            amount = parsed.amount,
            date = timestamp,
            reference = parsed.reference,
            merchant = parsed.merchant,
            account = parsed.account,
            cardLast4 = parsed.cardLast4,
            accountLast4 = parsed.accountLast4,
            balanceAfter = parsed.balanceAfter
        )
        return Expense(
            amount = parsed.amount,
            merchant = parsed.merchant,
            category = parsed.category,
            account = parsed.account,
            date = timestamp,
            source = SOURCE_SMS,
            fingerprint = fingerprint,
            kind = kind,
            cycleMonth = if (kind == KIND_SALARY) {
                SalaryCycle.salaryCycleFor(timestamp)
            } else {
                SalaryCycle.expenseCycleFor(timestamp)
            },
            reference = parsed.reference,
            paymentMethod = parsed.paymentMethod,
            accountType = parsed.accountType,
            bankName = parsed.bankName,
            cardLast4 = parsed.cardLast4,
            accountLast4 = parsed.accountLast4,
            upiId = parsed.upiId,
            originalSms = parsed.originalSms,
            normalizedSms = DuplicateDetector.normalizeSms(parsed.originalSms),
            balanceAfter = parsed.balanceAfter,
            outstandingDue = parsed.outstandingDue,
            targetAccount = parsed.targetAccount,
            targetCardLast4 = parsed.targetCardLast4
        )
    }

    suspend fun ingest(
        dao: SpendDao,
        parsed: ParsedTransaction,
        timestamp: Long,
        config: DuplicateConfig = DuplicateConfig.Default
    ): Boolean {
        val fingerprint = DuplicateDetector.canonicalFingerprint(
            kind = normalizeKind(parsed.type),
            amount = parsed.amount,
            date = timestamp,
            reference = parsed.reference,
            merchant = parsed.merchant,
            account = parsed.account,
            cardLast4 = parsed.cardLast4,
            accountLast4 = parsed.accountLast4,
            balanceAfter = parsed.balanceAfter
        )
        val legacyFingerprint = DuplicateDetector.legacyFingerprint(timestamp, parsed.originalSms)
        val candidate = buildExpense(parsed, timestamp)

        val active = dao.activeSnapshot()
        val match = DuplicateDetector.findDuplicate(candidate, active, config, legacyFingerprint)
        if (match != null) {
            val existing = active.firstOrNull { it.id == match.existingId }
            dao.addDuplicateEvent(
                DuplicateEvent(
                    existingExpenseId = match.existingId.takeIf { it > 0 },
                    incomingFingerprint = fingerprint,
                    existingFingerprint = existing?.fingerprint,
                    reason = match.reason,
                    smsBody = parsed.originalSms,
                    action = "SKIPPED"
                )
            )
            return false
        }

        val insertedId = dao.add(candidate)
        if (insertedId <= 0L) {
            // Atomic unique-index guard: another import inserted concurrently.
            val existing = dao.findByFingerprint(fingerprint)
            dao.addDuplicateEvent(
                DuplicateEvent(
                    existingExpenseId = existing?.id,
                    incomingFingerprint = fingerprint,
                    existingFingerprint = existing?.fingerprint,
                    reason = "database unique constraint (concurrent import)",
                    smsBody = parsed.originalSms,
                    action = "SKIPPED"
                )
            )
            return false
        }
        return true
    }
}
