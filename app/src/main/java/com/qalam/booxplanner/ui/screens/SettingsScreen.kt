package com.qalam.booxplanner.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qalam.booxplanner.BuildConfig
import com.qalam.booxplanner.date.HijriCalendar
import com.qalam.booxplanner.date.JordanHolidays
import com.qalam.booxplanner.model.AppLanguage
import com.qalam.booxplanner.model.AppSettings
import com.qalam.booxplanner.model.DeviceCalendarInfo
import com.qalam.booxplanner.model.PaperTemplate
import com.qalam.booxplanner.model.WeekStartDay
import com.qalam.booxplanner.ui.components.BooxCard
import com.qalam.booxplanner.ui.components.BooxChip
import com.qalam.booxplanner.ui.components.BooxOutlinedButton
import com.qalam.booxplanner.ui.components.BooxPrimaryButton
import com.qalam.booxplanner.ui.i18n.QalamStrings
import com.qalam.booxplanner.ui.theme.BooxColors
import com.qalam.booxplanner.update.UpdateReleaseInfo
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    hasCalendarPermission: Boolean,
    deviceCalendars: List<DeviceCalendarInfo>,
    geminiTestStatus: String?,
    updateStatusMessage: String?,
    availableUpdate: UpdateReleaseInfo?,
    updateDownloadProgress: Int?,
    onUpdateSettings: (AppSettings) -> Unit,
    onTestGemini: (apiKey: String, model: String) -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onRefreshDeviceCalendars: () -> Unit,
    onCheckOnlineUpdate: (url: String) -> Unit,
    onDownloadAndInstallUpdate: (UpdateReleaseInfo) -> Unit,
    onPickLocalApkUpdate: () -> Unit,
    dayNotesDayCount: Int = 0,
    externalFolderFileCount: Int = 0,
    onPickDayNotesZip: () -> Unit = {},
    onUnlinkDayNotesZip: () -> Unit = {},
    onPickExternalFolder: () -> Unit = {},
    onUnlinkExternalFolder: () -> Unit = {},
    onRefreshExternalSources: () -> Unit = {},
    onForceReimportDayNotes: () -> Unit = {}
) {
    val lang = settings.language
    var apiKeyDraft by remember(settings.geminiApiKey) { mutableStateOf(settings.geminiApiKey) }
    var modelDraft by remember(settings.geminiModel) { mutableStateOf(settings.geminiModel) }
    var updateUrlDraft by remember(settings.updateFeedUrl) { mutableStateOf(settings.updateFeedUrl) }
    var showApiKey by remember { mutableStateOf(false) }

    val modelPresets = listOf("gemini-3.8-flash", "gemini-3.5-flash-lite", "gemini-4-hydrogen", "gemini-2.5-flash")
    val today = LocalDate.now()
    val previewHolidays = remember(today.year, settings.hijriOffsetDays) {
        JordanHolidays.forYear(today.year, settings.hijriOffsetDays)
            .filter { it.id.contains("ramadan_start") || it.id.contains("eid_fitr_1") || it.id.contains("eid_adha_1") }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BooxColors.PaperWhite)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Language & Direction
        BooxCard(modifier = Modifier.fillMaxWidth()) {
            Text(QalamStrings.languageSection(lang), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BooxChip(
                    label = "English (LTR)",
                    selected = settings.language == AppLanguage.EN,
                    onClick = { onUpdateSettings(settings.copy(language = AppLanguage.EN)) }
                )
                BooxChip(
                    label = "العربية (RTL)",
                    selected = settings.language == AppLanguage.AR,
                    onClick = { onUpdateSettings(settings.copy(language = AppLanguage.AR)) }
                )
            }
        }

        // 2. Hijri Moon-Sighting Offset (-2 to +2 days) with Live Preview
        BooxCard(modifier = Modifier.fillMaxWidth()) {
            Text(QalamStrings.hijriOffsetSection(lang), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(Modifier.height(4.dp))
            Text(QalamStrings.hijriOffsetDesc(lang), fontSize = 12.sp, color = BooxColors.SlateDark)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (-2..2).forEach { offset ->
                    val label = if (offset > 0) "+$offset" else "$offset"
                    BooxChip(
                        label = label,
                        selected = settings.hijriOffsetDays == offset,
                        onClick = { onUpdateSettings(settings.copy(hijriOffsetDays = offset)) },
                        accentColor = BooxColors.Navy
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BooxColors.SubtleTint, RoundedCornerShape(6.dp))
                    .border(1.dp, BooxColors.Navy, RoundedCornerShape(6.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "${QalamStrings.livePreview(lang)}:",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = BooxColors.Navy
                )
                val arrow = if (lang == AppLanguage.AR) "←" else "→"
                Text(
                    text = "${HijriCalendar.formatGregorianFull(today, lang)}  $arrow  ${HijriCalendar.formatHijriFull(today, settings.hijriOffsetDays, lang)}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = BooxColors.InkBlack
                )
                previewHolidays.forEach { h ->
                    Text(
                        text = "• ${h.localizedName(lang)}: ${HijriCalendar.formatGregorianShort(h.date, lang)} (${h.localizedHijriLabel(lang).orEmpty()})",
                        fontSize = 12.sp,
                        color = BooxColors.SlateDark
                    )
                }
            }
        }

        // 3. Week Start Day
        BooxCard(modifier = Modifier.fillMaxWidth()) {
            Text(QalamStrings.weekStartSection(lang), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WeekStartDay.entries.forEach { wsd ->
                    BooxChip(
                        label = QalamStrings.weekStartLabel(wsd, lang),
                        selected = settings.weekStartDay == wsd,
                        onClick = { onUpdateSettings(settings.copy(weekStartDay = wsd)) }
                    )
                }
            }
        }

        // 4. Handwriting Defaults (BOOX)
        BooxCard(modifier = Modifier.fillMaxWidth()) {
            Text(QalamStrings.inkDefaultsSection(lang), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(Modifier.height(8.dp))
            Text(QalamStrings.defaultPaperLabel(lang), fontSize = 13.sp, color = BooxColors.SlateDark)
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PaperTemplate.entries.forEach { tpl ->
                    BooxChip(
                        label = QalamStrings.templateName(tpl, lang),
                        selected = settings.defaultTemplate == tpl,
                        onClick = { onUpdateSettings(settings.copy(defaultTemplate = tpl)) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = settings.stylusOnly,
                    onCheckedChange = { onUpdateSettings(settings.copy(stylusOnly = it)) },
                    colors = CheckboxDefaults.colors(checkedColor = BooxColors.Forest)
                )
                Text(QalamStrings.stylusOnly(lang), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = settings.hideBottomSystemNavBar,
                    onCheckedChange = { onUpdateSettings(settings.copy(hideBottomSystemNavBar = it)) },
                    colors = CheckboxDefaults.colors(checkedColor = BooxColors.Navy)
                )
                Text(
                    text = if (lang == AppLanguage.AR)
                        "إخفاء شريط التنقل والإيماءات السفلي للنظام (لمنع الخروج بالخطأ أثناء الكتابة)"
                    else
                        "Hide bottom system navigation/gesture bar (prevents accidental exit while writing)",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = settings.autoReturnToPenAfterErase,
                    onCheckedChange = { onUpdateSettings(settings.copy(autoReturnToPenAfterErase = it)) },
                    colors = CheckboxDefaults.colors(checkedColor = BooxColors.Navy)
                )
                Text(
                    text = if (lang == AppLanguage.AR) "العودة التلقائية للقلم بعد المسح" else "Auto-return to pen after erasing",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = settings.scribbleToEraseEnabled,
                    onCheckedChange = { onUpdateSettings(settings.copy(scribbleToEraseEnabled = it)) },
                    colors = CheckboxDefaults.colors(checkedColor = BooxColors.Navy)
                )
                Text(
                    text = if (lang == AppLanguage.AR) "المسح التلقائي بالشخبطة المتعرجة فوق الخط" else "Scribble-to-erase zigzag gesture",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = if (lang == AppLanguage.AR) "وظيفة زر الممحاة الجانبي للقلم" else "Stylus Side/Eraser Button Action",
                fontSize = 13.sp,
                color = BooxColors.SlateDark
            )
            Spacer(Modifier.height(4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                com.qalam.booxplanner.model.EraserButtonAction.entries.forEach { action ->
                    val label = when (action) {
                        com.qalam.booxplanner.model.EraserButtonAction.REGULAR -> if (lang == AppLanguage.AR) "ممحاة عادية" else "Regular Eraser"
                        com.qalam.booxplanner.model.EraserButtonAction.STROKE -> if (lang == AppLanguage.AR) "مسح الخط كامل" else "Stroke Eraser"
                        com.qalam.booxplanner.model.EraserButtonAction.SELECTION -> if (lang == AppLanguage.AR) "لاوسو تحديد" else "Lasso Select"
                        com.qalam.booxplanner.model.EraserButtonAction.HIGHLIGHTER -> if (lang == AppLanguage.AR) "تظليل" else "Highlighter"
                    }
                    BooxChip(
                        label = label,
                        selected = settings.eraserButtonAction == action,
                        onClick = { onUpdateSettings(settings.copy(eraserButtonAction = action)) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = if (lang == AppLanguage.AR) "حساسية ضغط القلم" else "Pen Pressure Sensitivity",
                fontSize = 13.sp,
                color = BooxColors.SlateDark
            )
            Spacer(Modifier.height(4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    0.7f to (if (lang == AppLanguage.AR) "خفيف (0.7×)" else "Light (0.7×)"),
                    1.0f to (if (lang == AppLanguage.AR) "متوسط (1.0×)" else "Normal (1.0×)"),
                    1.4f to (if (lang == AppLanguage.AR) "قوي (1.4×)" else "Firm (1.4×)")
                ).forEach { (valF, label) ->
                    BooxChip(
                        label = label,
                        selected = kotlin.math.abs(settings.pressureSensitivity - valF) < 0.05f,
                        onClick = { onUpdateSettings(settings.copy(pressureSensitivity = valF)) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = if (lang == AppLanguage.AR) "تنسيق الوقت" else "Time Format",
                fontSize = 13.sp,
                color = BooxColors.SlateDark
            )
            Spacer(Modifier.height(4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BooxChip(
                    label = if (lang == AppLanguage.AR) "12 ساعة (ص / م)" else "12-hour (AM/PM)",
                    selected = settings.timeFormat == com.qalam.booxplanner.model.TimeFormatMode.HOUR_12,
                    onClick = { onUpdateSettings(settings.copy(timeFormat = com.qalam.booxplanner.model.TimeFormatMode.HOUR_12)) }
                )
                BooxChip(
                    label = if (lang == AppLanguage.AR) "24 ساعة" else "24-hour",
                    selected = settings.timeFormat == com.qalam.booxplanner.model.TimeFormatMode.HOUR_24,
                    onClick = { onUpdateSettings(settings.copy(timeFormat = com.qalam.booxplanner.model.TimeFormatMode.HOUR_24)) }
                )
            }
        }

        // 5. Gemini AI Settings (Local API Key + Model)
        BooxCard(modifier = Modifier.fillMaxWidth()) {
            Text(QalamStrings.geminiSection(lang), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(Modifier.height(4.dp))
            Text(QalamStrings.geminiOfflineNote(lang), fontSize = 12.sp, color = BooxColors.SlateDark)
            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = apiKeyDraft,
                onValueChange = { apiKeyDraft = it },
                label = { Text(QalamStrings.apiKeyLabel(lang)) },
                singleLine = true,
                visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BooxOutlinedButton(
                    text = if (showApiKey) (if (lang == AppLanguage.AR) "إخفاء المفتاح" else "Hide Key") else (if (lang == AppLanguage.AR) "إظهار المفتاح" else "Show Key"),
                    onClick = { showApiKey = !showApiKey }
                )
                BooxPrimaryButton(
                    text = QalamStrings.save(lang),
                    onClick = {
                        onUpdateSettings(
                            settings.copy(
                                geminiApiKey = apiKeyDraft.trim(),
                                geminiModel = modelDraft.trim().ifBlank { "gemini-3.8-flash" }
                            )
                        )
                    }
                )
                BooxOutlinedButton(
                    text = QalamStrings.testGeminiBtn(lang),
                    borderColor = BooxColors.Navy,
                    textColor = BooxColors.Navy,
                    enabled = apiKeyDraft.isNotBlank(),
                    onClick = {
                        onUpdateSettings(
                            settings.copy(
                                geminiApiKey = apiKeyDraft.trim(),
                                geminiModel = modelDraft.trim().ifBlank { "gemini-3.8-flash" }
                            )
                        )
                        onTestGemini(apiKeyDraft.trim(), modelDraft.trim().ifBlank { "gemini-3.8-flash" })
                    }
                )
            }

            if (!geminiTestStatus.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = geminiTestStatus,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (geminiTestStatus.startsWith("✓")) BooxColors.Forest else BooxColors.Crimson
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(QalamStrings.modelLabel(lang), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                modelPresets.forEach { preset ->
                    BooxChip(
                        label = preset,
                        selected = modelDraft == preset,
                        onClick = {
                            modelDraft = preset
                            onUpdateSettings(settings.copy(geminiModel = preset))
                        },
                        accentColor = BooxColors.Navy
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = modelDraft,
                onValueChange = { modelDraft = it },
                label = { Text(if (lang == AppLanguage.AR) "اسم نموذج مخصص" else "Custom Model ID") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // 6. Android / BOOX Calendar Sync
        BooxCard(modifier = Modifier.fillMaxWidth()) {
            Text(QalamStrings.calendarSyncSection(lang), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(Modifier.height(8.dp))
            if (!hasCalendarPermission) {
                BooxPrimaryButton(
                    text = QalamStrings.grantCalendarPerm(lang),
                    containerColor = BooxColors.Navy,
                    onClick = onRequestCalendarPermission
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Checkbox(
                        checked = settings.autoSyncCalendar,
                        onCheckedChange = { onUpdateSettings(settings.copy(autoSyncCalendar = it)) },
                        colors = CheckboxDefaults.colors(checkedColor = BooxColors.Navy)
                    )
                    Text(QalamStrings.autoSyncToggle(lang), fontSize = 14.sp, modifier = Modifier.weight(1f))
                    BooxOutlinedButton(
                        text = if (lang == AppLanguage.AR) "تحديث" else "Refresh",
                        onClick = onRefreshDeviceCalendars
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = settings.showDeviceCalendarEvents,
                        onCheckedChange = { onUpdateSettings(settings.copy(showDeviceCalendarEvents = it)) },
                        colors = CheckboxDefaults.colors(checkedColor = BooxColors.Navy)
                    )
                    Text(
                        text = if (lang == AppLanguage.AR) "قراءة وعرض مواعيد Outlook و Google وتقويم الجهاز" else "Read & show Outlook / Google / device calendar events",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(Modifier.height(8.dp))
                Text(QalamStrings.targetCalendarLabel(lang), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                if (deviceCalendars.isEmpty()) {
                    Text(
                        text = if (lang == AppLanguage.AR) "لم يتم العثور على تقويم قابل للكتابة على الجهاز." else "No writable device calendars found.",
                        fontSize = 12.sp,
                        color = BooxColors.SlateDark
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        deviceCalendars.forEach { cal ->
                            val label = if (cal.accountName.isNotBlank()) "${cal.displayName} (${cal.accountName})" else cal.displayName
                            BooxChip(
                                label = label,
                                selected = settings.selectedCalendarId == cal.id,
                                onClick = {
                                    onUpdateSettings(
                                        settings.copy(
                                            selectedCalendarId = cal.id,
                                            selectedCalendarName = cal.displayName
                                        )
                                    )
                                },
                                accentColor = BooxColors.Navy
                            )
                        }
                    }
                }
            }
        }

        // 6B. Instant Bidirectional Read & Write Sync with DayNotes + External Folder
        BooxCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = if (lang == AppLanguage.AR) "المزامنة الفورية مع DayNotes (قراءة وكتابة) ومجلدات BOOX"
                else "Instant Bidirectional Sync with DayNotes (Read & Write)",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (lang == AppLanguage.AR)
                    "اربط ملف daynotes-sync.zip (من Google Drive) مرة واحدة للمزامنة الفورية بالاتجاهين: ما تكتبه في DayNotes يظهر مباشرة في «مفكرة قلم»، وما تكتبه هنا يُحفظ تلقائياً في daynotes-sync.zip (مع حفظ كل مهام وأسماء وصور DayNotes ونسخة أمان قبل كل كتابة)."
                else
                    "Link daynotes-sync.zip (on Google Drive) once for instant two-way sync: pages written in DayNotes appear here, and strokes written here push back automatically while preserving all DayNotes checkboxes, labels, images, and safety backups.",
                fontSize = 12.sp,
                color = BooxColors.SlateDark
            )
            Spacer(Modifier.height(8.dp))

            // DayNotes Sync/Backup ZIP
            val hasDnZip = settings.dayNotesSyncZipUri.isNotBlank()
            Text(
                text = if (hasDnZip) {
                    if (lang == AppLanguage.AR)
                        "✓ ملف DayNotes المربوط: ${settings.dayNotesSyncZipName.ifBlank { "daynotes-sync.zip" }} ($dayNotesDayCount يوم)"
                    else
                        "✓ Linked DayNotes ZIP: ${settings.dayNotesSyncZipName.ifBlank { "daynotes-sync.zip" }} ($dayNotesDayCount days)"
                } else {
                    if (lang == AppLanguage.AR) "ملف DayNotes: غير مربوط بعد" else "DayNotes Sync ZIP: Not linked yet"
                },
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (hasDnZip) BooxColors.Forest else BooxColors.SlateDark
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BooxPrimaryButton(
                    text = if (lang == AppLanguage.AR) "اختيار ملف daynotes-sync.zip" else "Select daynotes-sync.zip",
                    containerColor = BooxColors.Navy,
                    onClick = onPickDayNotesZip
                )
                if (hasDnZip) {
                    BooxOutlinedButton(
                        text = if (lang == AppLanguage.AR) "مزامنة الآن" else "Sync Now",
                        onClick = onRefreshExternalSources
                    )
                    BooxOutlinedButton(
                        text = if (lang == AppLanguage.AR) "استعادة نظيفة من DayNotes" else "Clean Restore from DayNotes",
                        borderColor = BooxColors.Forest,
                        textColor = BooxColors.Forest,
                        onClick = onForceReimportDayNotes
                    )
                    BooxOutlinedButton(
                        text = if (lang == AppLanguage.AR) "إلغاء الربط" else "Unlink",
                        borderColor = BooxColors.Crimson,
                        textColor = BooxColors.Crimson,
                        onClick = onUnlinkDayNotesZip
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = BooxColors.SubtleTint)
            Spacer(Modifier.height(8.dp))

            // External Folder (BOOX Notes / PDF / PNG)
            val hasExtFolder = settings.externalNotesTreeUri.isNotBlank()
            Text(
                text = if (hasExtFolder) {
                    if (lang == AppLanguage.AR)
                        "✓ المجلد الخارجي: ${settings.externalNotesFolderName.ifBlank { "مجلد" }} ($externalFolderFileCount ملف)"
                    else
                        "✓ Linked Folder: ${settings.externalNotesFolderName.ifBlank { "Folder" }} ($externalFolderFileCount files)"
                } else {
                    if (lang == AppLanguage.AR) "مجلد تصدير BOOX / PDF / صور: غير مربوط" else "BOOX / PDF / Image Export Folder: Not linked"
                },
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (hasExtFolder) BooxColors.Forest else BooxColors.SlateDark
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BooxOutlinedButton(
                    text = if (lang == AppLanguage.AR) "اختيار مجلد تصدير خارجي" else "Select Export Folder",
                    borderColor = BooxColors.Navy,
                    textColor = BooxColors.Navy,
                    onClick = onPickExternalFolder
                )
                if (hasExtFolder) {
                    BooxOutlinedButton(
                        text = if (lang == AppLanguage.AR) "إلغاء ربط المجلد" else "Unlink Folder",
                        borderColor = BooxColors.Crimson,
                        textColor = BooxColors.Crimson,
                        onClick = onUnlinkExternalFolder
                    )
                }
            }
        }

        // 7. In-App Self-Updater (Online JSON / GitHub Release / Direct APK + Local APK File)
        BooxCard(modifier = Modifier.fillMaxWidth()) {
            Text(QalamStrings.appUpdateSection(lang), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(Modifier.height(4.dp))
            Text(
                text = QalamStrings.currentVersionLabel(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE, lang),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = BooxColors.Navy
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = QalamStrings.updatePreserveNote(lang),
                fontSize = 12.sp,
                color = BooxColors.SlateDark
            )
            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = updateUrlDraft,
                onValueChange = { updateUrlDraft = it },
                label = { Text(QalamStrings.updateUrlLabel(lang)) },
                placeholder = { Text("https://api.github.com/repos/.../releases/latest") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BooxPrimaryButton(
                    text = QalamStrings.checkForUpdateBtn(lang),
                    containerColor = BooxColors.Navy,
                    enabled = updateUrlDraft.isNotBlank() && updateDownloadProgress == null,
                    onClick = {
                        val trimmed = updateUrlDraft.trim()
                        onUpdateSettings(settings.copy(updateFeedUrl = trimmed))
                        onCheckOnlineUpdate(trimmed)
                    }
                )
                BooxOutlinedButton(
                    text = QalamStrings.installLocalApkBtn(lang),
                    borderColor = BooxColors.Forest,
                    textColor = BooxColors.Forest,
                    enabled = updateDownloadProgress == null,
                    onClick = onPickLocalApkUpdate
                )
            }

            if (updateDownloadProgress != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (lang == AppLanguage.AR) "جارٍ التنزيل... $updateDownloadProgress%" else "Downloading update... $updateDownloadProgress%",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = BooxColors.Navy
                )
            }

            if (!updateStatusMessage.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = updateStatusMessage,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (updateStatusMessage.startsWith("✓")) BooxColors.Forest else BooxColors.Crimson
                )
            }

            if (availableUpdate != null) {
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BooxColors.SubtleTint, RoundedCornerShape(6.dp))
                        .border(1.25.dp, BooxColors.Forest, RoundedCornerShape(6.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (lang == AppLanguage.AR)
                            "تحديث متوفر: الإصدار ${availableUpdate.versionName}"
                        else
                            "Update Available: v${availableUpdate.versionName}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = BooxColors.Forest
                    )
                    if (availableUpdate.changelog.isNotBlank()) {
                        Text(
                            text = availableUpdate.changelog,
                            fontSize = 12.sp,
                            color = BooxColors.InkBlack
                        )
                    }
                    BooxPrimaryButton(
                        text = QalamStrings.downloadAndInstallBtn(lang),
                        containerColor = BooxColors.Forest,
                        enabled = updateDownloadProgress == null,
                        onClick = { onDownloadAndInstallUpdate(availableUpdate) }
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}
