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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import com.qalam.booxplanner.date.HijriCalendar
import com.qalam.booxplanner.date.JordanHolidays
import com.qalam.booxplanner.model.AppSettings
import com.qalam.booxplanner.model.DayActivitySummary
import com.qalam.booxplanner.model.HolidayCategory
import com.qalam.booxplanner.ui.components.BooxCard
import com.qalam.booxplanner.ui.components.BooxOutlinedButton
import com.qalam.booxplanner.ui.i18n.QalamStrings
import com.qalam.booxplanner.ui.theme.BooxColors
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun MonthScreen(
    displayedMonth: YearMonth,
    selectedDate: LocalDate,
    settings: AppSettings,
    activityMap: Map<String, DayActivitySummary>,
    onChangeMonth: (YearMonth) -> Unit,
    onJumpToDay: (LocalDate) -> Unit
) {
    val lang = settings.language
    val today = LocalDate.now()
    val orderedWeekdays = remember(settings.weekStartDay) {
        HijriCalendar.orderedDaysOfWeek(settings.weekStartDay)
    }

    val firstOfMonth = displayedMonth.atDay(1)
    val startDayIndex = orderedWeekdays.indexOf(firstOfMonth.dayOfWeek).coerceAtLeast(0)
    val daysInMonth = displayedMonth.lengthOfMonth()
    val totalCells = ((startDayIndex + daysInMonth + 6) / 7) * 7
    val rowsCount = totalCells / 7

    val holidaysByDate = remember(displayedMonth, settings.hijriOffsetDays) {
        JordanHolidays.mapByDateForMonth(displayedMonth.year, displayedMonth.monthValue, settings.hijriOffsetDays)
    }

    val currentMonth by rememberUpdatedState(displayedMonth)
    val currentOnChangeMonth by rememberUpdatedState(onChangeMonth)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val swipeThresholdPx = with(LocalDensity.current) { 56.dp.toPx() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BooxColors.PaperWhite)
            .pointerInput(isRtl, swipeThresholdPx) {
                awaitPointerEventScope {
                    var isTwoFinger = false
                    var startMidX = 0f
                    var lastMidX = 0f
                    var startMidY = 0f
                    var lastMidY = 0f
                    var fired = false
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.size >= 2) {
                            val midX = pressed.map { it.position.x }.average().toFloat()
                            val midY = pressed.map { it.position.y }.average().toFloat()
                            if (!isTwoFinger) {
                                isTwoFinger = true
                                startMidX = midX
                                startMidY = midY
                                fired = false
                            }
                            lastMidX = midX
                            lastMidY = midY
                            val dx = lastMidX - startMidX
                            val dy = lastMidY - startMidY
                            if (!fired && abs(dx) >= swipeThresholdPx && abs(dx) > abs(dy) * 1.2f) {
                                fired = true
                                // Natural RTL/LTR swipe:
                                // In LTR: swipe left (dx < 0) -> next month; swipe right (dx > 0) -> prev month
                                // In RTL: swipe right (dx > 0) -> next month; swipe left (dx < 0) -> prev month
                                val goNext = if (isRtl) dx > 0f else dx < 0f
                                currentOnChangeMonth(
                                    if (goNext) currentMonth.plusMonths(1) else currentMonth.minusMonths(1)
                                )
                            }
                            pressed.forEach { it.consume() }
                        } else if (pressed.isEmpty()) {
                            isTwoFinger = false
                            fired = false
                        }
                    }
                }
            }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Month Header (Dual Gregorian + Hijri Month Span)
        BooxCard(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onChangeMonth(displayedMonth.minusMonths(1)) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
                    }
                    Column {
                        Text(
                            text = "${HijriCalendar.gregorianMonthName(displayedMonth.monthValue, lang)} ${displayedMonth.year}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = BooxColors.InkBlack
                        )
                        Text(
                            text = HijriCalendar.formatHijriSpanForMonth(
                                displayedMonth.year,
                                displayedMonth.monthValue,
                                settings.hijriOffsetDays,
                                lang
                            ),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BooxColors.Navy
                        )
                    }
                    IconButton(onClick = { onChangeMonth(displayedMonth.plusMonths(1)) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
                    }
                }
                BooxOutlinedButton(
                    text = QalamStrings.today(lang),
                    onClick = { onChangeMonth(YearMonth.now()) }
                )
            }
        }

        // Weekday header row
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            orderedWeekdays.forEach { dow ->
                val isWeekend = HijriCalendar.isJordanWeekend(dow)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(
                            if (isWeekend) BooxColors.WeekendTint else BooxColors.SubtleTint,
                            RoundedCornerShape(4.dp)
                        )
                        .border(1.dp, BooxColors.SlateBorder, RoundedCornerShape(4.dp))
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = HijriCalendar.dayOfWeekShort(dow, lang),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isWeekend) BooxColors.Navy else BooxColors.InkBlack
                    )
                }
            }
        }

        // Calendar grid — tapping ANY day jumps directly into Day view for that date!
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (row in 0 until rowsCount) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (col in 0 until 7) {
                        val cellIndex = row * 7 + col
                        val dayNum = cellIndex - startDayIndex + 1
                        if (dayNum < 1 || dayNum > daysInMonth) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .background(BooxColors.PaperWhite)
                                    .border(0.75.dp, BooxColors.SubtleTint, RoundedCornerShape(4.dp))
                            )
                        } else {
                            val date = displayedMonth.atDay(dayNum)
                            val isToday = date == today
                            val isSelected = date == selectedDate
                            val isWeekend = HijriCalendar.isJordanWeekend(date)
                            val hijri = HijriCalendar.fromGregorian(date, settings.hijriOffsetDays)
                            val dayHolidays = holidaysByDate[date].orEmpty()
                            val activity = activityMap[date.toString()]

                            val cellBg = if (isWeekend) BooxColors.WeekendTint else BooxColors.PaperWhite
                            val borderColor = when {
                                isToday -> BooxColors.Crimson
                                isSelected -> BooxColors.Navy
                                else -> BooxColors.SlateBorder
                            }
                            val borderWidth = if (isToday || isSelected) 2.dp else 1.dp

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .background(cellBg, RoundedCornerShape(4.dp))
                                    .border(borderWidth, borderColor, RoundedCornerShape(4.dp))
                                    .clickable { onJumpToDay(date) }
                                    .padding(4.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                // Top: Gregorian day + Hijri day
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(
                                        text = "$dayNum",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = if (isToday) BooxColors.Crimson else BooxColors.InkBlack
                                    )
                                    val hijriLabel = if (hijri.day == 1) {
                                        "1 ${HijriCalendar.hijriMonthName(hijri.month, lang).take(6)}"
                                    } else {
                                        "${hijri.day}"
                                    }
                                    Text(
                                        text = hijriLabel,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = BooxColors.Navy,
                                        maxLines = 1,
                                        overflow = TextOverflow.Clip
                                    )
                                }

                                // Middle: Holiday badge if any
                                if (dayHolidays.isNotEmpty()) {
                                    val firstH = dayHolidays.first()
                                    val fg = if (firstH.category == HolidayCategory.NATIONAL) BooxColors.NationalHolidayFg else BooxColors.ReligiousHolidayFg
                                    val bg = if (firstH.category == HolidayCategory.NATIONAL) BooxColors.NationalHolidayBg else BooxColors.ReligiousHolidayBg
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(bg, RoundedCornerShape(3.dp))
                                            .border(0.75.dp, fg, RoundedCornerShape(3.dp))
                                            .padding(horizontal = 3.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = firstH.localizedName(lang),
                                            color = fg,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                // Bottom: Crisp Vector Icons for Notes, Appointments & Meetings inside the Month cell
                                val hasAnyActivity = activity != null && (
                                    activity.hasInk || activity.hasNotes || activity.appointmentCount > 0 || activity.meetingCount > 0
                                )
                                if (hasAnyActivity && activity != null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (activity.hasInk) {
                                            MonthCellIconChip(
                                                icon = Icons.Default.Draw,
                                                count = null,
                                                tint = BooxColors.InkBlack
                                            )
                                        }
                                        if (activity.hasNotes) {
                                            MonthCellIconChip(
                                                icon = Icons.Default.Description,
                                                count = null,
                                                tint = BooxColors.Navy
                                            )
                                        }
                                        if (activity.appointmentCount > 0) {
                                            MonthCellIconChip(
                                                icon = Icons.Default.Event,
                                                count = activity.appointmentCount,
                                                tint = BooxColors.Crimson
                                            )
                                        }
                                        if (activity.meetingCount > 0) {
                                            MonthCellIconChip(
                                                icon = Icons.Default.Mic,
                                                count = activity.meetingCount,
                                                tint = BooxColors.Forest
                                            )
                                        }
                                    }
                                } else {
                                    Spacer(Modifier.height(1.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthCellIconChip(
    icon: ImageVector,
    count: Int?,
    tint: Color
) {
    Row(
        modifier = Modifier
            .background(BooxColors.PaperWhite, RoundedCornerShape(3.dp))
            .border(0.9.dp, tint, RoundedCornerShape(3.dp))
            .padding(horizontal = 3.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(12.dp)
        )
        if (count != null && count > 0) {
            Text(
                text = "$count",
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = tint,
                maxLines = 1
            )
        }
    }
}
