package dev.yunuskorkmaz.evtile.shared.tile

import dev.yunuskorkmaz.evtile.shared.config.UnitStyle
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

// Değerlerin tile'da nasıl yazılacağı. Veri yoksa "--".
class ValueFormatter(
    private val locale: Locale = Locale.getDefault(),
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val now: () -> ZonedDateTime = { ZonedDateTime.now(zone) },
) {

    fun value(value: EntityValue?, decimals: Int, unitStyle: UnitStyle): String {
        val state = value?.state?.takeUnless { it in MISSING_STATES } ?: return MISSING
        val number = state.toDoubleOrNull()
        val text = if (number != null) {
            String.format(locale, "%.${decimals.coerceIn(0, MAX_DECIMALS)}f", number)
        } else {
            state
        }
        val unit = value.unit?.trim()?.takeIf { it.isNotEmpty() } ?: return text
        return when (unitStyle) {
            UnitStyle.NONE -> text
            UnitStyle.FULL -> "$text $unit"
            UnitStyle.SHORT -> text + shortUnit(unit)
        }
    }

    // "°C"/"°F" → "°", "%" yapışık; diğer birimler boşluklu kalır ("120 W").
    private fun shortUnit(unit: String): String = when {
        unit.startsWith("°") -> "°"
        unit == "%" -> "%"
        else -> " $unit"
    }

    fun stateText(value: EntityValue?): String =
        value?.state?.takeUnless { it in MISSING_STATES } ?: MISSING

    // Bugünse "HH:mm", değilse "d.MM HH:mm".
    fun lastChanged(value: EntityValue?): String {
        val raw = value?.lastChanged ?: return MISSING
        val changed = try {
            OffsetDateTime.parse(raw).atZoneSameInstant(zone)
        } catch (_: DateTimeParseException) {
            return MISSING
        }
        val pattern = if (changed.toLocalDate() == now().toLocalDate()) "HH:mm" else "d.MM HH:mm"
        return changed.format(DateTimeFormatter.ofPattern(pattern, locale))
    }

    companion object {
        const val MISSING = "--"
        private const val MAX_DECIMALS = 4
        private val MISSING_STATES = setOf("", "unavailable", "unknown")
    }
}
