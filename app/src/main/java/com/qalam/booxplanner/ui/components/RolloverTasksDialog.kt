package com.qalam.booxplanner.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qalam.booxplanner.model.AppLanguage
import com.qalam.booxplanner.model.Appointment
import com.qalam.booxplanner.model.TaskCheckbox
import com.qalam.booxplanner.ui.theme.BooxColors
import java.time.LocalDate

@Composable
fun RolloverTasksDialog(
    targetDate: LocalDate,
    unfinishedAppointments: List<Appointment>,
    unfinishedBoxes: List<TaskCheckbox>,
    lang: AppLanguage,
    onMoveAppointmentToDate: (Appointment, LocalDate) -> Unit,
    onCompleteAppointment: (Appointment) -> Unit,
    onMoveBoxToDate: (TaskCheckbox, LocalDate) -> Unit,
    onCompleteBox: (TaskCheckbox) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (lang == AppLanguage.AR) "ابدأ يومك — المهام غير المكتملة" else "Start Your Day — Unfinished Tasks",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (unfinishedAppointments.isEmpty() && unfinishedBoxes.isEmpty()) {
                    Text(
                        text = if (lang == AppLanguage.AR) "ممتاز! لا توجد مهام غير مكتملة من الأيام السابقة." else "Great! No unfinished tasks from previous days.",
                        fontSize = 13.sp,
                        color = BooxColors.Forest
                    )
                } else {
                    unfinishedAppointments.forEach { appt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(BooxColors.PaperWhite, RoundedCornerShape(6.dp))
                                .border(1.25.dp, BooxColors.SlateBorder, RoundedCornerShape(6.dp))
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(appt.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BooxColors.InkBlack)
                                Text(appt.dateIso, fontSize = 11.sp, color = BooxColors.SlateDark)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                BooxOutlinedButton(
                                    text = if (lang == AppLanguage.AR) "لليوم" else "Today",
                                    borderColor = BooxColors.Navy,
                                    textColor = BooxColors.Navy,
                                    onClick = { onMoveAppointmentToDate(appt, targetDate) }
                                )
                                BooxOutlinedButton(
                                    text = if (lang == AppLanguage.AR) "تمّت" else "Done",
                                    borderColor = BooxColors.Forest,
                                    textColor = BooxColors.Forest,
                                    onClick = { onCompleteAppointment(appt) }
                                )
                            }
                        }
                    }
                    unfinishedBoxes.forEach { box ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(BooxColors.SubtleTint, RoundedCornerShape(6.dp))
                                .border(1.25.dp, BooxColors.SlateBorder, RoundedCornerShape(6.dp))
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    box.label.ifBlank { if (lang == AppLanguage.AR) "مربع مهمة بخط اليد" else "Handwritten Task Box" },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BooxColors.InkBlack
                                )
                                Text(box.dateIso, fontSize = 11.sp, color = BooxColors.SlateDark)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                BooxOutlinedButton(
                                    text = if (lang == AppLanguage.AR) "لليوم" else "Today",
                                    borderColor = BooxColors.Navy,
                                    textColor = BooxColors.Navy,
                                    onClick = { onMoveBoxToDate(box, targetDate) }
                                )
                                BooxOutlinedButton(
                                    text = if (lang == AppLanguage.AR) "تمّت" else "Done",
                                    borderColor = BooxColors.Forest,
                                    textColor = BooxColors.Forest,
                                    onClick = { onCompleteBox(box) }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (lang == AppLanguage.AR) "إغلاق" else "Close", fontWeight = FontWeight.Bold)
            }
        }
    )
}
