package com.example.glucocalculateur.data.io

import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalTime
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Dates dans les fichiers : `2026-11-11`, ou les formes courtes qu'un tableur écrit à la place
 * (`11/11/2026`, `11.11.26`), lues mois en premier si [monthFirst].
 */
class FileDates(private val monthFirst: Boolean) {

    fun parseDate(raw: String): LocalDate? {
        val text = raw.trim()
        ISO_DATE.matchEntire(text)?.let { match ->
            val (year, month, day) = match.destructured
            return date(year.toInt(), month.toInt(), day.toInt())
        }
        val (first, second, yearText) = SHORT_DATE.matchEntire(text)?.destructured ?: return null
        val year = yearText.toInt() + if (yearText.length == 2) 2000 else 0
        return if (monthFirst) {
            date(year, first.toInt(), second.toInt())
        } else {
            date(year, second.toInt(), first.toInt())
        }
    }

    companion object {
        private val ISO_DATE = Regex("(\\d{4})[-/](\\d{1,2})[-/](\\d{1,2})")
        private val SHORT_DATE = Regex("(\\d{1,2})[-/.](\\d{1,2})[-/.](\\d{4}|\\d{2})")
        private val LINE_START_DATE = Regex("^[\\s\"\uFEFF]*" + SHORT_DATE.pattern + "(?!\\d)", RegexOption.MULTILINE)
        private val TIME = Regex("(\\d{1,2}):(\\d{2})(?::\\d{2})?(?:\\s*([AaPp])\\.?[Mm]\\.?)?")

        /** Ordre des dates courtes en début de ligne, ou `null` si aucune ne permet de trancher. */
        fun detectMonthFirst(text: String): Boolean? = LINE_START_DATE.findAll(text).firstNotNullOfOrNull { match ->
            val (first, second) = match.destructured
            when {
                first.toInt() > 12 -> false
                second.toInt() > 12 -> true
                else -> null
            }
        }

        /** Vrai si [locale] écrit le mois avant le jour (États-Unis). */
        fun isMonthFirst(locale: Locale): Boolean {
            val pattern = DateTimeFormatterBuilder.getLocalizedDateTimePattern(
                FormatStyle.SHORT, null, IsoChronology.INSTANCE, locale
            )
            return pattern.indexOf('M') < pattern.indexOf('d')
        }

        /** Heure à la minute près : `12:30`, `12:30:00` ou `1:30 PM`. */
        fun parseTime(raw: String): LocalTime? {
            val (hourText, minute, half) = TIME.matchEntire(raw.trim())?.destructured ?: return null
            val hour = hourText.toInt()
            val hour24 = when {
                half.isEmpty() -> hour
                hour !in 1..12 -> return null
                else -> hour % 12 + if (half.equals("p", ignoreCase = true)) 12 else 0
            }
            return try {
                LocalTime.of(hour24, minute.toInt())
            } catch (_: DateTimeException) {
                null
            }
        }

        private fun date(year: Int, month: Int, day: Int): LocalDate? = try {
            LocalDate.of(year, month, day)
        } catch (_: DateTimeException) {
            null
        }
    }
}
