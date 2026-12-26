package com.qalam.booxplanner.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qalam.booxplanner.audio.MeetingAudioController
import com.qalam.booxplanner.audio.RecorderState
import com.qalam.booxplanner.date.HijriCalendar
import com.qalam.booxplanner.model.AppLanguage
import com.qalam.booxplanner.model.AppSettings
import com.qalam.booxplanner.model.ExtractedItem
import com.qalam.booxplanner.model.MeetingRecord
import com.qalam.booxplanner.ui.components.BooxCard
import com.qalam.booxplanner.ui.components.BooxOutlinedButton
import com.qalam.booxplanner.ui.components.BooxPrimaryButton
import com.qalam.booxplanner.ui.i18n.QalamStrings
import com.qalam.booxplanner.ui.theme.BooxColors
import kotlinx.coroutines.delay
import java.io.File
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MeetingsScreen(
    meetings: List<MeetingRecord>,
    selectedMeetingId: Long?,
    settings: AppSettings,
    audioController: MeetingAudioController,
    recorderState: RecorderState,
    recordingSeconds: Int,
    aiBusyMessage: String?,
    onSelectMeeting: (Long?) -> Unit,
    onStartRecording: () -> Unit,
    onPauseRecording: () -> Unit,
    onResumeRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onImportAudio: () -> Unit,
    onAnalyzeMeeting: (MeetingRecord) -> Unit,
    onUpdateMeeting: (MeetingRecord) -> Unit,
    onDeleteMeeting: (MeetingRecord) -> Unit,
    onCopyToDailyNotes: (MeetingRecord) -> Unit,
    onReviewExtractedItems: (List<ExtractedItem>) -> Unit
) {
    val lang = settings.language
    val selectedMeeting = meetings.firstOrNull { it.id == selectedMeetingId } ?: meetings.firstOrNull()
    var showRenameSpeakersDialog by remember { mutableStateOf(false) }

    // Playback state tracker
    var isPlaying by remember { mutableStateOf(false) }
    var playbackPosMs by remember { mutableIntStateOf(0) }
    var playbackDurMs by remember { mutableIntStateOf(0) }

    LaunchedEffect(selectedMeeting?.id) {
        audioController.stopPlayback()
        isPlaying = false
        playbackPosMs = 0
        playbackDurMs = 0
    }

    LaunchedEffect(isPlaying, selectedMeeting?.audioPath) {
        while (isPlaying) {
            playbackPosMs = audioController.playbackPositionMs()
            playbackDurMs = audioController.playbackDurationMs()
            if (!audioController.isPlayingPath(selectedMeeting?.audioPath)) {
                isPlaying = false
            }
            delay(350L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BooxColors.PaperWhite)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Offline Voice Recorder & Import Bar
        BooxCard(borderColor = BooxColors.BorderStrong) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = null,
                        tint = if (recorderState == RecorderState.RECORDING) BooxColors.Crimson else BooxColors.InkBlack
                    )
                    Column {
                        Text(
                            text = QalamStrings.recordNewMeeting(lang),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = BooxColors.InkBlack
                        )
                        if (recorderState != RecorderState.IDLE) {
                            val stateText = if (recorderState == RecorderState.PAUSED) {
                                if (lang == AppLanguage.AR) "متوقف مؤقتاً" else "PAUSED"
                            } else {
                                if (lang == AppLanguage.AR) "جارٍ التسجيل" else "RECORDING"
                            }
                            Text(
                                text = "$stateText  •  ${formatDuration(recordingSeconds)}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = BooxColors.Crimson
                            )
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    when (recorderState) {
                        RecorderState.IDLE -> {
                            BooxPrimaryButton(
                                text = QalamStrings.startRecording(lang),
                                containerColor = BooxColors.Crimson,
                                onClick = onStartRecording
                            )
                            BooxOutlinedButton(
                                text = QalamStrings.importAudio(lang),
                                borderColor = BooxColors.Navy,
                                textColor = BooxColors.Navy,
                                onClick = onImportAudio
                            )
                        }

                        RecorderState.RECORDING -> {
                            BooxOutlinedButton(
                                text = QalamStrings.pauseRecording(lang),
                                onClick = onPauseRecording
                            )
                            BooxPrimaryButton(
                                text = QalamStrings.stopAndSave(lang),
                                containerColor = BooxColors.InkBlack,
                                onClick = onStopRecording
                            )
                        }

                        RecorderState.PAUSED -> {
                            BooxOutlinedButton(
                                text = QalamStrings.resumeRecording(lang),
                                borderColor = BooxColors.Forest,
                                textColor = BooxColors.Forest,
                                onClick = onResumeRecording
                            )
                            BooxPrimaryButton(
                                text = QalamStrings.stopAndSave(lang),
                                containerColor = BooxColors.InkBlack,
                                onClick = onStopRecording
                            )
                        }
                    }
                }
            }
        }

        if (meetings.isEmpty()) {
            BooxCard(modifier = Modifier.fillMaxWidth()) {
                Text(QalamStrings.noMeetingsYet(lang), fontSize = 14.sp, color = BooxColors.SlateDark)
            }
        } else {
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val isWide = maxWidth >= 780.dp

                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Left: Meeting List
                        MeetingListPane(
                            meetings = meetings,
                            selectedId = selectedMeeting?.id,
                            settings = settings,
                            onSelect = { onSelectMeeting(it.id) },
                            modifier = Modifier.weight(0.32f).fillMaxHeight()
                        )
                        // Right: Selected Meeting Detail
                        if (selectedMeeting != null) {
                            MeetingDetailPane(
                                meeting = selectedMeeting,
                                settings = settings,
                                isPlaying = isPlaying,
                                playbackPosMs = playbackPosMs,
                                playbackDurMs = playbackDurMs,
                                onTogglePlay = {
                                    val path = selectedMeeting.audioPath ?: return@MeetingDetailPane
                                    if (isPlaying) {
                                        audioController.pausePlayback()
                                        isPlaying = false
                                    } else {
                                        audioController.startOrResumePlayback(path) {
                                            isPlaying = false
                                        }
                                        playbackDurMs = audioController.playbackDurationMs()
                                        isPlaying = true
                                    }
                                },
                                onSeek = { ms ->
                                    audioController.seekTo(ms)
                                    playbackPosMs = ms
                                },
                                onAnalyze = { onAnalyzeMeeting(selectedMeeting) },
                                onRenameSpeakers = { showRenameSpeakersDialog = true },
                                onCopyToDailyNotes = { onCopyToDailyNotes(selectedMeeting) },
                                onReviewEvents = { onReviewExtractedItems(selectedMeeting.extractedItems) },
                                onDelete = {
                                    audioController.stopPlayback()
                                    onDeleteMeeting(selectedMeeting)
                                },
                                modifier = Modifier.weight(0.68f).fillMaxHeight()
                            )
                        }
                    }
                } else {
                    // Portrait stacked: compact list + detail below
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MeetingListPane(
                            meetings = meetings,
                            selectedId = selectedMeeting?.id,
                            settings = settings,
                            onSelect = { onSelectMeeting(it.id) },
                            modifier = Modifier.fillMaxWidth().height(155.dp)
                        )
                        if (selectedMeeting != null) {
                            MeetingDetailPane(
                                meeting = selectedMeeting,
                                settings = settings,
                                isPlaying = isPlaying,
                                playbackPosMs = playbackPosMs,
                                playbackDurMs = playbackDurMs,
                                onTogglePlay = {
                                    val path = selectedMeeting.audioPath ?: return@MeetingDetailPane
                                    if (isPlaying) {
                                        audioController.pausePlayback()
                                        isPlaying = false
                                    } else {
                                        audioController.startOrResumePlayback(path) {
                                            isPlaying = false
                                        }
                                        playbackDurMs = audioController.playbackDurationMs()
                                        isPlaying = true
                                    }
                                },
                                onSeek = { ms ->
                                    audioController.seekTo(ms)
                                    playbackPosMs = ms
                                },
                                onAnalyze = { onAnalyzeMeeting(selectedMeeting) },
                                onRenameSpeakers = { showRenameSpeakersDialog = true },
                                onCopyToDailyNotes = { onCopyToDailyNotes(selectedMeeting) },
                                onReviewEvents = { onReviewExtractedItems(selectedMeeting.extractedItems) },
                                onDelete = {
                                    audioController.stopPlayback()
                                    onDeleteMeeting(selectedMeeting)
                                },
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRenameSpeakersDialog && selectedMeeting != null) {
        val uniqueIds = selectedMeeting.transcriptSegments.map { it.speakerId }.distinct()
        SpeakerRenameDialog(
            speakerIds = uniqueIds,
            currentMap = selectedMeeting.speakerNames,
            lang = lang,
            onDismiss = { showRenameSpeakersDialog = false },
            onSave = { updatedMap ->
                showRenameSpeakersDialog = false
                onUpdateMeeting(selectedMeeting.copy(speakerNames = updatedMap))
            }
        )
    }
}

@Composable
private fun MeetingListPane(
    meetings: List<MeetingRecord>,
    selectedId: Long?,
    settings: AppSettings,
    onSelect: (MeetingRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = settings.language
    LazyColumn(
        modifier = modifier
            .border(1.25.dp, BooxColors.SlateBorder, RoundedCornerShape(6.dp))
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(meetings, key = { it.id }) { m ->
            val isSelected = m.id == selectedId
            val date = runCatching { LocalDate.parse(m.dateIso) }.getOrNull()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (isSelected) BooxColors.SubtleTint else BooxColors.PaperWhite,
                        RoundedCornerShape(6.dp)
                    )
                    .border(
                        if (isSelected) 2.dp else 1.dp,
                        if (isSelected) BooxColors.InkBlack else BooxColors.SlateBorder,
                        RoundedCornerShape(6.dp)
                    )
                    .clickable { onSelect(m) }
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = m.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = BooxColors.InkBlack,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (date != null) {
                    Text(
                        text = "${HijriCalendar.formatGregorianShort(date, lang)} • ${HijriCalendar.formatHijriShort(date, settings.hijriOffsetDays, lang)}",
                        fontSize = 11.sp,
                        color = BooxColors.Navy
                    )
                }
                Text(
                    text = buildString {
                        append(formatDuration(m.durationSeconds))
                        if (m.transcriptSegments.isNotEmpty()) {
                            append(" • ")
                            append(if (lang == AppLanguage.AR) "مُفرّغ" else "Transcribed")
                        }
                    },
                    fontSize = 11.sp,
                    color = BooxColors.SlateDark
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MeetingDetailPane(
    meeting: MeetingRecord,
    settings: AppSettings,
    isPlaying: Boolean,
    playbackPosMs: Int,
    playbackDurMs: Int,
    onTogglePlay: () -> Unit,
    onSeek: (Int) -> Unit,
    onAnalyze: () -> Unit,
    onRenameSpeakers: () -> Unit,
    onCopyToDailyNotes: () -> Unit,
    onReviewEvents: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = settings.language
    val date = runCatching { LocalDate.parse(meeting.dateIso) }.getOrNull()
    val hasAudioFile = meeting.audioPath?.let { File(it).exists() } == true
    val fileSizeMb = meeting.audioPath?.let { File(it).takeIf(File::exists)?.length() }
        ?.let { "%.1f MB".format(it / (1024.0 * 1024.0)) }

    Column(
        modifier = modifier
            .border(1.25.dp, BooxColors.BorderStrong, RoundedCornerShape(6.dp))
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Title & Dates
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = meeting.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = BooxColors.InkBlack
                )
                if (date != null) {
                    Text(
                        text = "${HijriCalendar.formatGregorianFull(date, lang)}  •  ${HijriCalendar.formatHijriFull(date, settings.hijriOffsetDays, lang)}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = BooxColors.Navy
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = QalamStrings.delete(lang), tint = BooxColors.Crimson)
            }
        }

        // Built-in Audio Playback Bar
        if (hasAudioFile) {
            BooxCard(
                backgroundColor = BooxColors.SubtleTint,
                borderColor = BooxColors.SlateBorder,
                contentPadding = PaddingValues(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onTogglePlay,
                        modifier = Modifier
                            .background(BooxColors.InkBlack, RoundedCornerShape(6.dp))
                            .size(38.dp)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = BooxColors.PaperWhite
                        )
                    }
                    val totalMs = playbackDurMs.coerceAtLeast(meeting.durationSeconds * 1000).coerceAtLeast(1000)
                    Slider(
                        value = playbackPosMs.coerceIn(0, totalMs).toFloat(),
                        onValueChange = { onSeek(it.toInt()) },
                        valueRange = 0f..totalMs.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = BooxColors.InkBlack,
                            activeTrackColor = BooxColors.InkBlack,
                            inactiveTrackColor = BooxColors.SlateBorder
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${formatDuration(playbackPosMs / 1000)} / ${formatDuration(totalMs / 1000)}" +
                            (fileSizeMb?.let { " ($it)" } ?: ""),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = BooxColors.SlateDark
                    )
                }
            }
        }

        // Action Toolbar
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (hasAudioFile) {
                BooxPrimaryButton(
                    text = QalamStrings.transcribeSummarize(lang),
                    containerColor = BooxColors.Navy,
                    onClick = onAnalyze
                )
            }
            if (meeting.transcriptSegments.isNotEmpty()) {
                BooxOutlinedButton(
                    text = QalamStrings.renameSpeakers(lang),
                    onClick = onRenameSpeakers
                )
            }
            if (meeting.summary.isNotBlank() || meeting.actionItems.isNotEmpty()) {
                BooxOutlinedButton(
                    text = QalamStrings.copyToDailyNotes(lang),
                    borderColor = BooxColors.Forest,
                    textColor = BooxColors.Forest,
                    onClick = onCopyToDailyNotes
                )
            }
            if (meeting.extractedItems.isNotEmpty()) {
                BooxOutlinedButton(
                    text = "${QalamStrings.reviewMeetingEvents(lang)} (${meeting.extractedItems.size})",
                    borderColor = BooxColors.Crimson,
                    textColor = BooxColors.Crimson,
                    onClick = onReviewEvents
                )
            }
        }

        // Executive Summary
        if (meeting.summary.isNotBlank()) {
            SectionBlock(title = QalamStrings.executiveSummary(lang)) {
                Text(text = meeting.summary, fontSize = 14.sp, color = BooxColors.InkBlack)
            }
        }

        // Key Points
        if (meeting.keyPoints.isNotEmpty()) {
            SectionBlock(title = QalamStrings.keyPoints(lang)) {
                meeting.keyPoints.forEach { pt ->
                    Text(text = "• $pt", fontSize = 13.sp, color = BooxColors.InkBlack)
                }
            }
        }

        // Decisions
        if (meeting.decisions.isNotEmpty()) {
            SectionBlock(title = QalamStrings.decisions(lang)) {
                meeting.decisions.forEach { d ->
                    Text(text = "✓ $d", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = BooxColors.Forest)
                }
            }
        }

        // Action Items (with speaker names applied!)
        if (meeting.actionItems.isNotEmpty()) {
            SectionBlock(title = QalamStrings.actionItems(lang)) {
                meeting.actionItems.forEach { act ->
                    val resolvedAct = applySpeakerNamesToText(act, meeting.speakerNames)
                    Text(text = "☐ $resolvedAct", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = BooxColors.InkBlack)
                }
            }
        }

        // Timestamped Multi-Speaker Diarization Transcript (color-coded per speaker, tap badge to rename!)
        if (meeting.transcriptSegments.isNotEmpty()) {
            val uniqueSpeakerIds = remember(meeting.transcriptSegments) {
                meeting.transcriptSegments.map { it.speakerId }.distinct()
            }
            val speakerColors = remember(uniqueSpeakerIds) {
                val palette = listOf(
                    BooxColors.Navy,
                    BooxColors.Forest,
                    BooxColors.Crimson,
                    BooxColors.InkBlack,
                    BooxColors.Amber
                )
                uniqueSpeakerIds.mapIndexed { idx, id -> id to palette[idx % palette.size] }.toMap()
            }

            SectionBlock(title = QalamStrings.transcriptTitle(lang)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Speaker legend strip — tap any speaker to rename!
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        uniqueSpeakerIds.forEach { spId ->
                            val spColor = speakerColors[spId] ?: BooxColors.Navy
                            val displayName = meeting.speakerNames[spId]?.ifBlank { spId } ?: spId
                            Box(
                                modifier = Modifier
                                    .background(BooxColors.PaperWhite, RoundedCornerShape(5.dp))
                                    .border(1.5.dp, spColor, RoundedCornerShape(5.dp))
                                    .clickable { onRenameSpeakers() }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "$displayName ✎",
                                    color = spColor,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    meeting.transcriptSegments.forEach { seg ->
                        val spColor = speakerColors[seg.speakerId] ?: BooxColors.Navy
                        val displaySpeaker = meeting.speakerNames[seg.speakerId]?.ifBlank { seg.speakerId } ?: seg.speakerId
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.5.dp, spColor, RoundedCornerShape(6.dp))
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .background(spColor, RoundedCornerShape(4.dp))
                                        .clickable { onRenameSpeakers() }
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = displaySpeaker,
                                        color = BooxColors.PaperWhite,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = seg.timestamp,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BooxColors.SlateDark
                                )
                            }
                            Text(text = seg.text, fontSize = 14.sp, color = BooxColors.InkBlack)
                        }
                    }
                }
            }
        }
    }
}

private fun applySpeakerNamesToText(text: String, speakerNames: Map<String, String>): String {
    var out = text
    speakerNames.forEach { (id, name) ->
        if (name.isNotBlank() && name != id) {
            out = out.replace(id, name)
        }
    }
    return out
}

@Composable
private fun SectionBlock(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        HorizontalDivider(color = BooxColors.SlateBorder)
        Text(
            text = title,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = BooxColors.Navy
        )
        content()
    }
}

@Composable
private fun SpeakerRenameDialog(
    speakerIds: List<String>,
    currentMap: Map<String, String>,
    lang: AppLanguage,
    onDismiss: () -> Unit,
    onSave: (Map<String, String>) -> Unit
) {
    val draft = remember(speakerIds, currentMap) {
        mutableStateMapOf<String, String>().apply {
            speakerIds.forEach { id -> put(id, currentMap[id] ?: id) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BooxColors.PaperWhite,
        title = { Text(QalamStrings.renameSpeakers(lang), fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                speakerIds.forEach { id ->
                    OutlinedTextField(
                        value = draft[id] ?: id,
                        onValueChange = { draft[id] = it },
                        label = { Text(id) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            BooxPrimaryButton(
                text = QalamStrings.save(lang),
                onClick = { onSave(draft.toMap()) }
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

private fun formatDuration(seconds: Int): String {
    val s = seconds.coerceAtLeast(0)
    val mins = s / 60
    val rem = s % 60
    return "%02d:%02d".format(mins, rem)
}
