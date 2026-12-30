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
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Classroom
import com.example.data.UiState
import com.example.data.UserRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InkabiHeaderBanner
import com.example.ui.components.InkabiSloganBackground
import com.example.ui.components.RoleBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatMetricCard
import com.example.ui.components.openSafeHttpsUrl
import com.example.ui.messaging.CompetitionsTabContent
import com.example.ui.messaging.MessagesTabContent
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.InkWhite
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextSecondary

@Composable
fun StudentDashboardScreen(
    viewModel: DashboardViewModel,
    onOpenClassroom: (Classroom) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val account by viewModel.userProfile.collectAsStateWithLifecycle()
    val classroomsState by viewModel.classroomsState.collectAsStateWithLifecycle()
    val competitionsState by viewModel.competitionsState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val toast by viewModel.toastMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toast) {
        toast?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeToast()
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val classrooms = (classroomsState as? UiState.Success)?.data.orEmpty()
    val competitions = (competitionsState as? UiState.Success)?.data.orEmpty()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val isClassRep = account.parsedRole == UserRole.CLASS_REP

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(containerColor = InkWhite, tonalElevation = 4.dp) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Class, contentDescription = "My Classes") },
                    label = { Text("Classes") },
                    modifier = Modifier.testTag("student_tab_0")
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.EmojiEvents, contentDescription = "Competitions") },
                    label = { Text("Compete") },
                    modifier = Modifier.testTag("student_tab_1")
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.ChatBubble, contentDescription = "Messages") },
                    label = { Text(if (isClassRep) "Rep/Admin" else "Admin") },
                    modifier = Modifier.testTag("student_tab_2")
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.Person, contentDescription = "Profile") },
                    label = { Text("Profile") },
                    modifier = Modifier.testTag("student_tab_3")
                )
            }
        }
    ) { innerPadding ->
        InkabiSloganBackground(modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())) {
            Column(modifier = Modifier.fillMaxSize()) {
                InkabiHeaderBanner(
                    title = if (isClassRep) "Class Rep Portal" else "Student Portal",
                    subtitle = account.fullName.ifBlank { account.username },
                    role = account.parsedRole,
                    onSignOut = onSignOut,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
                )

                when (selectedTab) {
                    0 -> LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                StatMetricCard("My Classes", "${classrooms.size}", Icons.Default.School, NavyPrimary, Modifier.weight(1f))
                                StatMetricCard("Live Now", "${classrooms.count { it.liveActive }}", Icons.Default.Videocam, SuccessGreen, Modifier.weight(1f))
                            }
                        }
                        item { SectionHeader("Registered Classrooms", "Open any class for live lessons, whiteboard, materials & marks") }
                        if (classrooms.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    Icons.Default.Class,
                                    "No Classrooms Enrolled Yet",
                                    "Use the Admin tab to request class enrollment from INKABI MATHEMATICS 23RD Admin."
                                )
                            }
                        } else {
                            items(classrooms, key = { it.id }) { cls ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenClassroom(cls) },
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
                                        Text("Teacher: ${cls.teacherName.ifBlank { "Pending" }}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                        Text("Schedule: ${cls.scheduleText.ifBlank { "See announcements" }}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                        Spacer(Modifier.height(10.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { onOpenClassroom(cls) },
                                                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                                            ) { Text("Enter Class") }
                                            if (cls.liveRoomUrl.startsWith("https://")) {
                                                OutlinedButton(onClick = { openSafeHttpsUrl(context, cls.liveRoomUrl) }) {
                                                    Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Join Live")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    1 -> CompetitionsTabContent(
                        account = account,
                        competitions = competitions,
                        viewModel = viewModel,
                        onEdit = {},
                        onDelete = {}
                    )
                    2 -> MessagesTabContent(
                        account = account,
                        messages = messages,
                        directoryUsers = emptyList(),
                        viewModel = viewModel
                    )
                    3 -> LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item { SectionHeader("Personal Profile", "Account & registered device verification") }
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = InkWhite),
                                border = BorderStroke(1.dp, SlateBorder)
                            ) {
                                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                        Text(account.fullName, style = MaterialTheme.typography.titleLarge, color = NavyDeep)
                                        RoleBadge(account.parsedRole)
                                    }
                                    Text("Username: ${account.username}", style = MaterialTheme.typography.bodyMedium)
                                    Text("Email: ${account.email}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                    Spacer(Modifier.height(4.dp))
                                    Surface(shape = RoundedCornerShape(12.dp), color = GoldSoft, modifier = Modifier.fillMaxWidth()) {
                                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Devices, contentDescription = "Registered device", tint = NavyPrimary)
                                            Spacer(Modifier.width(10.dp))
                                            Column {
                                                Text("Registered Device Lock", style = MaterialTheme.typography.labelLarge, color = NavyDeep)
                                                Text(
                                                    text = account.registeredDeviceName.ifBlank { "Binding on next session" },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = TextSecondary
                                                )
                                                Text(
                                                    "Only one active device is permitted. Contact Admin to reset.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = NavyPrimary
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
                                        Text("Sign Out")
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
