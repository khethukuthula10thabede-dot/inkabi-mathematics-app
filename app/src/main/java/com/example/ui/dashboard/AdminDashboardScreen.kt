package com.example.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AccountInvite
import com.example.data.Classroom
import com.example.data.Competition
import com.example.data.PlatformSettings
import com.example.data.UiState
import com.example.data.UserAccount
import com.example.data.UserRole
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InkabiHeaderBanner
import com.example.ui.components.InkabiSloganBackground
import com.example.ui.components.RoleBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatMetricCard
import com.example.ui.messaging.CompetitionsTabContent
import com.example.ui.messaging.MessagesTabContent
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.InkWhite
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.NavyTint
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextSecondary

@Composable
fun AdminDashboardScreen(
    viewModel: DashboardViewModel,
    onOpenClassroom: (Classroom) -> Unit,
    onSignOut: () -> Unit
) {
    val account by viewModel.userProfile.collectAsStateWithLifecycle()
    val classroomsState by viewModel.classroomsState.collectAsStateWithLifecycle()
    val usersState by viewModel.allUsersState.collectAsStateWithLifecycle()
    val invitesState by viewModel.allInvitesState.collectAsStateWithLifecycle()
    val competitionsState by viewModel.competitionsState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val logsState by viewModel.activityLogsState.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val toast by viewModel.toastMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toast) {
        toast?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeToast()
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showInviteDialog by remember { mutableStateOf(false) }
    var editingClassroom by remember { mutableStateOf<Classroom?>(null) }
    var showClassDialog by remember { mutableStateOf(false) }
    var rosterClassroom by remember { mutableStateOf<Classroom?>(null) }
    var deletingClassroom by remember { mutableStateOf<Classroom?>(null) }
    var showCompetitionDialog by remember { mutableStateOf(false) }
    var editingCompetition by remember { mutableStateOf<Competition?>(null) }
    var deletingCompetition by remember { mutableStateOf<Competition?>(null) }

    val classrooms = (classroomsState as? UiState.Success)?.data.orEmpty()
    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val invites = (invitesState as? UiState.Success)?.data.orEmpty()
    val competitions = (competitionsState as? UiState.Success)?.data.orEmpty()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val logs = (logsState as? UiState.Success)?.data.orEmpty()

    val teachers = users.filter { it.parsedRole == UserRole.TEACHER }
    val students = users.filter { it.parsedRole in listOf(UserRole.STUDENT, UserRole.CLASS_REP) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            when (selectedTab) {
                1 -> FloatingActionButton(
                    onClick = { editingClassroom = null; showClassDialog = true },
                    containerColor = GoldPrimary,
                    contentColor = InkWhite,
                    modifier = Modifier.testTag("fab_add_class")
                ) { Icon(Icons.Default.Add, contentDescription = "Create Class") }
                2 -> FloatingActionButton(
                    onClick = { showInviteDialog = true },
                    containerColor = GoldPrimary,
                    contentColor = InkWhite,
                    modifier = Modifier.testTag("fab_add_invite")
                ) { Icon(Icons.Default.PersonAdd, contentDescription = "Invite User") }
                3 -> FloatingActionButton(
                    onClick = { editingCompetition = null; showCompetitionDialog = true },
                    containerColor = GoldPrimary,
                    contentColor = InkWhite,
                    modifier = Modifier.testTag("fab_add_competition")
                ) { Icon(Icons.Default.Add, contentDescription = "Create Competition") }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = InkWhite, tonalElevation = 4.dp) {
                val items = listOf(
                    Triple(0, "Overview", Icons.Default.Dashboard),
                    Triple(1, "Classes", Icons.Default.Class),
                    Triple(2, "Users", Icons.Default.Group),
                    Triple(3, "Compete", Icons.Default.EmojiEvents),
                    Triple(4, "Inbox", Icons.Default.ChatBubble)
                )
                items.forEach { (index, label, icon) ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label, maxLines = 1) },
                        modifier = Modifier.testTag("admin_tab_$index")
                    )
                }
            }
        }
    ) { innerPadding ->
        InkabiSloganBackground(modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())) {
            Column(modifier = Modifier.fillMaxSize()) {
                InkabiHeaderBanner(
                    title = "Admin Command Center",
                    subtitle = account.fullName.ifBlank { account.email },
                    role = UserRole.ADMIN,
                    onSignOut = onSignOut,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
                )

                when (selectedTab) {
                    0 -> AdminOverviewTab(
                        classCount = classrooms.size,
                        teacherCount = teachers.size,
                        studentCount = students.size,
                        competitionCount = competitions.size,
                        lockedCount = users.count { it.locked },
                        logs = logs.map { "${it.action}: ${it.details}" to it.actorName },
                        settings = settings,
                        onSaveSettings = viewModel::updateSettings
                    )
                    1 -> AdminClassesTab(
                        classrooms = classrooms,
                        onOpen = onOpenClassroom,
                        onEdit = { editingClassroom = it; showClassDialog = true },
                        onRoster = { rosterClassroom = it },
                        onDelete = { deletingClassroom = it }
                    )
                    2 -> AdminUsersTab(
                        users = users,
                        invites = invites,
                        onResetDevice = viewModel::resetStudentDevice,
                        onUnlock = viewModel::unlockUser,
                        onPromoteRep = { u ->
                            val next = if (u.parsedRole == UserRole.CLASS_REP) UserRole.STUDENT else UserRole.CLASS_REP
                            viewModel.updateUserRole(u, next)
                        },
                        onToggleActive = viewModel::toggleUserActive,
                        onDeleteInvite = viewModel::deleteInvite
                    )
                    3 -> CompetitionsTabContent(
                        account = account,
                        competitions = competitions,
                        viewModel = viewModel,
                        onEdit = { editingCompetition = it; showCompetitionDialog = true },
                        onDelete = { deletingCompetition = it }
                    )
                    4 -> MessagesTabContent(
                        account = account,
                        messages = messages,
                        directoryUsers = users.filter { it.uid != account.uid },
                        viewModel = viewModel
                    )
                }
            }
        }
    }

    if (showInviteDialog) {
        InviteAccountDialog(
            classrooms = classrooms,
            onSave = viewModel::saveInvite,
            onDismiss = { showInviteDialog = false }
        )
    }
    if (showClassDialog) {
        ClassroomFormDialog(
            existing = editingClassroom,
            teachers = teachers,
            onSave = viewModel::saveClassroom,
            onDismiss = { showClassDialog = false; editingClassroom = null }
        )
    }
    rosterClassroom?.let { cls ->
        ManageRosterDialog(
            classroom = cls,
            students = students,
            onSaveMembers = { viewModel.updateClassroomMembers(cls, it) },
            onAssignRep = { viewModel.assignClassRep(cls, it) },
            onDismiss = { rosterClassroom = null }
        )
    }
    deletingClassroom?.let { cls ->
        ConfirmActionDialog(
            title = "Delete Classroom?",
            message = "Remove '${cls.name}' from the active classroom list?",
            confirmLabel = "Delete",
            onConfirm = { viewModel.deleteClassroom(cls); deletingClassroom = null },
            onDismiss = { deletingClassroom = null }
        )
    }
    if (showCompetitionDialog) {
        CompetitionFormDialog(
            existing = editingCompetition,
            onSave = viewModel::saveCompetition,
            onDismiss = { showCompetitionDialog = false; editingCompetition = null }
        )
    }
    deletingCompetition?.let { comp ->
        ConfirmActionDialog(
            title = "Remove Competition?",
            message = "Delete '${comp.title}' permanently?",
            confirmLabel = "Remove",
            onConfirm = { viewModel.deleteCompetition(comp); deletingCompetition = null },
            onDismiss = { deletingCompetition = null }
        )
    }
}

@Composable
private fun AdminOverviewTab(
    classCount: Int,
    teacherCount: Int,
    studentCount: Int,
    competitionCount: Int,
    lockedCount: Int,
    logs: List<Pair<String, String>>,
    settings: PlatformSettings,
    onSaveSettings: (PlatformSettings) -> Unit
) {
    var supportContact by remember(settings.supportContact) { mutableStateOf(settings.supportContact) }
    var requireDevice by remember(settings.requireDeviceBinding) { mutableStateOf(settings.requireDeviceBinding) }
    var allowJoin by remember(settings.allowStudentJoinRequests) { mutableStateOf(settings.allowStudentJoinRequests) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader("Platform Reports", "Live Firestore metrics & security overview")
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StatMetricCard("Classes", "$classCount", Icons.Default.Class, NavyPrimary, Modifier.weight(1f))
                StatMetricCard("Teachers", "$teacherCount", Icons.Default.People, GoldPrimary, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StatMetricCard("Students & Reps", "$studentCount", Icons.Default.Group, SuccessGreen, Modifier.weight(1f))
                StatMetricCard("Competitions", "$competitionCount", Icons.Default.EmojiEvents, GoldPrimary, Modifier.weight(1f))
            }
        }
        if (lockedCount > 0) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ErrorContainer),
                    border = BorderStroke(1.dp, ErrorCrimson.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Shield, contentDescription = "Locked accounts", tint = ErrorCrimson)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "$lockedCount account(s) locked after 7 failed attempts. Open Users tab to unlock.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ErrorCrimson,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        item { SectionHeader("System Settings", "Protected platform policies") }
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = InkWhite),
                border = BorderStroke(1.dp, SlateBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enforce Single Device Lock", style = MaterialTheme.typography.titleSmall)
                            Text("One active registered device per student", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Switch(checked = requireDevice, onCheckedChange = { requireDevice = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Allow Class Join Requests", style = MaterialTheme.typography.titleSmall)
                            Text("Students can request enrollment via Admin", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Switch(checked = allowJoin, onCheckedChange = { allowJoin = it })
                    }
                    OutlinedTextField(
                        value = supportContact,
                        onValueChange = { supportContact = it },
                        label = { Text("Admin Support Contact") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSaveSettings(
                                settings.copy(
                                    requireDeviceBinding = requireDevice,
                                    allowStudentJoinRequests = allowJoin,
                                    supportContact = supportContact
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save Settings")
                    }
                }
            }
        }

        item { SectionHeader("Recent User Activity", "Immutable security audit log") }
        if (logs.isEmpty()) {
            item {
                EmptyStateCard(Icons.Default.Shield, "No Activity Logged Yet", "Actions such as logins, device resets, and class updates appear here.")
            }
        } else {
            items(logs.take(15)) { (details, actor) ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = InkWhite),
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(details, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = NavyDeep)
                        Text("By: $actor", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminClassesTab(
    classrooms: List<Classroom>,
    onOpen: (Classroom) -> Unit,
    onEdit: (Classroom) -> Unit,
    onRoster: (Classroom) -> Unit,
    onDelete: (Classroom) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SectionHeader("Classrooms", "Create, edit, assign teachers & enroll students") }
        if (classrooms.isEmpty()) {
            item {
                EmptyStateCard(Icons.Default.Class, "No Classrooms Created", "Tap + to create your first mathematics classroom.")
            }
        } else {
            items(classrooms, key = { it.id }) { cls ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(cls) },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = InkWhite),
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cls.name, style = MaterialTheme.typography.titleLarge, color = NavyDeep)
                                Text("${cls.grade} • ${cls.subject}", style = MaterialTheme.typography.bodySmall, color = GoldPrimary, fontWeight = FontWeight.SemiBold)
                            }
                            if (cls.liveActive) {
                                Surface(shape = RoundedCornerShape(50), color = SuccessContainer) {
                                    Text("LIVE", style = MaterialTheme.typography.labelSmall, color = SuccessGreen, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("Teacher: ${cls.teacherName.ifBlank { "Unassigned" }}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Text("Students: ${cls.memberUids.size} • Rep: ${cls.classRepName.ifBlank { "None" }}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onOpen(cls) }) { Text("Open") }
                            OutlinedButton(onClick = { onRoster(cls) }) { Text("Roster") }
                            IconButton(onClick = { onEdit(cls) }) { Icon(Icons.Default.Edit, contentDescription = "Edit class", tint = NavyPrimary) }
                            IconButton(onClick = { onDelete(cls) }) { Icon(Icons.Default.Delete, contentDescription = "Delete class", tint = ErrorCrimson) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminUsersTab(
    users: List<UserAccount>,
    invites: List<AccountInvite>,
    onResetDevice: (UserAccount) -> Unit,
    onUnlock: (UserAccount) -> Unit,
    onPromoteRep: (UserAccount) -> Unit,
    onToggleActive: (UserAccount, Boolean) -> Unit,
    onDeleteInvite: (String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SectionHeader("Registered Users", "Manage roles, Class Reps, lockouts & devices") }
        if (users.isEmpty()) {
            item { EmptyStateCard(Icons.Default.Group, "No Activated Accounts", "Tap + to pre-authorize a teacher, student, or class representative.") }
        } else {
            items(users, key = { it.uid }) { user ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = InkWhite),
                    border = BorderStroke(1.dp, if (user.locked) ErrorCrimson else SlateBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.fullName, style = MaterialTheme.typography.titleMedium, color = NavyDeep, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${user.username} • ${user.email}", style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            RoleBadge(user.parsedRole)
                        }
                        if (user.parsedRole in listOf(UserRole.STUDENT, UserRole.CLASS_REP)) {
                            Text(
                                text = "Device: ${user.registeredDeviceName.ifBlank { "Not registered yet" }}",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                        }
                        if (user.locked) {
                            Text("LOCKED (${user.failedAttempts} failed attempts)", style = MaterialTheme.typography.labelSmall, color = ErrorCrimson, fontWeight = FontWeight.Bold)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (user.parsedRole in listOf(UserRole.STUDENT, UserRole.CLASS_REP)) {
                                OutlinedButton(onClick = { onResetDevice(user) }) {
                                    Icon(Icons.Default.Devices, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Reset Device")
                                }
                                OutlinedButton(onClick = { onPromoteRep(user) }) {
                                    Text(if (user.parsedRole == UserRole.CLASS_REP) "Demote" else "Make Rep")
                                }
                            }
                            if (user.locked) {
                                Button(
                                    onClick = { onUnlock(user) },
                                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary)
                                ) {
                                    Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Unlock")
                                }
                            }
                        }
                        if (user.parsedRole != UserRole.ADMIN) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text(if (user.active) "Account Active" else "Account Deactivated", style = MaterialTheme.typography.bodySmall)
                                Switch(checked = user.active, onCheckedChange = { onToggleActive(user, it) })
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(4.dp)); SectionHeader("Pre-Authorized Invites", "Waiting for Google Sign-In activation") }
        if (invites.isEmpty()) {
            item { EmptyStateCard(Icons.Default.PersonAdd, "No Pending Invites", "Use the + button to authorize teachers, students, or Class Reps.") }
        } else {
            items(invites, key = { it.email }) { inv ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = GoldSoft.copy(alpha = 0.55f)),
                    border = BorderStroke(1.dp, GoldBright.copy(alpha = 0.4f))
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${inv.fullName} (${inv.parsedRole.label})", style = MaterialTheme.typography.titleSmall, color = NavyDeep)
                            Text("${inv.username} • ${inv.email}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        IconButton(onClick = { onDeleteInvite(inv.email) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete invite", tint = ErrorCrimson)
                        }
                    }
                }
            }
        }
    }
}
