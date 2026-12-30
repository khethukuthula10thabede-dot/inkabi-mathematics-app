package com.example.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.Classroom
import com.example.data.Competition
import com.example.data.UserAccount
import com.example.data.UserRole

@Composable
fun InviteAccountDialog(
    classrooms: List<Classroom>,
    onSave: (email: String, username: String, fullName: String, role: UserRole, classIds: List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var fullName by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(UserRole.STUDENT) }
    val selectedClasses = remember { mutableStateListOf<String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Register Account Invite", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Only pre-authorized Google accounts can activate access. Select their exact role below.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Full Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Google Email") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Assigned Username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Account Role", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(UserRole.STUDENT, UserRole.CLASS_REP, UserRole.TEACHER).forEach { role ->
                        FilterChip(
                            selected = selectedRole == role,
                            onClick = { selectedRole = role },
                            label = { Text(role.label) }
                        )
                    }
                }
                if (classrooms.isNotEmpty()) {
                    Text("Initial Classes", style = MaterialTheme.typography.labelLarge)
                    classrooms.forEach { cls ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = cls.id in selectedClasses,
                                onCheckedChange = { checked ->
                                    if (checked) selectedClasses.add(cls.id) else selectedClasses.remove(cls.id)
                                }
                            )
                            Text("${cls.name} (${cls.grade})", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(email, username, fullName, selectedRole, selectedClasses.toList())
                    onDismiss()
                },
                enabled = email.contains("@") && username.trim().length >= 2 && fullName.trim().length >= 2
            ) { Text("Save Invite") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ClassroomFormDialog(
    existing: Classroom?,
    teachers: List<UserAccount>,
    onSave: (
        existingId: String?,
        name: String,
        grade: String,
        subject: String,
        description: String,
        teacherUid: String,
        teacherName: String,
        scheduleText: String,
        liveRoomUrl: String,
        liveRoomTitle: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var grade by remember { mutableStateOf(existing?.grade ?: "Grade 12") }
    var subject by remember { mutableStateOf(existing?.subject ?: "Pure Mathematics") }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var scheduleText by remember { mutableStateOf(existing?.scheduleText ?: "Mon & Wed • 16:00") }
    var liveRoomUrl by remember { mutableStateOf(existing?.liveRoomUrl.orEmpty()) }
    var liveRoomTitle by remember { mutableStateOf(existing?.liveRoomTitle ?: "Live Mathematics Session") }
    var teacherUid by remember { mutableStateOf(existing?.teacherUid.orEmpty()) }
    var teacherName by remember { mutableStateOf(existing?.teacherName.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (existing == null) "Create Classroom" else "Edit Classroom",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Class Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = grade, onValueChange = { grade = it }, label = { Text("Grade") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = scheduleText, onValueChange = { scheduleText = it }, label = { Text("Schedule") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = liveRoomUrl,
                    onValueChange = { liveRoomUrl = it },
                    label = { Text("Free Live Video URL (e.g. Jitsi https://)") },
                    placeholder = { Text("https://meet.jit.si/inkabi-math-12") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = liveRoomTitle, onValueChange = { liveRoomTitle = it }, label = { Text("Live Session Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                Text("Assign Teacher", style = MaterialTheme.typography.labelLarge)
                if (teachers.isEmpty()) {
                    Text("No active teachers registered yet. Invite a teacher first.", style = MaterialTheme.typography.bodySmall)
                } else {
                    teachers.forEach { t ->
                        FilterChip(
                            selected = teacherUid == t.uid,
                            onClick = {
                                teacherUid = t.uid
                                teacherName = t.fullName
                            },
                            label = { Text("${t.fullName} (${t.username})") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        existing?.id, name, grade, subject, description,
                        teacherUid, teacherName, scheduleText, liveRoomUrl, liveRoomTitle
                    )
                    onDismiss()
                },
                enabled = name.trim().length >= 2 && grade.trim().isNotEmpty()
            ) { Text("Save Class") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ManageRosterDialog(
    classroom: Classroom,
    students: List<UserAccount>,
    onSaveMembers: (List<String>) -> Unit,
    onAssignRep: (UserAccount?) -> Unit,
    onDismiss: () -> Unit
) {
    val selected = remember { mutableStateListOf<String>().apply { addAll(classroom.memberUids) } }
    var selectedRepUid by remember { mutableStateOf(classroom.classRepUid) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Roster & Class Rep", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(classroom.name, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                if (students.isEmpty()) {
                    Text("No registered students yet.", style = MaterialTheme.typography.bodySmall)
                } else {
                    students.forEach { s ->
                        val isMember = s.uid in selected
                        val isRep = s.uid == selectedRepUid
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isMember,
                                onCheckedChange = { checked ->
                                    if (checked) selected.add(s.uid)
                                    else {
                                        selected.remove(s.uid)
                                        if (isRep) selectedRepUid = ""
                                    }
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.fullName, style = MaterialTheme.typography.bodyMedium)
                                Text(s.email, style = MaterialTheme.typography.bodySmall)
                            }
                            FilterChip(
                                selected = isRep,
                                onClick = {
                                    if (isRep) selectedRepUid = ""
                                    else {
                                        if (s.uid !in selected) selected.add(s.uid)
                                        selectedRepUid = s.uid
                                    }
                                },
                                label = { Text("Rep") }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveMembers(selected.toList())
                    val repUser = students.firstOrNull { it.uid == selectedRepUid }
                    onAssignRep(repUser)
                    onDismiss()
                }
            ) { Text("Update Roster") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun CompetitionFormDialog(
    existing: Competition?,
    onSave: (
        existingId: String?,
        title: String,
        description: String,
        gradeBand: String,
        deadlineText: String,
        status: String,
        instructions: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var gradeBand by remember { mutableStateOf(existing?.gradeBand ?: "Grades 10–12") }
    var deadlineText by remember { mutableStateOf(existing?.deadlineText ?: "2027-03-31") }
    var status by remember { mutableStateOf(existing?.status ?: "OPEN") }
    var instructions by remember { mutableStateOf(existing?.entryInstructions ?: "Show complete mathematical reasoning and final answer.") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Create Competition" else "Edit Competition") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Competition Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = gradeBand, onValueChange = { gradeBand = it }, label = { Text("Grade Band") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = deadlineText, onValueChange = { deadlineText = it }, label = { Text("Deadline") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Problem / Overview") }, maxLines = 4, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = instructions, onValueChange = { instructions = it }, label = { Text("Entry Instructions") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("OPEN", "CLOSED").forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(existing?.id, title, description, gradeBand, deadlineText, status, instructions)
                    onDismiss()
                },
                enabled = title.trim().length >= 2 && description.trim().isNotEmpty()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
