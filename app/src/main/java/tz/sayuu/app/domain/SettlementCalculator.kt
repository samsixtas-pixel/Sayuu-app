package tz.sayuu.app.domain

/**
 * Pure domain settlement & monthly price impact calculations.
 * Enforces:
 * - Advance requests do NOT reduce payable until actually handed over (ADVANCE_PAID).
 * - Unapproved deductions do NOT reduce payable.
 * - Statuses are explicit enums so UI always displays both text and colour.
 */
object SettlementCalculator {

    enum class EntryType(val code: String) {
        ADVANCE_REQUEST("ADVANCE_REQUEST"),
        ADVANCE_PAID("ADVANCE_PAID"),
        PARTIAL_PAYMENT("PARTIAL_PAYMENT"),
        FINAL_PAYMENT("FINAL_PAYMENT"),
        DEDUCTION("DEDUCTION"),
        CORRECTION("CORRECTION");

        companion object {
            fun fromCode(code: String): EntryType =
                entries.firstOrNull { it.code == code } ?: PARTIAL_PAYMENT
        }
    }

    enum class ApprovalStatus(val code: String) {
        PENDING("PENDING"),
        APPROVED("APPROVED"),
        REJECTED("REJECTED");

        companion object {
            fun fromCode(code: String): ApprovalStatus =
                entries.firstOrNull { it.code == code } ?: APPROVED
        }
    }

    enum class SettlementStatus {
        ZERO_BALANCE,
        UNPAID,
        PARTIAL,
        PAID,
        OVERPAID
    }

    data class LedgerLine(
        val entryType: EntryType,
        val approvalStatus: ApprovalStatus,
        val amountTsh: Long
    )

    data class FarmerSettlement(
        val customerId: Long,
        val customerName: String,
        val cardNumber: String,
        val totalMillilitres: Long,
        val pricePerLitreTsh: Long,
        val grossTsh: Long,
        val advanceRequestsTsh: Long,
        val actualAdvancesTsh: Long,
        val otherPaymentsTsh: Long,
        val approvedDeductionsTsh: Long,
        val unapprovedDeductionsTsh: Long,
        val netPayableAfterDeductionsTsh: Long,
        val totalPaidTsh: Long,
        val remainingDueTsh: Long,
        val overpaidTsh: Long,
        val status: SettlementStatus
    )

    data class PriceImpactPreview(
        val totalLitresMl: Long,
        val oldPriceTsh: Long,
        val newPriceTsh: Long,
        val oldGrossTotalTsh: Long,
        val newGrossTotalTsh: Long,
        val differenceTsh: Long
    )

    fun calculateFarmerSettlement(
        customerId: Long,
        customerName: String,
        cardNumber: String,
        totalMillilitres: Long,
        pricePerLitreTsh: Long,
        ledgerLines: List<LedgerLine>
    ): FarmerSettlement {
        val gross = MilkCalculator.calculateGrossTsh(totalMillilitres, pricePerLitreTsh)

        var advanceRequests = 0L
        var actualAdvances = 0L
        var otherPayments = 0L
        var approvedDeductions = 0L
        var unapprovedDeductions = 0L
        var corrections = 0L

        for (line in ledgerLines) {
            when (line.entryType) {
                EntryType.ADVANCE_REQUEST -> advanceRequests += line.amountTsh
                EntryType.ADVANCE_PAID -> actualAdvances += line.amountTsh
                EntryType.PARTIAL_PAYMENT, EntryType.FINAL_PAYMENT -> otherPayments += line.amountTsh
                EntryType.DEDUCTION -> {
                    if (line.approvalStatus == ApprovalStatus.APPROVED) {
                        approvedDeductions += line.amountTsh
                    } else if (line.approvalStatus == ApprovalStatus.PENDING) {
                        unapprovedDeductions += line.amountTsh
                    }
                }
                EntryType.CORRECTION -> corrections += line.amountTsh
            }
        }

        val netPayable = (gross - approvedDeductions).coerceAtLeast(0L)
        val totalPaid = (actualAdvances + otherPayments + corrections).coerceAtLeast(0L)
        val balance = netPayable - totalPaid
        val remainingDue = balance.coerceAtLeast(0L)
        val overpaid = (-balance).coerceAtLeast(0L)

        val status = when {
            netPayable == 0L && totalPaid == 0L -> SettlementStatus.ZERO_BALANCE
            overpaid > 0L -> SettlementStatus.OVERPAID
            remainingDue == 0L -> SettlementStatus.PAID
            totalPaid == 0L -> SettlementStatus.UNPAID
            else -> SettlementStatus.PARTIAL
        }

        return FarmerSettlement(
            customerId = customerId,
            customerName = customerName,
            cardNumber = cardNumber,
            totalMillilitres = totalMillilitres,
            pricePerLitreTsh = pricePerLitreTsh,
            grossTsh = gross,
            advanceRequestsTsh = advanceRequests,
            actualAdvancesTsh = actualAdvances,
            otherPaymentsTsh = otherPayments,
            approvedDeductionsTsh = approvedDeductions,
            unapprovedDeductionsTsh = unapprovedDeductions,
            netPayableAfterDeductionsTsh = netPayable,
            totalPaidTsh = totalPaid,
            remainingDueTsh = remainingDue,
            overpaidTsh = overpaid,
            status = status
        )
    }

    fun previewPriceChange(
        farmerMonthMillilitres: List<Long>,
        oldPriceTsh: Long,
        newPriceTsh: Long
    ): PriceImpactPreview {
        val totalMl = farmerMonthMillilitres.sum()
        val oldGross = farmerMonthMillilitres.sumOf { MilkCalculator.calculateGrossTsh(it, oldPriceTsh) }
        val newGross = farmerMonthMillilitres.sumOf { MilkCalculator.calculateGrossTsh(it, newPriceTsh) }
        return PriceImpactPreview(
            totalLitresMl = totalMl,
            oldPriceTsh = oldPriceTsh,
            newPriceTsh = newPriceTsh,
            oldGrossTotalTsh = oldGross,
            newGrossTotalTsh = newGross,
            differenceTsh = newGross - oldGross
        )
    }
}
