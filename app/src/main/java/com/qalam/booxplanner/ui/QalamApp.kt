package com.qalam.booxplanner.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CalendarViewMonth
import androidx.compose.material.icons.filled.CalendarViewWeek
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.qalam.booxplanner.BuildConfig
import com.qalam.booxplanner.ai.GeminiClient
import com.qalam.booxplanner.audio.MeetingAudioController
import com.qalam.booxplanner.audio.RecorderState
import com.qalam.booxplanner.calendar.DeviceCalendarSync
import com.qalam.booxplanner.data.DayNotesBidirectionalSync
import com.qalam.booxplanner.data.DayNotesZipReader
import com.qalam.booxplanner.data.ExternalNoteFile
import com.qalam.booxplanner.data.ExternalNotesManager
import com.qalam.booxplanner.data.PlannerRepository
import com.qalam.booxplanner.date.HijriCalendar
import com.qalam.booxplanner.model.AppLanguage
import com.qalam.booxplanner.model.AppSettings
import com.qalam.booxplanner.model.Appointment
import com.qalam.booxplanner.model.DailyNote
import com.qalam.booxplanner.model.DayActivitySummary
import com.qalam.booxplanner.model.DeviceCalendarInfo
import com.qalam.booxplanner.model.ExternalCalendarEvent
import com.qalam.booxplanner.model.ExtractedItem
import com.qalam.booxplanner.model.HandwritingPage
import com.qalam.booxplanner.model.MainDestination
import com.qalam.booxplanner.model.MeetingRecord
import com.qalam.booxplanner.model.NoteLink
import com.qalam.booxplanner.model.PersonProfile
import com.qalam.booxplanner.model.TaskCheckbox
import com.qalam.booxplanner.reminder.ReminderScheduler
import com.qalam.booxplanner.ui.components.BooxOutlinedButton
import com.qalam.booxplanner.ui.components.ExtractedItemsReviewDialog
import com.qalam.booxplanner.ui.components.TopSystemStatusRow
import com.qalam.booxplanner.ui.i18n.QalamStrings
import com.qalam.booxplanner.ui.screens.AgendaScreen
import com.qalam.booxplanner.ui.screens.DayScreen
import com.qalam.booxplanner.ui.screens.HolidaysScreen
import com.qalam.booxplanner.ui.screens.MeetingsScreen
import com.qalam.booxplanner.ui.screens.MonthScreen
import com.qalam.booxplanner.ui.screens.PeopleScreen
import com.qalam.booxplanner.ui.screens.SearchScreen
import com.qalam.booxplanner.ui.screens.SettingsScreen
import com.qalam.booxplanner.ui.screens.WeekScreen
import com.qalam.booxplanner.ui.screens.YearScreen
import com.qalam.booxplanner.ui.theme.BooxColors
import com.qalam.booxplanner.ui.theme.BooxPlannerTheme
import com.qalam.booxplanner.update.AppUpdater
import com.qalam.booxplanner.update.UpdateReleaseInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun QalamApp(
    repository: PlannerRepository,
    geminiClient: GeminiClient,
    audioController: MeetingAudioController,
    initialDateIso: String? = null,
    onBottomSystemNavPreferenceChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appUpdater = remember { AppUpdater() }

    var settings by remember { mutableStateOf(repository.loadSettingsSync()) }
    var destination by remember { mutableStateOf(MainDestination.DAY) }
    var isFocusWritingMode by remember { mutableStateOf(false) }

    val parsedInitialDate = remember(initialDateIso) {
        initialDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.now()
    }
    var selectedDate by remember { mutableStateOf(parsedInitialDate) }
    var displayedMonth by remember { mutableStateOf(YearMonth.from(parsedInitialDate)) }
    var displayedYear by remember { mutableIntStateOf(parsedInitialDate.year) }

    // Day data
    var dayPages by remember { mutableStateOf<List<HandwritingPage>>(emptyList()) }
    var currentPageIndex by remember { mutableIntStateOf(0) }
    var dailyNoteText by remember { mutableStateOf("") }
    var dayAppointments by remember { mutableStateOf<List<Appointment>>(emptyList()) }

    // Global data
    var allAppointments by remember { mutableStateOf<List<Appointment>>(emptyList()) }
    var allDailyNotes by remember { mutableStateOf<List<DailyNote>>(emptyList()) }
    var meetings by remember { mutableStateOf<List<MeetingRecord>>(emptyList()) }
    var selectedMeetingId by remember { mutableStateOf<Long?>(null) }
    var activityMap by remember { mutableStateOf<Map<String, DayActivitySummary>>(emptyMap()) }
    var activityRefreshTick by remember { mutableIntStateOf(0) }

    // v1.7.0 state: Outlook/device events, linked notes, task boxes, people, dual day preview
    var externalDayEvents by remember { mutableStateOf<List<ExternalCalendarEvent>>(emptyList()) }
    var dayLinks by remember { mutableStateOf<List<NoteLink>>(emptyList()) }
    var dayTaskBoxes by remember { mutableStateOf<List<TaskCheckbox>>(emptyList()) }
    var unfinishedBoxes by remember { mutableStateOf<List<TaskCheckbox>>(emptyList()) }
    var people by remember { mutableStateOf<List<PersonProfile>>(emptyList()) }
    var previousDayNoteText by remember { mutableStateOf("") }

    // Audio recorder state
    var recorderState by remember { mutableStateOf(RecorderState.IDLE) }
    var recordingSeconds by remember { mutableIntStateOf(0) }

    // AI & UI feedback state
    var aiBusyMessage by remember { mutableStateOf<String?>(null) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var quietHeaderHint by remember { mutableStateOf<String?>(null) }
    var geminiTestStatus by remember { mutableStateOf<String?>(null) }
    var pendingExtractedItems by remember { mutableStateOf<List<ExtractedItem>?>(null) }

    // In-App Updater state
    var updateStatusMessage by remember { mutableStateOf<String?>(null) }
    var availableUpdate by remember { mutableStateOf<UpdateReleaseInfo?>(null) }
    var updateDownloadProgress by remember { mutableStateOf<Int?>(null) }

    // Instant Bidirectional DayNotes Sync ZIP (Read & Write) & External Notes Folder state
    var dayNotesArchive by remember { mutableStateOf<DayNotesZipReader.DnArchive?>(null) }
    var externalFolderFiles by remember { mutableStateOf<List<ExternalNoteFile>>(emptyList()) }
    var isExternalScanning by remember { mutableStateOf(false) }
    var syncReloadToken by remember { mutableIntStateOf(0) }

    // Device Calendar permission & calendars
    var hasCalendarPerm by remember { mutableStateOf(DeviceCalendarSync.hasCalendarPermissions(context)) }
    var deviceCalendars by remember { mutableStateOf<List<DeviceCalendarInfo>>(emptyList()) }
    var pendingCalendarSyncAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    var noteSaveJob by remember { mutableStateOf<Job?>(null) }
    var autoSyncJob by remember { mutableStateOf<Job?>(null) }

    fun showBanner(msg: String) {
        statusBanner = msg
    }

    LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            delay(5000L)
            statusBanner = null
        }
    }

    LaunchedEffect(quietHeaderHint) {
        if (quietHeaderHint != null) {
            delay(3500L)
            quietHeaderHint = null
        }
    }

    LaunchedEffect(recorderState) {
        while (recorderState == RecorderState.RECORDING) {
            delay(1000L)
            recordingSeconds++
        }
    }

    // Exit focus writing mode if leaving Day screen
    LaunchedEffect(destination) {
        if (destination != MainDestination.DAY && isFocusWritingMode) {
            isFocusWritingMode = false
        }
    }

    fun updateSettings(newSettings: AppSettings) {
        val navChanged = newSettings.hideBottomSystemNavBar != settings.hideBottomSystemNavBar
        settings = newSettings
        repository.saveSettingsSync(newSettings)
        if (navChanged) {
            onBottomSystemNavPreferenceChanged(newSettings.hideBottomSystemNavBar)
        }
    }

    suspend fun reloadDayData(date: LocalDate) {
        val iso = date.toString()
        val prevIso = date.minusDays(1).toString()
        val loadedPages = repository.getPagesForDate(iso, settings.defaultTemplate)
        val loadedNote = repository.getDailyNote(iso).textContent
        val loadedPrevNote = repository.getDailyNote(prevIso).textContent
        val loadedAppts = repository.getAppointmentsForDate(iso)
        val loadedLinks = repository.getLinksForDate(iso)
        val loadedBoxes = repository.getTaskBoxesForDate(iso)
        val loadedOpenBoxes = repository.getAllOpenTaskBoxesBefore(iso)
        val loadedExtEvents = if (settings.showDeviceCalendarEvents && DeviceCalendarSync.hasCalendarPermissions(context)) {
            withContext(Dispatchers.IO) { DeviceCalendarSync.readEventsForRange(context, date, date) }
        } else {
            emptyList()
        }
        if (date != selectedDate) return
        dayPages = loadedPages
        currentPageIndex = currentPageIndex.coerceIn(0, (loadedPages.size - 1).coerceAtLeast(0))
        dailyNoteText = loadedNote
        previousDayNoteText = loadedPrevNote
        dayAppointments = loadedAppts
        dayLinks = loadedLinks
        dayTaskBoxes = loadedBoxes
        unfinishedBoxes = loadedOpenBoxes
        externalDayEvents = loadedExtEvents
    }

    fun navigateToDate(newDate: LocalDate, openDayTab: Boolean = false) {
        if (newDate != selectedDate) {
            dayPages = emptyList()
            dailyNoteText = ""
            dayAppointments = emptyList()
            currentPageIndex = 0
            selectedDate = newDate
        }
        displayedMonth = YearMonth.from(newDate)
        displayedYear = newDate.year
        if (openDayTab) {
            destination = MainDestination.DAY
        }
    }

    fun forceReimportFromDayNotes() {
        val zipUri = settings.dayNotesSyncZipUri
        if (zipUri.isBlank()) return
        scope.launch {
            isExternalScanning = true
            val dm = context.resources.displayMetrics
            val canvasWidthPx = (dm.widthPixels * 0.92f).coerceAtLeast(900f)
            val density = dm.density.coerceAtLeast(1f)
            val res = DayNotesBidirectionalSync.forcePullAllFromDayNotes(
                context = context,
                repository = repository,
                zipUriString = zipUri,
                defaultTemplate = settings.defaultTemplate,
                canvasWidthPx = canvasWidthPx,
                density = density
            )
            isExternalScanning = false
            res.onSuccess { arch ->
                dayNotesArchive = arch
                activityRefreshTick++
                reloadDayData(selectedDate)
                syncReloadToken++
                showBanner(
                    if (settings.language == AppLanguage.AR)
                        "✓ تمت الاستعادة النظيفة من DayNotes (${arch.days.size} يوم مطابق 100%)."
                    else
                        "✓ Cleanly restored ${arch.days.size} day(s) from DayNotes."
                )
            }.onFailure { err ->
                showBanner("✗ ${err.message}")
            }
        }
    }

    suspend fun runBidirectionalDayNotesSync(
        zipUri: String = settings.dayNotesSyncZipUri,
        showFeedback: Boolean = false
    ) {
        if (zipUri.isBlank()) return
        val dm = context.resources.displayMetrics
        val canvasWidthPx = (dm.widthPixels * 0.92f).coerceAtLeast(900f)
        val density = dm.density.coerceAtLeast(1f)
        val res = DayNotesBidirectionalSync.syncNow(
            context = context,
            repository = repository,
            zipUriString = zipUri,
            defaultTemplate = settings.defaultTemplate,
            canvasWidthPx = canvasWidthPx,
            density = density
        )
        res.onSuccess { report ->
            dayNotesArchive = report.archive
            if (report.pulledDates.isNotEmpty()) {
                activityRefreshTick++
                if (selectedDate.toString() in report.pulledDates) {
                    reloadDayData(selectedDate)
                    syncReloadToken++
                }
            }
            val ar = settings.language == AppLanguage.AR
            when {
                report.needsWritePermissionReLink -> {
                    showBanner(
                        if (ar)
                            "تمت القراءة من DayNotes (${report.pulledDates.size} يوم)، لكن الملف مرتبط للقراءة فقط — اضغط «اختيار daynotes-sync.zip» مرة واحدة لمنح إذن الكتابة والمزامنة الثنائية."
                        else
                            "Read ${report.pulledDates.size} day(s) from DayNotes, but file has read-only permission — re-select daynotes-sync.zip once to enable Read & Write sync."
                    )
                }
                showFeedback -> {
                    val pulled = report.pulledDates.size
                    val pushed = report.pushedDates.size
                    showBanner(
                        when {
                            pulled > 0 || pushed > 0 ->
                                if (ar) "✓ تمت المزامنة الفورية: ↓ $pulled يوم من DayNotes • ↑ $pushed يوم إلى DayNotes"
                                else "✓ Synced: ↓ $pulled from DayNotes • ↑ $pushed to DayNotes"
                            else ->
                                if (ar) "✓ متزامن بالكامل مع DayNotes (${report.archive.days.size} يوم)."
                                else "✓ Fully synced with DayNotes (${report.archive.days.size} day(s))."
                        }
                    )
                }
                report.pulledDates.isNotEmpty() || report.pushedDates.isNotEmpty() -> {
                    val pulled = report.pulledDates.size
                    val pushed = report.pushedDates.size
                    quietHeaderHint = if (ar) "✓ مزامنة: ↓$pulled ↑$pushed" else "✓ Synced: ↓$pulled ↑$pushed"
                }
            }
        }.onFailure { err ->
            if (showFeedback) {
                showBanner("✗ ${err.message}")
            }
        }
    }

    fun scheduleAutoSyncToDayNotes() {
        val zipUri = settings.dayNotesSyncZipUri
        if (zipUri.isBlank()) return
        autoSyncJob?.cancel()
        autoSyncJob = scope.launch {
            delay(2500L)
            isExternalScanning = true
            runBidirectionalDayNotesSync(zipUri = zipUri, showFeedback = false)
            isExternalScanning = false
        }
    }

    fun refreshExternalSources(force: Boolean = false, showFeedback: Boolean = false) {
        val zipUri = settings.dayNotesSyncZipUri
        val folderUri = settings.externalNotesTreeUri
        if (zipUri.isBlank() && folderUri.isBlank()) return
        scope.launch {
            isExternalScanning = true
            if (zipUri.isNotBlank()) {
                runBidirectionalDayNotesSync(zipUri = zipUri, showFeedback = showFeedback)
            }
            if (folderUri.isNotBlank()) {
                val res = withContext(Dispatchers.IO) { ExternalNotesManager.scanLinkedFolder(context, folderUri) }
                res.onSuccess { list -> externalFolderFiles = list }
            }
            isExternalScanning = false
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, settings.dayNotesSyncZipUri, settings.externalNotesTreeUri) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshExternalSources(force = false, showFeedback = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    suspend fun reloadAllAppointments() {
        allAppointments = repository.getAllAppointments()
        dayAppointments = allAppointments.filter { it.dateIso == selectedDate.toString() }
        activityRefreshTick++
    }

    suspend fun reloadActivityForRange(start: LocalDate, end: LocalDate) {
        activityMap = repository.getActivityRange(start.toString(), end.toString())
    }

    LaunchedEffect(Unit) {
        reloadDayData(selectedDate)
        reloadAllAppointments()
        allDailyNotes = withContext(Dispatchers.IO) { repository.getAllNonEmptyDailyNotesSync().values.toList() }
        people = repository.getAllPeople()
        meetings = repository.getAllMeetings()
        selectedMeetingId = meetings.firstOrNull()?.id
        if (hasCalendarPerm) {
            deviceCalendars = withContext(Dispatchers.IO) { DeviceCalendarSync.listWritableCalendars(context) }
        }
        refreshExternalSources(force = true)
    }

    LaunchedEffect(selectedDate) {
        currentPageIndex = 0
        if (dayPages.any { it.dateIso != selectedDate.toString() }) {
            dayPages = emptyList()
            dailyNoteText = ""
            dayAppointments = emptyList()
        }
        reloadDayData(selectedDate)
    }

    LaunchedEffect(destination, selectedDate, displayedMonth, activityRefreshTick) {
        when (destination) {
            MainDestination.MONTH -> reloadActivityForRange(displayedMonth.atDay(1), displayedMonth.atEndOfMonth())
            MainDestination.WEEK -> {
                val week = HijriCalendar.weekDates(selectedDate, settings.weekStartDay)
                reloadActivityForRange(week.first(), week.last())
            }
            else -> Unit
        }
    }

    // Permission & Document Launchers
    val notificationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val calendarPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.READ_CALENDAR] == true &&
            result[Manifest.permission.WRITE_CALENDAR] == true
        hasCalendarPerm = granted
        if (granted) {
            scope.launch {
                deviceCalendars = withContext(Dispatchers.IO) { DeviceCalendarSync.listWritableCalendars(context) }
                if (settings.selectedCalendarId == null && deviceCalendars.isNotEmpty()) {
                    val first = deviceCalendars.first()
                    updateSettings(settings.copy(selectedCalendarId = first.id, selectedCalendarName = first.displayName))
                }
                pendingCalendarSyncAction?.invoke()
                pendingCalendarSyncAction = null
            }
        } else {
            pendingCalendarSyncAction = null
            showBanner(
                if (settings.language == AppLanguage.AR) "لم يتم منح إذن التقويم."
                else "Calendar permission was not granted."
            )
        }
    }

    fun startAudioRecordingActual() {
        runCatching {
            audioController.startRecording()
            recordingSeconds = 0
            recorderState = RecorderState.RECORDING
        }.onFailure { err ->
            showBanner("Recording error: ${err.message}")
        }
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startAudioRecordingActual()
        else showBanner(
            if (settings.language == AppLanguage.AR) "مطلوب إذن الميكروفون لتسجيل الاجتماعات."
            else "Microphone permission is required to record meetings."
        )
    }

    val importAudioLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val displayName = withContext(Dispatchers.IO) {
                    var name: String? = null
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) name = c.getString(0)
                    }
                    name
                }
                val (file, dur) = withContext(Dispatchers.IO) {
                    audioController.importAudioUri(uri, displayName)
                }
                val cleanTitle = displayName?.substringBeforeLast('.')?.ifBlank { null }
                    ?: if (settings.language == AppLanguage.AR) "اجتماع مستورد" else "Imported Meeting"
                val created = repository.upsertMeeting(
                    MeetingRecord(
                        dateIso = selectedDate.toString(),
                        title = cleanTitle,
                        audioPath = file.absolutePath,
                        durationSeconds = dur
                    )
                )
                meetings = repository.getAllMeetings()
                selectedMeetingId = created.id
                showBanner(
                    if (settings.language == AppLanguage.AR) "تم استيراد الملف الصوتي بنجاح."
                    else "Audio imported and saved offline."
                )
            }.onFailure { err ->
                showBanner("Import failed: ${err.message}")
            }
        }
    }

    val dayNotesZipPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }.onFailure {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        scope.launch {
            val name = withContext(Dispatchers.IO) { DayNotesZipReader.resolveZipDisplayName(context, uri) }
            val uriStr = uri.toString()
            updateSettings(settings.copy(dayNotesSyncZipUri = uriStr, dayNotesSyncZipName = name))
            isExternalScanning = true
            runBidirectionalDayNotesSync(zipUri = uriStr, showFeedback = true)
            isExternalScanning = false
        }
    }

    val externalFolderPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        scope.launch {
            val folderName = withContext(Dispatchers.IO) { ExternalNotesManager.resolveFolderDisplayName(context, uri) }
            updateSettings(settings.copy(externalNotesTreeUri = uri.toString(), externalNotesFolderName = folderName))
            isExternalScanning = true
            val res = withContext(Dispatchers.IO) { ExternalNotesManager.scanLinkedFolder(context, uri.toString()) }
            isExternalScanning = false
            res.onSuccess { files ->
                externalFolderFiles = files
                showBanner(
                    if (settings.language == AppLanguage.AR)
                        "✓ تم ربط مجلد «$folderName» (${files.size} ملف)."
                    else
                        "✓ Linked folder \"$folderName\" (${files.size} file(s))."
                )
            }.onFailure { err ->
                showBanner("✗ ${err.message}")
            }
        }
    }

    val localApkLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            updateStatusMessage = if (settings.language == AppLanguage.AR) "جارٍ تجهيز ملف التحديث..." else "Preparing APK update..."
            val res = appUpdater.copyLocalApkToCache(context, uri)
            res.onSuccess { apkFile ->
                val started = appUpdater.launchApkInstaller(context, apkFile)
                updateStatusMessage = if (started) {
                    if (settings.language == AppLanguage.AR) "✓ تم فتح مثبّت التحديث — اضغط «تحديث» للتثبيت."
                    else "✓ Installer opened — tap Update to install."
                } else {
                    if (settings.language == AppLanguage.AR) "يرجى تفعيل إذن «تثبيت التطبيقات غير المعروفة» لمفكرة قلم ثم إعادة المحاولة."
                    else "Please allow 'Install unknown apps' for Qalam Planner, then tap again."
                }
            }.onFailure { err ->
                updateStatusMessage = "✗ ${err.message}"
            }
        }
    }

    fun syncSingleAppointment(appt: Appointment) {
        val action: () -> Unit = {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    DeviceCalendarSync.syncAppointment(context, appt, settings.selectedCalendarId)
                }
                result.onSuccess { eventId ->
                    repository.upsertAppointment(appt.copy(calendarEventId = eventId))
                    reloadAllAppointments()
                    showBanner(
                        if (settings.language == AppLanguage.AR) "تمت المزامنة مع تقويم الجهاز."
                        else "Synced to Android/BOOX Calendar."
                    )
                }.onFailure { err ->
                    showBanner("Calendar sync error: ${err.message}")
                }
            }
        }
        if (DeviceCalendarSync.hasCalendarPermissions(context)) {
            hasCalendarPerm = true
            action()
        } else {
            pendingCalendarSyncAction = action
            calendarPermLauncher.launch(
                arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
            )
        }
    }

    fun saveAndScheduleAppointment(appt: Appointment, forceSyncCalendar: Boolean = false) {
        if (appt.reminderMinutesBefore != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        scope.launch {
            val saved = repository.upsertAppointment(appt)
            ReminderScheduler.schedule(context, saved)
            reloadAllAppointments()
            if ((forceSyncCalendar || settings.autoSyncCalendar) && DeviceCalendarSync.hasCalendarPermissions(context)) {
                val res = withContext(Dispatchers.IO) {
                    DeviceCalendarSync.syncAppointment(context, saved, settings.selectedCalendarId)
                }
                res.onSuccess { eventId ->
                    repository.upsertAppointment(saved.copy(calendarEventId = eventId))
                    reloadAllAppointments()
                }
            }
        }
    }

    val lang = settings.language
    val layoutDirection = if (lang == AppLanguage.AR) LayoutDirection.Rtl else LayoutDirection.Ltr

    @Composable
    fun RenderActiveDestination() {
        when (destination) {
            MainDestination.DAY -> DayScreen(
                selectedDate = selectedDate,
                settings = settings,
                pages = dayPages,
                currentPageIndex = currentPageIndex,
                dailyNoteText = dailyNoteText,
                dayAppointments = dayAppointments,
                aiBusyMessage = aiBusyMessage,
                hasGlobalOverlay = pendingExtractedItems != null,
                isFocusWritingMode = isFocusWritingMode,
                dayNotesArchive = dayNotesArchive,
                externalFolderFiles = externalFolderFiles,
                isExternalScanning = isExternalScanning,
                syncReloadToken = syncReloadToken,
                externalDayEvents = externalDayEvents,
                dayLinks = dayLinks,
                dayTaskBoxes = dayTaskBoxes,
                unfinishedAppointments = allAppointments.filter { it.isTask && !it.isCompleted && it.dateIso < selectedDate.toString() },
                unfinishedBoxes = unfinishedBoxes,
                people = people,
                previousDayNoteText = previousDayNoteText,
                previousDayDateIso = selectedDate.minusDays(1).toString(),
                onOpenAppointmentsTab = { destination = MainDestination.AGENDA },
                onOpenPeopleTab = { destination = MainDestination.PEOPLE },
                onOpenMeetingsTab = { destination = MainDestination.MEETINGS },
                isRecordingMeeting = recorderState != RecorderState.IDLE,
                onPickDayNotesZip = { dayNotesZipPickerLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                onPickExternalFolder = { externalFolderPickerLauncher.launch(null) },
                onRefreshExternalSources = { refreshExternalSources(force = true, showFeedback = true) },
                onToggleFocusWritingMode = { isFocusWritingMode = !isFocusWritingMode },
                onGenerateMorningPlan = {
                    if (settings.geminiApiKey.isBlank()) {
                        showBanner(QalamStrings.needApiKeyMsg(lang))
                    } else {
                        scope.launch {
                            aiBusyMessage = if (lang == AppLanguage.AR) "جارٍ إعداد خطة الصباح اليومية..." else "Generating Morning Plan..."
                            val iso = selectedDate.toString()
                            val evSummary = buildString {
                                dayAppointments.forEach { append("${it.startTime ?: ""} ${it.title}; ") }
                                externalDayEvents.forEach { append("[${if (it.isOutlook) "Outlook" else "Cal"}] ${it.startTime ?: ""} ${it.title}; ") }
                            }.ifBlank { "None" }
                            val tasksSummary = allAppointments.filter { it.isTask && !it.isCompleted }
                                .take(10).joinToString("; ") { "${it.title} (${it.dateIso})" }.ifBlank { "None" }
                            val peopleSummary = people.filter { it.followUps.isNotEmpty() }
                                .take(8).joinToString("; ") { "${it.name}: ${it.followUps.joinToString(", ")}" }.ifBlank { "None" }
                            val res = geminiClient.generateMorningPlan(
                                apiKey = settings.geminiApiKey,
                                model = settings.geminiModel,
                                dateIso = iso,
                                eventsSummary = evSummary,
                                openTasksSummary = tasksSummary,
                                peopleFollowUpsSummary = peopleSummary,
                                uiLanguage = lang
                            )
                            aiBusyMessage = null
                            res.onSuccess { text ->
                                updateSettings(settings.copy(morningPlanDateIso = iso, morningPlanText = text))
                                showBanner(if (lang == AppLanguage.AR) "✓ تم تجهيز خطة الصباح." else "✓ Morning Plan ready.")
                            }.onFailure { err ->
                                showBanner("Morning Plan Error: ${err.message}")
                            }
                        }
                    }
                },
                onAddNoteLink = { targetIso, note ->
                    scope.launch {
                        repository.addNoteLink(selectedDate.toString(), targetIso, note)
                        dayLinks = repository.getLinksForDate(selectedDate.toString())
                    }
                },
                onDeleteNoteLink = { id ->
                    scope.launch {
                        repository.deleteNoteLink(id)
                        dayLinks = repository.getLinksForDate(selectedDate.toString())
                    }
                },
                onAddTaskBox = { x, y ->
                    scope.launch {
                        val box = TaskCheckbox(dateIso = selectedDate.toString(), x = x, y = y)
                        repository.upsertTaskBox(box)
                        dayTaskBoxes = repository.getTaskBoxesForDate(selectedDate.toString())
                    }
                },
                onToggleTaskBox = { id ->
                    scope.launch {
                        val existing = dayTaskBoxes.firstOrNull { it.id == id } ?: return@launch
                        repository.upsertTaskBox(existing.copy(checked = !existing.checked, moved = false))
                        dayTaskBoxes = repository.getTaskBoxesForDate(selectedDate.toString())
                    }
                },
                onCarryTaskBoxTomorrow = { id ->
                    scope.launch {
                        val existing = dayTaskBoxes.firstOrNull { it.id == id } ?: return@launch
                        val tomorrow = selectedDate.plusDays(1).toString()
                        repository.upsertTaskBox(existing.copy(moved = true, checked = false))
                        repository.upsertTaskBox(existing.copy(id = java.util.UUID.randomUUID().toString(), dateIso = tomorrow, moved = false, checked = false))
                        dayTaskBoxes = repository.getTaskBoxesForDate(selectedDate.toString())
                        showBanner(if (lang == AppLanguage.AR) "✓ تم ترحيل مربع المهمة إلى الغد ($tomorrow)." else "✓ Carried task box to tomorrow ($tomorrow).")
                    }
                },
                onDeleteTaskBox = { id ->
                    scope.launch {
                        repository.deleteTaskBox(id)
                        dayTaskBoxes = repository.getTaskBoxesForDate(selectedDate.toString())
                        unfinishedBoxes = repository.getAllOpenTaskBoxesBefore(selectedDate.toString())
                    }
                },
                onMoveAppointmentToDate = { appt, target ->
                    saveAndScheduleAppointment(appt.copy(dateIso = target.toString()))
                    showBanner(if (lang == AppLanguage.AR) "✓ تم ترحيل المهمة إلى $target." else "✓ Moved task to $target.")
                },
                onMoveBoxToDate = { box, target ->
                    scope.launch {
                        repository.upsertTaskBox(box.copy(moved = true, checked = false))
                        repository.upsertTaskBox(box.copy(id = java.util.UUID.randomUUID().toString(), dateIso = target.toString(), moved = false, checked = false))
                        dayTaskBoxes = repository.getTaskBoxesForDate(selectedDate.toString())
                        unfinishedBoxes = repository.getAllOpenTaskBoxesBefore(selectedDate.toString())
                    }
                },
                onCompleteBox = { box ->
                    scope.launch {
                        repository.upsertTaskBox(box.copy(checked = true, moved = false))
                        dayTaskBoxes = repository.getTaskBoxesForDate(selectedDate.toString())
                        unfinishedBoxes = repository.getAllOpenTaskBoxesBefore(selectedDate.toString())
                    }
                },
                onLassoExtractToAppointment = { pngBytes, isTask, dateIso ->
                    if (settings.geminiApiKey.isBlank()) {
                        showBanner(QalamStrings.needApiKeyMsg(lang))
                    } else {
                        scope.launch {
                            aiBusyMessage = if (lang == AppLanguage.AR) "جارٍ قراءة المنطقة المحددة باللاسو..." else "Reading lassoed selection with Gemini..."
                            val res = geminiClient.recognizeHandwriting(
                                apiKey = settings.geminiApiKey,
                                model = settings.geminiModel,
                                pngBytes = pngBytes,
                                referenceDateIso = dateIso,
                                uiLanguage = lang
                            )
                            aiBusyMessage = null
                            res.onSuccess { ocr ->
                                val items = if (ocr.extractedItems.isNotEmpty()) {
                                    ocr.extractedItems.map { it.copy(isTask = isTask || it.isTask) }
                                } else if (ocr.text.isNotBlank()) {
                                    listOf(ExtractedItem(title = ocr.text.lines().first().take(80), dateIso = dateIso, isTask = isTask, notes = ocr.text))
                                } else {
                                    emptyList()
                                }
                                if (items.isNotEmpty()) pendingExtractedItems = items
                            }.onFailure { err ->
                                showBanner("Lasso AI Error: ${err.message}")
                            }
                        }
                    }
                },
                onSelectDate = { navigateToDate(it, openDayTab = false) },
                onSelectPageIndex = { currentPageIndex = it },
                onAddPage = { tpl ->
                    scope.launch {
                        val iso = selectedDate.toString()
                        val newIdx = dayPages.count { it.dateIso == iso }
                        repository.addPage(iso, newIdx, tpl)
                        if (selectedDate.toString() == iso) {
                            dayPages = repository.getPagesForDate(iso, settings.defaultTemplate)
                            currentPageIndex = (dayPages.size - 1).coerceAtLeast(0)
                        }
                    }
                },
                onDeletePage = { idx ->
                    scope.launch {
                        val iso = selectedDate.toString()
                        repository.deletePage(iso, idx)
                        if (selectedDate.toString() == iso) {
                            dayPages = repository.getPagesForDate(iso, settings.defaultTemplate)
                            currentPageIndex = (idx - 1).coerceIn(0, (dayPages.size - 1).coerceAtLeast(0))
                            syncReloadToken++
                        }
                    }
                },
                onSavePageStrokes = { dIso, pIdx, tpl, strokes ->
                    scope.launch {
                        repository.savePage(dIso, pIdx, tpl, strokes)
                        if (dIso == selectedDate.toString()) {
                            dayPages = dayPages.map { p ->
                                if (p.dateIso == dIso && p.pageIndex == pIdx) p.copy(template = tpl, strokes = strokes) else p
                            }
                        }
                        activityRefreshTick++
                        if (pIdx == 0) {
                            scheduleAutoSyncToDayNotes()
                        }
                    }
                },
                onUpdateDailyNoteText = { newText ->
                    dailyNoteText = newText
                    val iso = selectedDate.toString()
                    noteSaveJob?.cancel()
                    noteSaveJob = scope.launch {
                        delay(550L)
                        repository.saveDailyNote(iso, newText)
                        activityRefreshTick++
                        scheduleAutoSyncToDayNotes()
                    }
                },
                onToggleStylusOnly = { updateSettings(settings.copy(stylusOnly = it)) },
                onRunHandwritingOcr = { pngBytes, dateIso ->
                    if (settings.geminiApiKey.isBlank()) {
                        showBanner(QalamStrings.needApiKeyMsg(lang))
                        return@DayScreen
                    }
                    scope.launch {
                        aiBusyMessage = if (lang == AppLanguage.AR) "جارٍ قراءة الخط اليدوي بواسطة Gemini..." else "Reading handwriting with Gemini Vision..."
                        val res = geminiClient.recognizeHandwriting(
                            apiKey = settings.geminiApiKey,
                            model = settings.geminiModel,
                            pngBytes = pngBytes,
                            referenceDateIso = dateIso,
                            uiLanguage = lang
                        )
                        aiBusyMessage = null
                        res.onSuccess { ocr ->
                            if (ocr.text.isNotBlank()) {
                                val updated = repository.appendToDailyNote(dateIso, ocr.text)
                                if (dateIso == selectedDate.toString()) dailyNoteText = updated.textContent
                                activityRefreshTick++
                            }
                            if (ocr.extractedItems.isNotEmpty()) pendingExtractedItems = ocr.extractedItems
                            showBanner(
                                if (lang == AppLanguage.AR) "تم تحويل الخط اليدوي إلى نص وحفظه في ملاحظات اليوم."
                                else "Handwriting transcribed into Daily Typed Notes."
                            )
                        }.onFailure { err ->
                            showBanner("OCR Error: ${err.message}")
                        }
                    }
                },
                onExtractFromDailyNotes = { text, dateIso ->
                    if (settings.geminiApiKey.isBlank()) {
                        showBanner(QalamStrings.needApiKeyMsg(lang))
                        return@DayScreen
                    }
                    scope.launch {
                        aiBusyMessage = if (lang == AppLanguage.AR) "جارٍ استخراج المواعيد والمهام..." else "Extracting appointments & tasks with Gemini..."
                        val res = geminiClient.extractAppointmentsFromText(
                            apiKey = settings.geminiApiKey,
                            model = settings.geminiModel,
                            text = text,
                            referenceDateIso = dateIso
                        )
                        aiBusyMessage = null
                        res.onSuccess { items ->
                            if (items.isEmpty()) {
                                showBanner(
                                    if (lang == AppLanguage.AR) "لم يتم العثور على مواعيد أو مهام في النص."
                                    else "No appointments or tasks detected in the notes."
                                )
                            } else {
                                pendingExtractedItems = items
                            }
                        }.onFailure { err ->
                            showBanner("AI Error: ${err.message}")
                        }
                    }
                },
                onUpsertAppointment = { saveAndScheduleAppointment(it) },
                onDeleteAppointment = { id ->
                    scope.launch {
                        ReminderScheduler.cancel(context, id)
                        repository.deleteAppointment(id)
                        reloadAllAppointments()
                    }
                },
                onSyncAppointmentToCalendar = ::syncSingleAppointment,
                onShowMessage = ::showBanner,
                onShowQuietHeaderHint = { quietHeaderHint = it }
            )

            MainDestination.WEEK -> WeekScreen(
                selectedDate = selectedDate,
                settings = settings,
                activityMap = activityMap,
                onChangeReferenceDate = { navigateToDate(it, openDayTab = false) },
                onJumpToDay = { date -> navigateToDate(date, openDayTab = true) }
            )

            MainDestination.MONTH -> MonthScreen(
                displayedMonth = displayedMonth,
                selectedDate = selectedDate,
                settings = settings,
                activityMap = activityMap,
                onChangeMonth = { displayedMonth = it },
                onJumpToDay = { date -> navigateToDate(date, openDayTab = true) }
            )

            MainDestination.YEAR -> YearScreen(
                displayedYear = displayedYear,
                settings = settings,
                onChangeYear = { displayedYear = it },
                onOpenMonth = { ym ->
                    displayedMonth = ym
                    destination = MainDestination.MONTH
                },
                onJumpToDay = { date -> navigateToDate(date, openDayTab = true) },
                onOpenHolidaysTab = { destination = MainDestination.HOLIDAYS }
            )

            MainDestination.HOLIDAYS -> HolidaysScreen(
                displayedYear = displayedYear,
                settings = settings,
                onChangeYear = { displayedYear = it },
                onJumpToDay = { date -> navigateToDate(date, openDayTab = true) }
            )

            MainDestination.AGENDA -> AgendaScreen(
                allAppointments = allAppointments,
                settings = settings,
                onUpsertAppointment = { saveAndScheduleAppointment(it) },
                onDeleteAppointment = { id ->
                    scope.launch {
                        ReminderScheduler.cancel(context, id)
                        repository.deleteAppointment(id)
                        reloadAllAppointments()
                    }
                },
                onSyncAppointment = ::syncSingleAppointment,
                onSyncAllAppointments = { list ->
                    val action: () -> Unit = {
                        scope.launch {
                            var syncedCount = 0
                            for (item in list) {
                                val res = withContext(Dispatchers.IO) {
                                    DeviceCalendarSync.syncAppointment(context, item, settings.selectedCalendarId)
                                }
                                res.onSuccess { eid ->
                                    repository.upsertAppointment(item.copy(calendarEventId = eid))
                                    syncedCount++
                                }
                            }
                            reloadAllAppointments()
                            showBanner(
                                if (lang == AppLanguage.AR) "تمت مزامنة $syncedCount عنصر مع تقويم الجهاز."
                                else "Synced $syncedCount item(s) to Device Calendar."
                            )
                        }
                    }
                    if (DeviceCalendarSync.hasCalendarPermissions(context)) action()
                    else {
                        pendingCalendarSyncAction = action
                        calendarPermLauncher.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR))
                    }
                },
                onOpenDateInDayView = { date -> navigateToDate(date, openDayTab = true) }
            )

            MainDestination.PEOPLE -> PeopleScreen(
                settings = settings,
                people = people,
                onUpsertPerson = { p ->
                    scope.launch {
                        repository.upsertPerson(p)
                        people = repository.getAllPeople()
                    }
                },
                onDeletePerson = { name ->
                    scope.launch {
                        repository.deletePerson(name)
                        people = repository.getAllPeople()
                    }
                },
                onInsertTagToDay = { tag ->
                    scope.launch {
                        val updated = repository.appendToDailyNote(selectedDate.toString(), tag)
                        dailyNoteText = updated.textContent
                        allDailyNotes = withContext(Dispatchers.IO) { repository.getAllNonEmptyDailyNotesSync().values.toList() }
                        showBanner(if (lang == AppLanguage.AR) "تم إدراج $tag في ملاحظات اليوم." else "Inserted $tag into Daily Notes.")
                        destination = MainDestination.DAY
                    }
                }
            )

            MainDestination.SEARCH -> SearchScreen(
                settings = settings,
                allDailyNotes = allDailyNotes,
                allAppointments = allAppointments,
                allMeetings = meetings,
                dayNotesArchive = dayNotesArchive,
                onJumpToDay = { date -> navigateToDate(date, openDayTab = true) },
                onOpenMeeting = { mId ->
                    selectedMeetingId = mId
                    destination = MainDestination.MEETINGS
                }
            )

            MainDestination.MEETINGS -> MeetingsScreen(
                meetings = meetings,
                selectedMeetingId = selectedMeetingId,
                settings = settings,
                audioController = audioController,
                recorderState = recorderState,
                recordingSeconds = recordingSeconds,
                aiBusyMessage = aiBusyMessage,
                onSelectMeeting = { selectedMeetingId = it },
                onStartRecording = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        startAudioRecordingActual()
                    } else {
                        audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                onPauseRecording = {
                    audioController.pauseRecording()
                    recorderState = RecorderState.PAUSED
                },
                onResumeRecording = {
                    audioController.resumeRecording()
                    recorderState = RecorderState.RECORDING
                },
                onStopRecording = {
                    val savedFile = audioController.stopRecording()
                    val dur = recordingSeconds
                    recorderState = RecorderState.IDLE
                    recordingSeconds = 0
                    if (savedFile != null) {
                        scope.launch {
                            val defaultTitle = if (lang == AppLanguage.AR) "اجتماع $selectedDate" else "Meeting $selectedDate"
                            val created = repository.upsertMeeting(
                                MeetingRecord(
                                    dateIso = selectedDate.toString(),
                                    title = defaultTitle,
                                    audioPath = savedFile.absolutePath,
                                    durationSeconds = dur
                                )
                            )
                            meetings = repository.getAllMeetings()
                            selectedMeetingId = created.id
                            showBanner(
                                if (lang == AppLanguage.AR) "تم حفظ التسجيل الصوتي بدون إنترنت."
                                else "Offline AAC recording saved."
                            )
                        }
                    }
                },
                onImportAudio = { importAudioLauncher.launch(arrayOf("audio/*")) },
                onAnalyzeMeeting = { meeting ->
                    if (settings.geminiApiKey.isBlank()) {
                        showBanner(QalamStrings.needApiKeyMsg(lang))
                        return@MeetingsScreen
                    }
                    val audioFile = meeting.audioPath?.let { File(it) }
                    if (audioFile == null || !audioFile.exists()) {
                        showBanner(if (lang == AppLanguage.AR) "الملف الصوتي غير موجود." else "Audio file not found.")
                        return@MeetingsScreen
                    }
                    scope.launch {
                        aiBusyMessage = if (lang == AppLanguage.AR) "جارٍ التحضير لتحليل الاجتماع..." else "Preparing meeting analysis..."
                        val res = geminiClient.analyzeMeetingAudio(
                            apiKey = settings.geminiApiKey,
                            model = settings.geminiModel,
                            audioFile = audioFile,
                            referenceDateIso = meeting.dateIso,
                            uiLanguage = lang,
                            onStatus = { status -> aiBusyMessage = status }
                        )
                        aiBusyMessage = null
                        res.onSuccess { ai ->
                            val updated = meeting.copy(
                                title = ai.titleSuggestion.ifBlank { meeting.title },
                                transcriptSegments = ai.segments,
                                summary = ai.summary,
                                keyPoints = ai.keyPoints,
                                decisions = ai.decisions,
                                actionItems = ai.actionItems,
                                extractedItems = ai.extractedItems
                            )
                            repository.upsertMeeting(updated)
                            meetings = repository.getAllMeetings()
                            selectedMeetingId = updated.id
                            if (ai.extractedItems.isNotEmpty()) pendingExtractedItems = ai.extractedItems
                            showBanner(
                                if (lang == AppLanguage.AR) "تم التفريغ الصوتي والتلخيص بنجاح."
                                else "Meeting transcribed & summarized successfully."
                            )
                        }.onFailure { err ->
                            showBanner("Meeting AI Error: ${err.message}")
                        }
                    }
                },
                onUpdateMeeting = { m ->
                    scope.launch {
                        repository.upsertMeeting(m)
                        meetings = repository.getAllMeetings()
                    }
                },
                onDeleteMeeting = { m ->
                    scope.launch {
                        m.audioPath?.let { runCatching { File(it).delete() } }
                        repository.deleteMeeting(m.id)
                        meetings = repository.getAllMeetings()
                        selectedMeetingId = meetings.firstOrNull()?.id
                    }
                },
                onCopyToDailyNotes = { m ->
                    scope.launch {
                        val resolveSpeakers: (String) -> String = { raw ->
                            var out = raw
                            m.speakerNames.forEach { (id, name) ->
                                if (name.isNotBlank() && name != id) out = out.replace(id, name)
                            }
                            out
                        }
                        val formatted = buildString {
                            appendLine("=== ${if (lang == AppLanguage.AR) "محضر اجتماع" else "Meeting Minutes"}: ${m.title} ===")
                            if (m.summary.isNotBlank()) {
                                appendLine()
                                appendLine(if (lang == AppLanguage.AR) "الملخص والملاحظات:" else "Summary & Notes:")
                                appendLine(resolveSpeakers(m.summary))
                            }
                            if (m.keyPoints.isNotEmpty()) {
                                appendLine()
                                appendLine(if (lang == AppLanguage.AR) "النقاط الرئيسية:" else "Key Points:")
                                m.keyPoints.forEach { appendLine("• ${resolveSpeakers(it)}") }
                            }
                            if (m.decisions.isNotEmpty()) {
                                appendLine()
                                appendLine(if (lang == AppLanguage.AR) "المتفق عليه / القرارات:" else "Agreed Decisions:")
                                m.decisions.forEach { appendLine("✓ ${resolveSpeakers(it)}") }
                            }
                            if (m.actionItems.isNotEmpty()) {
                                appendLine()
                                appendLine(if (lang == AppLanguage.AR) "المهام الموكلة لكل شخص:" else "Assigned Action Items:")
                                m.actionItems.forEach { appendLine("[ ] ${resolveSpeakers(it)}") }
                            }
                            if (m.transcriptSegments.isNotEmpty()) {
                                appendLine()
                                appendLine(if (lang == AppLanguage.AR) "النص حسب المتحدثين:" else "Transcript by Speaker:")
                                m.transcriptSegments.forEach { seg ->
                                    val sp = m.speakerNames[seg.speakerId]?.ifBlank { seg.speakerId } ?: seg.speakerId
                                    appendLine("[$sp • ${seg.timestamp}] ${seg.text}")
                                }
                            }
                        }.trim()
                        val updated = repository.appendToDailyNote(m.dateIso, formatted)
                        if (m.dateIso == selectedDate.toString()) dailyNoteText = updated.textContent
                        showBanner(
                            if (lang == AppLanguage.AR) "تم نسخ محضر الاجتماع الكامل إلى ملاحظات يوم ${m.dateIso}."
                            else "Copied full meeting minutes to Daily Notes (${m.dateIso})."
                        )
                    }
                },
                onReviewExtractedItems = { pendingExtractedItems = it }
            )

            MainDestination.SETTINGS -> SettingsScreen(
                settings = settings,
                hasCalendarPermission = hasCalendarPerm,
                deviceCalendars = deviceCalendars,
                geminiTestStatus = geminiTestStatus,
                updateStatusMessage = updateStatusMessage,
                availableUpdate = availableUpdate,
                updateDownloadProgress = updateDownloadProgress,
                onUpdateSettings = ::updateSettings,
                onTestGemini = { key, model ->
                    scope.launch {
                        geminiTestStatus = if (lang == AppLanguage.AR) "جارٍ الاختبار..." else "Testing..."
                        val res = geminiClient.testConnection(key, model)
                        geminiTestStatus = res.fold(
                            onSuccess = {
                                if (lang == AppLanguage.AR) "✓ تم الاتصال بنجاح ($model)" else "✓ Connected successfully ($model)"
                            },
                            onFailure = { "✗ ${it.message}" }
                        )
                    }
                },
                onRequestCalendarPermission = {
                    calendarPermLauncher.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR))
                },
                onRefreshDeviceCalendars = {
                    scope.launch {
                        hasCalendarPerm = DeviceCalendarSync.hasCalendarPermissions(context)
                        deviceCalendars = withContext(Dispatchers.IO) { DeviceCalendarSync.listWritableCalendars(context) }
                    }
                },
                onCheckOnlineUpdate = { url ->
                    scope.launch {
                        availableUpdate = null
                        updateStatusMessage = if (lang == AppLanguage.AR) "جارٍ التحقق من التحديثات..." else "Checking for updates..."
                        val res = appUpdater.checkForUpdate(url)
                        res.onSuccess { info ->
                            if (info.isNewerThan(BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME)) {
                                availableUpdate = info
                                updateStatusMessage = if (lang == AppLanguage.AR)
                                    "✓ يتوفر إصدار جديد: ${info.versionName}"
                                else
                                    "✓ New version available: ${info.versionName}"
                            } else {
                                updateStatusMessage = if (lang == AppLanguage.AR)
                                    "✓ لديك أحدث إصدار (${BuildConfig.VERSION_NAME})."
                                else
                                    "✓ You are on the latest version (${BuildConfig.VERSION_NAME})."
                            }
                        }.onFailure { err ->
                            updateStatusMessage = "✗ ${err.message}"
                        }
                    }
                },
                onDownloadAndInstallUpdate = { info ->
                    scope.launch {
                        updateDownloadProgress = 0
                        updateStatusMessage = null
                        val dlRes = appUpdater.downloadApk(context, info.apkUrl) { pct ->
                            updateDownloadProgress = pct
                        }
                        updateDownloadProgress = null
                        dlRes.onSuccess { file ->
                            val launched = appUpdater.launchApkInstaller(context, file)
                            updateStatusMessage = if (launched) {
                                if (lang == AppLanguage.AR) "✓ اكتمل التنزيل — اضغط «تحديث» للتثبيت."
                                else "✓ Download complete — tap Update to install."
                            } else {
                                if (lang == AppLanguage.AR) "يرجى تفعيل إذن «تثبيت التطبيقات غير المعروفة» ثم الضغط على تنزيل وتثبيت مجدداً."
                                else "Please allow 'Install unknown apps' in Android settings, then tap Download & Install again."
                            }
                        }.onFailure { err ->
                            updateStatusMessage = "✗ ${err.message}"
                        }
                    }
                },
                onPickLocalApkUpdate = {
                    localApkLauncher.launch(arrayOf("application/vnd.android.package-archive", "*/*"))
                },
                dayNotesDayCount = dayNotesArchive?.days?.size ?: 0,
                externalFolderFileCount = externalFolderFiles.size,
                onPickDayNotesZip = { dayNotesZipPickerLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                onUnlinkDayNotesZip = {
                    dayNotesArchive = null
                    updateSettings(settings.copy(dayNotesSyncZipUri = "", dayNotesSyncZipName = ""))
                },
                onPickExternalFolder = { externalFolderPickerLauncher.launch(null) },
                onUnlinkExternalFolder = {
                    externalFolderFiles = emptyList()
                    updateSettings(settings.copy(externalNotesTreeUri = "", externalNotesFolderName = ""))
                },
                onRefreshExternalSources = {
                    refreshExternalSources(force = true, showFeedback = true)
                },
                onForceReimportDayNotes = ::forceReimportFromDayNotes
            )
        }
    }

    BooxPlannerTheme {
        CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BooxColors.PaperWhite)
                    .systemBarsPadding()
            ) {
                Column(
                    modifier = Modifier.fillMaxSize()
                ) {
                // 1. Always-visible TOP System Status Row: Date (Gregorian + Hijri), Live Clock, Live Battery %
                TopSystemStatusRow(
                    hijriOffsetDays = settings.hijriOffsetDays,
                    lang = lang
                )
                HorizontalDivider(thickness = 1.dp, color = BooxColors.SlateBorder)

                // 2. Compact App Header with 1-Tap DayNotes Sync + "EN / عربي" Toggle (hidden during Focus Writing Mode)
                if (!isFocusWritingMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(BooxColors.PaperWhite)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = QalamStrings.appName(lang),
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = BooxColors.InkBlack,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            if (quietHeaderHint != null) {
                                Text(
                                    text = quietHeaderHint!!,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BooxColors.Forest,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Instant 1-Tap Bidirectional DayNotes Sync button
                        val isLinked = settings.dayNotesSyncZipUri.isNotBlank()
                        Row(
                            modifier = Modifier
                                .background(
                                    if (isLinked) BooxColors.SubtleTint else BooxColors.PaperWhite,
                                    RoundedCornerShape(6.dp)
                                )
                                .border(
                                    1.25.dp,
                                    if (isLinked) BooxColors.Forest else BooxColors.SlateBorder,
                                    RoundedCornerShape(6.dp)
                                )
                                .clickable(enabled = !isExternalScanning) {
                                    if (isLinked) {
                                        refreshExternalSources(force = true, showFeedback = true)
                                    } else {
                                        dayNotesZipPickerLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = if (lang == AppLanguage.AR) "مزامنة DayNotes" else "Sync DayNotes",
                                tint = if (isLinked) BooxColors.Forest else BooxColors.Navy,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = when {
                                    isExternalScanning -> if (lang == AppLanguage.AR) "مزامنة..." else "Syncing..."
                                    isLinked -> if (lang == AppLanguage.AR) "مزامنة" else "Sync"
                                    else -> if (lang == AppLanguage.AR) "ربط DayNotes" else "Link DayNotes"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isLinked) BooxColors.Forest else BooxColors.Navy,
                                maxLines = 1
                            )
                        }

                        BooxOutlinedButton(
                            text = QalamStrings.langToggleLabel(lang),
                            borderColor = BooxColors.InkBlack,
                            textColor = BooxColors.InkBlack,
                            onClick = { updateSettings(settings.copy(language = settings.language.toggled())) }
                        )
                    }
                    HorizontalDivider(thickness = 1.5.dp, color = BooxColors.BorderStrong)
                }

                // 3. Adaptive Navigation (Landscape >= 760dp -> Slim 68dp Side Rail; Portrait -> Scrollable TOP Bar; Hidden in Focus Mode!)
                //    (Status & sync banners now float as overlays above the app so the canvas NEVER shifts!)
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val useSideRail = maxWidth >= 760.dp

                    if (useSideRail) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            if (!isFocusWritingMode) {
                                Column(
                                    modifier = Modifier
                                        .width(68.dp)
                                        .fillMaxHeight()
                                        .background(BooxColors.PaperWhite)
                                        .verticalScroll(rememberScrollState())
                                        .padding(vertical = 6.dp, horizontal = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    MainDestination.entries.forEach { dest ->
                                        val selected = destination == dest
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(
                                                    if (selected) BooxColors.InkBlack else BooxColors.PaperWhite,
                                                    RoundedCornerShape(6.dp)
                                                )
                                                .border(
                                                    1.25.dp,
                                                    if (selected) BooxColors.InkBlack else BooxColors.SlateBorder,
                                                    RoundedCornerShape(6.dp)
                                                )
                                                .clickable { destination = dest }
                                                .padding(vertical = 8.dp, horizontal = 2.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Icon(
                                                imageVector = navIcon(dest),
                                                contentDescription = QalamStrings.navLabel(dest, lang),
                                                tint = if (selected) BooxColors.PaperWhite else BooxColors.InkBlack,
                                                modifier = Modifier.size(19.dp)
                                            )
                                            Text(
                                                text = QalamStrings.navLabel(dest, lang),
                                                color = if (selected) BooxColors.PaperWhite else BooxColors.InkBlack,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                VerticalDivider(thickness = 1.5.dp, color = BooxColors.BorderStrong)
                            }
                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                RenderActiveDestination()
                            }
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            if (!isFocusWritingMode) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(BooxColors.PaperWhite)
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 6.dp, vertical = 5.dp),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MainDestination.entries.forEach { dest ->
                                        val selected = destination == dest
                                        Row(
                                            modifier = Modifier
                                                .background(
                                                    if (selected) BooxColors.InkBlack else BooxColors.PaperWhite,
                                                    RoundedCornerShape(6.dp)
                                                )
                                                .border(
                                                    1.25.dp,
                                                    if (selected) BooxColors.InkBlack else BooxColors.SlateBorder,
                                                    RoundedCornerShape(6.dp)
                                                )
                                                .clickable { destination = dest }
                                                .padding(horizontal = 9.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = navIcon(dest),
                                                contentDescription = null,
                                                tint = if (selected) BooxColors.PaperWhite else BooxColors.InkBlack,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = QalamStrings.navLabel(dest, lang),
                                                color = if (selected) BooxColors.PaperWhite else BooxColors.InkBlack,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(thickness = 1.25.dp, color = BooxColors.SlateBorder)
                            }
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                RenderActiveDestination()
                            }
                        }
                    }
                }
            }

                // Floating Overlay Notifications (NEVER shifts layout or misaligns handwriting lines!)
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 42.dp, start = 16.dp, end = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (aiBusyMessage != null) {
                        Row(
                            modifier = Modifier
                                .background(BooxColors.PaperWhite, RoundedCornerShape(8.dp))
                                .border(1.5.dp, BooxColors.Navy, RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Sync, contentDescription = null, tint = BooxColors.Navy, modifier = Modifier.size(16.dp))
                            Text(
                                text = aiBusyMessage!!,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = BooxColors.Navy
                            )
                        }
                    }
                    if (statusBanner != null) {
                        Row(
                            modifier = Modifier
                                .background(BooxColors.PaperWhite, RoundedCornerShape(8.dp))
                                .border(1.5.dp, BooxColors.InkBlack, RoundedCornerShape(8.dp))
                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = statusBanner!!,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BooxColors.InkBlack
                            )
                            IconButton(onClick = { statusBanner = null }, modifier = Modifier.size(26.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Close", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // Shared AI Extracted Appointments & Tasks Review Checklist Dialog
            pendingExtractedItems?.let { items ->
                ExtractedItemsReviewDialog(
                    items = items,
                    lang = lang,
                    defaultSyncCalendar = settings.autoSyncCalendar && hasCalendarPerm,
                    onDismiss = { pendingExtractedItems = null },
                    onConfirm = { selected, syncCal ->
                        pendingExtractedItems = null
                        selected.forEach { ext ->
                            saveAndScheduleAppointment(
                                Appointment(
                                    title = ext.title,
                                    dateIso = ext.dateIso.ifBlank { selectedDate.toString() },
                                    startTime = ext.startTime,
                                    endTime = ext.endTime,
                                    location = ext.location,
                                    notes = ext.notes,
                                    isTask = ext.isTask,
                                    reminderMinutesBefore = if (ext.startTime != null) 15 else null
                                ),
                                forceSyncCalendar = syncCal
                            )
                        }
                        showBanner(
                            if (lang == AppLanguage.AR) "تم حفظ ${selected.size} موعد/مهمة في جدولك."
                            else "Saved ${selected.size} extracted item(s) to your planner."
                        )
                    }
                )
            }
        }
    }
}

private fun navIcon(dest: MainDestination): ImageVector = when (dest) {
    MainDestination.DAY -> Icons.Default.CalendarToday
    MainDestination.WEEK -> Icons.Default.CalendarViewWeek
    MainDestination.MONTH -> Icons.Default.CalendarMonth
    MainDestination.YEAR -> Icons.Default.CalendarViewMonth
    MainDestination.HOLIDAYS -> Icons.Default.Celebration
    MainDestination.AGENDA -> Icons.AutoMirrored.Filled.EventNote
    MainDestination.PEOPLE -> Icons.Default.People
    MainDestination.SEARCH -> Icons.Default.Search
    MainDestination.MEETINGS -> Icons.Default.Mic
    MainDestination.SETTINGS -> Icons.Default.Settings
}
