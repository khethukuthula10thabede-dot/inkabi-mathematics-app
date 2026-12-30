package com.example.ui.classroom

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Announcement
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Assessment
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InkabiSloganBackground
import com.example.ui.components.SectionHeader
import com.example.ui.components.openSafeHttpsUrl
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.InkWhite
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ClassroomDetailScreen(
    viewModel: ClassroomViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val classroom by viewModel.classroom.collectAsStateWithLifecycle()
    val materials by viewModel.materials.collectAsStateWithLifecycle()
    val assessments by viewModel.assessments.collectAsStateWithLifecycle()
    val marks by viewModel.marks.collectAsStateWithLifecycle()
    val announcements by viewModel.announcements.collectAsStateWithLifecycle()
    val attendance by viewModel.attendance.collectAsStateWithLifecycle()
    val strokes by viewModel.strokes.collectAsStateWithLifecycle()
    val toast by viewModel.toast.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toast) {
        toast?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeToast()
        }
    }

    val canManage = viewModel.canManageClass
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Overview", "Whiteboard", "Materials", "Tests & Marks", "Notices", "Attendance")

    var showMaterialDialog by remember { mutableStateOf(false) }
    var showAssessmentDialog by remember { mutableStateOf(false) }
    var showAnnouncementDialog by remember { mutableStateOf(false) }
    var gradingAssessment by remember { mutableStateOf<Assessment?>(null) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (canManage) {
                when (selectedTab) {
                    2 -> FloatingActionButton(onClick = { showMaterialDialog = true }, containerColor = GoldPrimary, contentColor = InkWhite) {
                        Icon(Icons.Default.Add, contentDescription = "Add study material")
                    }
                    3 -> FloatingActionButton(onClick = { showAssessmentDialog = true }, containerColor = GoldPrimary, contentColor = InkWhite) {
                        Icon(Icons.Default.Add, contentDescription = "Create test or exam")
                    }
                    4 -> FloatingActionButton(onClick = { showAnnouncementDialog = true }, containerColor = GoldPrimary, contentColor = InkWhite) {
                        Icon(Icons.Default.Add, contentDescription = "Post announcement")
                    }
                }
            }
        }
    ) { innerPadding ->
        InkabiSloganBackground(modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Navy Header Bar
                Surface(
                    color = NavyDeep,
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = GoldBright)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(classroom.name, style = MaterialTheme.typography.titleLarge, color = InkWhite)
                                Text("${classroom.grade} • ${classroom.subject}", style = MaterialTheme.typography.bodySmall, color = GoldBright)
                            }
                            if (classroom.liveActive) {
                                Surface(shape = RoundedCornerShape(50), color = SuccessContainer, modifier = Modifier.padding(end = 12.dp)) {
                                    Text("LIVE", style = MaterialTheme.typography.labelSmall, color = SuccessGreen, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                                }
                            }
                        }

                        ScrollableTabRow(
                            selectedTabIndex = selectedTab,
                            containerColor = NavyDeep,
                            contentColor = GoldBright,
                            edgePadding = 12.dp
                        ) {
                            tabs.forEachIndexed { idx, label ->
                                Tab(
                                    selected = selectedTab == idx,
                                    onClick = { selectedTab = idx },
                                    text = { Text(label, color = if (selectedTab == idx) GoldBright else InkWhite.copy(alpha = 0.72f)) }
                                )
                            }
                        }
                    }
                }

                when (selectedTab) {
                    // 0. Overview: Teacher Info, Live Video Classroom, Student List
                    0 -> {
                        var liveUrl by remember(classroom.liveRoomUrl) { mutableStateOf(classroom.liveRoomUrl) }
                        var liveTitle by remember(classroom.liveRoomTitle) { mutableStateOf(classroom.liveRoomTitle) }
                        var liveActive by remember(classroom.liveActive) { mutableStateOf(classroom.liveActive) }

                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = NavyPrimary),
                                    border = BorderStroke(1.dp, GoldBright.copy(alpha = 0.5f))
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Videocam, contentDescription = "Live classroom", tint = GoldBright)
                                            Spacer(Modifier.width(8.dp))
                                            Text("Live Video Classroom", style = MaterialTheme.typography.titleLarge, color = InkWhite)
                                        }
                                        Text(
                                            classroom.liveRoomTitle.ifBlank { "Scheduled Live Mathematics Session" },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = GoldSoft
                                        )
                                        if (canManage) {
                                            OutlinedTextField(
                                                value = liveUrl,
                                                onValueChange = { liveUrl = it },
                                                label = { Text("Free Room URL (https://meet.jit.si/...)", color = GoldSoft) },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            OutlinedTextField(
                                                value = liveTitle,
                                                onValueChange = { liveTitle = it },
                                                label = { Text("Session Topic", color = GoldSoft) },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                                Text("Broadcast Live Status", color = InkWhite, style = MaterialTheme.typography.bodySmall)
                                                Switch(checked = liveActive, onCheckedChange = { liveActive = it })
                                            }
                                            Button(
                                                onClick = { viewModel.updateLiveRoom(liveUrl, liveTitle, liveActive) },
                                                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                                                modifier = Modifier.fillMaxWidth()
                                            ) { Text("Save Live Room Settings") }
                                        }
                                        Button(
                                            onClick = {
                                                val target = classroom.liveRoomUrl.ifBlank { "https://meet.jit.si/inkabi-math-${classroom.id.take(12)}" }
                                                openSafeHttpsUrl(context, target)
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = GoldBright, contentColor = NavyDeep),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Join Live Lesson", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            item {
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = InkWhite),
                                    border = BorderStroke(1.dp, SlateBorder)
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Teacher & Schedule", style = MaterialTheme.typography.titleMedium, color = NavyDeep)
                                        Text("Teacher: ${classroom.teacherName.ifBlank { "To be assigned" }}", style = MaterialTheme.typography.bodyMedium)
                                        Text("Class Rep: ${classroom.classRepName.ifBlank { "Not assigned" }}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                        Text("Schedule: ${classroom.scheduleText.ifBlank { "TBD" }}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                        if (classroom.description.isNotBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(classroom.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                        }
                                    }
                                }
                            }
                            item { SectionHeader("Enrolled Students (${classroom.memberUids.size})") }
                            if (classroom.memberUids.isEmpty()) {
                                item { EmptyStateCard(Icons.Default.FactCheck, "No Students Yet", "Admin can enroll students from the Admin Classes tab.") }
                            } else {
                                items(classroom.memberUids) { studentUid ->
                                    Card(
                                        shape = RoundedCornerShape(14.dp),
                                        colors = CardDefaults.cardColors(containerColor = InkWhite),
                                        border = BorderStroke(1.dp, SlateBorder)
                                    ) {
                                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Student ID: ${studentUid.take(16)}…", style = MaterialTheme.typography.labelMedium, color = NavyDeep)
                                                if (studentUid == classroom.classRepUid) {
                                                    Text("Class Representative", style = MaterialTheme.typography.labelSmall, color = GoldPrimary, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                            if (canManage) {
                                                IconButton(onClick = { viewModel.removeStudent(studentUid) }) {
                                                    Icon(Icons.Default.PersonRemove, contentDescription = "Remove student", tint = ErrorCrimson)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 1. Collaborative Whiteboard
                    1 -> WhiteboardPanel(
                        strokes = strokes,
                        canClearBoard = canManage,
                        onCommitStroke = viewModel::addStroke,
                        onUndoMine = viewModel::undoMyLastStroke,
                        onClearBoard = viewModel::clearBoard
                    )

                    // 2. Study Materials
                    2 -> LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item { SectionHeader("Study Materials", "Notes, worksheets, and past papers") }
                        if (materials.isEmpty()) {
                            item { EmptyStateCard(Icons.Default.MenuBook, "No Materials Uploaded", if (canManage) "Tap + to upload a study resource link or note." else "Your teacher has not posted study materials yet.") }
                        } else {
                            items(materials, key = { it.id }) { m ->
                                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = InkWhite), border = BorderStroke(1.dp, SlateBorder)) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Text(m.title, style = MaterialTheme.typography.titleMedium, color = NavyDeep, modifier = Modifier.weight(1f))
                                            Surface(shape = RoundedCornerShape(50), color = GoldSoft) {
                                                Text(m.category, style = MaterialTheme.typography.labelSmall, color = NavyPrimary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                            }
                                        }
                                        if (m.description.isNotBlank()) Text(m.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                        Text("By ${m.uploadedByName}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (m.linkUrl.startsWith("https://")) {
                                                OutlinedButton(onClick = { openSafeHttpsUrl(context, m.linkUrl) }) { Text("Open Resource") }
                                            }
                                            if (canManage) {
                                                IconButton(onClick = { viewModel.deleteMaterial(m.id) }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete material", tint = ErrorCrimson)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3. Tests, Examinations & Marks
                    3 -> LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item { SectionHeader("Tests & Examinations", "Assessments & schedules") }
                        if (assessments.isEmpty()) {
                            item { EmptyStateCard(Icons.Default.Assignment, "No Tests Scheduled", if (canManage) "Tap + to create a test or examination." else "Upcoming tests and exams will appear here.") }
                        } else {
                            items(assessments, key = { it.id }) { a ->
                                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = InkWhite), border = BorderStroke(1.dp, SlateBorder)) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                            Text(a.title, style = MaterialTheme.typography.titleMedium, color = NavyDeep)
                                            Surface(shape = RoundedCornerShape(50), color = GoldSoft) {
                                                Text(a.kind, style = MaterialTheme.typography.labelSmall, color = NavyPrimary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                            }
                                        }
                                        Text("${a.totalMarks} marks • ${a.durationMinutes} min • Due: ${a.dueDateText.ifBlank { "TBD" }}", style = MaterialTheme.typography.labelMedium, color = GoldPrimary)
                                        if (a.instructions.isNotBlank()) Text(a.instructions, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                        if (canManage) {
                                            OutlinedButton(onClick = { gradingAssessment = a }) { Text("Enter / Update Mark") }
                                        }
                                    }
                                }
                            }
                        }
                        item { Spacer(Modifier.height(6.dp)); SectionHeader(if (canManage) "Recorded Marks" else "My Private Results") }
                        if (marks.isEmpty()) {
                            item { EmptyStateCard(Icons.Default.Assignment, "No Marks Recorded", "Marks are strictly isolated per student.") }
                        } else {
                            items(marks, key = { it.id }) { mk ->
                                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = InkWhite), border = BorderStroke(1.dp, SlateBorder)) {
                                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(mk.assessmentTitle, style = MaterialTheme.typography.titleSmall, color = NavyDeep)
                                            Text(mk.studentName, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                            if (mk.feedback.isNotBlank()) Text(mk.feedback, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                        }
                                        Surface(shape = RoundedCornerShape(12.dp), color = SuccessContainer) {
                                            Text(
                                                "${mk.score}/${mk.totalMarks}",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = SuccessGreen,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 4. Announcements
                    4 -> LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item { SectionHeader("Classroom Announcements") }
                        if (announcements.isEmpty()) {
                            item { EmptyStateCard(Icons.Default.Announcement, "No Announcements Yet", if (canManage) "Tap + to notify the class." else "Class updates will appear here.") }
                        } else {
                            items(announcements, key = { it.id }) { ann ->
                                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = InkWhite), border = BorderStroke(1.dp, SlateBorder)) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(ann.title, style = MaterialTheme.typography.titleMedium, color = NavyDeep)
                                        Text(ann.body, style = MaterialTheme.typography.bodyMedium)
                                        Text("${ann.authorName} (${ann.authorRole})", style = MaterialTheme.typography.labelSmall, color = GoldPrimary)
                                    }
                                }
                            }
                        }
                    }

                    // 5. Attendance
                    5 -> {
                        val todayKey = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item { SectionHeader("Attendance", "Date: $todayKey") }
                            if (canManage && classroom.memberUids.isNotEmpty()) {
                                items(classroom.memberUids) { sUid ->
                                    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = InkWhite), border = BorderStroke(1.dp, SlateBorder)) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text("Student: ${sUid.take(18)}…", style = MaterialTheme.typography.labelMedium, color = NavyDeep)
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                listOf("PRESENT", "LATE", "ABSENT").forEach { st ->
                                                    OutlinedButton(onClick = { viewModel.markAttendance(todayKey, sUid, "Student ${sUid.take(6)}", st) }) {
                                                        Text(st)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (attendance.isEmpty()) {
                                item { EmptyStateCard(Icons.Default.FactCheck, "No Attendance Logs", "Attendance entries appear here once marked.") }
                            } else {
                                items(attendance, key = { it.id }) { att ->
                                    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = InkWhite), border = BorderStroke(1.dp, SlateBorder)) {
                                        Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Column {
                                                Text(att.studentName, style = MaterialTheme.typography.titleSmall, color = NavyDeep)
                                                Text(att.dateKey, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                            }
                                            Surface(shape = RoundedCornerShape(50), color = GoldSoft) {
                                                Text(att.status, style = MaterialTheme.typography.labelSmall, color = NavyPrimary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMaterialDialog) {
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Notes") }
        var url by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showMaterialDialog = false },
            title = { Text("Add Study Material") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Summary / Notes") }, maxLines = 3)
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category (Notes/Worksheet/Video)") }, singleLine = true)
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Secure Link (https://...)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = { viewModel.addMaterial(title, desc, category, url); showMaterialDialog = false }, enabled = title.trim().length >= 2) { Text("Upload") }
            },
            dismissButton = { TextButton(onClick = { showMaterialDialog = false }) { Text("Cancel") } }
        )
    }

    if (showAssessmentDialog) {
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var kind by remember { mutableStateOf("TEST") }
        var marksStr by remember { mutableStateOf("50") }
        var durStr by remember { mutableStateOf("60") }
        var due by remember { mutableStateOf("") }
        var instr by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAssessmentDialog = false },
            title = { Text("Create Test / Examination") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("TEST", "EXAM").forEach { k -> FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(k) }) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = marksStr, onValueChange = { marksStr = it.filter(Char::isDigit) }, label = { Text("Marks") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = durStr, onValueChange = { durStr = it.filter(Char::isDigit) }, label = { Text("Minutes") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = due, onValueChange = { due = it }, label = { Text("Date / Due") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Topics Covered") }, maxLines = 2)
                    OutlinedTextField(value = instr, onValueChange = { instr = it }, label = { Text("Instructions") }, maxLines = 2)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addAssessment(title, desc, kind, marksStr.toLongOrNull() ?: 50L, durStr.toLongOrNull() ?: 60L, due, instr)
                        showAssessmentDialog = false
                    },
                    enabled = title.trim().length >= 2
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showAssessmentDialog = false }) { Text("Cancel") } }
        )
    }

    if (showAnnouncementDialog) {
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAnnouncementDialog = false },
            title = { Text("Post Announcement") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Message") }, minLines = 3, maxLines = 6)
                }
            },
            confirmButton = {
                Button(onClick = { viewModel.addAnnouncement(title, body); showAnnouncementDialog = false }, enabled = title.trim().length >= 2 && body.trim().isNotEmpty()) { Text("Post") }
            },
            dismissButton = { TextButton(onClick = { showAnnouncementDialog = false }) { Text("Cancel") } }
        )
    }

    gradingAssessment?.let { assessment ->
        var studentUid by remember { mutableStateOf(classroom.memberUids.firstOrNull().orEmpty()) }
        var studentName by remember { mutableStateOf("") }
        var scoreStr by remember { mutableStateOf("") }
        var feedback by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { gradingAssessment = null },
            title = { Text("Enter Mark: ${assessment.title}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = studentUid, onValueChange = { studentUid = it }, label = { Text("Student UID") }, singleLine = true)
                    OutlinedTextField(value = studentName, onValueChange = { studentName = it }, label = { Text("Student Name") }, singleLine = true)
                    OutlinedTextField(value = scoreStr, onValueChange = { scoreStr = it.filter(Char::isDigit) }, label = { Text("Score (0–${assessment.totalMarks})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(value = feedback, onValueChange = { feedback = it }, label = { Text("Feedback") }, maxLines = 2)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveMark(assessment, studentUid.trim(), studentName.trim().ifBlank { "Student" }, scoreStr.toLongOrNull() ?: 0L, feedback)
                        gradingAssessment = null
                    },
                    enabled = studentUid.trim().isNotEmpty() && scoreStr.isNotEmpty()
                ) { Text("Save Mark") }
            },
            dismissButton = { TextButton(onClick = { gradingAssessment = null }) { Text("Cancel") } }
        )
    }
}
