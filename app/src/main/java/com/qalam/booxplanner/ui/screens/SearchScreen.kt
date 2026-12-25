package com.qalam.booxplanner.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qalam.booxplanner.data.DayNotesZipReader
import com.qalam.booxplanner.data.GlobalSearchEngine
import com.qalam.booxplanner.model.AppLanguage
import com.qalam.booxplanner.model.AppSettings
import com.qalam.booxplanner.model.Appointment
import com.qalam.booxplanner.model.DailyNote
import com.qalam.booxplanner.model.GlobalSearchResult
import com.qalam.booxplanner.model.MeetingRecord
import com.qalam.booxplanner.model.SearchResultKind
import com.qalam.booxplanner.ui.components.BooxCard
import com.qalam.booxplanner.ui.components.BooxChip
import com.qalam.booxplanner.ui.theme.BooxColors
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    settings: AppSettings,
    allDailyNotes: List<DailyNote>,
    allAppointments: List<Appointment>,
    allMeetings: List<MeetingRecord>,
    dayNotesArchive: DayNotesZipReader.DnArchive?,
    onJumpToDay: (LocalDate) -> Unit,
    onOpenMeeting: (Long) -> Unit
) {
    val lang = settings.language
    var query by remember { mutableStateOf("") }
    var filterKind by remember { mutableStateOf<SearchResultKind?>(null) }

    val dayNotesTextMap = remember(dayNotesArchive) {
        dayNotesArchive?.days?.mapValues { it.value.text }.orEmpty()
    }

    val results = remember(query, filterKind, allDailyNotes, allAppointments, allMeetings, dayNotesTextMap) {
        GlobalSearchEngine.search(
            query = query,
            dailyNotes = allDailyNotes,
            appointments = allAppointments,
            meetings = allMeetings,
            dayNotesTextByDate = dayNotesTextMap,
            filterKind = filterKind
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BooxColors.PaperWhite)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (lang == AppLanguage.AR) "البحث الشامل" else "Global Search",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = BooxColors.InkBlack
        )

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear")
                    }
                }
            },
            placeholder = {
                Text(
                    if (lang == AppLanguage.AR) "ابحث في الملاحظات، المواعيد، الاجتماعات، وDayNotes (يتجاهل الهمزات والتشكيل)..."
                    else "Search notes, appointments, meetings, transcripts, and DayNotes..."
                )
            }
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BooxChip(
                label = if (lang == AppLanguage.AR) "الكل" else "All",
                selected = filterKind == null,
                onClick = { filterKind = null }
            )
            BooxChip(
                label = if (lang == AppLanguage.AR) "الملاحظات" else "Notes",
                selected = filterKind == SearchResultKind.NOTE,
                onClick = { filterKind = SearchResultKind.NOTE }
            )
            BooxChip(
                label = if (lang == AppLanguage.AR) "المواعيد والمهام" else "Events & Tasks",
                selected = filterKind == SearchResultKind.APPOINTMENT,
                onClick = { filterKind = SearchResultKind.APPOINTMENT }
            )
            BooxChip(
                label = if (lang == AppLanguage.AR) "الاجتماعات" else "Meetings",
                selected = filterKind == SearchResultKind.MEETING,
                onClick = { filterKind = SearchResultKind.MEETING }
            )
            BooxChip(
                label = "DayNotes",
                selected = filterKind == SearchResultKind.DAYNOTES,
                onClick = { filterKind = SearchResultKind.DAYNOTES }
            )
        }

        if (query.isBlank()) {
            BooxCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (lang == AppLanguage.AR)
                        "اكتب كلمة أو جملة للبحث الفوري في جميع أيامك، المواعيد، تفريغ الاجتماعات، وصفحات DayNotes.\nيدعم البحث العربي الذكي (يتجاهل الهمزات والتاء المربوطة والتشكيل)."
                    else
                        "Type a word or phrase to search offline across all notes, events, meeting transcripts, and DayNotes.",
                    fontSize = 13.sp,
                    color = BooxColors.SlateDark
                )
            }
        } else if (results.isEmpty()) {
            BooxCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (lang == AppLanguage.AR) "لا توجد نتائج مطابقة لـ «$query»." else "No results found for \"$query\".",
                    fontSize = 13.sp,
                    color = BooxColors.SlateDark
                )
            }
        } else {
            Text(
                text = if (lang == AppLanguage.AR) "النتائج: ${results.size}" else "${results.size} result(s)",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = BooxColors.Navy
            )
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(results) { item ->
                    SearchResultCard(
                        item = item,
                        lang = lang,
                        onClick = {
                            if (item.kind == SearchResultKind.MEETING && item.meetingId != null) {
                                onOpenMeeting(item.meetingId)
                            } else {
                                runCatching { LocalDate.parse(item.dateIso) }.getOrNull()?.let(onJumpToDay)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchResultCard(
    item: GlobalSearchResult,
    lang: AppLanguage,
    onClick: () -> Unit
) {
    val icon = when (item.kind) {
        SearchResultKind.NOTE -> Icons.Default.Description
        SearchResultKind.APPOINTMENT -> Icons.Default.CalendarToday
        SearchResultKind.MEETING -> Icons.Default.Mic
        SearchResultKind.DAYNOTES -> Icons.Default.Description
    }
    val kindLabel = when (item.kind) {
        SearchResultKind.NOTE -> if (lang == AppLanguage.AR) "ملاحظة" else "Note"
        SearchResultKind.APPOINTMENT -> if (lang == AppLanguage.AR) "موعد/مهمة" else "Event"
        SearchResultKind.MEETING -> if (lang == AppLanguage.AR) "اجتماع" else "Meeting"
        SearchResultKind.DAYNOTES -> "DayNotes"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(BooxColors.PaperWhite, RoundedCornerShape(6.dp))
            .border(1.25.dp, BooxColors.SlateBorder, RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = BooxColors.Navy, modifier = Modifier.size(18.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = BooxColors.InkBlack,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "$kindLabel • ${item.dateIso}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = BooxColors.Navy
                )
            }
            if (item.snippet.isNotBlank()) {
                Text(
                    text = item.snippet,
                    fontSize = 12.sp,
                    color = BooxColors.SlateDark,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
