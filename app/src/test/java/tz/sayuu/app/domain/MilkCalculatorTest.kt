package tz.sayuu.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MilkCalculatorTest {

    @Test
    fun parseLitresToMillilitres_acceptsQuarterLitreAndCommaDecimal() {
        assertEquals(250L, MilkCalculator.parseLitresToMillilitres("0.25"))
        assertEquals(12_500L, MilkCalculator.parseLitresToMillilitres("12,5"))
        assertEquals(50L, MilkCalculator.parseLitresToMillilitres("0.05"))
        assertEquals(5_000_000L, MilkCalculator.parseLitresToMillilitres("5000"))
    }

    @Test
    fun parseLitresToMillilitres_rejectsInvalidAndOutOfRangeValues() {
        assertNull(MilkCalculator.parseLitresToMillilitres(""))
        assertNull(MilkCalculator.parseLitresToMillilitres("0"))
        assertNull(MilkCalculator.parseLitresToMillilitres("-2.5"))
        assertNull(MilkCalculator.parseLitresToMillilitres("0.04"))
        assertNull(MilkCalculator.parseLitresToMillilitres("5000.001"))
        assertNull(MilkCalculator.parseLitresToMillilitres("1.2345"))
        assertNull(MilkCalculator.parseLitresToMillilitres("abc"))
    }

    @Test
    fun calculateGrossTsh_usesExactBigDecimalArithmetic() {
        assertEquals(12_250L, MilkCalculator.calculateGrossTsh(12_250L, 1_000L))
        assertEquals(250L, MilkCalculator.calculateGrossTsh(250L, 1_000L))
        assertEquals(0L, MilkCalculator.calculateGrossTsh(0L, 1_000L))
        // 500 ml at 1 TSh/L = 0.5 -> HALF_UP rounds to 1 TSh
        assertEquals(1L, MilkCalculator.calculateGrossTsh(500L, 1L))
    }

    @Test
    fun suggestSessionForHour_respectsConfirmedWindowsAndLeavesBoundariesNull() {
        assertEquals(MilkCalculator.Session.MORNING, MilkCalculator.suggestSessionForHour(6))
        assertEquals(MilkCalculator.Session.MORNING, MilkCalculator.suggestSessionForHour(11))
        assertNull(MilkCalculator.suggestSessionForHour(13))
        assertEquals(MilkCalculator.Session.EVENING, MilkCalculator.suggestSessionForHour(16))
        assertEquals(MilkCalculator.Session.EVENING, MilkCalculator.suggestSessionForHour(18))
        assertNull(MilkCalculator.suggestSessionForHour(19))
    }
}
