package tz.sayuu.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class FarmerCardBuilderTest {

    @Test
    fun daysInMonth_handlesLeapYearsAndStandardMonths() {
        assertEquals(29, FarmerCardBuilder.daysInMonth(2024, 2))
        assertEquals(28, FarmerCardBuilder.daysInMonth(2025, 2))
        assertEquals(30, FarmerCardBuilder.daysInMonth(2026, 4))
        assertEquals(31, FarmerCardBuilder.daysInMonth(2026, 3))
    }

    @Test
    fun build_groupsDaysCorrectlyAndIgnoresOtherMonths() {
        val collections = listOf(
            FarmerCardBuilder.CollectionPoint("2024-02-01", "MORNING", 3_500L),
            FarmerCardBuilder.CollectionPoint("2024-02-01", "EVENING", 2_000L),
            FarmerCardBuilder.CollectionPoint("2024-02-29", "MORNING", 4_250L),
            FarmerCardBuilder.CollectionPoint("2024-03-01", "MORNING", 9_000L) // ignored
        )

        val card = FarmerCardBuilder.build(2024, 2, collections)
        assertEquals(29, card.daysInMonth)
        assertEquals(5, card.groups.size)
        assertEquals("1–7", card.groups[0].title)
        assertEquals("29–29", card.groups[4].title)
        assertEquals(5_500L, card.groups[0].groupTotalMl)
        assertEquals(4_250L, card.groups[4].groupTotalMl)
        assertEquals(7_750L, card.totalMorningMl)
        assertEquals(2_000L, card.totalEveningMl)
        assertEquals(9_750L, card.monthlyTotalMl)
    }

    @Test
    fun build_nonLeapFebruaryHasOnlyFourWeekGroups() {
        val card = FarmerCardBuilder.build(2025, 2, emptyList())
        assertEquals(28, card.daysInMonth)
        assertEquals(4, card.groups.size)
        assertEquals("22–28", card.groups.last().title)
    }
}
