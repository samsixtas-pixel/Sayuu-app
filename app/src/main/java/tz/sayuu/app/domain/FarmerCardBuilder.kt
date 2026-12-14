package tz.sayuu.app.domain

/**
 * Pure domain builder for KADI YA MFUGAJI monthly digital card.
 * Derives every value directly from stored collections without duplicating records.
 * Retains the familiar day groupings: 1-7, 8-14, 15-21, 22-28, and valid 29-31,
 * plus ASUBUHI, JIONI and visual-only SAHIHI rows.
 */
object FarmerCardBuilder {

    data class CardDayCell(
        val dayOfMonth: Int,
        val dateKey: String,
        val morningMl: Long,
        val eveningMl: Long
    )

    data class CardWeekGroup(
        val title: String,
        val days: List<CardDayCell>,
        val morningTotalMl: Long,
        val eveningTotalMl: Long,
        val groupTotalMl: Long
    )

    data class FarmerMonthlyCard(
        val year: Int,
        val month: Int,
        val yearMonth: String,
        val daysInMonth: Int,
        val groups: List<CardWeekGroup>,
        val totalMorningMl: Long,
        val totalEveningMl: Long,
        val monthlyTotalMl: Long
    )

    data class CollectionPoint(
        val date: String,
        val session: String,
        val millilitres: Long
    )

    fun isLeapYear(year: Int): Boolean =
        (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

    fun daysInMonth(year: Int, month: Int): Int {
        require(month in 1..12) { "month must be 1..12" }
        return when (month) {
            1, 3, 5, 7, 8, 10, 12 -> 31
            4, 6, 9, 11 -> 30
            2 -> if (isLeapYear(year)) 29 else 28
            else -> error("Invalid month")
        }
    }

    fun build(
        year: Int,
        month: Int,
        collections: List<CollectionPoint>
    ): FarmerMonthlyCard {
        val totalDays = daysInMonth(year, month)
        val ym = "%04d-%02d".format(year, month)

        val morningByDay = mutableMapOf<Int, Long>()
        val eveningByDay = mutableMapOf<Int, Long>()

        for (c in collections) {
            if (!c.date.startsWith("$ym-")) continue
            val day = c.date.substring(8, 10).toIntOrNull() ?: continue
            if (day !in 1..totalDays) continue
            if (c.session == MilkCalculator.Session.EVENING.code) {
                eveningByDay[day] = (eveningByDay[day] ?: 0L) + c.millilitres
            } else {
                morningByDay[day] = (morningByDay[day] ?: 0L) + c.millilitres
            }
        }

        val ranges = mutableListOf(1..7, 8..14, 15..21, 22..28)
        if (totalDays >= 29) {
            ranges.add(29..totalDays)
        }

        val groups = ranges.map { range ->
            val cells = range.map { day ->
                val dateKey = "%s-%02d".format(ym, day)
                CardDayCell(
                    dayOfMonth = day,
                    dateKey = dateKey,
                    morningMl = morningByDay[day] ?: 0L,
                    eveningMl = eveningByDay[day] ?: 0L
                )
            }
            val mSum = cells.sumOf { it.morningMl }
            val eSum = cells.sumOf { it.eveningMl }
            CardWeekGroup(
                title = "${range.first}–${range.last}",
                days = cells,
                morningTotalMl = mSum,
                eveningTotalMl = eSum,
                groupTotalMl = mSum + eSum
            )
        }

        val totalMorning = groups.sumOf { it.morningTotalMl }
        val totalEvening = groups.sumOf { it.eveningTotalMl }
        return FarmerMonthlyCard(
            year = year,
            month = month,
            yearMonth = ym,
            daysInMonth = totalDays,
            groups = groups,
            totalMorningMl = totalMorning,
            totalEveningMl = totalEvening,
            monthlyTotalMl = totalMorning + totalEvening
        )
    }
}
