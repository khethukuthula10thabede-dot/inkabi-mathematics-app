package com.example.ui.messaging

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ChatMessage
import com.example.data.Competition
import com.example.data.CompetitionEntry
import com.example.data.UserAccount
import com.example.data.UserRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.dashboard.DashboardViewModel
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

@Composable
fun CompetitionsTabContent(
    account: UserAccount,
    competitions: List<Competition>,
    viewModel: DashboardViewModel,
    onEdit: (Competition) -> Unit,
    onDelete: (Competition) -> Unit
) {
    val isAdmin = account.parsedRole == UserRole.ADMIN
    val isStudent = account.parsedRole in listOf(UserRole.STUDENT, UserRole.CLASS_REP)
    var activeCompetition by remember { mutableStateOf<Competition?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Mathematics Competitions",
                subtitle = if (isAdmin) "Only Admin can create, edit, and remove competitions" else "View challenges and submit your solutions"
            )
        }
        if (competitions.isEmpty()) {
            item {
                EmptyStateCard(
                    Icons.Default.EmojiEvents,
                    "No Active Competitions",
                    if (isAdmin) "Tap + to launch an INKABI MATHEMATICS 23RD challenge." else "Check back soon for new Olympiad challenges."
                )
            }
        } else {
            items(competitions, key = { it.id }) { comp ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = InkWhite),
                    border = BorderStroke(1.dp, if (comp.status == "OPEN") GoldBright else SlateBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(comp.title, style = MaterialTheme.typography.titleLarge, color = NavyDeep)
                                Text("${comp.gradeBand} • Due: ${comp.deadlineText}", style = MaterialTheme.typography.bodySmall, color = GoldPrimary, fontWeight = FontWeight.SemiBold)
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (comp.status == "OPEN") SuccessContainer else SlateBorder
                            ) {
                                Text(
                                    comp.status,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (comp.status == "OPEN") SuccessGreen else TextSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(comp.description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        if (comp.entryInstructions.isNotBlank()) {
                            Surface(shape = RoundedCornerShape(10.dp), color = GoldSoft.copy(alpha = 0.6f), modifier = Modifier.fillMaxWidth()) {
                                Text(comp.entryInstructions, style = MaterialTheme.typography.bodySmall, color = NavyDeep, modifier = Modifier.padding(10.dp))
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isStudent) {
                                Button(
                                    onClick = { activeCompetition = comp },
                                    enabled = comp.status == "OPEN",
                                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                                ) { Text("Participate / View Entry") }
                            }
                            if (isAdmin) {
                                OutlinedButton(onClick = { activeCompetition = comp }) { Text("View Entries") }
                                IconButton(onClick = { onEdit(comp) }) { Icon(Icons.Default.Edit, contentDescription = "Edit competition", tint = NavyPrimary) }
                                IconButton(onClick = { onDelete(comp) }) { Icon(Icons.Default.Delete, contentDescription = "Remove competition", tint = ErrorCrimson) }
                            }
                        }
                    }
                }
            }
        }
    }

    activeCompetition?.let { comp ->
        val entries by remember(comp.id) { viewModel.observeCompetitionEntries(comp.id) }
            .collectAsStateWithLifecycle(initialValue = emptyList())
        if (isAdmin) {
            AdminCompetitionEntriesDialog(
                competition = comp,
                entries = entries,
                onReview = { studentUid, score, fb ->
                    viewModel.reviewCompetitionEntry(comp.id, studentUid, score, fb)
                },
                onDismiss = { activeCompetition = null }
            )
        } else {
            val myEntry = entries.firstOrNull { it.studentUid == account.uid }
            StudentCompetitionEntryDialog(
                competition = comp,
                existingEntry = myEntry,
                onSubmit = { solution ->
                    viewModel.submitCompetitionEntry(comp.id, solution)
                    activeCompetition = null
                },
                onDismiss = { activeCompetition = null }
            )
        }
    }
}

@Composable
private fun StudentCompetitionEntryDialog(
    competition: Competition,
    existingEntry: CompetitionEntry?,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var solution by remember(existingEntry?.solutionText) { mutableStateOf(existingEntry?.solutionText.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(competition.title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (existingEntry != null && existingEntry.status == "REVIEWED") {
                    Surface(shape = RoundedCornerShape(10.dp), color = SuccessContainer, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Reviewed • Score: ${existingEntry.score}\n${existingEntry.feedback}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SuccessGreen,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = solution,
                    onValueChange = { solution = it },
                    label = { Text("Your Mathematical Solution & Proof") },
                    minLines = 4,
                    maxLines = 8,
                    enabled = existingEntry?.status != "REVIEWED",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            if (existingEntry?.status != "REVIEWED") {
                Button(
                    onClick = { onSubmit(solution) },
                    enabled = solution.trim().length >= 3
                ) { Text(if (existingEntry == null) "Submit Entry" else "Update Entry") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun AdminCompetitionEntriesDialog(
    competition: Competition,
    entries: List<CompetitionEntry>,
    onReview: (studentUid: String, score: Long, feedback: String) -> Unit,
    onDismiss: () -> Unit
) {
    var reviewingEntry by remember { mutableStateOf<CompetitionEntry?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Entries: ${competition.title}", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (entries.isEmpty()) {
                    Text("No student submissions yet.", style = MaterialTheme.typography.bodySmall)
                } else {
                    entries.forEach { entry ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = GoldSoft.copy(alpha = 0.4f)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${entry.studentName} • ${entry.status} (${entry.score})", style = MaterialTheme.typography.titleSmall)
                                Text(entry.solutionText, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                TextButton(onClick = { reviewingEntry = entry }) { Text("Score / Feedback") }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )

    reviewingEntry?.let { entry ->
        var scoreText by remember { mutableStateOf(entry.score.toString()) }
        var feedback by remember { mutableStateOf(entry.feedback) }
        AlertDialog(
            onDismissRequest = { reviewingEntry = null },
            title = { Text("Grade ${entry.studentName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = scoreText,
                        onValueChange = { scoreText = it.filter(Char::isDigit) },
                        label = { Text("Score (0–1000)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = feedback,
                        onValueChange = { feedback = it },
                        label = { Text("Feedback") },
                        maxLines = 3
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onReview(entry.studentUid, scoreText.toLongOrNull() ?: 0L, feedback)
                    reviewingEntry = null
                }) { Text("Save Grade") }
            },
            dismissButton = { TextButton(onClick = { reviewingEntry = null }) { Text("Cancel") } }
        )
    }
}

@Composable
fun MessagesTabContent(
    account: UserAccount,
    messages: List<ChatMessage>,
    directoryUsers: List<UserAccount>,
    viewModel: DashboardViewModel
) {
    val isAdmin = account.parsedRole == UserRole.ADMIN
    val isClassRep = account.parsedRole == UserRole.CLASS_REP
    var selectedChannel by remember { mutableStateOf("PRIVATE_ADMIN") }
    var subject by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var selectedRecipient by remember { mutableStateOf<UserAccount?>(null) }

    val channelMessages = messages.filter { it.channel == selectedChannel }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Communication",
                subtitle = "Private Admin messaging & separate Class Representative channel"
            )
        }
        if (isAdmin || isClassRep) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedChannel == "PRIVATE_ADMIN",
                        onClick = { selectedChannel = "PRIVATE_ADMIN" },
                        label = { Text("Private Admin") }
                    )
                    FilterChip(
                        selected = selectedChannel == "CLASS_REP_ADMIN",
                        onClick = { selectedChannel = "CLASS_REP_ADMIN" },
                        label = { Text("Class Rep Channel") }
                    )
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = InkWhite),
                border = BorderStroke(1.dp, SlateBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (isAdmin) "Send Message" else if (selectedChannel == "CLASS_REP_ADMIN") "Message Admin (Class Rep Channel)" else "Send Private Message to Admin",
                        style = MaterialTheme.typography.titleSmall,
                        color = NavyDeep
                    )
                    if (isAdmin && directoryUsers.isNotEmpty()) {
                        val candidates = if (selectedChannel == "CLASS_REP_ADMIN") {
                            directoryUsers.filter { it.parsedRole == UserRole.CLASS_REP }
                        } else {
                            directoryUsers
                        }
                        if (candidates.isEmpty()) {
                            Text("No recipients in this channel yet.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        } else {
                            candidates.take(6).forEach { candidate ->
                                FilterChip(
                                    selected = selectedRecipient?.uid == candidate.uid,
                                    onClick = { selectedRecipient = candidate },
                                    label = { Text("${candidate.fullName} (${candidate.parsedRole.label})") }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text("Subject") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("Message") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val canSend = subject.trim().isNotEmpty() && body.trim().isNotEmpty() &&
                        (!isAdmin || selectedRecipient != null)
                    Button(
                        onClick = {
                            val rUid = if (isAdmin) selectedRecipient?.uid ?: "" else "ADMIN"
                            val rName = if (isAdmin) selectedRecipient?.fullName ?: "" else "Admin"
                            viewModel.sendMessage(selectedChannel, rUid, rName, subject, body)
                            subject = ""
                            body = ""
                        },
                        enabled = canSend,
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Send Message")
                    }
                }
            }
        }
        if (channelMessages.isEmpty()) {
            item {
                EmptyStateCard(
                    Icons.Default.ChatBubble,
                    "No Messages Yet",
                    "Messages in this secure channel appear here in real time."
                )
            }
        } else {
            items(channelMessages, key = { it.id }) { msg ->
                val unread = !msg.readByRecipient && msg.senderUid != account.uid
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = if (unread) GoldSoft else InkWhite),
                    border = BorderStroke(1.dp, if (unread) GoldPrimary else SlateBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(msg.subject, style = MaterialTheme.typography.titleSmall, color = NavyDeep)
                            Text(msg.senderRole, style = MaterialTheme.typography.labelSmall, color = GoldPrimary)
                        }
                        Text("From: ${msg.senderName} → To: ${msg.recipientName}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Text(msg.body, style = MaterialTheme.typography.bodyMedium)
                        if (unread) {
                            TextButton(onClick = { viewModel.markMessageRead(msg.id) }) { Text("Mark as Read") }
                        }
                    }
                }
            }
        }
    }
}
