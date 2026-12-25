package com.qalam.booxplanner.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qalam.booxplanner.date.HijriCalendar
import com.qalam.booxplanner.model.AppLanguage
import com.qalam.booxplanner.model.AppSettings
import com.qalam.booxplanner.model.Appointment
import com.qalam.booxplanner.ui.components.AppointmentEditorDialog
import com.qalam.booxplanner.ui.components.BooxCard
import com.qalam.booxplanner.ui.components.BooxChip
import com.qalam.booxplanner.ui.components.BooxOutlinedButton
import com.qalam.booxplanner.ui.components.BooxPrimaryButton
import com.qalam.booxplanner.ui.i18n.QalamStrings
import com.qalam.booxplanner.ui.theme.BooxColors
import java.time.LocalDate

private enum class AgendaFilter {
    UPCOMING,
    TODAY,
    TASKS,
    COMPLETED,
    ALL
}

@Composable
fun AgendaScreen(
    allAppointments: List<Appointment>,
    settings: AppSettings,
    onUpsertAppointment: (Appointment) -> Unit,
    onDeleteAppointment: (Long) -> Unit,
    onSyncAppointment: (Appointment) -> Unit,
    onSyncAllAppointments: (List<Appointment>) -> Unit,
    onOpenDateInDayView: (LocalDate) -> Unit
) {
    val lang = settings.language
    val todayIso = LocalDate.now().toString()
    var filter by remember { mutableStateOf(AgendaFilter.UPCOMING) }
    var editing by remember { mutableStateOf<Appointment?>(null) }
    var showNewDialog by remember { mutableStateOf(false) }

    val filtered = remember(allAppointments, filter, todayIso) {
        when (filter) {
            AgendaFilter.UPCOMING -> allAppointments.filter { !it.isCompleted && it.dateIso >= todayIso }
            AgendaFilter.TODAY -> allAppointments.filter { it.dateIso == todayIso }
            AgendaFilter.TASKS -> allAppointments.filter { it.isTask && !it.isCompleted }
            AgendaFilter.COMPLETED -> allAppointments.filter { it.isCompleted }
            AgendaFilter.ALL -> allAppointments
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BooxColors.PaperWhite)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header + Actions
        BooxCard(contentPadding = PaddingValues(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = QalamStrings.navLabel(com.qalam.booxplanner.model.MainDestination.AGENDA, lang),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = BooxColors.InkBlack
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BooxOutlinedButton(
                        text = QalamStrings.syncAllToCalendar(lang),
                        borderColor = BooxColors.Navy,
                        textColor = BooxColors.Navy,
                        enabled = filtered.isNotEmpty(),
                        onClick = { onSyncAllAppointments(filtered) }
                    )
                    BooxPrimaryButton(
                        text = QalamStrings.addAppointment(lang),
                        onClick = { showNewDialog = true }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BooxChip(QalamStrings.filterUpcoming(lang), filter == AgendaFilter.UPCOMING, { filter = AgendaFilter.UPCOMING })
                BooxChip(QalamStrings.filterToday(lang), filter == AgendaFilter.TODAY, { filter = AgendaFilter.TODAY })
                BooxChip(QalamStrings.filterTasks(lang), filter == AgendaFilter.TASKS, { filter = AgendaFilter.TASKS })
                BooxChip(QalamStrings.filterCompleted(lang), filter == AgendaFilter.COMPLETED, { filter = AgendaFilter.COMPLETED })
                BooxChip(QalamStrings.filterAll(lang), filter == AgendaFilter.ALL, { filter = AgendaFilter.ALL })
            }
        }

        if (filtered.isEmpty()) {
            BooxCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (lang == AppLanguage.AR) "لا توجد عناصر مطابقة للفلتر الحالي." else "No appointments or tasks match this filter.",
                    fontSize = 14.sp,
                    color = BooxColors.SlateDark
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(filtered, key = { it.id }) { appt ->
                    val parsedDate = runCatching { LocalDate.parse(appt.dateIso) }.getOrNull()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(BooxColors.PaperWhite, RoundedCornerShape(6.dp))
                            .border(1.25.dp, BooxColors.BorderStrong, RoundedCornerShape(6.dp))
                            .clickable { editing = appt }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = appt.isCompleted,
                            onCheckedChange = { onUpsertAppointment(appt.copy(isCompleted = it)) },
                            colors = CheckboxDefaults.colors(checkedColor = BooxColors.InkBlack)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = appt.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = if (appt.isCompleted) BooxColors.SlateBorder else BooxColors.InkBlack,
                                textDecoration = if (appt.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                            )
                            if (parsedDate != null) {
                                Text(
                                    text = "${HijriCalendar.formatGregorianFull(parsedDate, lang)}  •  ${HijriCalendar.formatHijriFull(parsedDate, settings.hijriOffsetDays, lang)}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BooxColors.Navy,
                                    modifier = Modifier.clickable { onOpenDateInDayView(parsedDate) }
                                )
                            }
                            val details = listOfNotNull(
                                appt.startTime?.let { st -> if (appt.endTime != null) "$st–${appt.endTime}" else st },
                                appt.location,
                                appt.reminderMinutesBefore?.let { "⏰ ${it}m" },
                                if (appt.isTask) (if (lang == AppLanguage.AR) "مهمة" else "Task") else null
                            ).joinToString(" • ")
                            if (details.isNotBlank()) {
                                Text(text = details, fontSize = 12.sp, color = BooxColors.SlateDark)
                            }
                            if (!appt.notes.isNullOrBlank()) {
                                Text(text = appt.notes, fontSize = 12.sp, color = BooxColors.SlateDark)
                            }
                        }

                        BooxOutlinedButton(
                            text = if (appt.calendarEventId != null) QalamStrings.syncedBadge(lang) else QalamStrings.syncToCalendar(lang),
                            borderColor = if (appt.calendarEventId != null) BooxColors.Forest else BooxColors.Navy,
                            textColor = if (appt.calendarEventId != null) BooxColors.Forest else BooxColors.Navy,
                            onClick = { onSyncAppointment(appt) }
                        )
                    }
                }
            }
        }
    }

    if (showNewDialog) {
        AppointmentEditorDialog(
            initial = null,
            defaultDateIso = todayIso,
            lang = lang,
            onDismiss = { showNewDialog = false },
            onSave = {
                showNewDialog = false
                onUpsertAppointment(it)
            }
        )
    }

    editing?.let { current ->
        AppointmentEditorDialog(
            initial = current,
            defaultDateIso = current.dateIso,
            lang = lang,
            onDismiss = { editing = null },
            onSave = {
                editing = null
                onUpsertAppointment(it)
            },
            onDelete = { id ->
                editing = null
                onDeleteAppointment(id)
            }
        )
    }
}
