package com.qalam.booxplanner.date

import com.qalam.booxplanner.model.HolidayCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class JordanHolidaysTest {

    @Test
    fun allTenNationalHolidaysIncludingMothersDayArePresentWithExactDates() {
        val year = 2026
        val national = JordanHolidays.forYear(year, 0).filter { it.category == HolidayCategory.NATIONAL }
        assertEquals(10, national.size)
        assertTrue(national.any { it.id == "jo_mothers_day_$year" && it.date == LocalDate.of(year, 3, 21) && it.nameAr == "عيد الأم" })

        val expectedDates = setOf(
            LocalDate.of(year, 1, 1),   // New Year's Day
            LocalDate.of(year, 1, 30),  // King Abdullah II's Birthday
            LocalDate.of(year, 3, 21),  // Battle of Karameh Day & Mother's Day
            LocalDate.of(year, 4, 16),  // Jordan Flag Day
            LocalDate.of(year, 5, 1),   // Labour Day
            LocalDate.of(year, 5, 25),  // Independence Day
            LocalDate.of(year, 6, 9),   // Accession to the Throne Day
            LocalDate.of(year, 6, 10),  // Great Arab Revolt & Army Day
            LocalDate.of(year, 11, 14)  // King Hussein's Birthday
        )
        assertEquals(expectedDates, national.map { it.date }.toSet())
    }

    @Test
    fun orthodoxEasterAndPalmSundayMatchKnownYears() {
        assertEquals(LocalDate.of(2025, 4, 20), JordanHolidays.computeOrthodoxEaster(2025))
        assertEquals(LocalDate.of(2026, 4, 12), JordanHolidays.computeOrthodoxEaster(2026))
        assertEquals(LocalDate.of(2027, 5, 2), JordanHolidays.computeOrthodoxEaster(2027))

        val holidays2026 = JordanHolidays.forYear(2026, 0)
        val palm2026 = holidays2026.firstOrNull { it.id.startsWith("rel_orthodox_palm") }
        val easter2026 = holidays2026.firstOrNull { it.id.startsWith("rel_orthodox_easter") }
        val xmas2026 = holidays2026.firstOrNull { it.id.startsWith("rel_christmas") }

        assertNotNull(palm2026)
        assertNotNull(easter2026)
        assertNotNull(xmas2026)
        assertEquals(LocalDate.of(2026, 4, 5), palm2026!!.date)
        assertEquals(LocalDate.of(2026, 4, 12), easter2026!!.date)
        assertEquals(LocalDate.of(2026, 12, 25), xmas2026!!.date)
    }

    @Test
    fun dynamicIslamicHolidaysExistAndRespectHijriOffset() {
        val base = JordanHolidays.forYear(2026, hijriOffsetDays = 0)
        val plusOne = JordanHolidays.forYear(2026, hijriOffsetDays = +1)

        val eidFitrDays = base.filter { it.id.contains("eid_fitr_") }
        val eidAdhaDays = base.filter { it.id.contains("eid_adha_") }
        val arafah = base.firstOrNull { it.id.contains("arafah") }
        val ramadan = base.firstOrNull { it.id.contains("ramadan_start") }
        val laylatQadr = base.firstOrNull { it.id.contains("laylat_al_qadr") }
        val mawlid = base.firstOrNull { it.id.contains("mawlid") }
        val isra = base.firstOrNull { it.id.contains("isra_miraj") }
        val ashura = base.firstOrNull { it.id.contains("ashura") }
        val islamicNewYear = base.firstOrNull { it.id.contains("islamic_new_year") }

        assertEquals(3, eidFitrDays.size)
        assertEquals(4, eidAdhaDays.size)
        assertNotNull(arafah)
        assertNotNull(ramadan)
        assertNotNull(laylatQadr)
        assertNotNull(mawlid)
        assertNotNull(isra)
        assertNotNull(ashura)
        assertNotNull(islamicNewYear)

        // Day of Arafah is immediately before Eid al-Adha Day 1
        val eidAdha1 = eidAdhaDays.first { it.id.contains("eid_adha_1") }
        assertEquals(arafah!!.date.plusDays(1), eidAdha1.date)

        // With +1 Hijri offset (moon sighted 1 day earlier), Ramadan falls 1 Gregorian day earlier!
        val ramadanPlusOne = plusOne.first { it.id.contains("ramadan_start") }
        assertEquals(ramadan!!.date.minusDays(1), ramadanPlusOne.date)

        // Verify all returned holidays have both English and Arabic names
        assertTrue(base.all { it.nameEn.isNotBlank() && it.nameAr.isNotBlank() })
    }

    @Test
    fun groupedForYearCombinesEidFitr3DaysAndEidAdha4Days() {
        val grouped = JordanHolidays.groupedForYear(2026, 0)
        val fitrGroups = grouped.filter { it.id.startsWith("rel_eid_fitr_group_") }
        val adhaGroups = grouped.filter { it.id.startsWith("rel_eid_adha_group_") }

        assertEquals(1, fitrGroups.size)
        assertEquals(3, fitrGroups[0].durationDays)
        assertEquals(fitrGroups[0].startDate.plusDays(2), fitrGroups[0].endDate)
        assertTrue(fitrGroups[0].nameAr.contains("3 أيام"))

        assertEquals(1, adhaGroups.size)
        assertEquals(4, adhaGroups[0].durationDays)
        assertEquals(adhaGroups[0].startDate.plusDays(3), adhaGroups[0].endDate)
        assertTrue(adhaGroups[0].nameAr.contains("4 أيام"))
    }
}
