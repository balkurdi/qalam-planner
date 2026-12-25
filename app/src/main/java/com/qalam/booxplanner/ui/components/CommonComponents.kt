package com.qalam.booxplanner.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qalam.booxplanner.model.AppLanguage
import com.qalam.booxplanner.model.Appointment
import com.qalam.booxplanner.model.ExtractedItem
import com.qalam.booxplanner.model.HolidayCategory
import com.qalam.booxplanner.model.JordanHoliday
import com.qalam.booxplanner.ui.i18n.QalamStrings
import com.qalam.booxplanner.ui.theme.BooxColors

/**
 * Crisp zero-shadow E-Ink card with pure white fill and high-contrast border.
 */
@Composable
fun BooxCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color = BooxColors.PaperWhite,
    borderColor: Color = BooxColors.BorderStrong,
    borderWidth: Dp = 1.25.dp,
    contentPadding: PaddingValues = PaddingValues(12.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        color = backgroundColor,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(borderWidth, borderColor),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun BooxChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = BooxColors.InkBlack
) {
    val bg = if (selected) accentColor else BooxColors.PaperWhite
    val fg = if (selected) BooxColors.PaperWhite else BooxColors.InkBlack
    val border = if (selected) accentColor else BooxColors.SlateBorder

    Box(
        modifier = modifier
            .background(bg, RoundedCornerShape(6.dp))
            .border(1.25.dp, border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun BooxPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = BooxColors.InkBlack
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 40.dp),
        shape = RoundedCornerShape(6.dp),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = BooxColors.PaperWhite,
            disabledContainerColor = BooxColors.SubtleTint,
            disabledContentColor = BooxColors.SlateBorder
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(text = text, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
fun BooxOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    borderColor: Color = BooxColors.BorderStrong,
    textColor: Color = BooxColors.InkBlack,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 40.dp),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.25.dp, if (enabled) borderColor else BooxColors.SlateBorder),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = BooxColors.PaperWhite,
            contentColor = textColor,
            disabledContentColor = BooxColors.SlateBorder
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(2.dp))
        }
        Text(text = text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        if (trailingIcon != null) {
            Spacer(Modifier.width(2.dp))
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun HolidayBanner(
    holidays: List<JordanHoliday>,
    lang: AppLanguage,
    modifier: Modifier = Modifier
) {
    if (holidays.isEmpty()) return
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        holidays.forEach { holiday ->
            val isNational = holiday.category == HolidayCategory.NATIONAL
            val bg = if (isNational) BooxColors.NationalHolidayBg else BooxColors.ReligiousHolidayBg
            val fg = if (isNational) BooxColors.NationalHolidayFg else BooxColors.ReligiousHolidayFg
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(bg, RoundedCornerShape(6.dp))
                    .border(1.25.dp, fg, RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isNational) Icons.Default.Flag else Icons.Default.Star,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = holiday.localizedName(lang),
                    color = fg,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
                val catTag = QalamStrings.holidayCategoryLabel(holiday.category, lang)
                Text(
                    text = if (holiday.isOfficialHoliday) "$catTag • ${QalamStrings.officialHolidayBadge(lang)}" else catTag,
                    color = fg,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppointmentEditorDialog(
    initial: Appointment?,
    defaultDateIso: String,
    lang: AppLanguage,
    onDismiss: () -> Unit,
    onSave: (Appointment) -> Unit,
    onDelete: ((Long) -> Unit)? = null
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var dateIso by remember { mutableStateOf(initial?.dateIso ?: defaultDateIso) }
    var startTime by remember { mutableStateOf(initial?.startTime ?: "") }
    var endTime by remember { mutableStateOf(initial?.endTime ?: "") }
    var location by remember { mutableStateOf(initial?.location ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var isTask by remember { mutableStateOf(initial?.isTask ?: false) }
    var reminderMinutes by remember { mutableStateOf(initial?.reminderMinutesBefore) }

    val reminderChoices: List<Pair<Int?, String>> = listOf(
        null to QalamStrings.noReminder(lang),
        0 to QalamStrings.atTime(lang),
        10 to QalamStrings.minsBefore(10, lang),
        30 to QalamStrings.minsBefore(30, lang),
        60 to QalamStrings.hourBefore(lang)
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BooxColors.PaperWhite,
        shape = RoundedCornerShape(8.dp),
        title = {
            Text(
                text = if (initial == null) QalamStrings.newEvent(lang) else QalamStrings.editEvent(lang),
                fontWeight = FontWeight.Bold,
                color = BooxColors.InkBlack
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(QalamStrings.titleLabel(lang)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dateIso,
                    onValueChange = { dateIso = it },
                    label = { Text(QalamStrings.dateIsoLabel(lang)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { startTime = it },
                        label = { Text(QalamStrings.startTimeLabel(lang)) },
                        placeholder = { Text("09:30") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endTime,
                        onValueChange = { endTime = it },
                        label = { Text(QalamStrings.endTimeLabel(lang)) },
                        placeholder = { Text("10:30") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text(QalamStrings.locationLabel(lang)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(QalamStrings.notesLabel(lang)) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isTask = !isTask }
                ) {
                    Checkbox(
                        checked = isTask,
                        onCheckedChange = { isTask = it },
                        colors = CheckboxDefaults.colors(checkedColor = BooxColors.InkBlack)
                    )
                    Text(QalamStrings.markAsTask(lang), fontSize = 13.sp, color = BooxColors.InkBlack)
                }
                Text(QalamStrings.reminderLabel(lang), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    reminderChoices.forEach { (mins, label) ->
                        BooxChip(
                            label = label,
                            selected = reminderMinutes == mins,
                            onClick = { reminderMinutes = mins }
                        )
                    }
                }
            }
        },
        confirmButton = {
            BooxPrimaryButton(
                text = QalamStrings.save(lang),
                enabled = title.isNotBlank() && dateIso.trim().length == 10,
                onClick = {
                    val saved = Appointment(
                        id = initial?.id ?: 0L,
                        title = title.trim(),
                        dateIso = dateIso.trim(),
                        startTime = startTime.trim().ifBlank { null },
                        endTime = endTime.trim().ifBlank { null },
                        location = location.trim().ifBlank { null },
                        notes = notes.trim().ifBlank { null },
                        isTask = isTask,
                        isCompleted = initial?.isCompleted ?: false,
                        reminderMinutesBefore = reminderMinutes,
                        calendarEventId = initial?.calendarEventId,
                        createdAt = initial?.createdAt ?: System.currentTimeMillis()
                    )
                    onSave(saved)
                }
            )
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (initial != null && initial.id > 0L && onDelete != null) {
                    BooxOutlinedButton(
                        text = QalamStrings.delete(lang),
                        borderColor = BooxColors.Crimson,
                        textColor = BooxColors.Crimson,
                        onClick = { onDelete(initial.id) }
                    )
                }
                BooxOutlinedButton(
                    text = QalamStrings.cancel(lang),
                    onClick = onDismiss
                )
            }
        }
    )
}

@Composable
fun ExtractedItemsReviewDialog(
    items: List<ExtractedItem>,
    lang: AppLanguage,
    defaultSyncCalendar: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (selectedItems: List<ExtractedItem>, syncToDeviceCalendar: Boolean) -> Unit
) {
    val editableItems = remember(items) { mutableStateListOf(*items.toTypedArray()) }
    var syncCal by remember { mutableStateOf(defaultSyncCalendar) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BooxColors.PaperWhite,
        shape = RoundedCornerShape(8.dp),
        title = {
            Text(
                text = QalamStrings.reviewExtractedTitle(lang),
                fontWeight = FontWeight.Bold,
                color = BooxColors.InkBlack
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                editableItems.forEachIndexed { idx, item ->
                    BooxCard(
                        borderColor = if (item.selected) BooxColors.InkBlack else BooxColors.SlateBorder,
                        contentPadding = PaddingValues(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    editableItems[idx] = item.copy(selected = !item.selected)
                                }
                        ) {
                            Checkbox(
                                checked = item.selected,
                                onCheckedChange = { editableItems[idx] = item.copy(selected = it) },
                                colors = CheckboxDefaults.colors(checkedColor = BooxColors.InkBlack)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = BooxColors.InkBlack
                                )
                                val meta = listOfNotNull(
                                    item.dateIso,
                                    item.startTime?.let { st ->
                                        if (item.endTime != null) "$st–${item.endTime}" else st
                                    },
                                    item.location,
                                    if (item.isTask) (if (lang == AppLanguage.AR) "مهمة" else "Task") else (if (lang == AppLanguage.AR) "موعد" else "Event")
                                ).joinToString(" • ")
                                Text(text = meta, fontSize = 12.sp, color = BooxColors.SlateDark)
                                if (!item.notes.isNullOrBlank()) {
                                    Text(text = item.notes, fontSize = 12.sp, color = BooxColors.SlateDark)
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = BooxColors.SlateBorder)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { syncCal = !syncCal }
                ) {
                    Checkbox(
                        checked = syncCal,
                        onCheckedChange = { syncCal = it },
                        colors = CheckboxDefaults.colors(checkedColor = BooxColors.Navy)
                    )
                    Text(
                        text = QalamStrings.alsoSyncCalendar(lang),
                        fontSize = 13.sp,
                        color = BooxColors.InkBlack
                    )
                }
            }
        },
        confirmButton = {
            val selected = editableItems.filter { it.selected }
            BooxPrimaryButton(
                text = "${QalamStrings.saveSelected(lang)} (${selected.size})",
                enabled = selected.isNotEmpty(),
                onClick = { onConfirm(selected, syncCal) }
            )
        },
        dismissButton = {
            BooxOutlinedButton(
                text = QalamStrings.cancel(lang),
                onClick = onDismiss
            )
        }
    )
}
