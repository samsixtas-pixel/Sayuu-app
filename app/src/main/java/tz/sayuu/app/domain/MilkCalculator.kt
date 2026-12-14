package tz.sayuu.app.domain

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Pure domain calculations for milk quantities (integer millilitres)
 * and exact TSh monetary calculations (no binary floating-point arithmetic).
 */
object MilkCalculator {
    const val MIN_MILLILITRES = 50L       // 0.05 L
    const val MAX_MILLILITRES = 5_000_000L // 5000 L

    enum class Session(val code: String) {
        MORNING("MORNING"),
        EVENING("EVENING");

        companion object {
            fun fromCode(code: String): Session =
                if (code.equals("EVENING", ignoreCase = true)) EVENING else MORNING
        }
    }

    /**
     * Parses a decimal litres string (e.g. "0.25", "12,5") to exact integer millilitres.
     * Rejects non-positive values, > 3 decimal places, or values outside [0.05 L, 5000 L].
     * Returns null when invalid.
     */
    fun parseLitresToMillilitres(raw: String): Long? {
        val cleaned = raw.trim().replace(',', '.')
        if (cleaned.isEmpty()) return null
        val bd = try {
            BigDecimal(cleaned)
        } catch (_: NumberFormatException) {
            return null
        }
        val stripped = bd.stripTrailingZeros()
        if (stripped.scale() > 3) return null
        val ml = try {
            bd.movePointRight(3).longValueExact()
        } catch (_: ArithmeticException) {
            return null
        }
        return if (ml in MIN_MILLILITRES..MAX_MILLILITRES) ml else null
    }

    fun formatMillilitresAsLitres(millilitres: Long): String {
        return BigDecimal.valueOf(millilitres, 3).stripTrailingZeros().toPlainString()
    }

    /**
     * Suggests MORNING or EVENING from local 24h hour.
     * Per owner specification, evening is 16:00–19:00 (hours 16, 17, 18 are definite evening;
     * 19:00 boundary remains to be confirmed by owner so 19+ returns null to prompt collector confirmation,
     * and morning 04:00–11:59 suggests MORNING; 12:00–15:59 returns null so collector explicitly picks).
     */
    fun suggestSessionForHour(hourOfDay: Int): Session? = when (hourOfDay) {
        in 4..11 -> Session.MORNING
        in 16..18 -> Session.EVENING
        else -> null
    }

    /**
     * Computes gross payable in integer TSh using HALF_UP rounding.
     * Example: 12,250 ml (12.25 L) * 1,000 TSh/L = 12,250 TSh.
     */
    fun calculateGrossTsh(totalMillilitres: Long, pricePerLitreTsh: Long): Long {
        require(totalMillilitres >= 0L) { "totalMillilitres must be non-negative" }
        require(pricePerLitreTsh >= 0L) { "pricePerLitreTsh must be non-negative" }
        if (totalMillilitres == 0L || pricePerLitreTsh == 0L) return 0L
        return BigDecimal.valueOf(totalMillilitres)
            .multiply(BigDecimal.valueOf(pricePerLitreTsh))
            .divide(BigDecimal.valueOf(1000L), 0, RoundingMode.HALF_UP)
            .longValueExact()
    }
}
