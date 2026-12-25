package com.qalam.booxplanner.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qalam.booxplanner.date.HijriCalendar
import com.qalam.booxplanner.date.JordanHolidays
import com.qalam.booxplanner.model.AppLanguage
import com.qalam.booxplanner.model.AppSettings
import com.qalam.booxplanner.model.HolidayCategory
import com.qalam.booxplanner.ui.components.BooxCard
import com.qalam.booxplanner.ui.components.BooxChip
import com.qalam.booxplanner.ui.components.BooxOutlinedButton
import com.qalam.booxplanner.ui.i18n.QalamStrings
import com.qalam.booxplanner.ui.theme.BooxColors
import java.time.LocalDate
import java.time.Period
import java.time.temporal.ChronoUnit

@Composable
fun HolidaysScreen(
    displayedYear: Int,
    settings: AppSettings,
    onChangeYear: (Int) -> Unit,
    onJumpToDay: (LocalDate) -> Unit
) {
    val lang = settings.language
    val today = LocalDate.now()
    var holidayFilter by remember { mutableStateOf<HolidayCategory?>(null) }

    val allYearHolidays = remember(displayedYear, settings.hijriOffsetDays) {
        JordanHolidays.groupedForYear(displayedYear, settings.hijriOffsetDays)
    }
    val nationalCount = remember(allYearHolidays) { allYearHolidays.count { it.category == HolidayCategory.NATIONAL } }
    val religiousCount = remember(allYearHolidays) { allYearHolidays.count { it.category == HolidayCategory.RELIGIOUS } }

    val filteredHolidays = remember(allYearHolidays, holidayFilter) {
        if (holidayFilter == null) allYearHolidays else allYearHolidays.filter { it.category == holidayFilter }
    }

    val nextUpcoming = remember(today, settings.hijriOffsetDays) {
        val candidates = JordanHolidays.groupedForYear(today.year, settings.hijriOffsetDays) +
            JordanHolidays.groupedForYear(today.year + 1, settings.hijriOffsetDays)
        candidates.firstOrNull { !it.endDate.isBefore(today) }
    }

    val startHijriYear = remember(displayedYear, settings.hijriOffsetDays) {
        HijriCalendar.fromGregorian(LocalDate.of(displayedYear, 1, 1), settings.hijriOffsetDays).year
    }
    val endHijriYear = remember(displayedYear, settings.hijriOffsetDays) {
        HijriCalendar.fromGregorian(LocalDate.of(displayedYear, 12, 31), settings.hijriOffsetDays).year
    }
    val hijriYearLabel = if (startHijriYear == endHijriYear) {
        if (lang == AppLanguage.AR) "$startHijriYear هـ" else "$startHijriYear AH"
    } else {
        if (lang == AppLanguage.AR) "$startHijriYear – $endHijriYear هـ" else "$startHijriYear – $endHijriYear AH"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BooxColors.PaperWhite)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Header with Year Switcher + Filter Chips
        BooxCard(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Celebration,
                        contentDescription = null,
                        tint = BooxColors.Crimson,
                        modifier = Modifier.size(22.dp)
                    )
                    IconButton(onClick = { onChangeYear(displayedYear - 1) }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous year")
                    }
                    Column {
                        Text(
                            text = "${QalamStrings.jordanHolidaysTitle(lang)} — $displayedYear",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = BooxColors.InkBlack
                        )
                        Text(
                            text = hijriYearLabel,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = BooxColors.Navy
                        )
                    }
                    IconButton(onClick = { onChangeYear(displayedYear + 1) }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next year")
                    }
                }
                BooxOutlinedButton(
                    text = QalamStrings.today(lang),
                    onClick = { onChangeYear(today.year) }
                )
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BooxChip(
                    label = "${QalamStrings.holidayCategoryLabel(null, lang)} (${allYearHolidays.size})",
                    selected = holidayFilter == null,
                    onClick = { holidayFilter = null }
                )
                BooxChip(
                    label = "${QalamStrings.holidayCategoryLabel(HolidayCategory.NATIONAL, lang)} ($nationalCount)",
                    selected = holidayFilter == HolidayCategory.NATIONAL,
                    onClick = { holidayFilter = HolidayCategory.NATIONAL },
                    accentColor = BooxColors.Crimson
                )
                BooxChip(
                    label = "${QalamStrings.holidayCategoryLabel(HolidayCategory.RELIGIOUS, lang)} ($religiousCount)",
                    selected = holidayFilter == HolidayCategory.RELIGIOUS,
                    onClick = { holidayFilter = HolidayCategory.RELIGIOUS },
                    accentColor = BooxColors.Forest
                )
            }
        }

        // 2. Next Upcoming Holiday Countdown Card
        nextUpcoming?.let { next ->
            val isNational = next.category == HolidayCategory.NATIONAL
            val accent = if (isNational) BooxColors.NationalHolidayFg else BooxColors.ReligiousHolidayFg
            val bg = if (isNational) BooxColors.NationalHolidayBg else BooxColors.ReligiousHolidayBg
            val countdownLabel = formatHolidayCountdown(today, next.startDate, next.endDate, lang)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(bg, RoundedCornerShape(6.dp))
                    .border(1.5.dp, accent, RoundedCornerShape(6.dp))
                    .clickable { onJumpToDay(next.startDate) }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (lang == AppLanguage.AR) "المناسبة القادمة" else "Next Upcoming Occasion",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                    Text(
                        text = next.localizedName(lang),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = BooxColors.InkBlack
                    )
                    Text(
                        text = formatGroupedHolidayDates(next, settings.hijriOffsetDays, lang),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = BooxColors.Navy
                    )
                }
                Row(
                    modifier = Modifier
                        .background(accent, RoundedCornerShape(5.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = BooxColors.PaperWhite,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = countdownLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = BooxColors.PaperWhite
                    )
                }
            }
        }

        // 3. Scrollable List of Grouped Holidays — EACH with a Clear Countdown Timer Badge!
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            items(filteredHolidays, key = { "${it.id}_${it.startDate}" }) { h ->
                val isNational = h.category == HolidayCategory.NATIONAL
                val fg = if (isNational) BooxColors.NationalHolidayFg else BooxColors.ReligiousHolidayFg
                val bg = if (isNational) BooxColors.NationalHolidayBg else BooxColors.ReligiousHolidayBg
                val isPast = h.endDate.isBefore(today)
                val isOngoing = !today.isBefore(h.startDate) && !today.isAfter(h.endDate)
                val countdownText = formatHolidayCountdown(today, h.startDate, h.endDate, lang)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (isOngoing) bg else BooxColors.PaperWhite,
                            RoundedCornerShape(6.dp)
                        )
                        .border(
                            if (isOngoing) 2.dp else 1.25.dp,
                            if (isOngoing) fg else BooxColors.BorderStrong,
                            RoundedCornerShape(6.dp)
                        )
                        .clickable { onJumpToDay(h.startDate) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(bg, RoundedCornerShape(4.dp))
                                    .border(1.dp, fg, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = QalamStrings.holidayCategoryLabel(h.category, lang),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = fg
                                )
                            }
                            Text(
                                text = h.localizedName(lang),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = if (isPast) BooxColors.SlateDark else BooxColors.InkBlack
                            )
                        }
                        Text(
                            text = formatGroupedHolidayDates(h, settings.hijriOffsetDays, lang),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isPast) BooxColors.SlateDark else BooxColors.Navy
                        )
                    }

                    // Right column: Countdown Timer Badge + Official Holiday badge
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .background(
                                    when {
                                        isOngoing -> fg
                                        isPast -> BooxColors.SubtleTint
                                        else -> BooxColors.PaperWhite
                                    },
                                    RoundedCornerShape(5.dp)
                                )
                                .border(
                                    1.25.dp,
                                    when {
                                        isOngoing -> fg
                                        isPast -> BooxColors.SlateBorder
                                        else -> BooxColors.Navy
                                    },
                                    RoundedCornerShape(5.dp)
                                )
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = when {
                                    isOngoing -> BooxColors.PaperWhite
                                    isPast -> BooxColors.SlateDark
                                    else -> BooxColors.Navy
                                },
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = countdownText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    isOngoing -> BooxColors.PaperWhite
                                    isPast -> BooxColors.SlateDark
                                    else -> BooxColors.Navy
                                }
                            )
                        }
                        if (h.isOfficialHoliday) {
                            Box(
                                modifier = Modifier
                                    .border(1.dp, fg, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = QalamStrings.officialHolidayBadge(lang),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = fg
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatHolidayCountdown(
    today: LocalDate,
    startDate: LocalDate,
    endDate: LocalDate,
    lang: AppLanguage
): String {
    if (!today.isBefore(startDate) && !today.isAfter(endDate)) {
        return if (lang == AppLanguage.AR) "اليوم!" else "Today!"
    }
    if (endDate.isBefore(today)) {
        val ago = ChronoUnit.DAYS.between(endDate, today).toInt()
        return if (lang == AppLanguage.AR) {
            when (ago) {
                1 -> "مضى يوم"
                2 -> "مضى يومان"
                in 3..10 -> "مضت $ago أيام"
                else -> "مضى $ago يوماً"
            }
        } else {
            "${ago}d ago"
        }
    }
    val totalDays = ChronoUnit.DAYS.between(today, startDate).toInt()
    if (totalDays == 1) return if (lang == AppLanguage.AR) "غداً (باقي يوم)" else "Tomorrow (1d)"
    if (totalDays < 30) {
        return if (lang == AppLanguage.AR) {
            when (totalDays) {
                2 -> "باقي يومان"
                in 3..10 -> "باقي $totalDays أيام"
                else -> "باقي $totalDays يوماً"
            }
        } else {
            "In $totalDays days"
        }
    }
    val period = Period.between(today, startDate)
    val months = period.years * 12 + period.months
    val days = period.days
    return if (lang == AppLanguage.AR) {
        val mPart = when (months) {
            1 -> "شهر"
            2 -> "شهران"
            in 3..10 -> "$months أشهر"
            else -> "$months شهراً"
        }
        val dPart = when (days) {
            0 -> ""
            1 -> " ويوم"
            2 -> " ويومان"
            in 3..10 -> " و$days أيام"
            else -> " و$days يوماً"
        }
        "باقي $mPart$dPart ($totalDays ي)"
    } else {
        if (days == 0) "In ${months}mo (${totalDays}d)" else "In ${months}mo ${days}d (${totalDays}d)"
    }
}

private fun formatGroupedHolidayDates(
    h: JordanHolidays.GroupedHoliday,
    hijriOffsetDays: Int,
    lang: AppLanguage
): String {
    if (h.durationDays <= 1 || h.startDate == h.endDate) {
        return "${HijriCalendar.formatGregorianFull(h.startDate, lang)}  •  ${HijriCalendar.formatHijriFull(h.startDate, hijriOffsetDays, lang)}"
    }
    val gStart = HijriCalendar.formatGregorianFull(h.startDate, lang)
    val gEnd = HijriCalendar.formatGregorianFull(h.endDate, lang)
    val hStart = HijriCalendar.formatHijriFull(h.startDate, hijriOffsetDays, lang)
    val hEnd = HijriCalendar.formatHijriFull(h.endDate, hijriOffsetDays, lang)
    return if (lang == AppLanguage.AR) {
        "من $gStart إلى $gEnd\nمن $hStart إلى $hEnd"
    } else {
        "From $gStart to $gEnd\nFrom $hStart to $hEnd"
    }
}
