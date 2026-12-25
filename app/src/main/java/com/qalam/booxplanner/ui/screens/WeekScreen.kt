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
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qalam.booxplanner.date.HijriCalendar
import com.qalam.booxplanner.date.JordanHolidays
import com.qalam.booxplanner.model.AppLanguage
import com.qalam.booxplanner.model.AppSettings
import com.qalam.booxplanner.model.DayActivitySummary
import com.qalam.booxplanner.model.HolidayCategory
import com.qalam.booxplanner.ui.components.BooxCard
import com.qalam.booxplanner.ui.components.BooxOutlinedButton
import com.qalam.booxplanner.ui.i18n.QalamStrings
import com.qalam.booxplanner.ui.theme.BooxColors
import java.time.LocalDate

@Composable
fun WeekScreen(
    selectedDate: LocalDate,
    settings: AppSettings,
    activityMap: Map<String, DayActivitySummary>,
    onChangeReferenceDate: (LocalDate) -> Unit,
    onJumpToDay: (LocalDate) -> Unit
) {
    val lang = settings.language
    val today = LocalDate.now()
    val weekDates = remember(selectedDate, settings.weekStartDay) {
        HijriCalendar.weekDates(selectedDate, settings.weekStartDay)
    }

    val start = weekDates.first()
    val end = weekDates.last()
    val holidaysByDate = remember(start, end, settings.hijriOffsetDays) {
        val years = setOf(start.year, end.year)
        years.flatMap { JordanHolidays.forYear(it, settings.hijriOffsetDays) }.groupBy { it.date }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BooxColors.PaperWhite)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Week header
        BooxCard(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onChangeReferenceDate(selectedDate.minusWeeks(1)) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous week")
                    }
                    Column {
                        Text(
                            text = "${HijriCalendar.formatGregorianShort(start, lang)} – ${HijriCalendar.formatGregorianShort(end, lang)}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = BooxColors.InkBlack
                        )
                        Text(
                            text = "${HijriCalendar.formatHijriShort(start, settings.hijriOffsetDays, lang)} – ${HijriCalendar.formatHijriFull(end, settings.hijriOffsetDays, lang)}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BooxColors.Navy
                        )
                    }
                    IconButton(onClick = { onChangeReferenceDate(selectedDate.plusWeeks(1)) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next week")
                    }
                }
                BooxOutlinedButton(
                    text = QalamStrings.today(lang),
                    onClick = { onChangeReferenceDate(LocalDate.now()) }
                )
            }
        }

        Text(
            text = "${QalamStrings.tapAnyDayHint(lang)}  •  ${QalamStrings.weekendLabel(lang)}",
            fontSize = 12.sp,
            color = BooxColors.SlateDark
        )

        // 7-day vertical list of crisp cards — tapping ANY day jumps directly into Day view
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            items(weekDates, key = { it.toString() }) { day ->
                val isToday = day == today
                val isSelected = day == selectedDate
                val isWeekend = HijriCalendar.isJordanWeekend(day)
                val dayHolidays = holidaysByDate[day].orEmpty()
                val activity = activityMap[day.toString()]

                val bg = if (isWeekend) BooxColors.WeekendTint else BooxColors.PaperWhite
                val borderColor = when {
                    isToday -> BooxColors.Crimson
                    isSelected -> BooxColors.Navy
                    else -> BooxColors.BorderStrong
                }
                val borderWidth = if (isToday || isSelected) 2.dp else 1.25.dp

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(bg, RoundedCornerShape(6.dp))
                        .border(borderWidth, borderColor, RoundedCornerShape(6.dp))
                        .clickable { onJumpToDay(day) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = HijriCalendar.formatGregorianFull(day, lang),
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = if (isToday) BooxColors.Crimson else BooxColors.InkBlack
                            )
                            if (isToday) {
                                Box(
                                    modifier = Modifier
                                        .background(BooxColors.Crimson, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(QalamStrings.today(lang), color = BooxColors.PaperWhite, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Text(
                            text = HijriCalendar.formatHijriFull(day, settings.hijriOffsetDays, lang),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BooxColors.Navy
                        )

                        if (dayHolidays.isNotEmpty()) {
                            dayHolidays.forEach { h ->
                                val fg = if (h.category == HolidayCategory.NATIONAL) BooxColors.NationalHolidayFg else BooxColors.ReligiousHolidayFg
                                val hBg = if (h.category == HolidayCategory.NATIONAL) BooxColors.NationalHolidayBg else BooxColors.ReligiousHolidayBg
                                Box(
                                    modifier = Modifier
                                        .background(hBg, RoundedCornerShape(4.dp))
                                        .border(1.dp, fg, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = h.localizedName(lang),
                                        color = fg,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Crisp Vector Icon Badges inside Week Day Box for Notes, Appointments & Meetings
                    val hasAnyActivity = activity != null && (
                        activity.hasInk || activity.hasNotes || activity.appointmentCount > 0 || activity.meetingCount > 0
                    )
                    if (hasAnyActivity && activity != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (activity.hasInk) {
                                WeekActivityIconBadge(
                                    icon = Icons.Default.Draw,
                                    label = if (lang == AppLanguage.AR) "ملاحظة" else "Ink",
                                    accent = BooxColors.InkBlack
                                )
                            }
                            if (activity.hasNotes) {
                                WeekActivityIconBadge(
                                    icon = Icons.Default.Description,
                                    label = if (lang == AppLanguage.AR) "نص" else "Note",
                                    accent = BooxColors.Navy
                                )
                            }
                            if (activity.appointmentCount > 0) {
                                WeekActivityIconBadge(
                                    icon = Icons.Default.Event,
                                    label = "${activity.appointmentCount}",
                                    accent = BooxColors.Crimson
                                )
                            }
                            if (activity.meetingCount > 0) {
                                WeekActivityIconBadge(
                                    icon = Icons.Default.Mic,
                                    label = "${activity.meetingCount}",
                                    accent = BooxColors.Forest
                                )
                            }
                        }
                    } else {
                        Text(
                            text = if (lang == AppLanguage.AR) "فتح ←" else "Open →",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BooxColors.SlateBorder
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekActivityIconBadge(
    icon: ImageVector,
    label: String,
    accent: Color
) {
    Row(
        modifier = Modifier
            .background(BooxColors.PaperWhite, RoundedCornerShape(5.dp))
            .border(1.25.dp, accent, RoundedCornerShape(5.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = accent,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
            maxLines = 1
        )
    }
}
