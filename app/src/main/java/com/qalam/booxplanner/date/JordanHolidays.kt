package com.qalam.booxplanner.date

import com.qalam.booxplanner.model.HolidayCategory
import com.qalam.booxplanner.model.JordanHoliday
import java.time.LocalDate

object JordanHolidays {

    /**
     * Computes all Jordanian National and Religious holidays for the given Gregorian [year],
     * respecting the configured Hijri moon-sighting [hijriOffsetDays] (-2..+2).
     */
    fun forYear(year: Int, hijriOffsetDays: Int = 0): List<JordanHoliday> {
        val result = mutableListOf<JordanHoliday>()

        // 1. Fixed Jordanian National Holidays & Royal/Historical Occasions
        result += listOf(
            JordanHoliday(
                id = "jo_new_year_$year",
                nameEn = "New Year's Day",
                nameAr = "رأس السنة الميلادية",
                category = HolidayCategory.NATIONAL,
                date = LocalDate.of(year, 1, 1),
                isOfficialHoliday = true
            ),
            JordanHoliday(
                id = "jo_king_abdullah_bday_$year",
                nameEn = "King Abdullah II's Birthday",
                nameAr = "عيد ميلاد جلالة الملك عبدالله الثاني",
                category = HolidayCategory.NATIONAL,
                date = LocalDate.of(year, 1, 30),
                isOfficialHoliday = false
            ),
            JordanHoliday(
                id = "jo_karameh_$year",
                nameEn = "Battle of Karameh Day",
                nameAr = "ذكرى معركة الكرامة",
                category = HolidayCategory.NATIONAL,
                date = LocalDate.of(year, 3, 21),
                isOfficialHoliday = false
            ),
            JordanHoliday(
                id = "jo_mothers_day_$year",
                nameEn = "Mother's Day",
                nameAr = "عيد الأم",
                category = HolidayCategory.NATIONAL,
                date = LocalDate.of(year, 3, 21),
                isOfficialHoliday = false
            ),
            JordanHoliday(
                id = "jo_flag_day_$year",
                nameEn = "Jordan Flag Day",
                nameAr = "يوم العلم الأردني",
                category = HolidayCategory.NATIONAL,
                date = LocalDate.of(year, 4, 16),
                isOfficialHoliday = false
            ),
            JordanHoliday(
                id = "jo_labour_day_$year",
                nameEn = "Labour Day",
                nameAr = "عيد العمال",
                category = HolidayCategory.NATIONAL,
                date = LocalDate.of(year, 5, 1),
                isOfficialHoliday = true
            ),
            JordanHoliday(
                id = "jo_independence_day_$year",
                nameEn = "Independence Day",
                nameAr = "عيد الاستقلال الأردني",
                category = HolidayCategory.NATIONAL,
                date = LocalDate.of(year, 5, 25),
                isOfficialHoliday = true
            ),
            JordanHoliday(
                id = "jo_accession_day_$year",
                nameEn = "Accession to the Throne Day",
                nameAr = "عيد الجلوس الملكي",
                category = HolidayCategory.NATIONAL,
                date = LocalDate.of(year, 6, 9),
                isOfficialHoliday = false
            ),
            JordanHoliday(
                id = "jo_arab_revolt_army_$year",
                nameEn = "Great Arab Revolt & Army Day",
                nameAr = "ذكرى الثورة العربية الكبرى ويوم الجيش",
                category = HolidayCategory.NATIONAL,
                date = LocalDate.of(year, 6, 10),
                isOfficialHoliday = false
            ),
            JordanHoliday(
                id = "jo_king_hussein_bday_$year",
                nameEn = "King Hussein's Birthday",
                nameAr = "ذكرى ميلاد الملك الحسين بن طلال",
                category = HolidayCategory.NATIONAL,
                date = LocalDate.of(year, 11, 14),
                isOfficialHoliday = false
            )
        )

        // 2. Religious Holidays — Christian (Christmas + Orthodox Palm Sunday & Easter)
        result += JordanHoliday(
            id = "rel_christmas_$year",
            nameEn = "Christmas Day",
            nameAr = "عيد الميلاد المجيد",
            category = HolidayCategory.RELIGIOUS,
            date = LocalDate.of(year, 12, 25),
            isOfficialHoliday = true
        )

        val orthodoxEaster = computeOrthodoxEaster(year)
        val orthodoxPalmSunday = orthodoxEaster.minusDays(7)
        result += JordanHoliday(
            id = "rel_orthodox_palm_$year",
            nameEn = "Orthodox Palm Sunday",
            nameAr = "أحد الشعانين الشرقي",
            category = HolidayCategory.RELIGIOUS,
            date = orthodoxPalmSunday,
            isOfficialHoliday = false
        )
        result += JordanHoliday(
            id = "rel_orthodox_easter_$year",
            nameEn = "Orthodox Easter Sunday",
            nameAr = "عيد الفصح المجيد الشرقي",
            category = HolidayCategory.RELIGIOUS,
            date = orthodoxEaster,
            isOfficialHoliday = true
        )

        // 3. Religious Holidays — Islamic (dynamically computed from Hijri for any Hijri year intersecting [year])
        val startHijriYear = HijriCalendar.fromGregorian(LocalDate.of(year, 1, 1), hijriOffsetDays).year
        val endHijriYear = HijriCalendar.fromGregorian(LocalDate.of(year, 12, 31), hijriOffsetDays).year

        data class IslamicSpec(
            val key: String,
            val hijriMonth: Int,
            val hijriDay: Int,
            val nameEn: String,
            val nameAr: String,
            val official: Boolean
        )

        val islamicSpecs = listOf(
            IslamicSpec("islamic_new_year", 1, 1, "Islamic New Year", "رأس السنة الهجرية", true),
            IslamicSpec("ashura", 1, 10, "Ashura", "يوم عاشوراء", false),
            IslamicSpec("mawlid", 3, 12, "Prophet's Birthday (Al-Mawlid)", "المولد النبوي الشريف", true),
            IslamicSpec("isra_miraj", 7, 27, "Al-Isra' wal-Mi'raj", "ذكرى الإسراء والمعراج", false),
            IslamicSpec("ramadan_start", 9, 1, "First Day of Ramadan", "أول أيام شهر رمضان المبارك", false),
            IslamicSpec("laylat_al_qadr", 9, 27, "Laylat al-Qadr", "ليلة القدر", false),
            IslamicSpec("eid_fitr_1", 10, 1, "Eid al-Fitr (Day 1)", "عيد الفطر السعيد (اليوم الأول)", true),
            IslamicSpec("eid_fitr_2", 10, 2, "Eid al-Fitr (Day 2)", "عيد الفطر السعيد (اليوم الثاني)", true),
            IslamicSpec("eid_fitr_3", 10, 3, "Eid al-Fitr (Day 3)", "عيد الفطر السعيد (اليوم الثالث)", true),
            IslamicSpec("arafah", 12, 9, "Day of Arafah", "وقفة عرفة", true),
            IslamicSpec("eid_adha_1", 12, 10, "Eid al-Adha (Day 1)", "عيد الأضحى المبارك (اليوم الأول)", true),
            IslamicSpec("eid_adha_2", 12, 11, "Eid al-Adha (Day 2)", "عيد الأضحى المبارك (اليوم الثاني)", true),
            IslamicSpec("eid_adha_3", 12, 12, "Eid al-Adha (Day 3)", "عيد الأضحى المبارك (اليوم الثالث)", true),
            IslamicSpec("eid_adha_4", 12, 13, "Eid al-Adha (Day 4)", "عيد الأضحى المبارك (اليوم الرابع)", true)
        )

        for (hYear in (startHijriYear - 1)..(endHijriYear + 1)) {
            for (spec in islamicSpecs) {
                val gregDate = HijriCalendar.toGregorian(hYear, spec.hijriMonth, spec.hijriDay, hijriOffsetDays)
                    ?: continue
                if (gregDate.year == year) {
                    val mEn = HijriCalendar.hijriMonthName(spec.hijriMonth, com.qalam.booxplanner.model.AppLanguage.EN)
                    val mAr = HijriCalendar.hijriMonthName(spec.hijriMonth, com.qalam.booxplanner.model.AppLanguage.AR)
                    result += JordanHoliday(
                        id = "rel_${spec.key}_${hYear}",
                        nameEn = spec.nameEn,
                        nameAr = spec.nameAr,
                        category = HolidayCategory.RELIGIOUS,
                        date = gregDate,
                        isOfficialHoliday = spec.official,
                        hijriLabelEn = "${spec.hijriDay} $mEn $hYear AH",
                        hijriLabelAr = "${spec.hijriDay} $mAr $hYear هـ"
                    )
                }
            }
        }

        return result.sortedWith(compareBy<JordanHoliday> { it.date }.thenBy { it.category.ordinal })
    }

    data class GroupedHoliday(
        val id: String,
        val nameEn: String,
        val nameAr: String,
        val category: HolidayCategory,
        val startDate: LocalDate,
        val endDate: LocalDate,
        val durationDays: Int,
        val isOfficialHoliday: Boolean
    ) {
        fun localizedName(lang: com.qalam.booxplanner.model.AppLanguage): String =
            if (lang == com.qalam.booxplanner.model.AppLanguage.AR) nameAr else nameEn
    }

    /**
     * Returns the year's holidays with multi-day Eids combined into single entries:
     * - Eid al-Fitr (3 days): startDate (1 Shawwal) .. endDate (3 Shawwal)
     * - Eid al-Adha (4 days): startDate (10 Dhu al-Hijjah) .. endDate (13 Dhu al-Hijjah)
     */
    fun groupedForYear(year: Int, hijriOffsetDays: Int = 0): List<GroupedHoliday> {
        val raw = forYear(year, hijriOffsetDays)
        val out = mutableListOf<GroupedHoliday>()
        val fitrByHijriYear = linkedMapOf<String, MutableList<JordanHoliday>>()
        val adhaByHijriYear = linkedMapOf<String, MutableList<JordanHoliday>>()

        for (h in raw) {
            when {
                h.id.startsWith("rel_eid_fitr_") -> {
                    val hYearKey = h.id.substringAfterLast('_')
                    fitrByHijriYear.getOrPut(hYearKey) { mutableListOf() }.add(h)
                }
                h.id.startsWith("rel_eid_adha_") -> {
                    val hYearKey = h.id.substringAfterLast('_')
                    adhaByHijriYear.getOrPut(hYearKey) { mutableListOf() }.add(h)
                }
                else -> {
                    out += GroupedHoliday(
                        id = h.id,
                        nameEn = h.nameEn,
                        nameAr = h.nameAr,
                        category = h.category,
                        startDate = h.date,
                        endDate = h.date,
                        durationDays = 1,
                        isOfficialHoliday = h.isOfficialHoliday
                    )
                }
            }
        }

        for ((hYearKey, days) in fitrByHijriYear) {
            val sorted = days.sortedBy { it.date }
            val start = sorted.first().date
            val end = start.plusDays(2) // 3 days total
            out += GroupedHoliday(
                id = "rel_eid_fitr_group_$hYearKey",
                nameEn = "Eid al-Fitr (3 Days)",
                nameAr = "عيد الفطر السعيد (3 أيام)",
                category = HolidayCategory.RELIGIOUS,
                startDate = start,
                endDate = end,
                durationDays = 3,
                isOfficialHoliday = true
            )
        }

        for ((hYearKey, days) in adhaByHijriYear) {
            val sorted = days.sortedBy { it.date }
            val start = sorted.first().date
            val end = start.plusDays(3) // 4 days total
            out += GroupedHoliday(
                id = "rel_eid_adha_group_$hYearKey",
                nameEn = "Eid al-Adha (4 Days)",
                nameAr = "عيد الأضحى المبارك (4 أيام)",
                category = HolidayCategory.RELIGIOUS,
                startDate = start,
                endDate = end,
                durationDays = 4,
                isOfficialHoliday = true
            )
        }

        return out.sortedWith(compareBy<GroupedHoliday> { it.startDate }.thenBy { it.category.ordinal })
    }

    fun forDate(date: LocalDate, hijriOffsetDays: Int = 0): List<JordanHoliday> {
        return forYear(date.year, hijriOffsetDays).filter { it.date == date }
    }

    fun mapByDateForYear(year: Int, hijriOffsetDays: Int = 0): Map<LocalDate, List<JordanHoliday>> {
        return forYear(year, hijriOffsetDays).groupBy { it.date }
    }

    fun mapByDateForMonth(year: Int, month: Int, hijriOffsetDays: Int = 0): Map<LocalDate, List<JordanHoliday>> {
        return forYear(year, hijriOffsetDays)
            .filter { it.date.monthValue == month }
            .groupBy { it.date }
    }

    /**
     * Computes Eastern Orthodox Easter Sunday in the Gregorian calendar using Meeus's Julian Easter algorithm
     * plus the exact Julian-to-Gregorian calendar offset.
     */
    fun computeOrthodoxEaster(year: Int): LocalDate {
        val a = year % 4
        val b = year % 7
        val c = year % 19
        val d = (19 * c + 15) % 30
        val e = (2 * a + 4 * b - d + 34) % 7
        val julianMonth = (d + e + 114) / 31 // 3 = March, 4 = April
        val julianDay = ((d + e + 114) % 31) + 1

        // Julian to Gregorian offset: 13 days for 1900..2099, generally floor(year/100) - floor(year/400) - 2
        val julianToGregorianOffset = (year / 100) - (year / 400) - 2
        val baseJulianAsLocal = LocalDate.of(year, julianMonth, julianDay)
        return baseJulianAsLocal.plusDays(julianToGregorianOffset.toLong())
    }
}
