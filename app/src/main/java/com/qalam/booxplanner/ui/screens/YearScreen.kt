package com.qalam.booxplanner.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import java.time.YearMonth

@Composable
fun YearScreen(
    displayedYear: Int,
    settings: AppSettings,
    onChangeYear: (Int) -> Unit,
    onOpenMonth: (YearMonth) -> Unit,
    onJumpToDay: (LocalDate) -> Unit
) {
    val lang = settings.language
    var holidayFilter by remember { mutableStateOf<HolidayCategory?>(null) }

    val allYearHolidays = remember(displayedYear, settings.hijriOffsetDays) {
        JordanHolidays.forYear(displayedYear, settings.hijriOffsetDays)
    }
    val filteredHolidays = remember(allYearHolidays, holidayFilter) {
        if (holidayFilter == null) allYearHolidays else allYearHolidays.filter { it.category == holidayFilter }
    }
    val holidayDatesSet = remember(allYearHolidays) { allYearHolidays.map { it.date }.toSet() }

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

    val orderedWeekdays = remember(settings.weekStartDay) {
        HijriCalendar.orderedDaysOfWeek(settings.weekStartDay)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BooxColors.PaperWhite)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Year header
        BooxCard(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onChangeYear(displayedYear - 1) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous year")
                    }
                    Column {
                        Text(
                            text = "$displayedYear",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = BooxColors.InkBlack
                        )
                        Text(
                            text = hijriYearLabel,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = BooxColors.Navy
                        )
                    }
                    IconButton(onClick = { onChangeYear(displayedYear + 1) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next year")
                    }
                }
                BooxOutlinedButton(
                    text = QalamStrings.today(lang),
                    onClick = { onChangeYear(LocalDate.now().year) }
                )
            }
        }

        // 12 Mini-Month Calendars Grid
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val cols = if (maxWidth >= 820.dp) 4 else if (maxWidth >= 560.dp) 3 else 2
            val monthRows = (1..12).chunked(cols)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                monthRows.forEach { rowMonths ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowMonths.forEach { m ->
                            MiniMonthCard(
                                ym = YearMonth.of(displayedYear, m),
                                orderedWeekdays = orderedWeekdays,
                                holidayDates = holidayDatesSet,
                                lang = lang,
                                modifier = Modifier.weight(1f),
                                onOpenMonth = { onOpenMonth(YearMonth.of(displayedYear, m)) },
                                onSelectDay = onJumpToDay
                            )
                        }
                        repeat(cols - rowMonths.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Full-Year Filterable Jordanian National & Religious Holidays Directory
        BooxCard(borderColor = BooxColors.BorderStrong) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${QalamStrings.jordanHolidaysTitle(lang)} ($displayedYear)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = BooxColors.InkBlack
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BooxChip(
                        label = QalamStrings.holidayCategoryLabel(null, lang),
                        selected = holidayFilter == null,
                        onClick = { holidayFilter = null }
                    )
                    BooxChip(
                        label = QalamStrings.holidayCategoryLabel(HolidayCategory.NATIONAL, lang),
                        selected = holidayFilter == HolidayCategory.NATIONAL,
                        onClick = { holidayFilter = HolidayCategory.NATIONAL },
                        accentColor = BooxColors.Crimson
                    )
                    BooxChip(
                        label = QalamStrings.holidayCategoryLabel(HolidayCategory.RELIGIOUS, lang),
                        selected = holidayFilter == HolidayCategory.RELIGIOUS,
                        onClick = { holidayFilter = HolidayCategory.RELIGIOUS },
                        accentColor = BooxColors.Forest
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = BooxColors.SlateBorder)

            filteredHolidays.forEachIndexed { idx, h ->
                val isNational = h.category == HolidayCategory.NATIONAL
                val fg = if (isNational) BooxColors.NationalHolidayFg else BooxColors.ReligiousHolidayFg
                val bg = if (isNational) BooxColors.NationalHolidayBg else BooxColors.ReligiousHolidayBg

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onJumpToDay(h.date) }
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(bg, RoundedCornerShape(4.dp))
                                    .border(1.dp, fg, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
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
                                color = BooxColors.InkBlack
                            )
                        }
                        Text(
                            text = "${HijriCalendar.formatGregorianFull(h.date, lang)}  •  ${HijriCalendar.formatHijriFull(h.date, settings.hijriOffsetDays, lang)}",
                            fontSize = 12.sp,
                            color = BooxColors.SlateDark
                        )
                    }

                    if (h.isOfficialHoliday) {
                        Text(
                            text = QalamStrings.officialHolidayBadge(lang),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = fg
                        )
                    }
                }
                if (idx < filteredHolidays.lastIndex) {
                    HorizontalDivider(color = BooxColors.SubtleTint)
                }
            }
        }
    }
}

@Composable
private fun MiniMonthCard(
    ym: YearMonth,
    orderedWeekdays: List<java.time.DayOfWeek>,
    holidayDates: Set<LocalDate>,
    lang: AppLanguage,
    modifier: Modifier = Modifier,
    onOpenMonth: () -> Unit,
    onSelectDay: (LocalDate) -> Unit
) {
    val today = LocalDate.now()
    val firstDowIdx = orderedWeekdays.indexOf(ym.atDay(1).dayOfWeek).coerceAtLeast(0)
    val length = ym.lengthOfMonth()
    val rows = (firstDowIdx + length + 6) / 7

    BooxCard(
        modifier = modifier,
        borderColor = BooxColors.SlateBorder,
        contentPadding = PaddingValues(8.dp)
    ) {
        Text(
            text = HijriCalendar.gregorianMonthName(ym.monthValue, lang),
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = BooxColors.Navy,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenMonth)
                .padding(bottom = 4.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Row(modifier = Modifier.fillMaxWidth()) {
            orderedWeekdays.forEach { dow ->
                Text(
                    text = HijriCalendar.dayOfWeekSingleLetter(dow, lang),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (HijriCalendar.isJordanWeekend(dow)) BooxColors.Navy else BooxColors.SlateDark,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(2.dp))

        for (r in 0 until rows) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (c in 0 until 7) {
                    val d = r * 7 + c - firstDowIdx + 1
                    if (d < 1 || d > length) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        val date = ym.atDay(d)
                        val isToday = date == today
                        val isHoliday = date in holidayDates
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(
                                    when {
                                        isToday -> BooxColors.Crimson
                                        isHoliday -> BooxColors.NationalHolidayBg
                                        else -> BooxColors.PaperWhite
                                    },
                                    RoundedCornerShape(3.dp)
                                )
                                .clickable { onSelectDay(date) }
                                .padding(vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$d",
                                fontSize = 10.sp,
                                fontWeight = if (isToday || isHoliday) FontWeight.Bold else FontWeight.Normal,
                                color = when {
                                    isToday -> BooxColors.PaperWhite
                                    isHoliday -> BooxColors.NationalHolidayFg
                                    else -> BooxColors.InkBlack
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
