package com.qalam.booxplanner.date

import com.qalam.booxplanner.model.AppLanguage
import com.qalam.booxplanner.model.WeekStartDay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.chrono.HijrahChronology
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

data class HijriDateParts(
    val year: Int,
    val month: Int, // 1..12
    val day: Int    // 1..30
)

object HijriCalendar {

    // Levantine / Jordanian Arabic Gregorian Month Names
    val gregorianMonthsAr = listOf(
        "كانون الثاني",
        "شباط",
        "آذار",
        "نيسان",
        "أيار",
        "حزيران",
        "تموز",
        "آب",
        "أيلول",
        "تشرين الأول",
        "تشرين الثاني",
        "كانون الأول"
    )

    val gregorianMonthsEn = listOf(
        "January",
        "February",
        "March",
        "April",
        "May",
        "June",
        "July",
        "August",
        "September",
        "October",
        "November",
        "December"
    )

    val gregorianMonthsShortEn = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    val gregorianMonthsShortAr = listOf(
        "ك٢", "شباط", "آذار", "نيسان", "أيار", "حزيران",
        "تموز", "آب", "أيلول", "ت١", "ت٢", "ك١"
    )

    val hijriMonthsAr = listOf(
        "محرم",
        "صفر",
        "ربيع الأول",
        "ربيع الآخر",
        "جمادى الأولى",
        "جمادى الآخرة",
        "رجب",
        "شعبان",
        "رمضان",
        "شوال",
        "ذو القعدة",
        "ذو الحجة"
    )

    val hijriMonthsEn = listOf(
        "Muharram",
        "Safar",
        "Rabi' I",
        "Rabi' II",
        "Jumada I",
        "Jumada II",
        "Rajab",
        "Sha'ban",
        "Ramadan",
        "Shawwal",
        "Dhu al-Qi'dah",
        "Dhu al-Hijjah"
    )

    fun clampOffset(offsetDays: Int): Int = offsetDays.coerceIn(-2, 2)

    /**
     * Converts a Gregorian [LocalDate] to Hijri (Umm al-Qura) with a moon-sighting offset in days (-2..+2).
     * Positive offset advances the Hijri calendar (moon sighted earlier); negative delays it.
     */
    fun fromGregorian(date: LocalDate, offsetDays: Int = 0): HijriDateParts {
        val clamped = clampOffset(offsetDays)
        val shifted = date.plusDays(clamped.toLong())
        return try {
            val hijrah = HijrahDate.from(shifted)
            HijriDateParts(
                year = hijrah.get(ChronoField.YEAR_OF_ERA),
                month = hijrah.get(ChronoField.MONTH_OF_YEAR),
                day = hijrah.get(ChronoField.DAY_OF_MONTH)
            )
        } catch (_: Exception) {
            // Algorithmic Kuwaiti/tabular fallback if outside HijrahChronology table range
            tabularGregorianToHijri(shifted)
        }
    }

    /**
     * Converts a Hijri (Umm al-Qura) date back to Gregorian [LocalDate], applying the inverse of [offsetDays].
     * Guaranteed exact inverse: fromGregorian(toGregorian(y, m, d, offset), offset) == HijriDateParts(y, m, d)
     * whenever the date exists in Umm al-Qura.
     */
    fun toGregorian(hijriYear: Int, hijriMonth: Int, hijriDay: Int, offsetDays: Int = 0): LocalDate? {
        val clamped = clampOffset(offsetDays)
        return try {
            val hijrah = HijrahChronology.INSTANCE.date(hijriYear, hijriMonth, hijriDay)
            LocalDate.from(hijrah).minusDays(clamped.toLong())
        } catch (_: Exception) {
            try {
                // Handle 29-day months gracefully if day == 30 was requested
                if (hijriDay == 30) {
                    val hijrah29 = HijrahChronology.INSTANCE.date(hijriYear, hijriMonth, 29)
                    LocalDate.from(hijrah29).plusDays(1L - clamped.toLong())
                } else {
                    tabularHijriToGregorian(hijriYear, hijriMonth, hijriDay).minusDays(clamped.toLong())
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    fun gregorianMonthName(month: Int, lang: AppLanguage): String {
        val idx = (month - 1).coerceIn(0, 11)
        return if (lang == AppLanguage.AR) gregorianMonthsAr[idx] else gregorianMonthsEn[idx]
    }

    fun gregorianMonthShortName(month: Int, lang: AppLanguage): String {
        val idx = (month - 1).coerceIn(0, 11)
        return if (lang == AppLanguage.AR) gregorianMonthsShortAr[idx] else gregorianMonthsShortEn[idx]
    }

    fun hijriMonthName(month: Int, lang: AppLanguage): String {
        val idx = (month - 1).coerceIn(0, 11)
        return if (lang == AppLanguage.AR) hijriMonthsAr[idx] else hijriMonthsEn[idx]
    }

    fun dayOfWeekName(dow: DayOfWeek, lang: AppLanguage): String = when (lang) {
        AppLanguage.EN -> when (dow) {
            DayOfWeek.SUNDAY -> "Sunday"
            DayOfWeek.MONDAY -> "Monday"
            DayOfWeek.TUESDAY -> "Tuesday"
            DayOfWeek.WEDNESDAY -> "Wednesday"
            DayOfWeek.THURSDAY -> "Thursday"
            DayOfWeek.FRIDAY -> "Friday"
            DayOfWeek.SATURDAY -> "Saturday"
        }
        AppLanguage.AR -> when (dow) {
            DayOfWeek.SUNDAY -> "الأحد"
            DayOfWeek.MONDAY -> "الإثنين"
            DayOfWeek.TUESDAY -> "الثلاثاء"
            DayOfWeek.WEDNESDAY -> "الأربعاء"
            DayOfWeek.THURSDAY -> "الخميس"
            DayOfWeek.FRIDAY -> "الجمعة"
            DayOfWeek.SATURDAY -> "السبت"
        }
    }

    fun dayOfWeekShort(dow: DayOfWeek, lang: AppLanguage): String = when (lang) {
        AppLanguage.EN -> when (dow) {
            DayOfWeek.SUNDAY -> "Sun"
            DayOfWeek.MONDAY -> "Mon"
            DayOfWeek.TUESDAY -> "Tue"
            DayOfWeek.WEDNESDAY -> "Wed"
            DayOfWeek.THURSDAY -> "Thu"
            DayOfWeek.FRIDAY -> "Fri"
            DayOfWeek.SATURDAY -> "Sat"
        }
        AppLanguage.AR -> when (dow) {
            DayOfWeek.SUNDAY -> "أحد"
            DayOfWeek.MONDAY -> "إثنين"
            DayOfWeek.TUESDAY -> "ثلاثاء"
            DayOfWeek.WEDNESDAY -> "أربعاء"
            DayOfWeek.THURSDAY -> "خميس"
            DayOfWeek.FRIDAY -> "جمعة"
            DayOfWeek.SATURDAY -> "سبت"
        }
    }

    fun dayOfWeekSingleLetter(dow: DayOfWeek, lang: AppLanguage): String = when (lang) {
        AppLanguage.EN -> when (dow) {
            DayOfWeek.SUNDAY -> "S"
            DayOfWeek.MONDAY -> "M"
            DayOfWeek.TUESDAY -> "T"
            DayOfWeek.WEDNESDAY -> "W"
            DayOfWeek.THURSDAY -> "T"
            DayOfWeek.FRIDAY -> "F"
            DayOfWeek.SATURDAY -> "S"
        }
        AppLanguage.AR -> when (dow) {
            DayOfWeek.SUNDAY -> "ح"
            DayOfWeek.MONDAY -> "ن"
            DayOfWeek.TUESDAY -> "ث"
            DayOfWeek.WEDNESDAY -> "ر"
            DayOfWeek.THURSDAY -> "خ"
            DayOfWeek.FRIDAY -> "ج"
            DayOfWeek.SATURDAY -> "س"
        }
    }

    fun formatGregorianFull(date: LocalDate, lang: AppLanguage): String {
        val dow = dayOfWeekName(date.dayOfWeek, lang)
        val month = gregorianMonthName(date.monthValue, lang)
        return if (lang == AppLanguage.AR) {
            "$dow، ${date.dayOfMonth} $month ${date.year}"
        } else {
            "$dow, $month ${date.dayOfMonth}, ${date.year}"
        }
    }

    fun formatGregorianShort(date: LocalDate, lang: AppLanguage): String {
        val month = gregorianMonthShortName(date.monthValue, lang)
        return if (lang == AppLanguage.AR) {
            "${date.dayOfMonth} $month ${date.year}"
        } else {
            "$month ${date.dayOfMonth}, ${date.year}"
        }
    }

    fun formatHijriFull(date: LocalDate, offsetDays: Int, lang: AppLanguage): String {
        val h = fromGregorian(date, offsetDays)
        val month = hijriMonthName(h.month, lang)
        return if (lang == AppLanguage.AR) {
            "${h.day} $month ${h.year} هـ"
        } else {
            "${h.day} $month ${h.year} AH"
        }
    }

    fun formatHijriShort(date: LocalDate, offsetDays: Int, lang: AppLanguage): String {
        val h = fromGregorian(date, offsetDays)
        val month = hijriMonthName(h.month, lang)
        return "${h.day} $month"
    }

    /**
     * Returns the Hijri month span label for a full Gregorian month (e.g. "Jumada II – Rajab 1448 AH").
     */
    fun formatHijriSpanForMonth(year: Int, month: Int, offsetDays: Int, lang: AppLanguage): String {
        val first = fromGregorian(LocalDate.of(year, month, 1), offsetDays)
        val last = fromGregorian(LocalDate.of(year, month, LocalDate.of(year, month, 1).lengthOfMonth()), offsetDays)
        val m1 = hijriMonthName(first.month, lang)
        val m2 = hijriMonthName(last.month, lang)
        val suffix = if (lang == AppLanguage.AR) "هـ" else "AH"
        return when {
            first.month == last.month && first.year == last.year -> "$m1 ${first.year} $suffix"
            first.year == last.year -> "$m1 – $m2 ${first.year} $suffix"
            else -> "$m1 ${first.year} – $m2 ${last.year} $suffix"
        }
    }

    fun orderedDaysOfWeek(weekStartDay: WeekStartDay): List<DayOfWeek> {
        val start = weekStartDay.dayOfWeek.value // 1=Mon .. 7=Sun
        return (0..6).map { offset ->
            val v = ((start - 1 + offset) % 7) + 1
            DayOfWeek.of(v)
        }
    }

    fun startOfWeek(date: LocalDate, weekStartDay: WeekStartDay): LocalDate {
        val target = weekStartDay.dayOfWeek.value
        val current = date.dayOfWeek.value
        val diff = (current - target + 7) % 7
        return date.minusDays(diff.toLong())
    }

    fun weekDates(date: LocalDate, weekStartDay: WeekStartDay): List<LocalDate> {
        val start = startOfWeek(date, weekStartDay)
        return (0L..6L).map { start.plusDays(it) }
    }

    /**
     * Jordan weekend: Friday and Saturday.
     */
    fun isJordanWeekend(date: LocalDate): Boolean =
        date.dayOfWeek == DayOfWeek.FRIDAY || date.dayOfWeek == DayOfWeek.SATURDAY

    fun isJordanWeekend(dow: DayOfWeek): Boolean =
        dow == DayOfWeek.FRIDAY || dow == DayOfWeek.SATURDAY

    private fun tabularGregorianToHijri(date: LocalDate): HijriDateParts {
        val jd = gregorianToJdn(date.year, date.monthValue, date.dayOfMonth)
        val l = jd - 1948440 + 10632
        val n = (l - 1) / 10631
        val l2 = l - 10631 * n + 354
        val j = ((10985 - l2) / 5316) * ((50 * l2) / 17719) + (l2 / 5670) * ((43 * l2) / 15238)
        val l3 = l2 - ((30 - j) / 15) * ((17719 * j) / 50) - (j / 16) * ((15238 * j) / 43) + 29
        val month = (24 * l3) / 709
        val day = l3 - (709 * month) / 24
        val year = 30 * n + j - 30
        return HijriDateParts(year.toInt(), month.toInt(), day.toInt())
    }

    private fun tabularHijriToGregorian(year: Int, month: Int, day: Int): LocalDate {
        val y = year.toLong()
        val m = month.toLong()
        val d = day.toLong()
        val jd = ((11 * y + 3) / 30) + 354 * y + 30 * m - ((m - 1) / 2) + d + 1948440 - 385
        return jdnToGregorian(jd)
    }

    private fun gregorianToJdn(year: Int, month: Int, day: Int): Long {
        val a = (14 - month) / 12
        val y = year + 4800 - a
        val m = month + 12 * a - 3
        return day.toLong() + (153L * m + 2) / 5 + 365L * y + y / 4 - y / 100 + y / 400 - 32045
    }

    private fun jdnToGregorian(jd: Long): LocalDate {
        var l = jd + 68569
        val n = (4 * l) / 146097
        l -= (146097 * n + 3) / 4
        val i = (4000 * (l + 1)) / 1461001
        l = l - (1461 * i) / 4 + 31
        val j = (80 * l) / 2447
        val day = (l - (2447 * j) / 80).toInt()
        l = j / 11
        val month = (j + 2 - 12 * l).toInt()
        val year = (100 * (n - 49) + i + l).toInt()
        return LocalDate.of(year, month, day)
    }
}
