package com.qalam.booxplanner.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qalam.booxplanner.model.AppLanguage
import com.qalam.booxplanner.model.NoteLink
import com.qalam.booxplanner.ui.theme.BooxColors
import java.time.LocalDate

@Composable
fun LinkedNotesDialog(
    currentDateIso: String,
    links: List<NoteLink>,
    lang: AppLanguage,
    onAddLink: (targetDateIso: String, note: String) -> Unit,
    onDeleteLink: (Long) -> Unit,
    onJumpToDate: (LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    var targetDateDraft by remember {
        mutableStateOf(
            runCatching { LocalDate.parse(currentDateIso).minusDays(1).toString() }.getOrDefault(currentDateIso)
        )
    }
    var noteDraft by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Link, contentDescription = null, tint = BooxColors.Navy)
                Text(
                    if (lang == AppLanguage.AR) "ربط الملاحظات المتشابهة" else "Linked Notes",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = targetDateDraft,
                    onValueChange = { targetDateDraft = it },
                    label = { Text(if (lang == AppLanguage.AR) "تاريخ اليوم المرتبط (YYYY-MM-DD)" else "Linked Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    label = { Text(if (lang == AppLanguage.AR) "سبب الربط / عنوان قصير" else "Link label / reason") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                BooxPrimaryButton(
                    text = if (lang == AppLanguage.AR) "+ ربط بهذا اليوم" else "+ Link Day",
                    containerColor = BooxColors.Navy,
                    onClick = {
                        val parsed = runCatching { LocalDate.parse(targetDateDraft.trim()) }.getOrNull()
                        if (parsed != null && parsed.toString() != currentDateIso) {
                            onAddLink(parsed.toString(), noteDraft.trim())
                            noteDraft = ""
                        }
                    }
                )

                if (links.isEmpty()) {
                    Text(
                        text = if (lang == AppLanguage.AR) "لا توجد أيام مرتبطة بعد." else "No linked notes yet.",
                        fontSize = 12.sp,
                        color = BooxColors.SlateDark
                    )
                } else {
                    links.forEach { link ->
                        val other = if (link.sourceDateIso == currentDateIso) link.targetDateIso else link.sourceDateIso
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(BooxColors.SubtleTint, RoundedCornerShape(6.dp))
                                .border(1.dp, BooxColors.SlateBorder, RoundedCornerShape(6.dp))
                                .clickable {
                                    runCatching { LocalDate.parse(other) }.getOrNull()?.let(onJumpToDate)
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(other, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = BooxColors.Navy)
                                if (link.note.isNotBlank()) {
                                    Text(link.note, fontSize = 11.sp, color = BooxColors.InkBlack)
                                }
                            }
                            IconButton(onClick = { onDeleteLink(link.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = BooxColors.Crimson)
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
