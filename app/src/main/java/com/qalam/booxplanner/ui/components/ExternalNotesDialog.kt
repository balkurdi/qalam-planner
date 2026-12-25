package com.qalam.booxplanner.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.qalam.booxplanner.data.DayNotesZipReader
import com.qalam.booxplanner.data.ExternalNoteFile
import com.qalam.booxplanner.data.ExternalNoteKind
import com.qalam.booxplanner.data.ExternalNotesManager
import com.qalam.booxplanner.model.AppLanguage
import com.qalam.booxplanner.ui.theme.BooxColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class ReaderSourceTab {
    DAYNOTES_ZIP,
    EXTERNAL_FOLDER
}

@Composable
fun ExternalNotesViewerDialog(
    selectedDateIso: String,
    dayNotesZipName: String,
    isDayNotesZipLinked: Boolean,
    dayNotesArchive: DayNotesZipReader.DnArchive?,
    linkedFolderName: String,
    isFolderLinked: Boolean,
    allExternalFiles: List<ExternalNoteFile>,
    isScanning: Boolean,
    lang: AppLanguage,
    onDismiss: () -> Unit,
    onPickDayNotesZip: () -> Unit,
    onPickFolder: () -> Unit,
    onRefreshAll: () -> Unit,
    onRunOcrOnPng: (pngBytes: ByteArray, dateIso: String) -> Unit,
    onCopyTextToDailyNote: (text: String) -> Unit,
    onExtractAppointmentsFromText: (text: String, dateIso: String) -> Unit
) {
    val hasDnPageToday = dayNotesArchive?.days?.containsKey(selectedDateIso) == true
    val hasFolderToday = remember(allExternalFiles, selectedDateIso) {
        allExternalFiles.any { it.matchedDateIso == selectedDateIso }
    }
    var activeTab by remember {
        mutableStateOf(
            when {
                hasDnPageToday || isDayNotesZipLinked || !isFolderLinked -> ReaderSourceTab.DAYNOTES_ZIP
                hasFolderToday || isFolderLinked -> ReaderSourceTab.EXTERNAL_FOLDER
                else -> ReaderSourceTab.DAYNOTES_ZIP
            }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f)
                .background(BooxColors.PaperWhite, RoundedCornerShape(8.dp))
                .border(2.dp, BooxColors.InkBlack, RoundedCornerShape(8.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (activeTab == ReaderSourceTab.DAYNOTES_ZIP) Icons.Default.MenuBook else Icons.Default.FolderOpen,
                        contentDescription = null,
                        tint = BooxColors.Navy,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = if (lang == AppLanguage.AR) "مزامنة DayNotes الفورية وملفات BOOX"
                            else "Instant DayNotes Sync & External Notes",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = BooxColors.InkBlack,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (lang == AppLanguage.AR)
                                "مزامنة فورية (قراءة وكتابة) عبر daynotes-sync.zip — الأحدث يفوز لكل يوم"
                            else
                                "Instant bidirectional (Read & Write) sync via daynotes-sync.zip — newest wins per day",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BooxColors.Forest
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = onRefreshAll, enabled = !isScanning, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
            }

            // Source tabs: DayNotes Sync ZIP vs External Folder (BOOX Notes / PDF / PNG)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val dnCount = dayNotesArchive?.days?.size ?: 0
                BooxChip(
                    label = if (lang == AppLanguage.AR) "📖 DayNotes ($dnCount يوم)" else "📖 DayNotes ($dnCount days)",
                    selected = activeTab == ReaderSourceTab.DAYNOTES_ZIP,
                    onClick = { activeTab = ReaderSourceTab.DAYNOTES_ZIP },
                    accentColor = BooxColors.Navy
                )
                BooxChip(
                    label = if (lang == AppLanguage.AR) "📂 مجلد خارجي (${allExternalFiles.size})" else "📂 External Folder (${allExternalFiles.size})",
                    selected = activeTab == ReaderSourceTab.EXTERNAL_FOLDER,
                    onClick = { activeTab = ReaderSourceTab.EXTERNAL_FOLDER },
                    accentColor = BooxColors.InkBlack
                )
                if (isScanning) {
                    Text(
                        text = if (lang == AppLanguage.AR) "جارٍ القراءة..." else "Syncing...",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = BooxColors.Navy
                    )
                }
            }

            HorizontalDivider(color = BooxColors.SlateBorder)

            when (activeTab) {
                ReaderSourceTab.DAYNOTES_ZIP -> DayNotesZipTabContent(
                    selectedDateIso = selectedDateIso,
                    zipName = dayNotesZipName,
                    isLinked = isDayNotesZipLinked,
                    archive = dayNotesArchive,
                    lang = lang,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    onPickZip = onPickDayNotesZip,
                    onRunOcrOnPng = { png, dIso ->
                        onDismiss()
                        onRunOcrOnPng(png, dIso)
                    },
                    onCopyTextToDailyNote = { txt ->
                        onCopyTextToDailyNote(txt)
                        onDismiss()
                    },
                    onExtractAppointmentsFromText = { txt, dIso ->
                        onDismiss()
                        onExtractAppointmentsFromText(txt, dIso)
                    }
                )

                ReaderSourceTab.EXTERNAL_FOLDER -> ExternalFolderTabContent(
                    selectedDateIso = selectedDateIso,
                    linkedFolderName = linkedFolderName,
                    isFolderLinked = isFolderLinked,
                    allExternalFiles = allExternalFiles,
                    lang = lang,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    onPickFolder = onPickFolder,
                    onRunOcrOnPng = { png, dIso ->
                        onDismiss()
                        onRunOcrOnPng(png, dIso)
                    },
                    onCopyTextToDailyNote = { txt ->
                        onCopyTextToDailyNote(txt)
                        onDismiss()
                    },
                    onExtractAppointmentsFromText = { txt, dIso ->
                        onDismiss()
                        onExtractAppointmentsFromText(txt, dIso)
                    }
                )
            }
        }
    }
}

@Composable
private fun DayNotesZipTabContent(
    selectedDateIso: String,
    zipName: String,
    isLinked: Boolean,
    archive: DayNotesZipReader.DnArchive?,
    lang: AppLanguage,
    modifier: Modifier = Modifier,
    onPickZip: () -> Unit,
    onRunOcrOnPng: (pngBytes: ByteArray, dateIso: String) -> Unit,
    onCopyTextToDailyNote: (text: String) -> Unit,
    onExtractAppointmentsFromText: (text: String, dateIso: String) -> Unit
) {
    val allDates = remember(archive) {
        archive?.days?.keys?.sortedDescending().orEmpty()
    }
    var viewedDateIso by remember(selectedDateIso, allDates) {
        mutableStateOf(
            if (archive?.days?.containsKey(selectedDateIso) == true) selectedDateIso
            else allDates.firstOrNull() ?: selectedDateIso
        )
    }
    val viewedPage = archive?.days?.get(viewedDateIso)

    var renderedBitmap by remember(viewedDateIso, archive) { mutableStateOf<Bitmap?>(null) }
    var isRendering by remember(viewedDateIso, archive) { mutableStateOf(false) }

    DisposableEffect(renderedBitmap) {
        val current = renderedBitmap
        onDispose {
            if (current != null && !current.isRecycled) current.recycle()
        }
    }

    LaunchedEffect(viewedPage, archive?.imagesDir) {
        val page = viewedPage ?: run {
            renderedBitmap = null
            return@LaunchedEffect
        }
        isRendering = true
        renderedBitmap = withContext(Dispatchers.IO) {
            DayNotesZipReader.renderPageToBitmap(
                page = page,
                imagesDir = archive?.imagesDir,
                targetWidthPx = 1400,
                drawRuledLines = true
            )
        }
        isRendering = false
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!isLinked) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(20.dp)
                ) {
                    Icon(Icons.Default.MenuBook, contentDescription = null, tint = BooxColors.Navy, modifier = Modifier.size(48.dp))
                    Text(
                        text = if (lang == AppLanguage.AR)
                            "اختر ملف daynotes-sync.zip (من Google Drive) أو أي نسخة احتياطية daynotes-backup-*.zip مرة واحدة فقط — وسيعرض «مفكرة قلم» كل صفحاتك المكتوبة بخط اليد في DayNotes أولاً بأول للقراءة فقط مع تحويل الخط لنص ومواعيد عبر Gemini!"
                        else
                            "Pick your DayNotes daynotes-sync.zip (from Google Drive) or daynotes-backup-*.zip once — Qalam Planner will continuously display all your DayNotes handwritten pages read-only with 1-tap Gemini OCR!",
                        fontSize = 14.sp,
                        color = BooxColors.InkBlack
                    )
                    BooxPrimaryButton(
                        text = if (lang == AppLanguage.AR) "اختيار ملف daynotes-sync.zip الآن" else "Select daynotes-sync.zip Now",
                        containerColor = BooxColors.Navy,
                        onClick = onPickZip
                    )
                }
            }
            return
        }

        // Linked file header + Change button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (lang == AppLanguage.AR) "الملف: $zipName (${allDates.size} يوم)" else "File: $zipName (${allDates.size} days)",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = BooxColors.Navy,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            BooxOutlinedButton(
                text = if (lang == AppLanguage.AR) "تغيير الملف" else "Change File",
                onClick = onPickZip
            )
        }

        if (allDates.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .border(1.dp, BooxColors.SlateBorder, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (lang == AppLanguage.AR)
                        "لم يتم العثور على صفحات مكتوبة داخل هذا الملف. تأكد من اختيار daynotes-sync.zip أو daynotes-backup-*.zip."
                    else
                        "No DayNotes pages found inside this zip. Please select daynotes-sync.zip or daynotes-backup-*.zip.",
                    fontSize = 13.sp,
                    color = BooxColors.SlateDark
                )
            }
            return
        }

        // Day selector strip (all DayNotes days, with current date highlighted)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            allDates.forEach { dIso ->
                val isSel = dIso == viewedDateIso
                val isCurrentDay = dIso == selectedDateIso
                val p = archive?.days?.get(dIso)
                val badge = buildString {
                    append(dIso)
                    if (isCurrentDay) append(if (lang == AppLanguage.AR) " • اليوم" else " • Selected")
                    if (p != null && p.boxes.isNotEmpty()) append(" ☑${p.boxes.size}")
                }
                BooxChip(
                    label = badge,
                    selected = isSel,
                    onClick = { viewedDateIso = dIso },
                    accentColor = if (isCurrentDay) BooxColors.Crimson else BooxColors.Navy
                )
            }
        }

        // Rendered crisp scrollable DayNotes page
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(BooxColors.PaperWhite, RoundedCornerShape(6.dp))
                .border(1.5.dp, BooxColors.BorderStrong, RoundedCornerShape(6.dp))
                .padding(4.dp)
        ) {
            when {
                isRendering -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (lang == AppLanguage.AR) "جارٍ عرض صفحة DayNotes..." else "Rendering DayNotes page...",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = BooxColors.Navy
                        )
                    }
                }
                renderedBitmap != null && !renderedBitmap!!.isRecycled -> {
                    val bmp = renderedBitmap!!
                    val ratio = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()).coerceIn(0.2f, 2f)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (viewedPage != null && viewedPage.text.isNotBlank()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(BooxColors.SubtleTint, RoundedCornerShape(4.dp))
                                    .border(1.dp, BooxColors.SlateBorder, RoundedCornerShape(4.dp))
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = if (lang == AppLanguage.AR) "النص المكتوب بالكيبورد في DayNotes:" else "DayNotes Typed Text:",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BooxColors.Navy
                                )
                                Text(text = viewedPage.text, fontSize = 13.sp, color = BooxColors.InkBlack)
                            }
                        }
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "DayNotes $viewedDateIso",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(ratio)
                        )
                    }
                }
            }
        }

        // Bottom actions: 1-tap Gemini OCR on DayNotes handwriting + copy typed text
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (viewedPage != null && viewedPage.text.isNotBlank()) {
                    BooxOutlinedButton(
                        text = if (lang == AppLanguage.AR) "نسخ النص لملاحظاتي" else "Copy Text",
                        onClick = { onCopyTextToDailyNote(viewedPage.text) }
                    )
                }
                if (viewedPage != null && viewedPage.strokes.isNotEmpty()) {
                    BooxPrimaryButton(
                        text = if (lang == AppLanguage.AR) "قراءة خط DayNotes بالذكاء الاصطناعي (AI OCR)"
                        else "Read DayNotes Handwriting (AI OCR)",
                        containerColor = BooxColors.Navy,
                        onClick = {
                            val cleanBmp = DayNotesZipReader.renderPageToBitmap(
                                page = viewedPage,
                                imagesDir = archive?.imagesDir,
                                targetWidthPx = 1400,
                                drawRuledLines = false
                            )
                            val png = DayNotesZipReader.bitmapToPngBytes(cleanBmp)
                            cleanBmp.recycle()
                            onRunOcrOnPng(png, viewedDateIso)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ExternalFolderTabContent(
    selectedDateIso: String,
    linkedFolderName: String,
    isFolderLinked: Boolean,
    allExternalFiles: List<ExternalNoteFile>,
    lang: AppLanguage,
    modifier: Modifier = Modifier,
    onPickFolder: () -> Unit,
    onRunOcrOnPng: (pngBytes: ByteArray, dateIso: String) -> Unit,
    onCopyTextToDailyNote: (text: String) -> Unit,
    onExtractAppointmentsFromText: (text: String, dateIso: String) -> Unit
) {
    val context = LocalContext.current
    val dayFiles = remember(allExternalFiles, selectedDateIso) {
        allExternalFiles.filter { it.matchedDateIso == selectedDateIso }
    }
    var showAllFiles by remember(dayFiles.isEmpty()) { mutableStateOf(dayFiles.isEmpty()) }
    val visibleFiles = if (showAllFiles) allExternalFiles else dayFiles

    var selectedFileUri by remember(visibleFiles) { mutableStateOf(visibleFiles.firstOrNull()?.uriString) }
    val selectedFile = visibleFiles.firstOrNull { it.uriString == selectedFileUri } ?: visibleFiles.firstOrNull()

    var pdfPageIndex by remember(selectedFile?.uriString) { mutableIntStateOf(0) }
    var totalPdfPages by remember(selectedFile?.uriString) { mutableIntStateOf(1) }
    var renderedBitmap by remember(selectedFile?.uriString, pdfPageIndex) { mutableStateOf<Bitmap?>(null) }
    var loadedText by remember(selectedFile?.uriString) { mutableStateOf<String?>(null) }
    var loadError by remember(selectedFile?.uriString, pdfPageIndex) { mutableStateOf<String?>(null) }
    var isLoadingPage by remember(selectedFile?.uriString, pdfPageIndex) { mutableStateOf(false) }

    DisposableEffect(renderedBitmap) {
        val current = renderedBitmap
        onDispose {
            if (current != null && !current.isRecycled) current.recycle()
        }
    }

    LaunchedEffect(selectedFile?.uriString, pdfPageIndex) {
        val file = selectedFile ?: return@LaunchedEffect
        isLoadingPage = true
        loadError = null
        if (file.kind == ExternalNoteKind.TEXT) {
            renderedBitmap = null
            totalPdfPages = 1
            val res = withContext(Dispatchers.IO) { ExternalNotesManager.readTextContent(context, file) }
            res.onSuccess { loadedText = it }.onFailure { loadError = it.message }
        } else {
            loadedText = null
            val res = withContext(Dispatchers.IO) {
                ExternalNotesManager.renderPageToBitmap(context, file, pdfPageIndex, maxDimensionPx = 1800)
            }
            res.onSuccess { page ->
                renderedBitmap = page.bitmap
                totalPdfPages = page.totalPages
            }.onFailure { loadError = it.message }
        }
        isLoadingPage = false
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!isFolderLinked) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(20.dp)
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, tint = BooxColors.Navy, modifier = Modifier.size(48.dp))
                    Text(
                        text = if (lang == AppLanguage.AR)
                            "اربط مجلد التصدير التلقائي (مثل مجلد BOOX Notes أو Download/DayNotes) لقراءة ملفات PDF والصور (PNG/JPG) والنصوص تلقائياً."
                        else
                            "Link an export folder (such as BOOX Notes or Download/DayNotes) to automatically view PDF, PNG/JPG, and TXT pages.",
                        fontSize = 14.sp,
                        color = BooxColors.InkBlack
                    )
                    BooxPrimaryButton(
                        text = if (lang == AppLanguage.AR) "اختيار مجلد الآن" else "Select Folder Now",
                        containerColor = BooxColors.Navy,
                        onClick = onPickFolder
                    )
                }
            }
            return
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BooxChip(
                    label = if (lang == AppLanguage.AR) "هذا اليوم (${dayFiles.size})" else "This Day (${dayFiles.size})",
                    selected = !showAllFiles,
                    onClick = { showAllFiles = false },
                    accentColor = BooxColors.Navy
                )
                BooxChip(
                    label = if (lang == AppLanguage.AR) "الكل (${allExternalFiles.size})" else "All (${allExternalFiles.size})",
                    selected = showAllFiles,
                    onClick = { showAllFiles = true },
                    accentColor = BooxColors.InkBlack
                )
            }
            BooxOutlinedButton(
                text = if (lang == AppLanguage.AR) "تغيير المجلد ($linkedFolderName)" else "Folder: $linkedFolderName",
                onClick = onPickFolder
            )
        }

        if (visibleFiles.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .border(1.dp, BooxColors.SlateBorder, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (lang == AppLanguage.AR) "لا توجد ملفات PDF أو صور مطابقة حالياً." else "No matching PDF or image files found.",
                    fontSize = 13.sp,
                    color = BooxColors.SlateDark
                )
            }
            return
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            visibleFiles.forEach { file ->
                val isSel = file.uriString == selectedFile?.uriString
                val tag = when (file.kind) {
                    ExternalNoteKind.PDF -> "PDF"
                    ExternalNoteKind.IMAGE -> "IMG"
                    ExternalNoteKind.TEXT -> "TXT"
                }
                BooxChip(
                    label = "[$tag] ${file.displayName}",
                    selected = isSel,
                    onClick = {
                        selectedFileUri = file.uriString
                        pdfPageIndex = 0
                    }
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(BooxColors.PaperWhite, RoundedCornerShape(6.dp))
                .border(1.5.dp, BooxColors.BorderStrong, RoundedCornerShape(6.dp))
                .padding(6.dp),
            contentAlignment = Alignment.Center
        ) {
            when {
                isLoadingPage -> Text(if (lang == AppLanguage.AR) "جارٍ فتح الصفحة..." else "Loading...", fontWeight = FontWeight.Bold, color = BooxColors.Navy)
                loadError != null -> Text("✗ $loadError", color = BooxColors.Crimson)
                selectedFile?.kind == ExternalNoteKind.TEXT -> {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(8.dp)) {
                        Text(loadedText.orEmpty(), fontSize = 14.sp, color = BooxColors.InkBlack)
                    }
                }
                renderedBitmap != null && !renderedBitmap!!.isRecycled -> {
                    Image(
                        bitmap = renderedBitmap!!.asImageBitmap(),
                        contentDescription = selectedFile?.displayName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (selectedFile?.kind == ExternalNoteKind.PDF && totalPdfPages > 1) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.border(1.25.dp, BooxColors.SlateBorder, RoundedCornerShape(6.dp))
                ) {
                    IconButton(onClick = { if (pdfPageIndex > 0) pdfPageIndex-- }, enabled = pdfPageIndex > 0, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Prev page")
                    }
                    Text("${pdfPageIndex + 1} / $totalPdfPages", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { if (pdfPageIndex < totalPdfPages - 1) pdfPageIndex++ }, enabled = pdfPageIndex < totalPdfPages - 1, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next page")
                    }
                }
            } else {
                Spacer(Modifier.height(1.dp))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (selectedFile?.kind == ExternalNoteKind.TEXT && !loadedText.isNullOrBlank()) {
                    BooxOutlinedButton(
                        text = if (lang == AppLanguage.AR) "نسخ لملاحظات اليوم" else "Copy to Notes",
                        onClick = { onCopyTextToDailyNote(loadedText!!) }
                    )
                    BooxPrimaryButton(
                        text = if (lang == AppLanguage.AR) "استخراج المواعيد (AI)" else "Extract Events (AI)",
                        containerColor = BooxColors.Navy,
                        onClick = { onExtractAppointmentsFromText(loadedText!!, selectedDateIso) }
                    )
                } else if (renderedBitmap != null && !renderedBitmap!!.isRecycled) {
                    BooxPrimaryButton(
                        text = if (lang == AppLanguage.AR) "قراءة خط اليد (AI OCR)" else "Read Handwriting (AI OCR)",
                        containerColor = BooxColors.Navy,
                        onClick = {
                            val png = ExternalNotesManager.bitmapToPngBytes(renderedBitmap!!)
                            onRunOcrOnPng(png, selectedDateIso)
                        }
                    )
                }
            }
        }
    }
}
