package tz.sayuu.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SettlementCalculatorTest {

    @Test
    fun calculateFarmerSettlement_subtractsActualAdvanceAndNotAdvanceRequest() {
        val result = SettlementCalculator.calculateFarmerSettlement(
            customerId = 1L,
            customerName = "Amina Juma",
            cardNumber = "F-001",
            totalMillilitres = 12_250L,
            pricePerLitreTsh = 1_000L,
            ledgerLines = listOf(
                SettlementCalculator.LedgerLine(
                    SettlementCalculator.EntryType.ADVANCE_REQUEST,
                    SettlementCalculator.ApprovalStatus.APPROVED,
                    5_000L
                ),
                SettlementCalculator.LedgerLine(
                    SettlementCalculator.EntryType.ADVANCE_PAID,
                    SettlementCalculator.ApprovalStatus.APPROVED,
                    3_000L
                )
            )
        )

        assertEquals(12_250L, result.grossTsh)
        assertEquals(5_000L, result.advanceRequestsTsh)
        assertEquals(3_000L, result.actualAdvancesTsh)
        assertEquals(9_250L, result.remainingDueTsh)
        assertEquals(0L, result.overpaidTsh)
        assertEquals(SettlementCalculator.SettlementStatus.PARTIAL, result.status)
    }

    @Test
    fun calculateFarmerSettlement_onlyApprovedDeductionsReduceNetPayable() {
        val result = SettlementCalculator.calculateFarmerSettlement(
            customerId = 2L,
            customerName = "Baraka Musa",
            cardNumber = "F-002",
            totalMillilitres = 10_000L,
            pricePerLitreTsh = 1_000L,
            ledgerLines = listOf(
                SettlementCalculator.LedgerLine(
                    SettlementCalculator.EntryType.DEDUCTION,
                    SettlementCalculator.ApprovalStatus.PENDING,
                    2_000L
                ),
                SettlementCalculator.LedgerLine(
                    SettlementCalculator.EntryType.DEDUCTION,
                    SettlementCalculator.ApprovalStatus.APPROVED,
                    1_500L
                ),
                SettlementCalculator.LedgerLine(
                    SettlementCalculator.EntryType.FINAL_PAYMENT,
                    SettlementCalculator.ApprovalStatus.APPROVED,
                    8_500L
                )
            )
        )

        assertEquals(10_000L, result.grossTsh)
        assertEquals(1_500L, result.approvedDeductionsTsh)
        assertEquals(2_000L, result.unapprovedDeductionsTsh)
        assertEquals(8_500L, result.netPayableAfterDeductionsTsh)
        assertEquals(0L, result.remainingDueTsh)
        assertEquals(SettlementCalculator.SettlementStatus.PAID, result.status)
    }

    @Test
    fun calculateFarmerSettlement_detectsZeroBalanceAndOverpaid() {
        val zero = SettlementCalculator.calculateFarmerSettlement(
            3L, "Zero", "F-003", 0L, 1_000L, emptyList()
        )
        assertEquals(SettlementCalculator.SettlementStatus.ZERO_BALANCE, zero.status)

        val overpaid = SettlementCalculator.calculateFarmerSettlement(
            4L, "Over", "F-004", 5_000L, 1_000L,
            listOf(
                SettlementCalculator.LedgerLine(
                    SettlementCalculator.EntryType.PARTIAL_PAYMENT,
                    SettlementCalculator.ApprovalStatus.APPROVED,
                    6_000L
                )
            )
        )
        assertEquals(0L, overpaid.remainingDueTsh)
        assertEquals(1_000L, overpaid.overpaidTsh)
        assertEquals(SettlementCalculator.SettlementStatus.OVERPAID, overpaid.status)
    }

    @Test
    fun previewPriceChange_calculatesImpactAcrossFarmers() {
        val preview = SettlementCalculator.previewPriceChange(
            farmerMonthMillilitres = listOf(10_000L, 5_500L),
            oldPriceTsh = 1_000L,
            newPriceTsh = 1_200L
        )
        assertEquals(15_500L, preview.totalLitresMl)
        assertEquals(15_500L, preview.oldGrossTotalTsh)
        assertEquals(18_600L, preview.newGrossTotalTsh)
        assertEquals(3_100L, preview.differenceTsh)
    }
}
