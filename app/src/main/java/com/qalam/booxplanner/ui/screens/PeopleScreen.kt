package com.qalam.booxplanner.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Person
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
import com.qalam.booxplanner.model.AppSettings
import com.qalam.booxplanner.model.PersonProfile
import com.qalam.booxplanner.ui.components.BooxCard
import com.qalam.booxplanner.ui.components.BooxOutlinedButton
import com.qalam.booxplanner.ui.components.BooxPrimaryButton
import com.qalam.booxplanner.ui.theme.BooxColors

@Composable
fun PeopleScreen(
    settings: AppSettings,
    people: List<PersonProfile>,
    onUpsertPerson: (PersonProfile) -> Unit,
    onDeletePerson: (String) -> Unit,
    onInsertTagToDay: (String) -> Unit
) {
    val lang = settings.language
    var showAddDialog by remember { mutableStateOf(false) }
    var editingPerson by remember { mutableStateOf<PersonProfile?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BooxColors.PaperWhite)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (lang == AppLanguage.AR) "الأشخاص والمتابعات (#)" else "People & Follow-ups (#)",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = BooxColors.InkBlack
            )
            BooxPrimaryButton(
                text = if (lang == AppLanguage.AR) "+ إضافة شخص" else "+ Add Person",
                containerColor = BooxColors.Navy,
                onClick = { showAddDialog = true }
            )
        }

        if (people.isEmpty()) {
            BooxCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (lang == AppLanguage.AR)
                        "أضف أسماء فريقك أو الأشخاص الذين تتابع معهم لربط الملاحظات والمتابعات والاجتماعات الفردية (1:1) بوسم #اسم."
                    else
                        "Add team members or contacts here to track open follow-ups and insert #name tags into your daily notes.",
                    fontSize = 13.sp,
                    color = BooxColors.SlateDark
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(people, key = { it.name }) { person ->
                    BooxCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Person, contentDescription = null, tint = BooxColors.Navy, modifier = Modifier.size(20.dp))
                                Column {
                                    Text("#${person.name}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BooxColors.InkBlack)
                                    if (person.role.isNotBlank()) {
                                        Text(person.role, fontSize = 12.sp, color = BooxColors.SlateDark)
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                BooxOutlinedButton(
                                    text = if (lang == AppLanguage.AR) "إدراج في اليوم" else "Tag Today",
                                    onClick = { onInsertTagToDay("#${person.name}") }
                                )
                                BooxOutlinedButton(
                                    text = if (lang == AppLanguage.AR) "تعديل" else "Edit",
                                    borderColor = BooxColors.Navy,
                                    textColor = BooxColors.Navy,
                                    onClick = { editingPerson = person }
                                )
                                IconButton(onClick = { onDeletePerson(person.name) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = BooxColors.Crimson)
                                }
                            }
                        }

                        if (person.followUps.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (lang == AppLanguage.AR) "متابعات مفتوحة:" else "Open Follow-ups:",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = BooxColors.Forest
                            )
                            person.followUps.forEach { fu ->
                                Text("• $fu", fontSize = 12.sp, color = BooxColors.InkBlack)
                            }
                        }
                        if (person.notes.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(person.notes, fontSize = 12.sp, color = BooxColors.SlateDark)
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog || editingPerson != null) {
        val initial = editingPerson
        var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
        var role by remember(initial) { mutableStateOf(initial?.role.orEmpty()) }
        var notes by remember(initial) { mutableStateOf(initial?.notes.orEmpty()) }
        var followUpsText by remember(initial) { mutableStateOf(initial?.followUps?.joinToString("\n").orEmpty()) }

        AlertDialog(
            onDismissRequest = {
                showAddDialog = false
                editingPerson = null
            },
            title = {
                Text(
                    if (initial == null) (if (lang == AppLanguage.AR) "إضافة شخص جديد" else "Add Person")
                    else (if (lang == AppLanguage.AR) "تعديل بيانات الشخص" else "Edit Person"),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(if (lang == AppLanguage.AR) "الاسم" else "Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = role,
                        onValueChange = { role = it },
                        label = { Text(if (lang == AppLanguage.AR) "الدور / المسمى" else "Role") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = followUpsText,
                        onValueChange = { followUpsText = it },
                        label = { Text(if (lang == AppLanguage.AR) "متابعات مفتوحة (سطر لكل متابعة)" else "Follow-ups (one per line)") },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text(if (lang == AppLanguage.AR) "ملاحظات" else "Notes") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        onUpsertPerson(
                            PersonProfile(
                                name = name.trim(),
                                role = role.trim(),
                                notes = notes.trim(),
                                followUps = followUpsText.lines().map { it.trim() }.filter { it.isNotEmpty() }
                            )
                        )
                        showAddDialog = false
                        editingPerson = null
                    }
                ) {
                    Text(if (lang == AppLanguage.AR) "حفظ" else "Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showAddDialog = false
                    editingPerson = null
                }) {
                    Text(if (lang == AppLanguage.AR) "إلغاء" else "Cancel")
                }
            }
        )
    }
}
