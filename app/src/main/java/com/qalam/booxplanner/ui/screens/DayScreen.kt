package com.qalam.booxplanner.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AssignmentReturn
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixNormal
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.LinearScale
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.qalam.booxplanner.data.DayNotesZipReader
import com.qalam.booxplanner.data.ExternalNoteFile
import com.qalam.booxplanner.date.HijriCalendar
import com.qalam.booxplanner.date.JordanHolidays
import com.qalam.booxplanner.ink.BooxInkView
import com.qalam.booxplanner.ink.StrokeBitmapExporter
import com.qalam.booxplanner.model.AppLanguage
import com.qalam.booxplanner.model.AppSettings
import com.qalam.booxplanner.model.Appointment
import com.qalam.booxplanner.model.EraserMode
import com.qalam.booxplanner.model.EraserWidthPreset
import com.qalam.booxplanner.model.ExternalCalendarEvent
import com.qalam.booxplanner.model.HandwritingPage
import com.qalam.booxplanner.model.InkStroke
import com.qalam.booxplanner.model.LassoMode
import com.qalam.booxplanner.model.NoteLink
import com.qalam.booxplanner.model.PaperTemplate
import com.qalam.booxplanner.model.PenTool
import com.qalam.booxplanner.model.PersonProfile
import com.qalam.booxplanner.model.StrokeWidthPreset
import com.qalam.booxplanner.model.TaskCheckbox
import com.qalam.booxplanner.model.formatTimeDisplay
import com.qalam.booxplanner.ui.components.AppointmentEditorDialog
import com.qalam.booxplanner.ui.components.BooxCard
import com.qalam.booxplanner.ui.components.BooxChip
import com.qalam.booxplanner.ui.components.BooxOutlinedButton
import com.qalam.booxplanner.ui.components.BooxPrimaryButton
import com.qalam.booxplanner.ui.components.ExternalNotesViewerDialog
import com.qalam.booxplanner.ui.components.HolidayBanner
import com.qalam.booxplanner.ui.components.LinkedNotesDialog
import com.qalam.booxplanner.ui.components.RolloverTasksDialog
import com.qalam.booxplanner.ui.i18n.QalamStrings
import com.qalam.booxplanner.ui.theme.BooxColors
import java.time.LocalDate
import java.time.YearMonth

private enum class DaySubTab {
    CANVAS,
    NOTES,
    SCHEDULE
}

@Composable
fun DayScreen(
    selectedDate: LocalDate,
    settings: AppSettings,
    pages: List<HandwritingPage>,
    currentPageIndex: Int,
    dailyNoteText: String,
    dayAppointments: List<Appointment>,
    aiBusyMessage: String?,
    hasGlobalOverlay: Boolean = false,
    isFocusWritingMode: Boolean = false,
    dayNotesArchive: DayNotesZipReader.DnArchive? = null,
    externalFolderFiles: List<ExternalNoteFile> = emptyList(),
    isExternalScanning: Boolean = false,
    syncReloadToken: Int = 0,
    externalDayEvents: List<ExternalCalendarEvent> = emptyList(),
    dayLinks: List<NoteLink> = emptyList(),
    dayTaskBoxes: List<TaskCheckbox> = emptyList(),
    unfinishedAppointments: List<Appointment> = emptyList(),
    unfinishedBoxes: List<TaskCheckbox> = emptyList(),
    people: List<PersonProfile> = emptyList(),
    previousDayNoteText: String = "",
    previousDayDateIso: String = "",
    onOpenAppointmentsTab: () -> Unit = {},
    onOpenPeopleTab: () -> Unit = {},
    onOpenMeetingsTab: () -> Unit = {},
    isRecordingMeeting: Boolean = false,
    onPickDayNotesZip: () -> Unit = {},
    onPickExternalFolder: () -> Unit = {},
    onRefreshExternalSources: () -> Unit = {},
    onToggleFocusWritingMode: () -> Unit = {},
    onGenerateMorningPlan: () -> Unit = {},
    onAddNoteLink: (targetDateIso: String, note: String) -> Unit = { _, _ -> },
    onDeleteNoteLink: (Long) -> Unit = {},
    onAddTaskBox: (x: Float, y: Float) -> Unit = { _, _ -> },
    onToggleTaskBox: (String) -> Unit = {},
    onCarryTaskBoxTomorrow: (String) -> Unit = {},
    onDeleteTaskBox: (String) -> Unit = {},
    onMoveAppointmentToDate: (Appointment, LocalDate) -> Unit = { _, _ -> },
    onMoveBoxToDate: (TaskCheckbox, LocalDate) -> Unit = { _, _ -> },
    onCompleteBox: (TaskCheckbox) -> Unit = {},
    onLassoExtractToAppointment: (pngBytes: ByteArray, isTask: Boolean, dateIso: String) -> Unit = { _, _, _ -> },
    onSelectDate: (LocalDate) -> Unit,
    onSelectPageIndex: (Int) -> Unit,
    onAddPage: (PaperTemplate) -> Unit,
    onDeletePage: (Int) -> Unit,
    onSavePageStrokes: (dateIso: String, pageIndex: Int, template: PaperTemplate, strokes: List<InkStroke>) -> Unit,
    onUpdateDailyNoteText: (String) -> Unit,
    onToggleStylusOnly: (Boolean) -> Unit,
    onRunHandwritingOcr: (pngBytes: ByteArray, dateIso: String) -> Unit,
    onExtractFromDailyNotes: (text: String, dateIso: String) -> Unit,
    onUpsertAppointment: (Appointment) -> Unit,
    onDeleteAppointment: (Long) -> Unit,
    onSyncAppointmentToCalendar: (Appointment) -> Unit,
    onShowMessage: (String) -> Unit,
    onShowQuietHeaderHint: (String) -> Unit = {}
) {
    val lang = settings.language
    val dateIso = selectedDate.toString()
    val density = LocalDensity.current.density

    val holidays = remember(selectedDate, settings.hijriOffsetDays) {
        JordanHolidays.forDate(selectedDate, settings.hijriOffsetDays)
    }

    val weekDays = remember(selectedDate, settings.weekStartDay) {
        HijriCalendar.weekDates(selectedDate, settings.weekStartDay)
    }

    // Active pen & eraser state
    var activeTool by remember { mutableStateOf(PenTool.PEN) }
    var lastPenTool by remember { mutableStateOf(PenTool.PEN) }
    var activeInkColor by remember { mutableIntStateOf(BooxColors.InkPalette[0].second) }
    var activeHighlighterColor by remember { mutableIntStateOf(BooxColors.HighlighterPalette[0].second) }
    var widthPreset by remember { mutableStateOf(StrokeWidthPreset.MEDIUM) }
    var eraserMode by remember { mutableStateOf(EraserMode.REGULAR) }
    var eraserWidth by remember { mutableStateOf(EraserWidthPreset.MEDIUM) }
    var lassoMode by remember { mutableStateOf(LassoMode.ERASE) }

    // Menus & Dialogs state
    var canUndo by remember { mutableStateOf(false) }
    var canRedo by remember { mutableStateOf(false) }
    var showPenOptionsMenu by remember { mutableStateOf(false) }
    var showQalamOptionsMenu by remember { mutableStateOf(false) }
    var showHighlighterOptionsMenu by remember { mutableStateOf(false) }
    var showEraserOptionsMenu by remember { mutableStateOf(false) }
    var showPaperMenu by remember { mutableStateOf(false) }
    var showClearDialogStep1 by remember { mutableStateOf(false) }
    var showClearDialogStep2 by remember { mutableStateOf(false) }
    var showDatePickerDialog by remember { mutableStateOf(false) }
    var showExternalReaderDialog by remember { mutableStateOf(false) }
    var showRolloverDialog by remember { mutableStateOf(false) }
    var showLinkedNotesDialog by remember { mutableStateOf(false) }
    var showDualDaysPanel by remember { mutableStateOf(false) }
    var showMorningPlanCard by remember { mutableStateOf(false) }
    var isPlacingTaskBox by remember { mutableStateOf(false) }
    var showAppointmentsPopup by remember { mutableStateOf(false) }
    var showPeoplePopup by remember { mutableStateOf(false) }
    var showLocationPopup by remember { mutableStateOf(false) }
    var locationInput by remember { mutableStateOf("") }
    var pendingLocationForNewAppt by remember { mutableStateOf<String?>(null) }
    var activeSubTab by remember { mutableStateOf(DaySubTab.CANVAS) }
    var showLandscapeSidePanel by remember { mutableStateOf(false) }

    val hasDayNotesForToday = dayNotesArchive?.days?.containsKey(dateIso) == true
    val dayExternalCount = remember(externalFolderFiles, dateIso, hasDayNotesForToday) {
        (if (hasDayNotesForToday) 1 else 0) + externalFolderFiles.count { it.matchedDateIso == dateIso }
    }

    // Appointment modal state
    var editingAppointment by remember { mutableStateOf<Appointment?>(null) }
    var showNewAppointmentDialog by remember { mutableStateOf(false) }

    var inkViewRef by remember { mutableStateOf<BooxInkView?>(null) }

    val matchedPages = remember(pages, dateIso) { pages.filter { it.dateIso == dateIso } }
    val safeIndex = currentPageIndex.coerceIn(0, (matchedPages.size - 1).coerceAtLeast(0))
    val currentPage = matchedPages.getOrNull(safeIndex)
    var activeTemplate by remember(dateIso, safeIndex, currentPage?.template) {
        mutableStateOf(currentPage?.template ?: settings.defaultTemplate)
    }

    DisposableEffect(Unit) {
        onDispose { inkViewRef?.flushPendingSave() }
    }

    val effectiveWidthDp = when (activeTool) {
        PenTool.PEN -> widthPreset.penDp
        PenTool.QALAM -> widthPreset.qalamDp
        PenTool.HIGHLIGHTER -> widthPreset.highlighterDp
        PenTool.ERASER -> eraserWidth.widthDp
    }
    val effectiveColorInt = if (activeTool == PenTool.HIGHLIGHTER) activeHighlighterColor else activeInkColor

    val isAnyOverlayOpen = hasGlobalOverlay ||
        showPenOptionsMenu ||
        showQalamOptionsMenu ||
        showHighlighterOptionsMenu ||
        showEraserOptionsMenu ||
        showPaperMenu ||
        showClearDialogStep1 ||
        showClearDialogStep2 ||
        showDatePickerDialog ||
        showExternalReaderDialog ||
        showRolloverDialog ||
        showLinkedNotesDialog ||
        showAppointmentsPopup ||
        showPeoplePopup ||
        showLocationPopup ||
        showNewAppointmentDialog ||
        editingAppointment != null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BooxColors.PaperWhite)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // 1. Compact Day Switcher Header + 7-Day Interactive Week Strip
        BooxCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
            borderColor = BooxColors.BorderStrong
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    BooxOutlinedButton(
                        text = QalamStrings.prevDayShort(lang),
                        leadingIcon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        onClick = {
                            inkViewRef?.flushPendingSave()
                            onSelectDate(selectedDate.minusDays(1))
                        }
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { showDatePickerDialog = true }
                            .padding(horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = HijriCalendar.formatGregorianFull(selectedDate, lang),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = BooxColors.InkBlack,
                            maxLines = 1
                        )
                        Text(
                            text = HijriCalendar.formatHijriFull(selectedDate, settings.hijriOffsetDays, lang),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = BooxColors.Navy,
                            maxLines = 1
                        )
                    }
                    BooxOutlinedButton(
                        text = QalamStrings.nextDayShort(lang),
                        trailingIcon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        onClick = {
                            inkViewRef?.flushPendingSave()
                            onSelectDate(selectedDate.plusDays(1))
                        }
                    )
                }

                Spacer(Modifier.width(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Read-Only DayNotes / External Notes Quick Button
                    Row(
                        modifier = Modifier
                            .background(
                                if (dayExternalCount > 0) BooxColors.Navy else BooxColors.PaperWhite,
                                RoundedCornerShape(6.dp)
                            )
                            .border(
                                1.25.dp,
                                if (dayExternalCount > 0) BooxColors.Navy else BooxColors.SlateBorder,
                                RoundedCornerShape(6.dp)
                            )
                            .clickable { showExternalReaderDialog = true }
                            .padding(horizontal = 7.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MenuBook,
                            contentDescription = "DayNotes",
                            tint = if (dayExternalCount > 0) BooxColors.PaperWhite else BooxColors.Navy,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (dayExternalCount > 0) "DayNotes ($dayExternalCount)" else "DayNotes",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (dayExternalCount > 0) BooxColors.PaperWhite else BooxColors.Navy,
                            maxLines = 1
                        )
                    }
                    BooxOutlinedButton(
                        text = QalamStrings.today(lang),
                        onClick = {
                            inkViewRef?.flushPendingSave()
                            onSelectDate(LocalDate.now())
                        }
                    )
                    BooxOutlinedButton(
                        text = QalamStrings.pickDateLabel(lang),
                        borderColor = BooxColors.Navy,
                        textColor = BooxColors.Navy,
                        onClick = { showDatePickerDialog = true }
                    )
                }
            }

            if (!isFocusWritingMode) {
                Spacer(Modifier.height(5.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    IconButton(
                        onClick = {
                            inkViewRef?.flushPendingSave()
                            onSelectDate(selectedDate.minusWeeks(1))
                        },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Prev week")
                    }

                    val today = LocalDate.now()
                    weekDays.forEach { d ->
                        val isSel = d == selectedDate
                        val isToday = d == today
                        val isWeekend = HijriCalendar.isJordanWeekend(d)
                        val hijri = HijriCalendar.fromGregorian(d, settings.hijriOffsetDays)
                        val bg = when {
                            isSel -> BooxColors.InkBlack
                            isWeekend -> BooxColors.WeekendTint
                            else -> BooxColors.PaperWhite
                        }
                        val fg = if (isSel) BooxColors.PaperWhite else if (isToday) BooxColors.Crimson else BooxColors.InkBlack
                        val subFg = if (isSel) BooxColors.PaperWhite else BooxColors.Navy
                        val border = when {
                            isSel -> BooxColors.InkBlack
                            isToday -> BooxColors.Crimson
                            else -> BooxColors.SlateBorder
                        }
                        val gregorianSlotLabel = if (lang == AppLanguage.AR) {
                            "${d.dayOfMonth} ${HijriCalendar.gregorianMonthName(d.monthValue, lang)}"
                        } else {
                            "${d.dayOfMonth} ${HijriCalendar.gregorianMonthShortName(d.monthValue, lang)}"
                        }
                        val hijriSlotLabel = "${hijri.day} ${HijriCalendar.hijriMonthName(hijri.month, lang)}"
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .background(bg, RoundedCornerShape(5.dp))
                                .border(if (isSel || isToday) 1.5.dp else 1.dp, border, RoundedCornerShape(5.dp))
                                .clickable {
                                    if (d != selectedDate) {
                                        inkViewRef?.flushPendingSave()
                                        onSelectDate(d)
                                    }
                                }
                                .padding(vertical = 3.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (lang == AppLanguage.AR) HijriCalendar.dayOfWeekName(d.dayOfWeek, lang)
                                else HijriCalendar.dayOfWeekShort(d.dayOfWeek, lang),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = fg,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                            Text(
                                text = gregorianSlotLabel,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = fg,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                            Text(
                                text = hijriSlotLabel,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = subFg,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            inkViewRef?.flushPendingSave()
                            onSelectDate(selectedDate.plusWeeks(1))
                        },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next week")
                    }
                }
            }
        }

        // 2. Jordan Holiday Banner (compact, hidden in focus writing mode)
        if (holidays.isNotEmpty() && !isFocusWritingMode) {
            HolidayBanner(holidays = holidays, lang = lang)
        }

        // 2B. Compact v1.7.0 Smart Actions Row (hidden in focus writing mode)
        if (!isFocusWritingMode) {
            val rolloverCount = unfinishedAppointments.size + unfinishedBoxes.size
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BooxChip(
                    label = if (lang == AppLanguage.AR)
                        (if (rolloverCount > 0) "ابدأ يومك ($rolloverCount)" else "مهام سابقة")
                    else
                        (if (rolloverCount > 0) "Carry Over ($rolloverCount)" else "Rollover"),
                    selected = rolloverCount > 0,
                    accentColor = BooxColors.Crimson,
                    onClick = { showRolloverDialog = true }
                )
                BooxChip(
                    label = if (lang == AppLanguage.AR) "☀ خطة الصباح" else "☀ Morning Plan",
                    selected = showMorningPlanCard,
                    accentColor = BooxColors.Navy,
                    onClick = {
                        showMorningPlanCard = !showMorningPlanCard
                        if (showMorningPlanCard && settings.morningPlanDateIso != dateIso && settings.morningPlanText.isBlank()) {
                            onGenerateMorningPlan()
                        }
                    }
                )
                BooxChip(
                    label = if (lang == AppLanguage.AR)
                        (if (dayLinks.isNotEmpty()) "ربط (${dayLinks.size})" else "ربط الأيام")
                    else
                        (if (dayLinks.isNotEmpty()) "Links (${dayLinks.size})" else "Link Days"),
                    selected = dayLinks.isNotEmpty(),
                    accentColor = BooxColors.Forest,
                    onClick = { showLinkedNotesDialog = true }
                )
                BooxChip(
                    label = if (lang == AppLanguage.AR)
                        (if (isPlacingTaskBox) "إلغاء وضع المربع" else "☑ + مربع مهمة")
                    else
                        (if (isPlacingTaskBox) "Cancel Place" else "☑ + Task Box"),
                    selected = isPlacingTaskBox,
                    accentColor = if (isPlacingTaskBox) BooxColors.Crimson else BooxColors.Navy,
                    onClick = {
                        isPlacingTaskBox = !isPlacingTaskBox
                        if (isPlacingTaskBox) {
                            onShowQuietHeaderHint(
                                if (lang == AppLanguage.AR) "اضغط في مكان الصفحة لوضع مربع المهمة"
                                else "Tap anywhere on the page to place the task box"
                            )
                        }
                    }
                )
                BooxChip(
                    label = when {
                        isRecordingMeeting && lang == AppLanguage.AR -> "● تسجيل اجتماع"
                        isRecordingMeeting -> "● Recording"
                        lang == AppLanguage.AR -> "🎙 اجتماع"
                        else -> "🎙 Meeting"
                    },
                    selected = isRecordingMeeting,
                    accentColor = BooxColors.Crimson,
                    onClick = {
                        inkViewRef?.flushPendingSave()
                        onOpenMeetingsTab()
                    }
                )
                BooxChip(
                    label = if (lang == AppLanguage.AR) "عرض يومين" else "Dual Days",
                    selected = showDualDaysPanel,
                    accentColor = BooxColors.InkBlack,
                    onClick = { showDualDaysPanel = !showDualDaysPanel }
                )
                if (externalDayEvents.isNotEmpty()) {
                    val hasOutlook = externalDayEvents.any { it.isOutlook }
                    BooxChip(
                        label = if (lang == AppLanguage.AR)
                            "${if (hasOutlook) "Outlook/" else ""}تقويم (${externalDayEvents.size})"
                        else
                            "${if (hasOutlook) "Outlook/" else ""}Cal (${externalDayEvents.size})",
                        selected = true,
                        accentColor = BooxColors.Forest,
                        onClick = {
                            showLandscapeSidePanel = true
                            activeSubTab = DaySubTab.SCHEDULE
                        }
                    )
                }
            }
        }

        // 2C. Collapsible Morning Plan Card
        if (showMorningPlanCard && !isFocusWritingMode) {
            BooxCard(modifier = Modifier.fillMaxWidth(), borderColor = BooxColors.Navy) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (lang == AppLanguage.AR) "☀ خطة الصباح اليومية (Gemini)" else "☀ Daily Morning Plan (Gemini)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = BooxColors.Navy
                    )
                    BooxOutlinedButton(
                        text = if (lang == AppLanguage.AR) "تحديث الخطة" else "Refresh Plan",
                        onClick = onGenerateMorningPlan
                    )
                }
                Spacer(Modifier.height(4.dp))
                val planText = if (settings.morningPlanDateIso == dateIso && settings.morningPlanText.isNotBlank()) {
                    settings.morningPlanText
                } else {
                    if (lang == AppLanguage.AR)
                        "اضغط «تحديث الخطة» لتوليد أهم 3 أولويات اليوم + المواعيد (بما فيها Outlook) + المهام المفتوحة + متابعات الأشخاص."
                    else
                        "Tap \"Refresh Plan\" to generate today's top 3 priorities, schedule (incl. Outlook), open tasks, and follow-ups."
                }
                Text(text = planText, fontSize = 12.sp, color = BooxColors.InkBlack)
            }
        }

        // 3. Main Workspace — FULL WIDTH writing canvas (no inline banners shifting the canvas!)
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWide = maxWidth >= 820.dp

            @Composable
            fun ColumnScope.RenderCanvasWorkspace(showSideToggle: Boolean) {
                IconHandwritingWorkspace(
                    dateIso = dateIso,
                    pages = matchedPages,
                    safeIndex = safeIndex,
                    currentPage = currentPage,
                    syncReloadToken = syncReloadToken,
                    activeTemplate = activeTemplate,
                    activeTool = activeTool,
                    activeInkColor = activeInkColor,
                    activeHighlighterColor = activeHighlighterColor,
                    effectiveColorInt = effectiveColorInt,
                    effectiveWidthDp = effectiveWidthDp,
                    widthPreset = widthPreset,
                    eraserMode = eraserMode,
                    eraserWidth = eraserWidth,
                    canUndo = canUndo,
                    canRedo = canRedo,
                    stylusOnly = settings.stylusOnly,
                    isOverlayPaused = isAnyOverlayOpen,
                    showPenMenu = showPenOptionsMenu,
                    showQalamMenu = showQalamOptionsMenu,
                    showHighlighterMenu = showHighlighterOptionsMenu,
                    showEraserMenu = showEraserOptionsMenu,
                    showPaperMenu = showPaperMenu,
                    lang = lang,
                    showSidePanelToggle = showSideToggle,
                    isSidePanelVisible = showLandscapeSidePanel,
                    isFocusWritingMode = isFocusWritingMode,
                    onToggleSidePanel = { showLandscapeSidePanel = !showLandscapeSidePanel },
                    onToggleFocusWritingMode = onToggleFocusWritingMode,
                    onPenIconClick = {
                        if (activeTool == PenTool.PEN) showPenOptionsMenu = true
                        else activeTool = PenTool.PEN
                    },
                    onQalamIconClick = {
                        if (activeTool == PenTool.QALAM) showQalamOptionsMenu = true
                        else activeTool = PenTool.QALAM
                    },
                    onHighlighterIconClick = {
                        if (activeTool == PenTool.HIGHLIGHTER) showHighlighterOptionsMenu = true
                        else activeTool = PenTool.HIGHLIGHTER
                    },
                    onEraserIconClick = {
                        if (activeTool == PenTool.ERASER) showEraserOptionsMenu = true
                        else activeTool = PenTool.ERASER
                    },
                    onDismissMenus = {
                        showPenOptionsMenu = false
                        showQalamOptionsMenu = false
                        showHighlighterOptionsMenu = false
                        showEraserOptionsMenu = false
                        showPaperMenu = false
                    },
                    onSelectInkColor = { activeInkColor = it },
                    onSelectHighlighterColor = { activeHighlighterColor = it },
                    onSelectWidth = { widthPreset = it },
                    onSelectEraserMode = { eraserMode = it },
                    onSelectEraserWidth = { eraserWidth = it },
                    onUndo = { inkViewRef?.undo() },
                    onRedo = { inkViewRef?.redo() },
                    onRequestClear = { showClearDialogStep1 = true },
                    onRefreshEInk = { inkViewRef?.refreshScreenClean() },
                    onOpenPaperMenu = { showPaperMenu = true },
                    onSelectTemplate = { tpl ->
                        activeTemplate = tpl
                        showPaperMenu = false
                        inkViewRef?.setPaperTemplate(tpl, triggerSave = true)
                    },
                    onToggleStylusOnly = onToggleStylusOnly,
                    onPrevPage = {
                        if (safeIndex > 0) {
                            inkViewRef?.flushPendingSave()
                            onSelectPageIndex(safeIndex - 1)
                        }
                    },
                    onNextPage = {
                        if (safeIndex < matchedPages.lastIndex) {
                            inkViewRef?.flushPendingSave()
                            onSelectPageIndex(safeIndex + 1)
                        }
                    },
                    onAddPage = {
                        inkViewRef?.flushPendingSave()
                        onAddPage(activeTemplate)
                    },
                    onDeleteCurrentPage = {
                        if (matchedPages.size > 1) onDeletePage(safeIndex)
                    },
                    onRunOcr = {
                        val view = inkViewRef
                        view?.flushPendingSave()
                        val snapshot = view?.getStrokesSnapshot().orEmpty()
                        if (snapshot.isEmpty()) {
                            onShowMessage(
                                if (lang == AppLanguage.AR) "الصفحة فارغة — اكتب أولاً ثم اضغط تحويل الخط لنص."
                                else "Page is empty — write notes first before running OCR."
                            )
                        } else {
                            val png = StrokeBitmapExporter.exportCleanWhitePng(snapshot, density)
                            if (png != null) onRunHandwritingOcr(png, dateIso)
                        }
                    },
                    onBindView = { view ->
                        inkViewRef = view
                        view.setAdvancedPenSettings(
                            pressureSensitivity = settings.pressureSensitivity,
                            scribbleToEraseEnabled = settings.scribbleToEraseEnabled,
                            autoReturnToPenAfterErase = settings.autoReturnToPenAfterErase,
                            eraserButtonAction = settings.eraserButtonAction,
                            lassoMode = lassoMode
                        )
                        view.setTaskBoxes(dayTaskBoxes)
                        view.setTaskBoxPlacementMode(isPlacingTaskBox)
                        view.onToolbarStateChanged = { u, r, _ ->
                            if (canUndo != u) canUndo = u
                            if (canRedo != r) canRedo = r
                        }
                        view.onFingerRejectedHint = {
                            onShowQuietHeaderHint(QalamStrings.fingerRejectedHint(lang))
                        }
                        view.onAutoReturnToPen = {
                            activeTool = lastPenTool
                        }
                        view.onLassoExtractToAppointment = { pngBytes, isTask ->
                            onLassoExtractToAppointment(pngBytes, isTask, dateIso)
                        }
                        view.onToggleTaskBox = onToggleTaskBox
                        view.onCarryTaskBoxTomorrow = onCarryTaskBoxTomorrow
                        view.onCancelTaskBox = { boxId ->
                            onDeleteTaskBox(boxId)
                        }
                        view.onTaskBoxPlaced = { x, y ->
                            isPlacingTaskBox = false
                            onAddTaskBox(x, y)
                        }
                        view.onSquareDrawnTaskBox = { x, y ->
                            onAddTaskBox(x, y)
                            onShowQuietHeaderHint(
                                if (lang == AppLanguage.AR) "✓ تم تحويل المربع إلى مربع مهمة"
                                else "✓ Converted square to task checkbox"
                            )
                        }
                        view.onStarDrawn = {
                            showAppointmentsPopup = true
                        }
                        view.onHashtagDrawn = {
                            showPeoplePopup = true
                        }
                        view.onAtSymbolDrawn = {
                            locationInput = ""
                            showLocationPopup = true
                        }
                        view.onSignalConvertedHint = { sym ->
                            val msg = when (sym) {
                                "✓" -> if (lang == AppLanguage.AR) "✓ تمت المهمة" else "✓ Task completed"
                                "╱" -> if (lang == AppLanguage.AR) "╱ المهمة لم تتم بعد" else "╱ Not done yet"
                                "→" -> if (lang == AppLanguage.AR) "→ تم ترحيل المهمة إلى الغد" else "→ Carried task to tomorrow"
                                "×" -> if (lang == AppLanguage.AR) "× تم إلغاء المهمة" else "× Task cancelled"
                                "—" -> if (lang == AppLanguage.AR) "— تسطير مستقيم" else "— Straight underline"
                                else -> sym
                            }
                            onShowQuietHeaderHint(msg)
                        }
                        view.onDebouncedSave = { key, tpl, strokesSnapshot ->
                            val parts = key.split("|")
                            if (parts.size == 2) {
                                val d = parts[0]
                                val pIdx = parts[1].toIntOrNull() ?: 0
                                onSavePageStrokes(d, pIdx, tpl, strokesSnapshot)
                            }
                        }
                    }
                )
            }

            val showAnySidePanel = (showLandscapeSidePanel || showDualDaysPanel) && !isFocusWritingMode
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(if (showAnySidePanel) 0.66f else 1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        RenderCanvasWorkspace(showSideToggle = !isFocusWritingMode)
                    }

                    if (showAnySidePanel) {
                        Column(
                            modifier = Modifier
                                .weight(0.34f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (showDualDaysPanel) {
                                BooxCard(modifier = Modifier.fillMaxWidth(), borderColor = BooxColors.InkBlack) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (lang == AppLanguage.AR) "عرض يومين: $previousDayDateIso" else "Dual Day: $previousDayDateIso",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = BooxColors.InkBlack
                                        )
                                        BooxOutlinedButton(
                                            text = if (lang == AppLanguage.AR) "فتح" else "Open",
                                            onClick = {
                                                runCatching { LocalDate.parse(previousDayDateIso) }.getOrNull()?.let(onSelectDate)
                                            }
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    val prevDnText = dayNotesArchive?.days?.get(previousDayDateIso)?.text.orEmpty()
                                    val combined = listOf(previousDayNoteText, prevDnText).filter { it.isNotBlank() }.joinToString("\n---\n")
                                    Text(
                                        text = combined.ifBlank {
                                            if (lang == AppLanguage.AR) "لا توجد ملاحظات نصية مسجّلة لليوم السابق." else "No typed notes for the previous day."
                                        },
                                        fontSize = 12.sp,
                                        color = BooxColors.SlateDark
                                    )
                                }
                            }
                            if (externalDayEvents.isNotEmpty()) {
                                BooxCard(modifier = Modifier.fillMaxWidth(), borderColor = BooxColors.Forest) {
                                    Text(
                                        text = if (lang == AppLanguage.AR) "مواعيد Outlook والتقويم الخارجي" else "Outlook & Device Calendar",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = BooxColors.Forest
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    externalDayEvents.forEach { ev ->
                                        val timeTxt = if (ev.isAllDay) (if (lang == AppLanguage.AR) "طوال اليوم" else "All day")
                                        else formatTimeDisplay(ev.startTime, settings.timeFormat, lang)
                                        val srcBadge = if (ev.isOutlook) "Outlook" else ev.calendarName.ifBlank { "Calendar" }
                                        Text(
                                            text = "• [$srcBadge] $timeTxt — ${ev.title}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = BooxColors.InkBlack
                                        )
                                    }
                                }
                            }
                            if (showLandscapeSidePanel) {
                                DailyTypedNotesCard(
                                    text = dailyNoteText,
                                    lang = lang,
                                    onTextChanged = onUpdateDailyNoteText,
                                    onExtractAi = { onExtractFromDailyNotes(dailyNoteText, dateIso) }
                                )
                                DayScheduleCard(
                                    appointments = dayAppointments,
                                    lang = lang,
                                    onAddClick = { showNewAppointmentDialog = true },
                                    onToggleComplete = { appt ->
                                        onUpsertAppointment(appt.copy(isCompleted = !appt.isCompleted))
                                    },
                                    onEditClick = { editingAppointment = it },
                                    onSyncClick = onSyncAppointmentToCalendar
                                )
                            }
                        }
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!isFocusWritingMode) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            BooxChip(
                                label = QalamStrings.tabCanvas(lang),
                                selected = activeSubTab == DaySubTab.CANVAS,
                                onClick = { activeSubTab = DaySubTab.CANVAS },
                                modifier = Modifier.weight(1f)
                            )
                            BooxChip(
                                label = QalamStrings.tabNotes(lang),
                                selected = activeSubTab == DaySubTab.NOTES,
                                onClick = {
                                    inkViewRef?.flushPendingSave()
                                    activeSubTab = DaySubTab.NOTES
                                },
                                modifier = Modifier.weight(1f)
                            )
                            BooxChip(
                                label = "${QalamStrings.tabSchedule(lang)} (${dayAppointments.size})",
                                selected = activeSubTab == DaySubTab.SCHEDULE,
                                onClick = {
                                    inkViewRef?.flushPendingSave()
                                    activeSubTab = DaySubTab.SCHEDULE
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    when (if (isFocusWritingMode) DaySubTab.CANVAS else activeSubTab) {
                        DaySubTab.CANVAS -> RenderCanvasWorkspace(showSideToggle = false)
                        DaySubTab.NOTES -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                            ) {
                                DailyTypedNotesCard(
                                    text = dailyNoteText,
                                    lang = lang,
                                    minLines = 12,
                                    onTextChanged = onUpdateDailyNoteText,
                                    onExtractAi = { onExtractFromDailyNotes(dailyNoteText, dateIso) }
                                )
                            }
                        }
                        DaySubTab.SCHEDULE -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                            ) {
                                DayScheduleCard(
                                    appointments = dayAppointments,
                                    lang = lang,
                                    onAddClick = { showNewAppointmentDialog = true },
                                    onToggleComplete = { appt ->
                                        onUpsertAppointment(appt.copy(isCompleted = !appt.isCompleted))
                                    },
                                    onEditClick = { editingAppointment = it },
                                    onSyncClick = onSyncAppointmentToCalendar
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Double Confirmation Step 1 of 2 before Clear
    if (showClearDialogStep1) {
        AlertDialog(
            onDismissRequest = { showClearDialogStep1 = false },
            containerColor = BooxColors.PaperWhite,
            title = { Text(QalamStrings.clearConfirmTitle(lang), fontWeight = FontWeight.Bold) },
            text = { Text(QalamStrings.clearConfirmBody(lang)) },
            confirmButton = {
                BooxPrimaryButton(
                    text = QalamStrings.clearContinueBtn(lang),
                    containerColor = BooxColors.Amber,
                    onClick = {
                        showClearDialogStep1 = false
                        showClearDialogStep2 = true
                    }
                )
            },
            dismissButton = {
                BooxOutlinedButton(
                    text = QalamStrings.cancel(lang),
                    onClick = { showClearDialogStep1 = false }
                )
            }
        )
    }

    // Double Confirmation Step 2 of 2 (Final) before Clear
    if (showClearDialogStep2) {
        AlertDialog(
            onDismissRequest = { showClearDialogStep2 = false },
            containerColor = BooxColors.PaperWhite,
            title = {
                Text(
                    text = QalamStrings.clearFinalTitle(lang),
                    fontWeight = FontWeight.Bold,
                    color = BooxColors.Crimson
                )
            },
            text = { Text(QalamStrings.clearFinalBody(lang), fontWeight = FontWeight.SemiBold) },
            confirmButton = {
                BooxPrimaryButton(
                    text = QalamStrings.clearFinalBtn(lang),
                    containerColor = BooxColors.Crimson,
                    onClick = {
                        showClearDialogStep2 = false
                        inkViewRef?.clearPage()
                    }
                )
            },
            dismissButton = {
                BooxOutlinedButton(
                    text = QalamStrings.cancel(lang),
                    onClick = { showClearDialogStep2 = false }
                )
            }
        )
    }

    if (showDatePickerDialog) {
        QuickDatePickerDialog(
            currentDate = selectedDate,
            settings = settings,
            onDismiss = { showDatePickerDialog = false },
            onSelectDate = { picked ->
                showDatePickerDialog = false
                inkViewRef?.flushPendingSave()
                onSelectDate(picked)
            }
        )
    }

    if (showExternalReaderDialog) {
        ExternalNotesViewerDialog(
            selectedDateIso = dateIso,
            dayNotesZipName = settings.dayNotesSyncZipName.ifBlank { "daynotes-sync.zip" },
            isDayNotesZipLinked = settings.dayNotesSyncZipUri.isNotBlank(),
            dayNotesArchive = dayNotesArchive,
            linkedFolderName = settings.externalNotesFolderName.ifBlank { "External Folder" },
            isFolderLinked = settings.externalNotesTreeUri.isNotBlank(),
            allExternalFiles = externalFolderFiles,
            isScanning = isExternalScanning,
            lang = lang,
            onDismiss = { showExternalReaderDialog = false },
            onPickDayNotesZip = onPickDayNotesZip,
            onPickFolder = onPickExternalFolder,
            onRefreshAll = onRefreshExternalSources,
            onRunOcrOnPng = onRunHandwritingOcr,
            onCopyTextToDailyNote = { importedText ->
                val merged = if (dailyNoteText.isBlank()) importedText else "$dailyNoteText\n\n$importedText"
                onUpdateDailyNoteText(merged)
                onShowMessage(
                    if (lang == AppLanguage.AR) "تم نسخ النص إلى ملاحظات اليوم."
                    else "Copied text into Daily Notes."
                )
            },
            onExtractAppointmentsFromText = onExtractFromDailyNotes
        )
    }

    if (showNewAppointmentDialog) {
        val prefillLoc = pendingLocationForNewAppt
        AppointmentEditorDialog(
            initial = if (!prefillLoc.isNullOrBlank()) {
                Appointment(title = "", dateIso = dateIso, location = prefillLoc)
            } else {
                null
            },
            defaultDateIso = dateIso,
            lang = lang,
            onDismiss = {
                showNewAppointmentDialog = false
                pendingLocationForNewAppt = null
            },
            onSave = {
                showNewAppointmentDialog = false
                pendingLocationForNewAppt = null
                onUpsertAppointment(it)
            }
        )
    }

    editingAppointment?.let { current ->
        AppointmentEditorDialog(
            initial = current,
            defaultDateIso = dateIso,
            lang = lang,
            onDismiss = { editingAppointment = null },
            onSave = {
                editingAppointment = null
                onUpsertAppointment(it)
            },
            onDelete = { id ->
                editingAppointment = null
                onDeleteAppointment(id)
            }
        )
    }

    if (showRolloverDialog) {
        RolloverTasksDialog(
            targetDate = selectedDate,
            unfinishedAppointments = unfinishedAppointments,
            unfinishedBoxes = unfinishedBoxes,
            lang = lang,
            onMoveAppointmentToDate = { appt, d -> onMoveAppointmentToDate(appt, d) },
            onCompleteAppointment = { appt -> onUpsertAppointment(appt.copy(isCompleted = true)) },
            onMoveBoxToDate = { box, d -> onMoveBoxToDate(box, d) },
            onCompleteBox = onCompleteBox,
            onDismiss = { showRolloverDialog = false }
        )
    }

    if (showLinkedNotesDialog) {
        LinkedNotesDialog(
            currentDateIso = dateIso,
            links = dayLinks,
            lang = lang,
            onAddLink = onAddNoteLink,
            onDeleteLink = onDeleteNoteLink,
            onJumpToDate = { d ->
                showLinkedNotesDialog = false
                onSelectDate(d)
            },
            onDismiss = { showLinkedNotesDialog = false }
        )
    }

    // ★ Star Quick Signal Popup — Appointments for today + jump to full Agenda
    if (showAppointmentsPopup) {
        AlertDialog(
            onDismissRequest = { showAppointmentsPopup = false },
            containerColor = BooxColors.PaperWhite,
            title = {
                Text(
                    text = if (lang == AppLanguage.AR) "★ مواعيد اليوم ($dateIso)" else "★ Appointments ($dateIso)",
                    fontWeight = FontWeight.Bold,
                    color = BooxColors.InkBlack
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (dayAppointments.isEmpty() && externalDayEvents.isEmpty()) {
                        Text(
                            text = if (lang == AppLanguage.AR) "لا توجد مواعيد مسجّلة لهذا اليوم." else "No appointments scheduled for today.",
                            color = BooxColors.SlateDark
                        )
                    } else {
                        dayAppointments.forEach { appt ->
                            val timeTxt = formatTimeDisplay(appt.startTime, settings.timeFormat, lang)
                            Text(
                                text = "• ${if (timeTxt.isNotBlank()) "$timeTxt — " else ""}${appt.title}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (appt.isCompleted) BooxColors.SlateDark else BooxColors.InkBlack
                            )
                        }
                        externalDayEvents.forEach { ev ->
                            val timeTxt = if (ev.isAllDay) (if (lang == AppLanguage.AR) "طوال اليوم" else "All day")
                            else formatTimeDisplay(ev.startTime, settings.timeFormat, lang)
                            val src = if (ev.isOutlook) "Outlook" else ev.calendarName.ifBlank { "Calendar" }
                            Text(
                                text = "• [$src] $timeTxt — ${ev.title}",
                                fontSize = 12.sp,
                                color = BooxColors.Forest
                            )
                        }
                    }
                }
            },
            confirmButton = {
                BooxPrimaryButton(
                    text = if (lang == AppLanguage.AR) "إضافة موعد" else "New Event",
                    onClick = {
                        showAppointmentsPopup = false
                        showNewAppointmentDialog = true
                    }
                )
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BooxOutlinedButton(
                        text = if (lang == AppLanguage.AR) "كل المواعيد" else "All Events",
                        onClick = {
                            showAppointmentsPopup = false
                            onOpenAppointmentsTab()
                        }
                    )
                    BooxOutlinedButton(
                        text = if (lang == AppLanguage.AR) "إغلاق" else "Close",
                        onClick = { showAppointmentsPopup = false }
                    )
                }
            }
        )
    }

    // # Hashtag Quick Signal Popup — People related to tasks / appointments
    if (showPeoplePopup) {
        AlertDialog(
            onDismissRequest = { showPeoplePopup = false },
            containerColor = BooxColors.PaperWhite,
            title = {
                Text(
                    text = if (lang == AppLanguage.AR) "# الأشخاص والمتابعات" else "# People & Follow-ups",
                    fontWeight = FontWeight.Bold,
                    color = BooxColors.InkBlack
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (people.isEmpty()) {
                        Text(
                            text = if (lang == AppLanguage.AR) "لا توجد أسماء أشخاص مضافة بعد. افتح تبويب «الأشخاص» لإضافة الأسماء." else "No people added yet. Open the People tab to add contacts.",
                            color = BooxColors.SlateDark
                        )
                    } else {
                        people.forEach { person ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, BooxColors.SlateBorder, RoundedCornerShape(6.dp))
                                    .clickable {
                                        showPeoplePopup = false
                                        val tag = "#${person.name}"
                                        val merged = if (dailyNoteText.isBlank()) tag else "$dailyNoteText\n$tag"
                                        onUpdateDailyNoteText(merged)
                                        onShowQuietHeaderHint(
                                            if (lang == AppLanguage.AR) "✓ تم إدراج $tag في ملاحظات اليوم" else "✓ Inserted $tag into Daily Notes"
                                        )
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "#${person.name}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = BooxColors.Navy
                                    )
                                    if (person.role.isNotBlank()) {
                                        Text(text = person.role, fontSize = 11.sp, color = BooxColors.SlateDark)
                                    }
                                    if (person.followUps.isNotEmpty()) {
                                        Text(
                                            text = "${person.followUps.size} ${if (lang == AppLanguage.AR) "متابعة" else "follow-up(s)"}",
                                            fontSize = 11.sp,
                                            color = BooxColors.Forest
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                BooxPrimaryButton(
                    text = if (lang == AppLanguage.AR) "فتح الأشخاص" else "Open People",
                    onClick = {
                        showPeoplePopup = false
                        onOpenPeopleTab()
                    }
                )
            },
            dismissButton = {
                BooxOutlinedButton(
                    text = if (lang == AppLanguage.AR) "إغلاق" else "Close",
                    onClick = { showPeoplePopup = false }
                )
            }
        )
    }

    // @ Location Quick Signal Popup — Set location for appointment or task
    if (showLocationPopup) {
        AlertDialog(
            onDismissRequest = { showLocationPopup = false },
            containerColor = BooxColors.PaperWhite,
            title = {
                Text(
                    text = if (lang == AppLanguage.AR) "@ موقع الموعد أو المهمة" else "@ Location",
                    fontWeight = FontWeight.Bold,
                    color = BooxColors.InkBlack
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = locationInput,
                        onValueChange = { locationInput = it },
                        singleLine = true,
                        label = {
                            Text(if (lang == AppLanguage.AR) "اسم المكان أو العنوان" else "Place or address")
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    val existingLocations = remember(dayAppointments) {
                        dayAppointments.mapNotNull { it.location?.takeIf { l -> l.isNotBlank() } }.distinct()
                    }
                    if (existingLocations.isNotEmpty()) {
                        Text(
                            text = if (lang == AppLanguage.AR) "مواقع اليوم:" else "Today's locations:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BooxColors.SlateDark
                        )
                        existingLocations.forEach { loc ->
                            Text(
                                text = "• @$loc",
                                fontSize = 12.5.sp,
                                color = BooxColors.Navy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { locationInput = loc }
                                    .padding(vertical = 2.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                BooxPrimaryButton(
                    text = if (lang == AppLanguage.AR) "موعد جديد بالموقع" else "New Event Here",
                    onClick = {
                        val loc = locationInput.trim()
                        showLocationPopup = false
                        pendingLocationForNewAppt = loc
                        showNewAppointmentDialog = true
                    }
                )
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BooxOutlinedButton(
                        text = if (lang == AppLanguage.AR) "إدراج في الملاحظات" else "Insert in Notes",
                        onClick = {
                            val loc = locationInput.trim()
                            showLocationPopup = false
                            if (loc.isNotBlank()) {
                                val tag = "@$loc"
                                val merged = if (dailyNoteText.isBlank()) tag else "$dailyNoteText\n$tag"
                                onUpdateDailyNoteText(merged)
                                onShowQuietHeaderHint(
                                    if (lang == AppLanguage.AR) "✓ تم إدراج $tag في ملاحظات اليوم"
                                    else "✓ Inserted $tag into Daily Notes"
                                )
                            }
                        }
                    )
                    BooxOutlinedButton(
                        text = if (lang == AppLanguage.AR) "إغلاق" else "Close",
                        onClick = { showLocationPopup = false }
                    )
                }
            }
        )
    }
}

@Composable
private fun ColumnScope.IconHandwritingWorkspace(
    dateIso: String,
    pages: List<HandwritingPage>,
    safeIndex: Int,
    currentPage: HandwritingPage?,
    syncReloadToken: Int,
    activeTemplate: PaperTemplate,
    activeTool: PenTool,
    activeInkColor: Int,
    activeHighlighterColor: Int,
    effectiveColorInt: Int,
    effectiveWidthDp: Float,
    widthPreset: StrokeWidthPreset,
    eraserMode: EraserMode,
    eraserWidth: EraserWidthPreset,
    canUndo: Boolean,
    canRedo: Boolean,
    stylusOnly: Boolean,
    isOverlayPaused: Boolean,
    showPenMenu: Boolean,
    showQalamMenu: Boolean,
    showHighlighterMenu: Boolean,
    showEraserMenu: Boolean,
    showPaperMenu: Boolean,
    lang: AppLanguage,
    showSidePanelToggle: Boolean,
    isSidePanelVisible: Boolean,
    isFocusWritingMode: Boolean,
    onToggleSidePanel: () -> Unit,
    onToggleFocusWritingMode: () -> Unit,
    onPenIconClick: () -> Unit,
    onQalamIconClick: () -> Unit,
    onHighlighterIconClick: () -> Unit,
    onEraserIconClick: () -> Unit,
    onDismissMenus: () -> Unit,
    onSelectInkColor: (Int) -> Unit,
    onSelectHighlighterColor: (Int) -> Unit,
    onSelectWidth: (StrokeWidthPreset) -> Unit,
    onSelectEraserMode: (EraserMode) -> Unit,
    onSelectEraserWidth: (EraserWidthPreset) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onRequestClear: () -> Unit,
    onRefreshEInk: () -> Unit,
    onOpenPaperMenu: () -> Unit,
    onSelectTemplate: (PaperTemplate) -> Unit,
    onToggleStylusOnly: (Boolean) -> Unit,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onAddPage: () -> Unit,
    onDeleteCurrentPage: () -> Unit,
    onRunOcr: () -> Unit,
    onBindView: (BooxInkView) -> Unit
) {
    val isRtl = lang == AppLanguage.AR

    // Single-Row Crisp E-Ink Icon Toolbar (Pen / Qalam / Highlighter / Eraser popups + All Icon Commands!)
    BooxCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 5.dp),
        borderColor = BooxColors.SlateBorder
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // 1. PEN Icon + Popup (Stroke Width + 6 Ink Colors)
            Box {
                ToolIconButton(
                    icon = com.qalam.booxplanner.ui.components.QalamToolIcons.BallpointPen,
                    contentDesc = QalamStrings.toolName(PenTool.PEN, lang),
                    selected = activeTool == PenTool.PEN,
                    swatchColor = Color(activeInkColor),
                    showDropIndicator = activeTool == PenTool.PEN,
                    onClick = onPenIconClick
                )
                PenOptionsDropdown(
                    expanded = showPenMenu,
                    title = if (lang == AppLanguage.AR) "خيارات القلم" else "Pen Options",
                    selectedWidth = widthPreset,
                    selectedColor = activeInkColor,
                    palette = BooxColors.InkPalette,
                    lang = lang,
                    onDismiss = onDismissMenus,
                    onSelectWidth = onSelectWidth,
                    onSelectColor = onSelectInkColor
                )
            }

            // 2. HIGHLIGHTER Icon + Popup (Width + 4 Kaleido 3 Colors)
            Box {
                ToolIconButton(
                    icon = Icons.Default.BorderColor,
                    contentDesc = QalamStrings.toolName(PenTool.HIGHLIGHTER, lang),
                    selected = activeTool == PenTool.HIGHLIGHTER,
                    swatchColor = Color(activeHighlighterColor),
                    showDropIndicator = activeTool == PenTool.HIGHLIGHTER,
                    onClick = onHighlighterIconClick
                )
                PenOptionsDropdown(
                    expanded = showHighlighterMenu,
                    title = if (lang == AppLanguage.AR) "خيارات التظليل" else "Highlighter Options",
                    selectedWidth = widthPreset,
                    selectedColor = activeHighlighterColor,
                    palette = BooxColors.HighlighterPalette,
                    lang = lang,
                    onDismiss = onDismissMenus,
                    onSelectWidth = onSelectWidth,
                    onSelectColor = onSelectHighlighterColor
                )
            }

            // 4. ERASER Icon + Popup (Regular / Stroke / Selection Lasso + Eraser Width)
            Box {
                val eraserIcon = when (eraserMode) {
                    EraserMode.REGULAR -> Icons.Default.AutoFixNormal
                    EraserMode.STROKE -> Icons.Default.LinearScale
                    EraserMode.SELECTION -> Icons.Default.CropFree
                }
                ToolIconButton(
                    icon = eraserIcon,
                    contentDesc = QalamStrings.toolName(PenTool.ERASER, lang),
                    selected = activeTool == PenTool.ERASER,
                    activeBg = BooxColors.Crimson,
                    showDropIndicator = activeTool == PenTool.ERASER,
                    onClick = onEraserIconClick
                )
                EraserOptionsDropdown(
                    expanded = showEraserMenu,
                    selectedMode = eraserMode,
                    selectedWidth = eraserWidth,
                    lang = lang,
                    onDismiss = onDismissMenus,
                    onSelectMode = {
                        onSelectEraserMode(it)
                    },
                    onSelectWidth = {
                        onSelectEraserWidth(it)
                    }
                )
            }

            ToolbarDivider()

            // 5. Undo / Redo / Clear (Double Confirm!) / E-Ink Clean Refresh
            ToolbarIconAction(
                icon = Icons.AutoMirrored.Filled.Undo,
                contentDesc = QalamStrings.undo(lang),
                enabled = canUndo,
                onClick = onUndo
            )
            ToolbarIconAction(
                icon = Icons.AutoMirrored.Filled.Redo,
                contentDesc = QalamStrings.redo(lang),
                enabled = canRedo,
                onClick = onRedo
            )
            ToolbarIconAction(
                icon = Icons.Default.DeleteSweep,
                contentDesc = QalamStrings.clear(lang),
                tint = BooxColors.Crimson,
                borderColor = BooxColors.Crimson,
                onClick = onRequestClear
            )
            ToolbarIconAction(
                icon = Icons.Default.Refresh,
                contentDesc = if (lang == AppLanguage.AR) "إنعاش الشاشة" else "Refresh E-Ink",
                onClick = onRefreshEInk
            )

            ToolbarDivider()

            // 6. Paper Template Icon + Active Template Name Popup
            Box {
                Row(
                    modifier = Modifier
                        .height(38.dp)
                        .background(BooxColors.PaperWhite, RoundedCornerShape(6.dp))
                        .border(1.25.dp, BooxColors.Navy, RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenPaperMenu)
                        .padding(horizontal = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.GridOn,
                        contentDescription = QalamStrings.paperButtonLabel(activeTemplate, lang),
                        tint = BooxColors.Navy,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = QalamStrings.templateName(activeTemplate, lang),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = BooxColors.Navy,
                        maxLines = 1
                    )
                }
                DropdownMenu(
                    expanded = showPaperMenu,
                    onDismissRequest = onDismissMenus,
                    modifier = Modifier.background(BooxColors.PaperWhite)
                ) {
                    PaperTemplate.entries.forEach { tpl ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = QalamStrings.templateName(tpl, lang),
                                    fontWeight = if (tpl == activeTemplate) FontWeight.Bold else FontWeight.Normal,
                                    color = if (tpl == activeTemplate) BooxColors.Navy else BooxColors.InkBlack
                                )
                            },
                            onClick = { onSelectTemplate(tpl) }
                        )
                    }
                }
            }

            // 7. Stylus-Only Palm Rejection Icon Toggle (Monochrome Ink Black when ON — no harsh green!)
            ToolIconButton(
                icon = Icons.Default.PanTool,
                contentDesc = QalamStrings.stylusOnly(lang),
                selected = stylusOnly,
                activeBg = BooxColors.InkBlack,
                onClick = { onToggleStylusOnly(!stylusOnly) }
            )

            ToolbarDivider()

            // 8. Multi-Page Controls (Compact Icon Style)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .height(38.dp)
                    .border(1.25.dp, BooxColors.SlateBorder, RoundedCornerShape(6.dp))
                    .padding(horizontal = 2.dp)
            ) {
                IconButton(onClick = onPrevPage, enabled = safeIndex > 0, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Prev page", modifier = Modifier.size(18.dp))
                }
                Text(
                    text = "${safeIndex + 1}/${pages.size.coerceAtLeast(1)}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = BooxColors.InkBlack
                )
                IconButton(onClick = onNextPage, enabled = safeIndex < pages.lastIndex, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next page", modifier = Modifier.size(18.dp))
                }
            }
            ToolbarIconAction(
                icon = Icons.Default.Add,
                contentDesc = QalamStrings.addPage(lang),
                onClick = onAddPage
            )
            if (pages.size > 1) {
                ToolbarIconAction(
                    icon = Icons.Default.DeleteOutline,
                    contentDesc = QalamStrings.deletePage(lang),
                    tint = BooxColors.Crimson,
                    onClick = onDeleteCurrentPage
                )
            }

            ToolbarDivider()

            // 9. AI OCR Icon
            ToolIconButton(
                icon = Icons.Default.AutoAwesome,
                contentDesc = QalamStrings.ocrHandwriting(lang),
                selected = true,
                activeBg = BooxColors.Navy,
                onClick = onRunOcr
            )

            // 10. Notes / Schedule Side Panel Icon (Landscape)
            if (showSidePanelToggle) {
                ToolIconButton(
                    icon = Icons.Default.Description,
                    contentDesc = QalamStrings.notesAndScheduleToggle(isSidePanelVisible, lang),
                    selected = isSidePanelVisible,
                    activeBg = BooxColors.InkBlack,
                    onClick = onToggleSidePanel
                )
            }

            // 11. Fullscreen / Wide Writing Mode Icon
            ToolIconButton(
                icon = if (isFocusWritingMode) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                contentDesc = QalamStrings.focusWritingMode(isFocusWritingMode, lang),
                selected = isFocusWritingMode,
                activeBg = BooxColors.Navy,
                onClick = onToggleFocusWritingMode
            )
        }
    }

    // Native High-Speed BOOX Handwriting View (Edge-to-Edge, Zero SurfaceView Tearing!)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .border(1.5.dp, BooxColors.BorderStrong)
            .background(BooxColors.PaperWhite)
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                BooxInkView(ctx).also { view -> onBindView(view) }
            },
            update = { view ->
                onBindView(view)
                view.configureTool(
                    tool = activeTool,
                    colorInt = effectiveColorInt,
                    widthDp = effectiveWidthDp,
                    eraserMode = eraserMode,
                    eraserWidthDp = eraserWidth.widthDp
                )
                view.setStylusOnly(stylusOnly)
                view.setRtlLayout(isRtl)
                view.setOverlayPaused(isOverlayPaused)
                val verifiedPage = currentPage?.takeIf { it.dateIso == dateIso }
                if (verifiedPage != null) {
                    val verifiedPageKey = "${verifiedPage.dateIso}|${verifiedPage.pageIndex}"
                    view.loadPage(verifiedPageKey, verifiedPage.template, verifiedPage.strokes, syncReloadToken)
                    if (view.getPaperTemplate() != activeTemplate) {
                        view.setPaperTemplate(activeTemplate, triggerSave = false)
                    }
                }
            }
        )
    }
}

@Composable
private fun ToolIconButton(
    icon: ImageVector,
    contentDesc: String,
    selected: Boolean,
    activeBg: Color = BooxColors.InkBlack,
    swatchColor: Color? = null,
    showDropIndicator: Boolean = false,
    onClick: () -> Unit
) {
    val bg = if (selected) activeBg else BooxColors.PaperWhite
    val tint = if (selected) BooxColors.PaperWhite else BooxColors.InkBlack
    val border = if (selected) activeBg else BooxColors.SlateBorder

    Box(
        modifier = Modifier
            .size(width = if (showDropIndicator) 44.dp else 38.dp, height = 38.dp)
            .background(bg, RoundedCornerShape(6.dp))
            .border(1.25.dp, border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDesc,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
                if (showDropIndicator) {
                    Text(
                        text = "▾",
                        color = tint,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (swatchColor != null) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .width(20.dp)
                        .height(3.5.dp)
                        .background(
                            if (selected && swatchColor == Color(0xFF000000.toInt())) BooxColors.PaperWhite else swatchColor,
                            RoundedCornerShape(2.dp)
                        )
                )
            }
        }
    }
}

@Composable
private fun ToolbarIconAction(
    icon: ImageVector,
    contentDesc: String,
    enabled: Boolean = true,
    tint: Color = BooxColors.InkBlack,
    borderColor: Color = BooxColors.SlateBorder,
    onClick: () -> Unit
) {
    val actualTint = if (enabled) tint else BooxColors.SlateBorder
    Box(
        modifier = Modifier
            .size(38.dp)
            .background(BooxColors.PaperWhite, RoundedCornerShape(6.dp))
            .border(1.25.dp, if (enabled) borderColor else BooxColors.SubtleTint, RoundedCornerShape(6.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDesc,
            tint = actualTint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ToolbarDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(26.dp)
            .background(BooxColors.SlateBorder)
    )
}

@Composable
private fun PenOptionsDropdown(
    expanded: Boolean,
    title: String,
    selectedWidth: StrokeWidthPreset,
    selectedColor: Int,
    palette: List<Pair<String, Int>>,
    lang: AppLanguage,
    onDismiss: () -> Unit,
    onSelectWidth: (StrokeWidthPreset) -> Unit,
    onSelectColor: (Int) -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier
            .background(BooxColors.PaperWhite)
            .border(1.5.dp, BooxColors.BorderStrong, RoundedCornerShape(6.dp))
            .padding(10.dp)
    ) {
        Text(
            text = title,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = BooxColors.InkBlack
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (lang == AppLanguage.AR) "عرض الخط" else "Stroke Width",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = BooxColors.SlateDark
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StrokeWidthPreset.entries.forEach { preset ->
                val isSel = preset == selectedWidth
                val barThickness: Dp = when (preset) {
                    StrokeWidthPreset.EXTRA_FINE -> 1.5.dp
                    StrokeWidthPreset.FINE -> 2.5.dp
                    StrokeWidthPreset.MEDIUM -> 4.dp
                    StrokeWidthPreset.THICK -> 6.dp
                    StrokeWidthPreset.EXTRA_THICK -> 8.5.dp
                }
                Column(
                    modifier = Modifier
                        .width(46.dp)
                        .background(if (isSel) BooxColors.InkBlack else BooxColors.PaperWhite, RoundedCornerShape(6.dp))
                        .border(1.25.dp, if (isSel) BooxColors.InkBlack else BooxColors.SlateBorder, RoundedCornerShape(6.dp))
                        .clickable { onSelectWidth(preset) }
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(26.dp)
                            .height(barThickness)
                            .background(if (isSel) BooxColors.PaperWhite else BooxColors.InkBlack, RoundedCornerShape(2.dp))
                    )
                    Text(
                        text = QalamStrings.strokeWidthLabel(preset, lang),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isSel) BooxColors.PaperWhite else BooxColors.InkBlack,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = BooxColors.SlateBorder)
        Spacer(Modifier.height(8.dp))

        Text(
            text = if (lang == AppLanguage.AR) "الألوان" else "Colors",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = BooxColors.SlateDark
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            palette.forEach { (_, hex) ->
                ColorDot(
                    colorInt = hex,
                    selected = selectedColor == hex,
                    onClick = { onSelectColor(hex) }
                )
            }
        }
    }
}

@Composable
private fun EraserOptionsDropdown(
    expanded: Boolean,
    selectedMode: EraserMode,
    selectedWidth: EraserWidthPreset,
    lang: AppLanguage,
    onDismiss: () -> Unit,
    onSelectMode: (EraserMode) -> Unit,
    onSelectWidth: (EraserWidthPreset) -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier
            .background(BooxColors.PaperWhite)
            .border(1.5.dp, BooxColors.BorderStrong, RoundedCornerShape(6.dp))
            .padding(10.dp)
    ) {
        Text(
            text = if (lang == AppLanguage.AR) "خيارات الممحاة" else "Eraser Options",
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = BooxColors.Crimson
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (lang == AppLanguage.AR) "طريقة المسح" else "Eraser Mode",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = BooxColors.SlateDark
        )
        Spacer(Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            EraserMode.entries.forEach { mode ->
                val isSel = mode == selectedMode
                val icon = when (mode) {
                    EraserMode.REGULAR -> Icons.Default.AutoFixNormal
                    EraserMode.STROKE -> Icons.Default.LinearScale
                    EraserMode.SELECTION -> Icons.Default.CropFree
                }
                Row(
                    modifier = Modifier
                        .width(230.dp)
                        .background(if (isSel) BooxColors.Crimson else BooxColors.PaperWhite, RoundedCornerShape(6.dp))
                        .border(1.25.dp, if (isSel) BooxColors.Crimson else BooxColors.SlateBorder, RoundedCornerShape(6.dp))
                        .clickable { onSelectMode(mode) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isSel) BooxColors.PaperWhite else BooxColors.InkBlack,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = QalamStrings.eraserModeLabel(mode, lang),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isSel) BooxColors.PaperWhite else BooxColors.InkBlack
                    )
                }
            }
        }

        if (selectedMode != EraserMode.SELECTION) {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = BooxColors.SlateBorder)
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (lang == AppLanguage.AR) "عرض خط الممحاة" else "Eraser Width",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = BooxColors.SlateDark
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EraserWidthPreset.entries.forEach { preset ->
                    val isSel = preset == selectedWidth
                    val circleSize = when (preset) {
                        EraserWidthPreset.SMALL -> 10.dp
                        EraserWidthPreset.MEDIUM -> 16.dp
                        EraserWidthPreset.LARGE -> 22.dp
                    }
                    Column(
                        modifier = Modifier
                            .width(70.dp)
                            .background(if (isSel) BooxColors.InkBlack else BooxColors.PaperWhite, RoundedCornerShape(6.dp))
                            .border(1.25.dp, if (isSel) BooxColors.InkBlack else BooxColors.SlateBorder, RoundedCornerShape(6.dp))
                            .clickable { onSelectWidth(preset) }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(circleSize)
                                .border(1.5.dp, if (isSel) BooxColors.PaperWhite else BooxColors.InkBlack, CircleShape)
                        )
                        Text(
                            text = QalamStrings.eraserWidthLabel(preset, lang),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSel) BooxColors.PaperWhite else BooxColors.InkBlack
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickDatePickerDialog(
    currentDate: LocalDate,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onSelectDate: (LocalDate) -> Unit
) {
    val lang = settings.language
    var displayedMonth by remember(currentDate) { mutableStateOf(YearMonth.from(currentDate)) }
    val orderedWeekdays = remember(settings.weekStartDay) {
        HijriCalendar.orderedDaysOfWeek(settings.weekStartDay)
    }
    val today = LocalDate.now()
    val firstDowIdx = orderedWeekdays.indexOf(displayedMonth.atDay(1).dayOfWeek).coerceAtLeast(0)
    val daysInMonth = displayedMonth.lengthOfMonth()
    val rows = (firstDowIdx + daysInMonth + 6) / 7

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BooxColors.PaperWhite,
        shape = RoundedCornerShape(8.dp),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { displayedMonth = displayedMonth.minusMonths(1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Prev month")
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${HijriCalendar.gregorianMonthName(displayedMonth.monthValue, lang)} ${displayedMonth.year}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = BooxColors.InkBlack
                    )
                    Text(
                        text = HijriCalendar.formatHijriSpanForMonth(displayedMonth.year, displayedMonth.monthValue, settings.hijriOffsetDays, lang),
                        fontSize = 12.sp,
                        color = BooxColors.Navy
                    )
                }
                IconButton(onClick = { displayedMonth = displayedMonth.plusMonths(1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    orderedWeekdays.forEach { dow ->
                        Text(
                            text = HijriCalendar.dayOfWeekShort(dow, lang),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (HijriCalendar.isJordanWeekend(dow)) BooxColors.Navy else BooxColors.SlateDark,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                for (r in 0 until rows) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        for (c in 0 until 7) {
                            val dNum = r * 7 + c - firstDowIdx + 1
                            if (dNum < 1 || dNum > daysInMonth) {
                                Spacer(Modifier.weight(1f))
                            } else {
                                val d = displayedMonth.atDay(dNum)
                                val isSel = d == currentDate
                                val isToday = d == today
                                val h = HijriCalendar.fromGregorian(d, settings.hijriOffsetDays)
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .background(
                                            when {
                                                isSel -> BooxColors.InkBlack
                                                HijriCalendar.isJordanWeekend(d) -> BooxColors.WeekendTint
                                                else -> BooxColors.PaperWhite
                                            },
                                            RoundedCornerShape(4.dp)
                                        )
                                        .border(
                                            if (isToday || isSel) 1.5.dp else 1.dp,
                                            if (isToday) BooxColors.Crimson else BooxColors.SlateBorder,
                                            RoundedCornerShape(4.dp)
                                        )
                                        .clickable { onSelectDate(d) }
                                        .padding(vertical = 5.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "$dNum",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSel) BooxColors.PaperWhite else if (isToday) BooxColors.Crimson else BooxColors.InkBlack
                                    )
                                    Text(
                                        text = "${h.day}",
                                        fontSize = 9.sp,
                                        color = if (isSel) BooxColors.PaperWhite else BooxColors.Navy
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            BooxPrimaryButton(
                text = QalamStrings.today(lang),
                onClick = { onSelectDate(LocalDate.now()) }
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

@Composable
private fun ColorDot(
    colorInt: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val outerBorder = if (selected) 2.5.dp else 1.dp
    val borderColor = if (selected) BooxColors.InkBlack else BooxColors.SlateBorder
    Box(
        modifier = Modifier
            .size(32.dp)
            .border(outerBorder, borderColor, CircleShape)
            .padding(3.dp)
            .background(Color(colorInt), CircleShape)
            .clickable(onClick = onClick)
    )
}

@Composable
private fun DailyTypedNotesCard(
    text: String,
    lang: AppLanguage,
    minLines: Int = 6,
    onTextChanged: (String) -> Unit,
    onExtractAi: () -> Unit
) {
    BooxCard(modifier = Modifier.fillMaxWidth(), borderColor = BooxColors.BorderStrong) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = QalamStrings.dailyNotesTitle(lang),
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = BooxColors.InkBlack
            )
            BooxOutlinedButton(
                text = QalamStrings.extractFromNotes(lang),
                borderColor = BooxColors.Navy,
                textColor = BooxColors.Navy,
                enabled = text.isNotBlank(),
                onClick = onExtractAi
            )
        }
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = text,
            onValueChange = onTextChanged,
            placeholder = { Text(QalamStrings.dailyNotesHint(lang), fontSize = 13.sp) },
            minLines = minLines,
            maxLines = 18,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun DayScheduleCard(
    appointments: List<Appointment>,
    lang: AppLanguage,
    onAddClick: () -> Unit,
    onToggleComplete: (Appointment) -> Unit,
    onEditClick: (Appointment) -> Unit,
    onSyncClick: (Appointment) -> Unit
) {
    BooxCard(modifier = Modifier.fillMaxWidth(), borderColor = BooxColors.BorderStrong) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = QalamStrings.dayScheduleTitle(lang),
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = BooxColors.InkBlack
            )
            BooxPrimaryButton(
                text = QalamStrings.addAppointment(lang),
                onClick = onAddClick
            )
        }
        Spacer(Modifier.height(8.dp))
        if (appointments.isEmpty()) {
            Text(
                text = QalamStrings.noAppointmentsDay(lang),
                fontSize = 13.sp,
                color = BooxColors.SlateDark
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                appointments.forEach { appt ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, BooxColors.SlateBorder, RoundedCornerShape(6.dp))
                            .clickable { onEditClick(appt) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = appt.isCompleted,
                            onCheckedChange = { onToggleComplete(appt) },
                            colors = CheckboxDefaults.colors(checkedColor = BooxColors.InkBlack)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = appt.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = if (appt.isCompleted) BooxColors.SlateBorder else BooxColors.InkBlack,
                                textDecoration = if (appt.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                            )
                            val subtitle = listOfNotNull(
                                appt.startTime?.let { st -> if (appt.endTime != null) "$st–${appt.endTime}" else st },
                                appt.location,
                                appt.reminderMinutesBefore?.let { "⏰ ${it}m" }
                            ).joinToString(" • ")
                            if (subtitle.isNotBlank()) {
                                Text(text = subtitle, fontSize = 12.sp, color = BooxColors.SlateDark)
                            }
                        }
                        BooxOutlinedButton(
                            text = if (appt.calendarEventId != null) QalamStrings.syncedBadge(lang) else QalamStrings.syncToCalendar(lang),
                            borderColor = if (appt.calendarEventId != null) BooxColors.Forest else BooxColors.Navy,
                            textColor = if (appt.calendarEventId != null) BooxColors.Forest else BooxColors.Navy,
                            onClick = { onSyncClick(appt) }
                        )
                    }
                }
            }
        }
    }
}
